package com.example.ui.partner

import android.app.Activity
import android.media.AudioManager
import android.media.ToneGenerator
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

/**
 * Rapid QR / Code Scanning Mode for Delivery Partners:
 * - Factory & Shift selector (Morning 4 AM+ / Evening 1 PM+ IST)
 * - Keeps screen awake via FLAG_KEEP_SCREEN_ON
 * - ToneGenerator beep feedback + green/red result banner
 * - Per-beneficiary breakdown & total quantity ("Vijay – 2, Rahul – 1, Total – 3")
 * - Auto-clears token field immediately for continuous rapid scanning
 * - Honest CameraX blocker banner (CameraX deps are commented out in protected build.gradle.kts)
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
    var selectedShift by remember { mutableStateOf("Morning") }
    var codeInput by remember { mutableStateOf("") }

    // Keep screen ON while Rapid Scanning Mode is active
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val toneGen = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { toneGen?.release() } }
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

    fun triggerVerify() {
        val token = codeInput.trim()
        if (token.isEmpty() || isBusy) return
        onVerifyCode(activeFactoryId, selectedShift, token) { ok ->
            runCatching {
                toneGen?.startTone(
                    if (ok) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_NACK,
                    220
                )
            }
            codeInput = ""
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
            // CameraX limitation notice (honest blocker reporting)
            item {
                Surface(
                    color = StatusWarnBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = StatusWarnFg, modifier = Modifier.size(18.dp))
                        Text(
                            "Live CameraX preview disabled hai kyunki protected app/build.gradle.kts me CameraX dependencies commented out hain. Screen Awake ON hai — Bluetooth/USB QR scanner wedge ya fast code entry se lagatar verify karein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusWarnFg
                        )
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
                                        onClick = { onSelectFactory(fid) },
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
                                    onClick = { selectedShift = s },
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

            // Rapid Input Card
            item {
                HairlineCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary.copy(alpha = 0.5f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Continuous Scan / Code Input", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it },
                            label = { Text("QR Token / Group Code / Delivery OTP") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { triggerVerify() }),
                            modifier = Modifier.fillMaxWidth().testTag("rapid_scanner_input")
                        )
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
    onSubmit: (name: String, address: String, city: String, pin: String, phone: String, lat: Double, lng: Double) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Jaipur") }
    var pin by remember { mutableStateOf("303007") }
    var phone by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf("") }
    var lngText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request New Factory", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Factory Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address / Block *") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = pin, onValueChange = { pin = it }, label = { Text("PIN") }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Contact Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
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
                    onSubmit(name, address, city, pin, phone, latText.toDoubleOrNull() ?: 0.0, lngText.toDoubleOrNull() ?: 0.0)
                    onDismiss()
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
