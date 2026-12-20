package com.example.ui.customer

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.TimeAndUpiUtils
import kotlinx.coroutines.delay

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
        phone: String, lat: Double, lng: Double, onSuccess: () -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    var showForm by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Jaipur") }
    var pin by remember { mutableStateOf("303007") }
    var phone by remember { mutableStateOf("") }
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
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Contact Phone (Optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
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
                                lngText.toDoubleOrNull() ?: 0.0
                            ) {
                                name = ""; address = ""; phone = ""; latText = ""; lngText = ""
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
 * - 10-minute deterministic sequential UPI rotation (sticky once user starts paying)
 * - Option A: UPI App chooser (Paytm / PhonePe / GPay / Any UPI via upi://pay deep link)
 * - Option B: Assigned QR code display
 * - Mandatory UTR + local screenshot picker (explicitly notes Firebase Storage blocker!)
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
    var durationDays by remember { mutableStateOf(30) }
    var shift by remember(selectedPlan) { mutableStateOf(selectedPlan?.shift?.ifBlank { "Both" } ?: "Both") }
    var qty by remember { mutableStateOf(1) }
    var bookForOther by remember { mutableStateOf(false) }
    var benName by remember { mutableStateOf("") }
    var benPhone by remember { mutableStateOf("") }
    var benFactoryId by remember { mutableStateOf(profile?.factoryId.orEmpty()) }
    var benAddress by remember { mutableStateOf("") }
    var universalCodeInput by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("UPI_QR") } // "UPI_QR" or "DIRECT_UPI"
    var upiAppLaunched by remember { mutableStateOf(false) }
    var upiLaunchError by remember { mutableStateOf<String?>(null) }
    var utr by remember { mutableStateOf("") }
    var proofNote by remember { mutableStateOf("") }
    var pickedPhotoUri by remember { mutableStateOf<android.net.Uri?>(null) }

    // 10-minute rotation ticker (sticky assignment once user taps Pay or starts entering UTR)
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var stickyUpi by remember { mutableStateOf<UpiAccount?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val rotatedUpi = remember(upiAccounts, nowMillis / TimeAndUpiUtils.TEN_MINUTES_MS) {
        TimeAndUpiUtils.pickActiveUpiForTimestamp(upiAccounts, nowMillis)
    }
    val activeUpi = stickyUpi ?: rotatedUpi ?: UpiAccount(
        id = "default_config",
        upiId = config.upiId,
        accountName = config.upiAccountName
    )
    val secsLeft = TimeAndUpiUtils.secondsRemainingInRotationWindow(nowMillis)
    val mm = (secsLeft / 60).toString().padStart(2, '0')
    val ss = (secsLeft % 60).toString().padStart(2, '0')

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        pickedPhotoUri = uri
    }

    val plan = selectedPlan ?: activePlans.firstOrNull()
    val (totalMeals, computedTotal) = if (plan != null) {
        TimeAndUpiUtils.calculatePlanPayable(
            baseDailyOrPerShiftPrice = plan.price,
            durationDays = durationDays,
            shift = shift,
            mealQuantity = qty,
            baseDurationDays = plan.durationDays
        )
    } else {
        (durationDays * (if (shift == "Both") 2 else 1) * qty) to (durationDays * 100.0 * qty)
    }

    val selectedBenFactory = factories.firstOrNull { it.id == benFactoryId }
    val isCrossFactory = bookForOther && selectedBenFactory != null &&
        profile?.factoryId?.isNotBlank() == true &&
        selectedBenFactory.id != profile.factoryId
    val matchingUniversalCode = universalCodes.firstOrNull {
        it.active && !it.revoked && it.code.equals(universalCodeInput.trim(), ignoreCase = true)
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Payments & Checkout", showBack = true, onBackClick = onBack)
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (banner != null) {
                CustomerFeedbackBanner(banner = banner, onDismiss = onDismissBanner)
            }

            // Plan selector strip + Selected Plan Photo Preview
            if (activePlans.isNotEmpty()) {
                Text("Select Base Plan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activePlans.forEach { p ->
                        val isSel = p.id == plan?.id
                        FilterChip(
                            selected = isSel,
                            onClick = { onSelectPlan(p) },
                            label = { Text("${p.name} (₹${"%.0f".format(p.price)})") }
                        )
                    }
                }
                if (plan != null) {
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EmeraldSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                if (plan.photoUrl.startsWith("http://", true) || plan.photoUrl.startsWith("https://", true)) {
                                    AsyncImage(
                                        model = plan.photoUrl,
                                        contentDescription = plan.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(Icons.Outlined.RestaurantMenu, contentDescription = null, tint = EmeraldDarkText, modifier = Modifier.size(28.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(plan.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (plan.description.isNotBlank()) {
                                    Text(plan.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                }
                                Text("₹${"%.0f".format(plan.price)} · ${plan.durationDays}d · ${plan.shift}", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Duration, Shift & Quantity
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Plan Duration (Days)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1, 3, 7, 15, 30).forEach { d ->
                            FilterChip(
                                selected = durationDays == d,
                                onClick = { durationDays = d },
                                label = { Text("$d Day${if (d > 1) "s" else ""}") }
                            )
                        }
                    }

                    Text("Shift", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Morning", "Evening", "Both").forEach { s ->
                            val enabled = when (s) {
                                "Morning" -> plan?.morningAvailable != false
                                "Evening" -> plan?.eveningAvailable != false
                                else -> plan?.morningAvailable != false && plan?.eveningAvailable != false
                            }
                            FilterChip(
                                selected = shift == s,
                                enabled = enabled,
                                onClick = { shift = s },
                                label = { Text(s) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Meal Quantity", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text("$totalMeals total meals · ₹${"%.0f".format(computedTotal)}", style = MaterialTheme.typography.bodySmall, color = EmeraldDarkText)
                        }
                        QuantityStepperPill(
                            quantity = qty,
                            onDecrement = { if (qty > 1) qty-- },
                            onIncrement = { if (qty < 20) qty++ }
                        )
                    }
                }
            }

            // Book for Self vs Other Person (Beneficiary)
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Book Meal for Someone Else?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Same factory: shared group code. Different factory: Universal Code required.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                else "Cross-factory booking ke liye Admin se Universal Code approve karwayein.",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (matchingUniversalCode != null) EmeraldDarkText else StatusWarnFg
                            )
                        }
                    }
                }
            }

            // Vertical Payment Options Card (1. Scan QR Code, 2. Pay Directly Using UPI)
            HairlineCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary.copy(alpha = 0.4f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Payable: ₹${"%.0f".format(computedTotal)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                            Text(
                                if (stickyUpi != null) "UPI locked for this payment" else "Slot rotates in $mm:$ss",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SoftTag(
                            text = if (upiAccounts.isNotEmpty()) "10m Rotation" else "Default UPI",
                            backgroundColor = TagMintBg,
                            contentColor = TagMintFg
                        )
                    }

                    Text("Choose Payment Method", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                    // Option 1: Scan QR Code (Vertical Radio Card)
                    val qrSelected = paymentMethod == "UPI_QR"
                    Surface(
                        color = if (qrSelected) EmeraldSoft else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (qrSelected) 1.5.dp else 1.dp,
                                color = if (qrSelected) EmeraldPrimary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { paymentMethod = "UPI_QR" }
                            .testTag("payment_option_qr")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(selected = qrSelected, onClick = { paymentMethod = "UPI_QR" })
                            Icon(Icons.Outlined.QrCode2, contentDescription = null, tint = EmeraldDarkText)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("1. Scan QR Code", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Admin configured QR scan karein, phir UTR submit karein", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    // Option 2: Pay Directly Using UPI (Vertical Radio Card)
                    val directSelected = paymentMethod == "DIRECT_UPI"
                    Surface(
                        color = if (directSelected) EmeraldSoft else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (directSelected) 1.5.dp else 1.dp,
                                color = if (directSelected) EmeraldPrimary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { paymentMethod = "DIRECT_UPI" }
                            .testTag("payment_option_direct_upi")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(selected = directSelected, onClick = { paymentMethod = "DIRECT_UPI" })
                            Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = EmeraldDarkText)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("2. Pay Directly Using UPI", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Android UPI chooser se PhonePe / GPay / Paytm kholein (prefilled amount)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    // Option 3: Info row for Manual / Cash / Credit Khata via Admin
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(18.dp))
                            Text(
                                "3. Cash / Credit Khata payment Admin office me manual record hoti hai (Admin Approval ke baad active).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    if (activeUpi.upiId.isBlank()) {
                        Text(
                            "Admin ne abhi koi active UPI ID configure nahi ki hai. Kripya Admin se sampark karein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusErrorFg
                        )
                    } else if (qrSelected) {
                        // A. Scan QR Code Flow
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val qrPayload = TimeAndUpiUtils.buildUpiPaymentUri(
                                activeUpi.upiId, activeUpi.accountName, computedTotal,
                                "BT ${plan?.name.orEmpty().take(12)} ${durationDays}d $shift"
                            ).toString()
                            DeliveryQrCodeView(code = qrPayload)
                            Text(
                                "${activeUpi.accountName.ifBlank { "Balaji Tiffin" }} · ${activeUpi.upiId}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = DeepForest
                            )
                            Text(
                                "Amount: ₹${"%.2f".format(computedTotal)} · Payment ke baad neeche UTR zaroor daalein.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        // B. Direct UPI Payment Intent Flow
                        val txNote = "Balaji Tiffin ${plan?.name.orEmpty().take(14)} ${durationDays}d $shift"
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Merchant: ${activeUpi.accountName.ifBlank { "Balaji Tiffin" }}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                    Text("UPI ID: ${activeUpi.upiId}", style = MaterialTheme.typography.bodySmall, color = EmeraldDarkText, fontWeight = FontWeight.SemiBold)
                                    Text("Amount Prefilled: ₹${"%.2f".format(computedTotal)}", style = MaterialTheme.typography.bodySmall)
                                    Text("Note: $txNote", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                }
                            }
                            SolidEmeraldButton(
                                text = "Open UPI App & Pay ₹${"%.0f".format(computedTotal)}",
                                icon = Icons.Outlined.OpenInNew,
                                onClick = {
                                    stickyUpi = activeUpi
                                    upiLaunchError = null
                                    val launchRes = TimeAndUpiUtils.launchUpiApp(
                                        context = context,
                                        upiId = activeUpi.upiId,
                                        payeeName = activeUpi.accountName.ifBlank { "Balaji Tiffin" },
                                        amount = computedTotal,
                                        note = txNote,
                                        targetPackage = null // Opens Android system UPI app chooser
                                    )
                                    if (launchRes.isSuccess) {
                                        upiAppLaunched = true
                                    } else {
                                        upiLaunchError = "UPI app open nahi hua: ${launchRes.exceptionOrNull()?.message ?: "Device par koi UPI app installed nahi mili."}"
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("direct_upi_launch_button")
                            )
                            if (upiLaunchError != null) {
                                Text(upiLaunchError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusErrorFg)
                            }
                            if (upiAppLaunched) {
                                Surface(
                                    color = StatusWarnBg,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "Important: UPI app khulne ya wapas aane ka matlab Payment Success nahi hai. Payment complete karne ke baad neeche exact UTR Number daalkar Submit karein. Admin verify karne ke baad hi Plan Active hoga.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusWarnFg,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    // Shared Mandatory UTR + Optional Screenshot Preview / Remove / Honest Storage Notice
                    Text(
                        if (paymentMethod == "DIRECT_UPI" && upiAppLaunched) "Payment Confirmation & UTR Submission"
                        else "Enter UTR & Optional Screenshot",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = utr,
                        onValueChange = {
                            if (stickyUpi == null && activeUpi.upiId.isNotBlank()) stickyUpi = activeUpi
                            utr = it
                        },
                        label = { Text("UTR / Transaction Ref Number *") },
                        supportingText = { Text("Mandatory: Admin verifies this exact UTR before activating your plan.") },
                        modifier = Modifier.fillMaxWidth().testTag("checkout_utr_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = proofNote,
                        onValueChange = { proofNote = it },
                        label = { Text("Payer Name / Note (Optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    // Screenshot Picker + Preview + Change / Remove
                    if (pickedPhotoUri != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AsyncImage(
                                model = pickedPhotoUri,
                                contentDescription = "Selected payment screenshot preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedEmeraldPill(
                                    text = "Change",
                                    icon = Icons.Outlined.SwapHoriz,
                                    onClick = {
                                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                )
                                OutlinedEmeraldPill(
                                    text = "Remove",
                                    icon = Icons.Outlined.DeleteOutline,
                                    accentColor = StatusErrorFg,
                                    borderColor = StatusErrorFg.copy(alpha = 0.4f),
                                    onClick = { pickedPhotoUri = null }
                                )
                            }
                        }
                    } else {
                        OutlinedEmeraldPill(
                            text = "Pick Payment Screenshot (Optional)",
                            icon = Icons.Outlined.Image,
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.testTag("pick_screenshot_button")
                        )
                    }

                    // Honest Firebase Storage Blocker Notice
                    Surface(
                        color = StatusWarnBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Local Only – Firebase Storage Not Configured: Screenshot sirf is device par preview hoti hai, server par upload nahi hoti. Local file path ko server URL ki tarah save nahi kiya jata. Screenshot optional hai — UTR ke aadhar par Admin payment verify karega.",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusWarnFg,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    SolidEmeraldButton(
                        text = if (isBusy) "Submitting..." else "Submit Payment for Verification",
                        enabled = !isBusy && utr.trim().length >= 4 && activeUpi.upiId.isNotBlank() &&
                            (!bookForOther || (benName.isNotBlank() && benPhone.isNotBlank() && (!isCrossFactory || matchingUniversalCode != null))),
                        onClick = {
                            val noteForScreenshot = if (pickedPhotoUri != null) {
                                "Screenshot previewed locally on customer device (not uploaded — Firebase Storage not configured)"
                            } else ""
                            onSubmitExtendedPayment(
                                plan, durationDays, shift, qty,
                                computedTotal, computedTotal, utr, proofNote,
                                noteForScreenshot,
                                activeUpi,
                                if (bookForOther) benName else "",
                                if (bookForOther) benPhone else "",
                                if (bookForOther) benFactoryId else "",
                                if (bookForOther) selectedBenFactory?.name.orEmpty() else "",
                                if (bookForOther) benAddress else "",
                                if (isCrossFactory) matchingUniversalCode?.id.orEmpty() else "",
                                paymentMethod,
                                "" // NEVER store a raw local content:// URI as screenshotUrl
                            ) {
                                utr = ""; proofNote = ""; pickedPhotoUri = null; stickyUpi = null; upiAppLaunched = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("checkout_submit_button")
                    )
                }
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
                            Text("₹${"%.0f".format(pay.amount)} · UTR: ${pay.utr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
