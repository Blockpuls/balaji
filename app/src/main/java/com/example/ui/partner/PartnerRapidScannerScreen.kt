package com.example.ui.partner

import android.app.Activity
import android.content.Context
import android.hardware.input.InputManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.view.InputDevice
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.TimeAndUpiUtils
import kotlinx.coroutines.delay

private const val DUPLICATE_SCAN_WINDOW_MS = 3_500L

private fun detectExternalScanners(context: Context): List<String> {
    val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager ?: return emptyList()
    val found = mutableListOf<String>()
    im.inputDeviceIds.forEach { id ->
        val device = im.getInputDevice(id) ?: return@forEach
        val isKeyboard = (device.sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD
        val isExternal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            device.isExternal
        } else {
            !device.isVirtual
        }
        val isAlphaKeyboard = device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
        if (isKeyboard && isExternal && isAlphaKeyboard) {
            found.add(device.name.ifBlank { "HID QR Scanner #$id" })
        }
    }
    return found.distinct()
}

/**
 * Rapid QR / Code Scanning Mode for Delivery Partners:
 * - USB / Bluetooth / Keyboard Wedge HID QR scanner auto-read + manual fast entry
 * - Duplicate scan cooldown protection (prevents double-processing same token)
 * - Auto-refocus for continuous scanning without tapping
 * - Keeps screen awake via FLAG_KEEP_SCREEN_ON
 * - Live scanner connect/disconnect detection + reconnect button
 * - ToneGenerator beep feedback + green/red result banner
 * - Live CameraX preview intentionally disabled (CameraX deps commented out in protected build.gradle.kts)
 */
@Composable
fun PartnerRapidScannerScreen(
    partnerProfile: DeliveryPartnerProfile?,
    factories: List<Factory>,
    selectedFactoryId: String,
    logs: List<VerificationLog>,
    rapidResult: Pair<Boolean, String>?,
    isBusy: Boolean,
    onSelectFactory: (String) -> Unit,
    onVerifyCode: (factoryId: String, shift: String, code: String, onDone: (Boolean) -> Unit) -> Unit,
    onClearResult: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    var selectedShift by remember { mutableStateOf("Morning") }
    var codeInput by remember { mutableStateOf("") }
    var lastScannedToken by remember { mutableStateOf("") }
    var lastScannedTimeMs by remember { mutableStateOf(0L) }
    var duplicateWarning by remember { mutableStateOf<String?>(null) }
    var connectedScanners by remember { mutableStateOf(detectExternalScanners(context)) }
    var focusTrigger by remember { mutableStateOf(0) }

    // Keep screen ON while Rapid Scanning Mode is active
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Listen to USB / Bluetooth HID scanner connect & disconnect events live
    DisposableEffect(context) {
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                connectedScanners = detectExternalScanners(context)
                focusTrigger++
            }
            override fun onInputDeviceRemoved(deviceId: Int) {
                connectedScanners = detectExternalScanners(context)
            }
            override fun onInputDeviceChanged(deviceId: Int) {
                connectedScanners = detectExternalScanners(context)
            }
        }
        im?.registerInputDeviceListener(listener, null)
        onDispose {
            im?.unregisterInputDeviceListener(listener)
        }
    }

    val toneGen = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { toneGen?.release() } }
    }

    // Keep focus inside input field so USB/Bluetooth keyboard-wedge scans land automatically
    LaunchedEffect(focusTrigger) {
        delay(120L)
        runCatching { focusRequester.requestFocus() }
    }

    val assignedIds = remember(partnerProfile) {
        val list = mutableListOf<String>()
        if (!partnerProfile?.assignedFactoryId.isNullOrBlank()) list.add(partnerProfile!!.assignedFactoryId)
        partnerProfile?.assignedFactoryIds?.filter { it.isNotBlank() }?.let { list.addAll(it) }
        list.distinct()
    }
    val assignedFactories = remember(factories, assignedIds) {
        if (assignedIds.isEmpty()) emptyList()
        else factories.filter { it.id in assignedIds }
    }
    val activeFactoryId = selectedFactoryId.takeIf { it in assignedIds }
        ?: assignedIds.firstOrNull().orEmpty()
    val shiftOpen = TimeAndUpiUtils.isShiftQrOpen(selectedShift)

    fun triggerVerify(rawOverride: String? = null) {
        val token = (rawOverride ?: codeInput).replace("\n", "").replace("\r", "").trim()
        if (token.isEmpty() || isBusy) {
            codeInput = ""
            focusTrigger++
            return
        }
        val now = System.currentTimeMillis()
        if (token.equals(lastScannedToken, ignoreCase = true) && (now - lastScannedTimeMs) < DUPLICATE_SCAN_WINDOW_MS) {
            duplicateWarning = "Duplicate scan blocked ($token). 3 sec wait karein ya agla code scan karein."
            runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_NACK, 180) }
            codeInput = ""
            focusTrigger++
            return
        }
        if (activeFactoryId.isBlank()) {
            duplicateWarning = "Pehle apni assigned factory select karein."
            runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_NACK, 180) }
            codeInput = ""
            focusTrigger++
            return
        }
        if (!shiftOpen) {
            duplicateWarning = TimeAndUpiUtils.shiftAvailabilityLabel(selectedShift)
            runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_NACK, 180) }
            codeInput = ""
            focusTrigger++
            return
        }
        duplicateWarning = null
        lastScannedToken = token
        lastScannedTimeMs = now
        codeInput = ""
        onVerifyCode(activeFactoryId, selectedShift, token) { ok ->
            runCatching {
                toneGen?.startTone(
                    if (ok) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_NACK,
                    220
                )
            }
            focusTrigger++
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Rapid Verify Mode", showBack = true, onBackClick = onBack)
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Scanner Status & Screen Awake Card
            item {
                val hasScanner = connectedScanners.isNotEmpty()
                HairlineCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = if (hasScanner) TagMintBg else StatusWarnBg,
                    borderColor = if (hasScanner) EmeraldPrimary.copy(alpha = 0.45f) else StatusWarnFg.copy(alpha = 0.35f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (hasScanner) Icons.Outlined.BluetoothConnected else Icons.Outlined.UsbOff,
                                    contentDescription = "Scanner status",
                                    tint = if (hasScanner) TagMintFg else StatusWarnFg,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = if (hasScanner) "Scanner Connected" else "External Scanner Disconnected",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hasScanner) TagMintFg else StatusWarnFg
                                    )
                                    Text(
                                        text = if (hasScanner) connectedScanners.joinToString(", ")
                                        else "USB / Bluetooth QR scanner connect karein ya Manual / Fast Entry use karein.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hasScanner) TagMintFg else StatusWarnFg
                                    )
                                }
                            }
                            SoftTag("Screen ON", TagMintBg, TagMintFg)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedEmeraldPill(
                                text = "Reconnect / Refocus",
                                icon = Icons.Outlined.Refresh,
                                onClick = {
                                    connectedScanners = detectExternalScanners(context)
                                    duplicateWarning = null
                                    focusTrigger++
                                },
                                modifier = Modifier.testTag("scanner_reconnect_button")
                            )
                            Text(
                                text = "CameraX locked in Gradle — HID wedge mode active.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Assigned Factory Selector
            item {
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Assigned Factory (${assignedIds.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (assignedIds.isEmpty()) {
                            Text("Admin ne abhi koi factory assign nahi ki hai.", style = MaterialTheme.typography.bodySmall, color = StatusErrorFg)
                        } else {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                assignedIds.forEach { fid ->
                                    val label = assignedFactories.firstOrNull { it.id == fid }?.name
                                        ?: partnerProfile?.assignedFactoryName?.takeIf { it.isNotBlank() && partnerProfile.assignedFactoryId == fid }
                                        ?: "Factory ${fid.take(6)}"
                                    FilterChip(
                                        selected = activeFactoryId == fid,
                                        onClick = { onSelectFactory(fid); focusTrigger++ },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        Text("Shift (IST Window)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Morning", "Evening").forEach { s ->
                                FilterChip(
                                    selected = selectedShift == s,
                                    onClick = { selectedShift = s; focusTrigger++ },
                                    label = { Text(s) }
                                )
                            }
                        }
                        SoftTag(
                            text = TimeAndUpiUtils.shiftAvailabilityLabel(selectedShift),
                            backgroundColor = if (shiftOpen) TagMintBg else StatusWarnBg,
                            contentColor = if (shiftOpen) TagMintFg else StatusWarnFg
                        )
                    }
                }
            }

            // Rapid Input Card (Auto-reads Enter/Newline wedge suffix!)
            item {
                HairlineCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary.copy(alpha = 0.5f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Continuous Scan / Code Input", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            SoftTag("Auto-Verify", TagLavenderBg, TagLavenderFg)
                        }
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { incoming ->
                                if (incoming.contains('\n') || incoming.contains('\r')) {
                                    triggerVerify(incoming)
                                } else {
                                    codeInput = incoming
                                }
                            },
                            label = { Text("QR Token / Group Code / Delivery OTP") },
                            supportingText = { Text("USB/Bluetooth wedge scanner Enter bhejte hi automatic verify ho jayega (duplicate block active).") },
                            singleLine = false,
                            maxLines = 2,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { triggerVerify() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("rapid_scanner_input")
                        )
                        if (duplicateWarning != null) {
                            Surface(
                                color = StatusWarnBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = StatusWarnFg, modifier = Modifier.size(18.dp))
                                    Text(duplicateWarning.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusWarnFg, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        SolidEmeraldButton(
                            text = if (isBusy) "Verifying..." else "Verify & Ready for Next",
                            icon = Icons.Outlined.QrCodeScanner,
                            enabled = !isBusy && activeFactoryId.isNotBlank() && codeInput.isNotBlank() && shiftOpen,
                            onClick = { triggerVerify() },
                            modifier = Modifier.fillMaxWidth().testTag("rapid_scanner_verify_button")
                        )
                    }
                }
            }

            // Green / Red Flash Result Indicator
            if (rapidResult != null) {
                val (isOk, msg) = rapidResult
                item {
                    Surface(
                        color = if (isOk) TagMintBg else StatusErrorBg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, if (isOk) EmeraldPrimary else StatusErrorFg, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isOk) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = if (isOk) TagMintFg else StatusErrorFg,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isOk) TagMintFg else StatusErrorFg,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onClearResult) {
                                Icon(Icons.Outlined.Close, contentDescription = "Dismiss", tint = if (isOk) TagMintFg else StatusErrorFg)
                            }
                        }
                    }
                }
            }

            item {
                Text("Recent Immutable Verification Logs (${logs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(logs.sortedByDescending { it.createdAt }.take(12)) { log ->
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${log.shift} · Qty ${log.verifiedQuantity} · ${log.dateString}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            if (log.groupCode.isNotBlank()) {
                                Text("Code: ${log.groupCode}", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            }
                            if (log.failureReason.isNotBlank()) {
                                Text(log.failureReason, style = MaterialTheme.typography.bodySmall, color = StatusErrorFg)
                            }
                        }
                        SoftTag(
                            text = log.result,
                            backgroundColor = if (log.result == "SUCCESS") TagMintBg else StatusErrorBg,
                            contentColor = if (log.result == "SUCCESS") TagMintFg else StatusErrorFg
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PartnerFactoryAddRequestDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        name: String,
        address: String,
        city: String,
        pin: String,
        phone: String,
        lat: Double,
        lng: Double,
        contactPerson: String,
        reason: String
    ) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Jaipur") }
    var pin by remember { mutableStateOf("303007") }
    var contactPerson by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf("") }
    var lngText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request New Factory", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Factory Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Full Address / Block *") }, modifier = Modifier.fillMaxWidth(), maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = pin, onValueChange = { pin = it }, label = { Text("PIN") }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                OutlinedTextField(value = contactPerson, onValueChange = { contactPerson = it }, label = { Text("Contact Person") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Contact Number") }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Request Reason") }, modifier = Modifier.fillMaxWidth(), maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = latText, onValueChange = { latText = it }, label = { Text("Lat (opt)") }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(value = lngText, onValueChange = { lngText = it }, label = { Text("Lng (opt)") }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                OutlinedEmeraldPill(
                    text = "Open in Google Maps",
                    icon = Icons.Outlined.Map,
                    onClick = {
                        TimeAndUpiUtils.openInGoogleMaps(
                            context,
                            latText.toDoubleOrNull() ?: 26.8124,
                            lngText.toDoubleOrNull() ?: 75.5515,
                            name.ifBlank { "Bagru Industrial Area" }
                        )
                    }
                )
            }
        },
        confirmButton = {
            SolidEmeraldButton(
                text = "Submit",
                enabled = !isBusy && name.isNotBlank() && address.isNotBlank(),
                onClick = {
                    onSubmit(
                        name,
                        address,
                        city,
                        pin,
                        phone,
                        latText.toDoubleOrNull() ?: 0.0,
                        lngText.toDoubleOrNull() ?: 0.0,
                        contactPerson.trim(),
                        reason.trim()
                    )
                    onDismiss()
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
