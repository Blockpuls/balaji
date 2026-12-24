package com.example.ui.customer

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun CustomerProfileEditScreen(
    profile: UserProfile?,
    email: String,
    userId: String,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onSave: (String, String, String, String, String, String) -> Unit,
    onBack: () -> Unit,
    factories: List<Factory> = emptyList(),
    myFactoryRequests: List<FactoryRequest> = emptyList(),
    onLocationCaptured: (Double, Double) -> Unit = { _, _ -> },
    onSubmitFactoryRequest: (String, String, String, String, String, Double, Double, String, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> }
) {
    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var phone by remember(profile?.phone) { mutableStateOf(profile?.phone.orEmpty()) }
    var address by remember(profile?.address) { mutableStateOf(profile?.address.orEmpty()) }
    var factoryName by remember(profile?.factoryName) { mutableStateOf(profile?.factoryName.orEmpty()) }
    var factoryGate by remember(profile?.factoryGate) { mutableStateOf(profile?.factoryGate.orEmpty()) }
    var photoUrl by remember(profile?.photoUrl) { mutableStateOf(profile?.photoUrl.orEmpty()) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) photoUrl = uri.toString()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "My Profile", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(DeepForest),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayName.firstOrNull()?.uppercase() ?: email.firstOrNull()?.uppercase() ?: "B",
                            color = EmeraldPrimary,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(email, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("UID: ${userId.take(12)}...", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedEmeraldPill(
                            text = if (photoUrl.isNotBlank()) "Photo Selected" else "Choose Photo",
                            icon = Icons.Outlined.PhotoCamera,
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                    }
                }
            }

            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Personal & Delivery Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Mobile Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_phone_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Delivery Address") },
                        modifier = Modifier.fillMaxWidth().testTag("profile_address_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = factoryName,
                        onValueChange = { factoryName = it },
                        label = { Text("Registered Factory / Workplace") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_factory_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = factoryGate,
                        onValueChange = { factoryGate = it },
                        label = { Text("Factory Gate / Landmark") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_gate_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    SolidEmeraldButton(
                        text = if (isBusy) "Saving..." else "Save Profile Changes",
                        enabled = !isBusy,
                        height = 50.dp,
                        onClick = { onSave(displayName, phone, address, factoryName, factoryGate, photoUrl) },
                        modifier = Modifier.fillMaxWidth().testTag("save_profile_button")
                    )
                }
            }

            CustomerGpsCaptureCard(
                profile = profile,
                onLocationCaptured = onLocationCaptured
            )

            CustomerFactoryRequestCard(
                factories = factories,
                myRequests = myFactoryRequests,
                isBusy = isBusy,
                onSubmitFactoryRequest = onSubmitFactoryRequest
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun CustomerHolidayScreen(
    config: CustomerFeatureConfig,
    requests: List<LeaveRequest>,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onSubmit: (String, String, String, String, () -> Unit) -> Unit,
    onBack: () -> Unit,
    activeSub: CustomerSubscription? = null,
    onViewPlans: () -> Unit = {}
) {
    var startDate by remember { mutableStateOf(CustomerRepository.todayDateString()) }
    var endDate by remember { mutableStateOf(CustomerRepository.todayDateString()) }
    var shift by remember { mutableStateOf("Both") }
    var reason by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Holiday / Pause", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!config.holidaysEnabled) {
                CustomerEmptyState(
                    Icons.Outlined.EventBusy,
                    "Holiday requests paused",
                    "Admin has temporarily disabled new holiday/pause requests."
                )
            } else if (activeSub == null) {
                HairlineCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = StatusWarnBg,
                    borderColor = StatusWarnFg.copy(alpha = 0.45f)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Block,
                            contentDescription = "Active plan required",
                            tint = StatusWarnFg,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Active Plan Required",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = StatusWarnFg
                        )
                        Text(
                            text = CustomerRepository.NO_ACTIVE_SUBSCRIPTION_MSG,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkPrimary
                        )
                        SolidEmeraldButton(
                            text = "View Tiffin Plans",
                            icon = Icons.Outlined.RestaurantMenu,
                            onClick = onViewPlans,
                            modifier = Modifier.fillMaxWidth().testTag("holiday_view_plans_button")
                        )
                    }
                }
            } else {
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Request Holiday / Pause", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (config.holidayRules.isNotBlank() || config.maxHolidayDaysPerMonth > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(TagMintBg)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = buildString {
                                        if (config.maxHolidayDaysPerMonth > 0) {
                                            append("Monthly limit: ${config.maxHolidayDaysPerMonth} days. ")
                                        }
                                        append(config.holidayRules.ifBlank { "Meal adjustments follow Admin policy." })
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TagMintFg
                                )
                            }
                        }
                        OutlinedTextField(
                            value = startDate,
                            onValueChange = { startDate = it },
                            label = { Text("Start Date (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = endDate,
                            onValueChange = { endDate = it },
                            label = { Text("End Date (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Morning", "Evening", "Both").forEach { option ->
                                val selected = shift == option
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(if (selected) DeepForest else MaterialTheme.colorScheme.surface)
                                        .border(
                                            1.dp,
                                            if (selected) DeepForest else MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(100.dp)
                                        )
                                        .clickable { shift = option }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        option,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) PureWhite else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it },
                            label = { Text("Reason") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        SolidEmeraldButton(
                            text = if (isBusy) "Submitting..." else "Submit Holiday Request",
                            enabled = !isBusy,
                            height = 50.dp,
                            onClick = { onSubmit(startDate, endDate, shift, reason) { reason = "" } },
                            modifier = Modifier.fillMaxWidth().testTag("submit_holiday_button")
                        )
                    }
                }
            }

            Text("REQUEST HISTORY", style = MaterialTheme.typography.labelSmall, color = InkTertiary, fontWeight = FontWeight.Bold)
            if (requests.isEmpty()) {
                CustomerEmptyState(
                    Icons.Outlined.EventNote,
                    "No holiday requests yet",
                    "Submitted pause requests and their Admin approval status appear here."
                )
            } else {
                requests.forEach { req ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${req.startDate} → ${req.endDate}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusChip(req.status)
                            }
                            Text("Shift: ${req.shift} · ${req.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (req.adminRemark.isNotBlank()) {
                                Text("Admin: ${req.adminRemark}", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerReferralWalletScreen(
    profile: UserProfile?,
    config: CustomerFeatureConfig,
    commissionRate: Double,
    referrals: List<ReferralRecord>,
    walletTx: List<WalletTransaction>,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onApplyCode: (String) -> Unit,
    onBack: () -> Unit,
    referralSettings: ReferralSettings = ReferralSettings(),
    withdrawals: List<ReferralWithdrawal> = emptyList(),
    onRequestWithdrawal: (upiId: String, amountText: String, availableBalance: Double, onSuccess: () -> Unit) -> Unit = { _, _, _, _ -> }
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var applyCodeInput by remember { mutableStateOf("") }
    var withdrawUpi by remember { mutableStateOf("") }
    var withdrawAmount by remember { mutableStateOf("") }
    val code = com.example.util.TimeAndUpiUtils.normalizePhone10(profile?.phone.orEmpty())
        .ifBlank {
            profile?.referralCode.orEmpty().takeIf { it.length == 10 && it.all(Char::isDigit) }.orEmpty()
        }

    val validCredits = remember(referrals) {
        referrals.filter {
            !it.entryType.equals("SIGNUP", true) &&
                !it.status.equals("Rejected", true) &&
                !it.status.equals("Reversed", true)
        }
    }
    val totalEarned = remember(validCredits, profile?.referralEarnings) {
        val fromLedger = validCredits.sumOf { it.commissionEarned }
        maxOf(fromLedger, profile?.referralEarnings ?: 0.0)
    }
    val withdrawnOrPending = remember(withdrawals) {
        withdrawals.filter { !it.status.equals("Rejected", true) }.sumOf { it.amount }
    }
    val availableReferralBalance = (totalEarned - withdrawnOrPending).coerceAtLeast(0.0)
    val referredGroups = remember(referrals) {
        referrals.filter { it.referredUserId.isNotBlank() }.groupBy { it.referredUserId }
    }
    val totalSignedUp = referredGroups.size
    val activePlanCount = remember(referredGroups) {
        referredGroups.count { (_, list) ->
            list.any {
                it.planActive || (
                    !it.entryType.equals("SIGNUP", true) &&
                        !it.status.equals("Rejected", true) &&
                        !it.status.equals("Reversed", true) &&
                        it.commissionEarned > 0.0
                    )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Referral & Rewards", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!config.referralsEnabled && !config.walletEnabled) {
                CustomerEmptyState(
                    Icons.Outlined.CardGiftcard,
                    "Rewards temporarily disabled",
                    "Admin has disabled Referral and Wallet features for now."
                )
            }

            if (config.walletEnabled) {
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Wallet / Reward Balance", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "₹${(profile?.walletBalance ?: 0.0).toInt()}",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = DeepForest
                        )
                        Text(
                            text = "Credits are issued strictly by Admin verification.",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkTertiary
                        )
                    }
                }
            }

            if (config.referralsEnabled && referralSettings.enabled) {
                ForestPromoBanner(
                    title = "Lifetime Referral: Up to ₹${referralSettings.rate30Days.toInt()} per renewal!",
                    actionText = "Share your referral code & earn on EVERY renewal forever",
                    onActionClick = {
                        if (code.isNotBlank()) {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Join Balaji Tiffin using my referral code: $code"
                                )
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share referral code"))
                        }
                    }
                )
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Lifetime Commission per Booking / Renewal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("30 Days Plan", style = MaterialTheme.typography.bodySmall)
                            Text("₹${referralSettings.rate30Days.toInt()}", fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("15 Days Plan", style = MaterialTheme.typography.bodySmall)
                            Text("₹${referralSettings.rate15Days.toInt()}", fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("7 Days Plan", style = MaterialTheme.typography.bodySmall)
                            Text("₹${referralSettings.rate7Days.toInt()}", fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("3 Days Plan", style = MaterialTheme.typography.bodySmall)
                            Text("₹${referralSettings.rate3Days.toInt()}", fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("1 Day Plan", style = MaterialTheme.typography.bodySmall)
                            Text("₹${referralSettings.rate1Day.toInt()}", fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                        }
                        Text(
                            "Once a customer registers with your code, you earn commission on EVERY approved renewal forever.",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkTertiary
                        )
                    }
                }
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Your Referral Code", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = code.ifBlank { "Add mobile in Profile" },
                                style = if (code.isNotBlank()) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (code.isNotBlank()) DeepForest else StatusWarnFg
                            )
                            OutlinedEmeraldPill(
                                text = if (copied) "Copied" else "Copy",
                                icon = if (copied) Icons.Default.Check else Icons.Outlined.ContentCopy,
                                onClick = {
                                    if (code.isNotBlank()) {
                                        clipboard.setText(AnnotatedString(code))
                                        copied = true
                                    }
                                }
                            )
                        }
                        if (code.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Aapka 10-digit mobile number hi aapka Referral Code hai.",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldDarkText
                            )
                        }
                        if (profile?.referredBy.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = applyCodeInput,
                                    onValueChange = { incoming -> applyCodeInput = incoming.filter(Char::isDigit).take(10) },
                                    label = { Text("10-digit referrer mobile") },
                                    placeholder = { Text("e.g. 7727879055") },
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone
                                    ),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                SolidEmeraldButton(
                                    text = "Apply",
                                    enabled = !isBusy && applyCodeInput.length == 10,
                                    height = 48.dp,
                                    onClick = { onApplyCode(applyCodeInput) }
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            SoftTag("Referred by: ${profile?.referredBy}", TagMintBg, TagMintFg)
                        }
                    }
                }

                IconMetricStrip(
                    items = listOf(
                        MetricItem(Icons.Outlined.GroupAdd, "$totalSignedUp", "Signed Up"),
                        MetricItem(Icons.Outlined.CheckCircle, "$activePlanCount", "Active Plans", EmeraldPrimary),
                        MetricItem(Icons.Outlined.AccountBalanceWallet, "₹${"%.0f".format(totalEarned)}", "Total Earned", DeepForest)
                    )
                )

                // ₹50+ UPI Withdrawal Request Card
                HairlineCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary.copy(alpha = 0.45f)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Referral Withdrawal (UPI)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Minimum ₹50 hone par UPI se withdraw karein", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            SoftTag("Min ₹50", TagMintBg, TagMintFg)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Available to Withdraw", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                Text("₹${"%.0f".format(availableReferralBalance)}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = DeepForest)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Requested / Paid", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                Text("₹${"%.0f".format(withdrawnOrPending)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                            }
                        }
                        OutlinedTextField(
                            value = withdrawUpi,
                            onValueChange = { withdrawUpi = it },
                            label = { Text("Your UPI ID (e.g., name@upi)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("cust_withdraw_upi_input")
                        )
                        OutlinedTextField(
                            value = withdrawAmount,
                            onValueChange = { incoming -> withdrawAmount = incoming.filter { it.isDigit() || it == '.' } },
                            label = { Text("Amount (₹) — Min ₹50") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("cust_withdraw_amount_input")
                        )
                        SolidEmeraldButton(
                            text = if (isBusy) "Submitting..." else "Request UPI Withdrawal",
                            icon = Icons.Outlined.AccountBalanceWallet,
                            enabled = !isBusy && availableReferralBalance >= 50.0,
                            onClick = {
                                onRequestWithdrawal(withdrawUpi, withdrawAmount, availableReferralBalance) {
                                    withdrawAmount = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("cust_withdraw_submit_button")
                        )
                        if (availableReferralBalance < 50.0) {
                            Text(
                                "Withdrawal unlock karne ke liye kam se kam ₹50 available balance hona zaroori hai.",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkTertiary
                            )
                        }
                    }
                }

                if (withdrawals.isNotEmpty()) {
                    Text("WITHDRAWAL HISTORY", style = MaterialTheme.typography.labelSmall, color = InkTertiary, fontWeight = FontWeight.Bold)
                    withdrawals.sortedByDescending { it.createdAt }.forEach { w ->
                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("₹${"%.0f".format(w.amount)} · ${w.upiId}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    StatusChip(w.status)
                                }
                                Text("Requested: ${CustomerRepository.formatShortDate(w.createdAt)}", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                if (w.status.equals("Paid", true)) {
                                    Text("UTR: ${w.utr.ifBlank { "N/A" }}", style = MaterialTheme.typography.bodySmall, color = EmeraldDarkText, fontWeight = FontWeight.SemiBold)
                                    if (w.paidAt != null) {
                                        Text("Paid at: ${CustomerRepository.formatShortDate(w.paidAt)}", style = MaterialTheme.typography.labelSmall, color = TagMintFg)
                                    }
                                } else if (w.rejectionReason.isNotBlank()) {
                                    Text("Reason: ${w.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                                }
                            }
                        }
                    }
                }

                Text("REFERRED CUSTOMERS ($totalSignedUp)", style = MaterialTheme.typography.labelSmall, color = InkTertiary, fontWeight = FontWeight.Bold)
                if (referredGroups.isEmpty()) {
                    CustomerEmptyState(
                        Icons.Outlined.GroupAdd,
                        "No referrals recorded yet",
                        "Jaise hi koi customer aapke code se sign in karega, uski profile aur active plan status yahan dikhega."
                    )
                } else {
                    referredGroups.values.forEach { entries ->
                        val head = entries.firstOrNull { it.entryType.equals("SIGNUP", true) } ?: entries.first()
                        val earnedFromUser = entries.filter {
                            !it.entryType.equals("SIGNUP", true) &&
                                !it.status.equals("Rejected", true) &&
                                !it.status.equals("Reversed", true)
                        }.sumOf { it.commissionEarned }
                        val isActive = entries.any {
                            it.planActive || (!it.entryType.equals("SIGNUP", true) && it.commissionEarned > 0.0)
                        }
                        val renewalCount = entries.maxOfOrNull { it.renewalCount } ?: 0
                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(head.referredUserName.ifBlank { "Referred Customer" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    val contactInfo = listOf(head.referredUserPhone, head.referredUserEmail).filter { it.isNotBlank() }.joinToString(" · ")
                                    if (contactInfo.isNotBlank()) {
                                        Text(contactInfo, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                    }
                                    Text(
                                        "Renewals: $renewalCount · Commission: ₹${"%.0f".format(earnedFromUser)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (earnedFromUser > 0) EmeraldDarkText else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (earnedFromUser > 0) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                                SoftTag(
                                    text = if (isActive) "Active Plan" else "Signed Up",
                                    backgroundColor = if (isActive) TagMintBg else StatusWarnBg,
                                    contentColor = if (isActive) TagMintFg else StatusWarnFg
                                )
                            }
                        }
                    }
                }
            }

            if (config.walletEnabled) {
                Text("WALLET TRANSACTIONS", style = MaterialTheme.typography.labelSmall, color = InkTertiary, fontWeight = FontWeight.Bold)
                if (walletTx.isEmpty()) {
                    CustomerEmptyState(
                        Icons.Outlined.AccountBalanceWallet,
                        "No wallet transactions",
                        "Admin-verified credits and debits will appear here."
                    )
                } else {
                    walletTx.forEach { tx ->
                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(tx.title.ifBlank { "Wallet Adjustment" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(CustomerRepository.formatShortDate(tx.createdAt), style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                }
                                Text(
                                    text = (if (tx.type.equals("DEBIT", true)) "-₹" else "+₹") + tx.amount.toInt(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (tx.type.equals("DEBIT", true)) ErrorRed else EmeraldDarkText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerReviewsScreen(
    config: CustomerFeatureConfig,
    reviews: List<FoodReview>,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onSubmit: (String?, String, Int, String, () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    var editingId by remember { mutableStateOf<String?>(null) }
    var category by remember { mutableStateOf("Food") }
    var rating by remember { mutableStateOf(5) }
    var comment by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Reviews & Ratings", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!config.reviewsEnabled) {
                CustomerEmptyState(
                    Icons.Outlined.RateReview,
                    "Reviews disabled",
                    "Admin has disabled review submissions temporarily."
                )
            } else {
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            if (editingId != null) "Edit Your Review" else "Write a Genuine Review",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Food", "Service").forEach { cat ->
                                val selected = category == cat
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(if (selected) DeepForest else MaterialTheme.colorScheme.surface)
                                        .border(1.dp, if (selected) DeepForest else MaterialTheme.colorScheme.outline, RoundedCornerShape(100.dp))
                                        .clickable { category = cat }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(cat, color = if (selected) PureWhite else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            (1..5).forEach { star ->
                                IconButton(onClick = { rating = star }) {
                                    Icon(
                                        imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                        contentDescription = "$star stars",
                                        tint = if (star <= rating) UrgentOrange else InkTertiary
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = comment,
                            onValueChange = { comment = it },
                            label = { Text("Share your feedback") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        SolidEmeraldButton(
                            text = if (isBusy) "Submitting..." else if (editingId != null) "Update Review" else "Submit Review",
                            enabled = !isBusy,
                            height = 50.dp,
                            onClick = {
                                onSubmit(editingId, category, rating, comment) {
                                    editingId = null
                                    comment = ""
                                    rating = 5
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("submit_review_button")
                        )
                    }
                }
            }

            Text("MY REVIEWS", style = MaterialTheme.typography.labelSmall, color = InkTertiary, fontWeight = FontWeight.Bold)
            if (reviews.isEmpty()) {
                CustomerEmptyState(Icons.Outlined.RateReview, "No reviews submitted yet", "Your feedback helps improve meal quality.")
            } else {
                reviews.forEach { rev ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${rev.category} · ${rev.rating} ★", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusChip(rev.status)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(rev.comment, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedEmeraldPill(
                                text = "Edit",
                                icon = Icons.Outlined.Edit,
                                onClick = {
                                    editingId = rev.id
                                    category = rev.category
                                    rating = rev.rating
                                    comment = rev.comment
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerSupportScreen(
    tickets: List<SupportTicket>,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onSubmit: (String, String, () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    var category by remember { mutableStateOf("Delivery") }
    var description by remember { mutableStateOf("") }
    val categories = listOf("Delivery", "Food Quality", "Payment", "Subscription", "Other")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Help & Support", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val ctx = LocalContext.current
            HairlineCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary.copy(alpha = 0.45f)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Contact Support", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        SoftTag("WhatsApp Only", TagMintBg, TagMintFg)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.Chat, contentDescription = "WhatsApp Only", tint = EmeraldPrimary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("WhatsApp Support (Only Message)", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            Text(com.example.util.SupportConstants.WHATSAPP_DISPLAY, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.Email, contentDescription = "Support Email", tint = EmeraldPrimary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Email Support", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            Text(com.example.util.SupportConstants.SUPPORT_EMAIL, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SolidEmeraldButton(
                            text = "WhatsApp",
                            icon = Icons.Outlined.Chat,
                            onClick = {
                                val waIntent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://wa.me/${com.example.util.SupportConstants.WHATSAPP_DIGITS}")
                                )
                                runCatching { ctx.startActivity(waIntent) }
                            },
                            modifier = Modifier.weight(1f).testTag("support_whatsapp_button")
                        )
                        OutlinedEmeraldPill(
                            text = "Email",
                            icon = Icons.Outlined.Email,
                            onClick = {
                                val mailIntent = Intent(
                                    Intent.ACTION_SENDTO,
                                    Uri.parse("mailto:${com.example.util.SupportConstants.SUPPORT_EMAIL}")
                                )
                                runCatching { ctx.startActivity(mailIntent) }
                            },
                            modifier = Modifier.testTag("support_email_button")
                        )
                    }
                }
            }
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Create Support Ticket", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            val selected = category == cat
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(if (selected) DeepForest else MaterialTheme.colorScheme.surface)
                                    .border(1.dp, if (selected) DeepForest else MaterialTheme.colorScheme.outline, RoundedCornerShape(100.dp))
                                    .clickable { category = cat }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(cat, color = if (selected) PureWhite else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Describe your issue") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    SolidEmeraldButton(
                        text = if (isBusy) "Submitting..." else "Submit Ticket",
                        enabled = !isBusy,
                        height = 50.dp,
                        onClick = { onSubmit(category, description) { description = "" } },
                        modifier = Modifier.fillMaxWidth().testTag("submit_ticket_button")
                    )
                }
            }

            Text("PREVIOUS TICKETS", style = MaterialTheme.typography.labelSmall, color = InkTertiary, fontWeight = FontWeight.Bold)
            if (tickets.isEmpty()) {
                CustomerEmptyState(Icons.Outlined.SupportAgent, "No complaints yet", "Track all your support requests and Admin replies here.")
            } else {
                tickets.forEach { ticket ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("#${ticket.id.take(6).uppercase()} · ${ticket.category}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusChip(ticket.status)
                            }
                            Text(ticket.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (ticket.adminReply.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(TagMintBg)
                                        .padding(8.dp)
                                ) {
                                    Text("Admin Reply: ${ticket.adminReply}", style = MaterialTheme.typography.bodySmall, color = TagMintFg)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerNotificationsScreen(
    notifications: List<AppNotification>,
    announcements: List<Announcement>,
    onMarkRead: (AppNotification) -> Unit,
    onBack: () -> Unit,
    readReceiptIds: Set<String> = emptySet(),
    onMarkAllRead: () -> Unit = {}
) {
    var filterMode by remember { mutableStateOf(0) } // 0 = All, 1 = Unread, 2 = Read
    val locallyRead = remember { mutableStateListOf<String>() }
    fun isNotifRead(n: AppNotification): Boolean =
        n.isRead || readReceiptIds.contains(n.id) || locallyRead.contains(n.id)

    val unreadCount = notifications.count { !isNotifRead(it) }
    val filtered = remember(notifications, filterMode, readReceiptIds, locallyRead.size) {
        notifications.sortedByDescending { it.createdAt }.filter { n ->
            when (filterMode) {
                1 -> !isNotifRead(n)
                2 -> isNotifRead(n)
                else -> true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(
            title = if (unreadCount > 0) "Notifications ($unreadCount)" else "Notifications",
            showBack = true,
            onBackClick = onBack,
            actions = {
                if (unreadCount > 0) {
                    TextButton(onClick = {
                        notifications.forEach { if (!locallyRead.contains(it.id)) locallyRead.add(it.id) }
                        onMarkAllRead()
                    }) {
                        Text("Mark All Read", fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                    }
                }
            }
        )
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Unread ($unreadCount)", "Read").forEachIndexed { idx, label ->
                FilterChip(
                    selected = filterMode == idx,
                    onClick = { filterMode = idx },
                    label = { Text(label) }
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (announcements.isNotEmpty() && filterMode == 0) {
                Text("ANNOUNCEMENTS", style = MaterialTheme.typography.labelSmall, color = InkTertiary, fontWeight = FontWeight.Bold)
                announcements.forEach { ann ->
                    ForestPromoBanner(
                        title = ann.title,
                        actionText = ann.message,
                        onActionClick = {}
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            Text("UPDATES & ALERTS", style = MaterialTheme.typography.labelSmall, color = InkTertiary, fontWeight = FontWeight.Bold)
            if (filtered.isEmpty()) {
                CustomerEmptyState(
                    Icons.Outlined.NotificationsNone,
                    if (filterMode == 1) "All caught up!" else "No notifications yet",
                    "Subscription, payment, delivery, holiday, referral, and support alerts appear here."
                )
            } else {
                filtered.forEach { notif ->
                    val read = isNotifRead(notif)
                    HairlineCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (read) MaterialTheme.colorScheme.outline else EmeraldPrimary,
                        onClick = {
                            if (!read) {
                                if (!locallyRead.contains(notif.id)) locallyRead.add(notif.id)
                                onMarkRead(notif)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 5.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (read) InkTertiary.copy(alpha = 0.3f) else EmeraldPrimary)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    SoftTag(
                                        text = if (read) "Read" else "Unread",
                                        backgroundColor = if (read) MaterialTheme.colorScheme.surfaceVariant else TagMintBg,
                                        contentColor = if (read) InkTertiary else TagMintFg
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(notif.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(CustomerRepository.formatShortDate(notif.createdAt), style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            }
                        }
                    }
                }
            }
        }
    }
}
