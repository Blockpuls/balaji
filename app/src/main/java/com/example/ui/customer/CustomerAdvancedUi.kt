package com.example.ui.customer

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.PlanPhotoImage
import com.example.util.TimeAndUpiUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Optional foreground GPS capture using standard Android LocationManager
 * (play-services-location is commented out in protected build.gradle.kts).
 * Never blocks delivery if permission is denied or GPS is unavailable.
 */
@Composable
fun CustomerGpsCaptureCard(
    profile: UserProfile?,
    onLocationCaptured: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    var statusNote by remember { mutableStateOf("") }

    @SuppressLint("MissingPermission")
    fun captureBestLastKnown() {
        try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val gps = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val net = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            val best = gps ?: net
            if (best != null) {
                onLocationCaptured(best.latitude, best.longitude)
                statusNote = "GPS captured: ${"%.5f".format(best.latitude)}, ${"%.5f".format(best.longitude)}"
            } else {
                statusNote = "Location abhi available nahi hai (device GPS on karke retry karein). Delivery block nahi hogi."
            }
        } catch (e: Exception) {
            statusNote = "Location access unavailable: ${e.message ?: "skipped"}."
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) captureBestLastKnown()
        else statusNote = "Permission denied — location optional hai, delivery continue rahegi."
    }

    HairlineCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.MyLocation, contentDescription = null, tint = EmeraldPrimary)
                Text("Delivery GPS Location (Optional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            val savedText = if (profile?.locationCaptured == true) {
                "Saved: ${"%.5f".format(profile.latitude)}, ${"%.5f".format(profile.longitude)}"
            } else {
                "Not captured yet (Optional — does not block delivery)"
            }
            Text(savedText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (statusNote.isNotBlank()) {
                Text(statusNote, style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedEmeraldPill(
                    text = if (profile?.locationCaptured == true) "Update GPS" else "Capture GPS",
                    icon = Icons.Outlined.LocationOn,
                    onClick = {
                        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (hasFine || hasCoarse) captureBestLastKnown()
                        else permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    },
                    modifier = Modifier.testTag("capture_gps_button")
                )
                if (profile?.locationCaptured == true) {
                    OutlinedEmeraldPill(
                        text = "Open Map",
                        icon = Icons.Outlined.Map,
                        onClick = {
                            TimeAndUpiUtils.openInGoogleMaps(context, profile.latitude, profile.longitude, profile.displayName)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun CustomerFactoryRequestCard(
    factories: List<Factory>,
    myRequests: List<FactoryRequest>,
    isBusy: Boolean,
    onSubmitFactoryRequest: (
        name: String, address: String, city: String, pinCode: String,
        phone: String, lat: Double, lng: Double,
        contactPerson: String, reason: String, onSuccess: () -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    var showForm by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Jaipur") }
    var pin by remember { mutableStateOf("303007") }
    var contactPerson by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf("") }
    var lngText by remember { mutableStateOf("") }

    HairlineCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Factory, contentDescription = null, tint = EmeraldPrimary)
                    Text("Factory Add Request", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                OutlinedEmeraldPill(
                    text = if (showForm) "Close" else "Request New",
                    onClick = { showForm = !showForm },
                    modifier = Modifier.testTag("cust_toggle_factory_req")
                )
            }
            Text(
                "Available factories: ${factories.size}. Agar aapki factory list me nahi hai to request bhejein (Admin approval ke baad link hogi).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (showForm) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Factory Name *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Full Address / Plot / RIICO Block *") }, modifier = Modifier.fillMaxWidth(), maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = pin, onValueChange = { pin = it }, label = { Text("PIN") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                OutlinedTextField(value = contactPerson, onValueChange = { contactPerson = it }, label = { Text("Contact Person (Optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Contact Number (Optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Request Reason (Optional)") }, modifier = Modifier.fillMaxWidth(), maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = latText, onValueChange = { latText = it }, label = { Text("Latitude (opt)") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(value = lngText, onValueChange = { lngText = it }, label = { Text("Longitude (opt)") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedEmeraldPill(
                        text = "Open Maps",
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
                    SolidEmeraldButton(
                        text = "Submit Request",
                        enabled = !isBusy && name.isNotBlank() && address.isNotBlank(),
                        onClick = {
                            onSubmitFactoryRequest(
                                name, address, city, pin, phone,
                                latText.toDoubleOrNull() ?: 0.0,
                                lngText.toDoubleOrNull() ?: 0.0,
                                contactPerson.trim(),
                                reason.trim()
                            ) {
                                name = ""; address = ""; contactPerson = ""; phone = ""; reason = ""; latText = ""; lngText = ""
                                showForm = false
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("cust_submit_factory_req")
                    )
                }
            }

            myRequests.take(3).forEach { req ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.factoryName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(req.address, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        SoftTag(
                            text = req.status,
                            backgroundColor = if (req.status == "Approved") TagMintBg else StatusWarnBg,
                            contentColor = if (req.status == "Approved") TagMintFg else StatusWarnFg
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-featured Base Plan Checkout & UPI 10-Min Rotation Screen:
 * - Duration selector (1, 3, 7, 15, 30 Days)
 * - Shift selector (Morning, Evening, Both)
 * - Meal quantity stepper
 * - Beneficiary booking (Self vs Other Person with Factory + Universal Code)
 * - Single UPI Payment System using Admin-configured UPI ID (Android UPI app chooser)
 * - Mandatory UTR verification before Admin approves and activates the subscription
 */
@Composable
fun CustomerExtendedCheckoutScreen(
    config: CustomerFeatureConfig,
    selectedPlan: SubscriptionPlan?,
    activePlans: List<SubscriptionPlan>,
    factories: List<Factory>,
    upiAccounts: List<UpiAccount>,
    universalCodes: List<UniversalCode>,
    payments: List<PaymentRecord>,
    profile: UserProfile?,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onSelectPlan: (SubscriptionPlan?) -> Unit,
    onSubmitExtendedPayment: (
        plan: SubscriptionPlan?, durationDays: Int, shift: String, qty: Int,
        amount: Double, expectedAmount: Double, utr: String, proofNote: String,
        screenshotNote: String, assignedUpi: UpiAccount?,
        beneficiaryName: String, beneficiaryPhone: String,
        beneficiaryFactoryId: String, beneficiaryFactoryName: String,
        beneficiaryAddress: String, universalCodeId: String,
        paymentMethod: String, screenshotUrl: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var step by remember { mutableStateOf(1) } // 1 = Shift & Days, 2 = Payment & UTR
    var durationDays by remember { mutableStateOf(30) }
    var shift by remember(selectedPlan) { mutableStateOf(selectedPlan?.shift?.ifBlank { "Both" } ?: "Both") }
    var qty by remember { mutableStateOf(1) }
    var bookForOther by remember { mutableStateOf(false) }
    var benName by remember { mutableStateOf("") }
    var benPhone by remember { mutableStateOf("") }
    var benFactoryId by remember { mutableStateOf(profile?.factoryId.orEmpty()) }
    var benAddress by remember { mutableStateOf("") }
    var universalCodeInput by remember { mutableStateOf("") }
    var upiAppLaunched by remember { mutableStateOf(false) }
    var upiLaunchError by remember { mutableStateOf<String?>(null) }
    var copiedUpi by remember { mutableStateOf(false) }
    var utr by remember { mutableStateOf("") }
    var confirmUtr by remember { mutableStateOf("") }
    var confirmedCheckbox by remember { mutableStateOf(false) }
    var proofNote by remember { mutableStateOf("") }

    // Single UPI source: prioritize Admin Settings UPI ID & Name, defaulting to paytmqr5ga4pv@ptys
    val activeUpi = remember(config.upiId, config.upiAccountName, upiAccounts) {
        val resolvedUpi = config.upiId.trim().ifBlank {
            upiAccounts.firstOrNull { it.active && it.upiId.isNotBlank() }?.upiId?.trim()
                ?: TimeAndUpiUtils.DEFAULT_UPI_ID
        }
        val resolvedName = config.upiAccountName.trim().ifBlank { TimeAndUpiUtils.DEFAULT_MERCHANT_NAME }
        UpiAccount(
            id = "admin_upi_config",
            upiId = resolvedUpi,
            accountName = resolvedName,
            qrImageUrl = config.defaultQrUrl.trim()
        )
    }

    val plan = selectedPlan ?: activePlans.firstOrNull()
    val basePrice30Both = plan?.price ?: 3600.0
    val shiftsPerDay = if (shift.equals("Both", true)) 2 else 1
    val totalMeals = durationDays * shiftsPerDay * qty
    val computedTotal = TimeAndUpiUtils.calculateShiftDayWisePrice(
        monthlyBothPrice = basePrice30Both,
        selectedDays = durationDays,
        shift = shift,
        mealQuantity = qty
    )
    val perMealRate = TimeAndUpiUtils.calculateShiftDayWisePrice(basePrice30Both, 1, "Morning", 1)
    val perDayRate = TimeAndUpiUtils.calculateShiftDayWisePrice(basePrice30Both, 1, shift, qty)

    val dateRangeText = remember(durationDays) {
        val fmt = SimpleDateFormat("dd MMM", Locale.US)
        val start = Calendar.getInstance()
        val end = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, durationDays - 1) }
        "${fmt.format(start.time)} – ${fmt.format(end.time)}"
    }

    val selectedBenFactory = factories.firstOrNull { it.id == benFactoryId }
    val isCrossFactory = bookForOther && selectedBenFactory != null &&
        profile?.factoryId?.isNotBlank() == true &&
        selectedBenFactory.id != profile.factoryId
    val matchingUniversalCode = universalCodes.firstOrNull {
        it.active && !it.revoked && it.code.equals(universalCodeInput.trim(), ignoreCase = true)
    }

    val cleanUtr = utr.trim()
    val cleanConfirmUtr = confirmUtr.trim()
    val utrMatches = cleanUtr.length >= 6 && cleanUtr.equals(cleanConfirmUtr, ignoreCase = true)

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Header matching Reference Screenshots 4, 5 & 2
        RoleTopBar(
            title = if (step == 1) "Select Shift & Package Days" else "Payment & UTR",
            showBack = true,
            onBackClick = { if (step == 2) step = 1 else onBack() },
            actions = {
                TextButton(onClick = onBack) {
                    Text("Cancel", color = InkSecondary, style = MaterialTheme.typography.labelLarge)
                }
            }
        )

        // Two-Step Progress Indicator Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(1 to "1. Shift & Days", 2 to "2. Payment & UTR").forEach { (num, label) ->
                val isActive = step == num
                Surface(
                    color = if (isActive) DeepForest else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { if (num == 1 || plan != null) step = num }
                        .testTag("checkout_step_$num")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (banner != null) {
                CustomerFeedbackBanner(banner = banner, onDismiss = onDismissBanner)
            }

            if (step == 1) {
                // Switch plan strip if user opened checkout directly
                if (activePlans.size > 1) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activePlans.forEach { p ->
                            val isSel = p.id == plan?.id
                            FilterChip(
                                selected = isSel,
                                onClick = { onSelectPlan(p) },
                                label = { Text("${p.name} (${TimeAndUpiUtils.formatInr(p.price)})") }
                            )
                        }
                    }
                }

                // Compact Selected Plan Summary Card (matching Reference Screenshot 4)
                if (plan != null) {
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EmeraldSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                PlanPhotoImage(
                                    photoValue = plan.photoUrl,
                                    contentDescription = plan.name
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "30d Both (60 meals): ${TimeAndUpiUtils.formatInr(basePrice30Both)} · ${TimeAndUpiUtils.formatInr(perMealRate)}/meal · ${TimeAndUpiUtils.formatInr(perDayRate)}/day",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldDarkText,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // 1. Select Delivery Shift * (vertical selectable cards)
                Text("1. Select Delivery Shift *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple("Morning", "Morning Only", "1 Tiffin / day"),
                        Triple("Evening", "Evening Only", "1 Tiffin / day"),
                        Triple("Both", "Morning & Evening Both", "2 Tiffins / day")
                    ).forEach { (key, title, subtitle) ->
                        val enabled = when (key) {
                            "Morning" -> plan?.morningAvailable != false
                            "Evening" -> plan?.eveningAvailable != false
                            else -> plan?.morningAvailable != false && plan?.eveningAvailable != false
                        }
                        val isSelected = shift.equals(key, true)
                        Surface(
                            color = if (isSelected) EmeraldSoft else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (isSelected) 1.8.dp else 1.dp,
                                color = if (isSelected) EmeraldPrimary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = enabled) { shift = key }
                                .testTag("shift_card_${key.lowercase()}")
                        ) {
                            val shiftPrice = TimeAndUpiUtils.calculateShiftDayWisePrice(basePrice30Both, durationDays, key, qty)
                            val shiftMeals = durationDays * (if (key == "Both") 2 else 1) * qty
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (enabled) MaterialTheme.colorScheme.onSurface else InkTertiary
                                    )
                                    Text(
                                        text = if (enabled) "$subtitle · $shiftMeals meals (${durationDays}d)" else "Not available for this plan",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (enabled) {
                                    Text(
                                        text = TimeAndUpiUtils.formatInr(shiftPrice),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isSelected) DeepForest else EmeraldDarkText,
                                        modifier = Modifier.padding(end = 6.dp)
                                    )
                                }
                                RadioButton(
                                    selected = isSelected,
                                    enabled = enabled,
                                    onClick = { if (enabled) shift = key }
                                )
                            }
                        }
                    }
                }

                // 2. Select Package Duration * (2-column grid matching Reference Screenshot 4)
                Text("2. Select Package Duration *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                val durationRows = listOf(listOf(1, 3), listOf(7, 15), listOf(30))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    durationRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { d ->
                                val isSel = durationDays == d
                                val priceForD = TimeAndUpiUtils.calculateShiftDayWisePrice(
                                    monthlyBothPrice = basePrice30Both,
                                    selectedDays = d,
                                    shift = shift,
                                    mealQuantity = qty
                                )
                                val mealsForD = d * shiftsPerDay * qty
                                val dLabel = when (d) {
                                    1 -> "1 Day"
                                    3 -> "3 Days Trial"
                                    else -> "$d Days"
                                }
                                Surface(
                                    color = if (isSel) Color(0xFFF3ECE4) else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (isSel) 2.dp else 1.dp,
                                        color = if (isSel) Color(0xFFC27B43) else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { durationDays = d }
                                        .testTag("duration_card_$d")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = dLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = TimeAndUpiUtils.formatInr(priceForD),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = DeepForest
                                        )
                                        Text(
                                            text = "$mealsForD meals · ${if (shift == "Both") "Both" else shift}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Quantity Stepper
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Meal Quantity", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text("$totalMeals total deliveries · $dateRangeText", style = MaterialTheme.typography.bodySmall, color = EmeraldDarkText)
                        }
                        QuantityStepperPill(
                            quantity = qty,
                            onDecrement = { if (qty > 1) qty-- },
                            onIncrement = { if (qty < 20) qty++ }
                        )
                    }
                }

                // Book for Self vs Other Person (Beneficiary — preserved!)
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Book Meal for Someone Else?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Same factory: group code. Different factory: Universal Code.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = bookForOther, onCheckedChange = { bookForOther = it })
                        }
                        if (bookForOther) {
                            OutlinedTextField(value = benName, onValueChange = { benName = it }, label = { Text("Beneficiary Name *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(value = benPhone, onValueChange = { benPhone = it }, label = { Text("Beneficiary Phone *") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                            Text("Beneficiary Factory", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                factories.forEach { f ->
                                    FilterChip(
                                        selected = benFactoryId == f.id,
                                        onClick = { benFactoryId = f.id },
                                        label = { Text(f.name) }
                                    )
                                }
                            }
                            OutlinedTextField(value = benAddress, onValueChange = { benAddress = it }, label = { Text("Gate / Delivery Address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            if (isCrossFactory) {
                                OutlinedTextField(
                                    value = universalCodeInput,
                                    onValueChange = { universalCodeInput = it.uppercase() },
                                    label = { Text("Universal Code (Admin Approved) *") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                Text(
                                    if (matchingUniversalCode != null) "Valid code (${matchingUniversalCode.usedCount}/${matchingUniversalCode.maxUses} used)"
                                    else "Cross-factory booking requires an Admin-approved Universal Code.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (matchingUniversalCode != null) EmeraldDarkText else StatusWarnFg
                                )
                            }
                        }
                    }
                }

                // Bottom Summary Card matching Reference Screenshot 4
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Selected Shift:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(if (shift == "Both") "Both Morning & Evening" else "$shift Only", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Duration & Total Meals:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$durationDays Days · $totalMeals Deliveries", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Schedule:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(dateRangeText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Total Payable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(TimeAndUpiUtils.formatInr(computedTotal), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = DeepForest)
                        }
                    }
                }

                SolidEmeraldButton(
                    text = "Proceed to Payment Page (${TimeAndUpiUtils.formatInr(computedTotal)}) →",
                    height = 52.dp,
                    enabled = plan != null && (!bookForOther || (benName.isNotBlank() && benPhone.isNotBlank() && (!isCrossFactory || matchingUniversalCode != null))),
                    onClick = { step = 2 },
                    modifier = Modifier.fillMaxWidth().testTag("proceed_to_payment_button")
                )
            } else {
                // Step 2: Payment & UTR (Reference Screenshot 2 — WITHOUT payment screenshot upload!)
                val txNote = "Balaji Tiffin ${plan?.name.orEmpty().take(14)} ${durationDays}d $shift"

                // Top Summary Card
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(plan?.name ?: "Tiffin Plan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(TimeAndUpiUtils.formatInr(computedTotal), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "$durationDays Days · ${if (shift == "Both") "Both Morning & Evening" else "$shift Only"} ($totalMeals deliveries)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Payable Amount", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(TimeAndUpiUtils.formatInr(computedTotal), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = DeepForest)
                        }
                    }
                }

                // Centered QR Code + UPI ID + Copy + Pay Using UPI Card
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(210.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                config.defaultQrUrl.startsWith("https://", true) || config.defaultQrUrl.startsWith("http://", true) -> {
                                    AsyncImage(
                                        model = config.defaultQrUrl.trim(),
                                        contentDescription = "Admin Payment QR Code",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                activeUpi.upiId.equals(TimeAndUpiUtils.DEFAULT_UPI_ID, ignoreCase = true) -> {
                                    Image(
                                        painter = painterResource(id = R.drawable.default_payment_qr),
                                        contentDescription = "Balaji Tiffin Default UPI QR Code",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                else -> {
                                    val dynamicQr = TimeAndUpiUtils.buildUpiPaymentUri(
                                        activeUpi.upiId, activeUpi.accountName, computedTotal, txNote
                                    ).toString()
                                    DeliveryQrCodeView(code = dynamicQr, modifier = Modifier.fillMaxSize())
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = activeUpi.upiId,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        clipboard.setText(AnnotatedString(activeUpi.upiId))
                                        copiedUpi = true
                                    }
                                    .testTag("copy_upi_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (copiedUpi) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                        contentDescription = "Copy UPI ID",
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(if (copiedUpi) "Copied" else "Copy", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        Text(
                            text = activeUpi.accountName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        SolidEmeraldButton(
                            text = "Pay Using UPI · ${TimeAndUpiUtils.formatInr(computedTotal)}",
                            icon = Icons.Outlined.OpenInNew,
                            height = 48.dp,
                            onClick = {
                                upiLaunchError = null
                                val launchRes = TimeAndUpiUtils.launchUpiApp(
                                    context = context,
                                    upiId = activeUpi.upiId,
                                    payeeName = activeUpi.accountName,
                                    amount = computedTotal,
                                    note = txNote,
                                    targetPackage = null
                                )
                                if (launchRes.isSuccess) upiAppLaunched = true
                                else upiLaunchError = "UPI app open nahi hua: ${launchRes.exceptionOrNull()?.message ?: "No UPI app found."}"
                            },
                            modifier = Modifier.fillMaxWidth().testTag("direct_upi_launch_button")
                        )

                        if (upiLaunchError != null) {
                            Text(upiLaunchError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusErrorFg)
                        }
                        if (upiAppLaunched) {
                            Surface(color = StatusWarnBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "Important: Payment complete karne ke baad neeche exact UTR Number daalein. Subscription sirf Admin Approval ke baad activate hoga.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusWarnFg,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }

                // Mandatory UTR + Confirm UTR + Confirmation Checkbox (NO screenshot upload!)
                Text("UPI UTR / Transaction Reference Number *", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = utr,
                    onValueChange = { utr = it.filter { ch -> ch.isLetterOrDigit() } },
                    placeholder = { Text("E.G. 612345678901") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("checkout_utr_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Text("Confirm UTR Number (Re-enter to Verify) *", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = confirmUtr,
                    onValueChange = { confirmUtr = it.filter { ch -> ch.isLetterOrDigit() } },
                    placeholder = { Text("RE-ENTER EXACT 12-DIGIT UTR") },
                    singleLine = true,
                    isError = confirmUtr.isNotBlank() && !utrMatches,
                    supportingText = {
                        if (confirmUtr.isNotBlank() && !utrMatches) {
                            Text("Both UTR numbers must match (minimum 6 characters).", color = StatusErrorFg)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("checkout_confirm_utr_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                // Confirmation Checkbox Card matching Reference Screenshot 2
                Surface(
                    color = EmeraldSoft.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { confirmedCheckbox = !confirmedCheckbox }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = confirmedCheckbox,
                            onCheckedChange = { confirmedCheckbox = it },
                            modifier = Modifier.testTag("checkout_confirm_checkbox")
                        )
                        Text(
                            text = "I confirm that I have completed the UPI payment to ${activeUpi.upiId} and verified my UTR reference number above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DeepForest
                        )
                    }
                }

                Text(
                    "No payment screenshot required. Duplicate UTR numbers are strictly blocked.",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkTertiary
                )

                SolidEmeraldButton(
                    text = if (isBusy) "Submitting..." else "Submit Payment & Confirm UTR",
                    height = 52.dp,
                    enabled = !isBusy && utrMatches && confirmedCheckbox && activeUpi.upiId.isNotBlank(),
                    onClick = {
                        onSubmitExtendedPayment(
                            plan, durationDays, shift, qty,
                            computedTotal, computedTotal, cleanUtr, proofNote,
                            "",
                            activeUpi,
                            if (bookForOther) benName else "",
                            if (bookForOther) benPhone else "",
                            if (bookForOther) benFactoryId else "",
                            if (bookForOther) selectedBenFactory?.name.orEmpty() else "",
                            if (bookForOther) benAddress else "",
                            if (isCrossFactory) matchingUniversalCode?.id.orEmpty() else "",
                            "UPI",
                            ""
                        ) {
                            utr = ""; confirmUtr = ""; proofNote = ""; confirmedCheckbox = false; upiAppLaunched = false; step = 1
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("checkout_submit_button")
                )
            }

            // Recent Payments History
            Text("Payment History (${payments.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            payments.sortedByDescending { it.createdAt }.take(10).forEach { pay ->
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${pay.planName} (${pay.selectedDurationDays.takeIf { it > 0 } ?: pay.durationDays}d · ${pay.shift})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("${TimeAndUpiUtils.formatInr(pay.amount)} · UTR: ${pay.utr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (pay.assignedUpiId.isNotBlank()) {
                                Text("UPI: ${pay.assignedUpiId}", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            }
                            if (pay.beneficiaryName.isNotBlank()) {
                                Text("For: ${pay.beneficiaryName} (${pay.beneficiaryFactoryName})", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText)
                            }
                            if (pay.rejectionReason.isNotBlank()) {
                                Text("Reason: ${pay.rejectionReason}", style = MaterialTheme.typography.labelSmall, color = StatusErrorFg)
                            }
                        }
                        SoftTag(
                            text = pay.status,
                            backgroundColor = when (pay.status) {
                                "Approved" -> TagMintBg
                                "Rejected", "Refunded" -> StatusErrorBg
                                else -> StatusWarnBg
                            },
                            contentColor = when (pay.status) {
                                "Approved" -> TagMintFg
                                "Rejected", "Refunded" -> StatusErrorFg
                                else -> StatusWarnFg
                            }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
