package com.example.ui.partner

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.customer.ActionBanner
import com.example.ui.customer.CustomerEmptyState
import com.example.ui.customer.CustomerFeedbackBanner
import com.example.ui.customer.StatusChip
import com.example.ui.theme.*

@Composable
fun PartnerFilteredOrdersScreen(
    title: String,
    orders: List<DeliveryOrder>,
    isCompletedFilter: Boolean,
    isActivePartner: Boolean,
    onVerifyOrder: (DeliveryOrder) -> Unit,
    onBack: () -> Unit
) {
    val filtered = remember(orders, isCompletedFilter) {
        orders.filter { it.status.equals("Completed", true) == isCompletedFilter }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = title, showBack = true, onBackClick = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filtered.isEmpty()) {
                CustomerEmptyState(
                    icon = if (isCompletedFilter) Icons.Outlined.TaskAlt else Icons.Outlined.PendingActions,
                    title = "No ${title.lowercase()}",
                    subtitle = "Records synced from Firestore will appear here."
                )
            } else {
                filtered.forEach { order ->
                    PartnerOrderCard(
                        order = order,
                        isActivePartner = isActivePartner,
                        showVerifyAction = !isCompletedFilter,
                        onVerifyClick = { onVerifyOrder(order) }
                    )
                }
            }
        }
    }
}

@Composable
fun PartnerHistoryScreen(
    orders: List<DeliveryOrder>,
    logs: List<VerificationLog>,
    onBack: () -> Unit
) {
    var tab by remember { mutableStateOf(0) }
    val historyOrders = remember(orders) {
        orders.sortedByDescending { it.completedAt ?: it.date }
    }
    val sortedLogs = remember(logs) {
        logs.sortedByDescending { it.createdAt }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Delivery History", showBack = true, onBackClick = onBack)
        UnderlinedTabStrip(
            tabs = listOf("Orders (${historyOrders.size})", "Audit Logs (${sortedLogs.size})"),
            selectedIndex = tab,
            onTabSelected = { tab = it }
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (tab == 0) {
                if (historyOrders.isEmpty()) {
                    CustomerEmptyState(
                        icon = Icons.Outlined.History,
                        title = "No delivery history yet",
                        subtitle = "Past completed and assigned deliveries will appear here."
                    )
                } else {
                    historyOrders.forEach { order ->
                        PartnerOrderCard(order = order, isActivePartner = false, showVerifyAction = false, onVerifyClick = {})
                    }
                }
            } else {
                if (sortedLogs.isEmpty()) {
                    CustomerEmptyState(
                        icon = Icons.Outlined.FactCheck,
                        title = "No verification attempts logged",
                        subtitle = "Every verification attempt is recorded immutably for audit."
                    )
                } else {
                    sortedLogs.forEach { log ->
                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Order ${log.deliveryOrderId.take(8).ifBlank { "-" }}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    SoftTag(
                                        text = log.result,
                                        backgroundColor = if (log.result == "SUCCESS") TagMintBg else ErrorRedSoft,
                                        contentColor = if (log.result == "SUCCESS") TagMintFg else ErrorRed
                                    )
                                }
                                Text("${log.shift.ifBlank { "-" }} · ${log.dateString}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (log.failureReason.isNotBlank()) {
                                    Text(log.failureReason, style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                                }
                                Text(CustomerRepository.formatShortDate(log.createdAt), style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PartnerFactoryRequestsScreen(
    requests: List<FactoryRequest>,
    isActivePartner: Boolean,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onSubmit: (requestType: String, qty: Int, description: String) -> Unit,
    onBack: () -> Unit,
    onSubmitAddFactory: (String, String, String, String, String, Double, Double, String, String) -> Unit = { _, _, _, _, _, _, _, _, _ -> }
) {
    val types = listOf("Tiffin Quantity", "Insufficient Meal", "Delivery Issue", "Operational Issue")
    var selectedType by remember { mutableStateOf(types.first()) }
    var qtyText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var showAddFactoryDialog by remember { mutableStateOf(false) }

    if (showAddFactoryDialog) {
        PartnerFactoryAddRequestDialog(
            isBusy = isBusy,
            onDismiss = { showAddFactoryDialog = false },
            onSubmit = onSubmitAddFactory
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(
            title = "Factory Requests",
            showBack = true,
            onBackClick = onBack,
            actions = {
                TextButton(onClick = { showAddFactoryDialog = true }) {
                    Text("+ Add Factory", fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                }
            }
        )
        CustomerFeedbackBanner(banner, onDismissBanner)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Submit New Request", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        types.take(2).forEach { t ->
                            FilterChip(selected = selectedType == t, onClick = { selectedType = t }, label = { Text(t) })
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        types.drop(2).forEach { t ->
                            FilterChip(selected = selectedType == t, onClick = { selectedType = t }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { if (it.all(Char::isDigit)) qtyText = it },
                        label = { Text("Requested Tiffin Quantity (optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Issue or request details") },
                        minLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("factory_request_desc")
                    )
                    SolidEmeraldButton(
                        text = if (isBusy) "Submitting..." else "Submit Request to Admin",
                        enabled = isActivePartner && !isBusy && description.trim().length >= 4,
                        onClick = {
                            onSubmit(selectedType, qtyText.toIntOrNull() ?: 0, description)
                            description = ""
                            qtyText = ""
                        },
                        modifier = Modifier.fillMaxWidth().testTag("factory_request_submit")
                    )
                }
            }

            Text("My Submitted Requests", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (requests.isEmpty()) {
                CustomerEmptyState(
                    icon = Icons.Outlined.Assignment,
                    title = "No factory requests yet",
                    subtitle = "Submit shortage or operational requests above for Admin review."
                )
            } else {
                requests.sortedByDescending { it.createdAt }.forEach { req ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(req.requestType, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusChip(req.status)
                            }
                            if (req.requestedQty > 0) {
                                Text("Qty requested: ${req.requestedQty}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            }
                            Text(req.description, style = MaterialTheme.typography.bodySmall)
                            if (req.adminResponse.isNotBlank()) {
                                Text("Admin: ${req.adminResponse}", style = MaterialTheme.typography.bodySmall, color = EmeraldDarkText, fontWeight = FontWeight.SemiBold)
                            }
                            Text(CustomerRepository.formatShortDate(req.createdAt), style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PartnerEarningsScreen(
    partnerProfile: DeliveryPartnerProfile?,
    earnings: List<PartnerEarningRecord>,
    onBack: () -> Unit
) {
    val configured = partnerProfile?.earningsConfigured == true || earnings.isNotEmpty()
    val totalAmount = remember(earnings) { earnings.sumOf { it.amount } }
    val totalIncentives = remember(earnings) { earnings.sumOf { it.incentiveAmount } }
    val totalDeliveries = remember(earnings) { earnings.sumOf { it.completedDeliveries } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Earnings", showBack = true, onBackClick = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!configured) {
                CustomerEmptyState(
                    icon = Icons.Outlined.AccountBalanceWallet,
                    title = "Earnings not configured yet",
                    subtitle = "No earnings records or per-delivery rate have been set by Admin for your account."
                )
            } else {
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Total Recorded Earnings", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${"%.2f".format(totalAmount + totalIncentives)}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = DeepForest)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SoftTag("Base: ₹${"%.0f".format(totalAmount)}", TagMintBg, TagMintFg)
                            SoftTag("Incentives: ₹${"%.0f".format(totalIncentives)}", TagLavenderBg, TagLavenderFg)
                            SoftTag("Drops: $totalDeliveries", SubtleSurface, InkSecondary)
                        }
                        if ((partnerProfile?.perDeliveryRate ?: 0.0) > 0.0) {
                            Text("Configured rate: ₹${"%.2f".format(partnerProfile!!.perDeliveryRate)} / delivery", style = MaterialTheme.typography.bodySmall, color = EmeraldDarkText)
                        }
                    }
                }
                earnings.sortedByDescending { it.createdAt }.forEach { record ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(record.dateString.ifBlank { "Earning Entry" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(record.description.ifBlank { "${record.completedDeliveries} deliveries completed" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("₹${"%.2f".format(record.amount + record.incentiveAmount)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PartnerPayoutsScreen(
    payouts: List<PartnerPayoutRecord>,
    earnings: List<PartnerEarningRecord>,
    onBack: () -> Unit
) {
    val incentiveSum = remember(earnings) { earnings.sumOf { it.incentiveAmount } }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Incentives & Payouts", showBack = true, onBackClick = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Total Incentives Recorded", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("₹${"%.2f".format(incentiveSum)}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = DeepForest)
                    Text("Payout settlements are processed exclusively by Admin.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (payouts.isEmpty()) {
                CustomerEmptyState(
                    icon = Icons.Outlined.Payments,
                    title = "No payouts recorded yet",
                    subtitle = "Settlement records published by Admin will appear here."
                )
            } else {
                payouts.sortedByDescending { it.createdAt }.forEach { payout ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(payout.periodLabel.ifBlank { "Payout" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusChip(payout.status)
                            }
                            Text("₹${"%.2f".format(payout.amount)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DeepForest)
                            if (payout.referenceId.isNotBlank()) {
                                Text("Ref: ${payout.referenceId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(CustomerRepository.formatShortDate(payout.createdAt), style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PartnerReferralsScreen(
    referralCode: String,
    commissionRate: Double,
    referrals: List<ReferralRecord>,
    referralsEnabled: Boolean,
    onBack: () -> Unit,
    withdrawals: List<ReferralWithdrawal> = emptyList(),
    isBusy: Boolean = false,
    banner: ActionBanner? = null,
    onDismissBanner: () -> Unit = {},
    onRequestWithdrawal: (upiId: String, amountText: String, availableBalance: Double, onSuccess: () -> Unit) -> Unit = { _, _, _, _ -> }
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var withdrawUpi by remember { mutableStateOf("") }
    var withdrawAmount by remember { mutableStateOf("") }

    val validCredits = remember(referrals) {
        referrals.filter {
            !it.entryType.equals("SIGNUP", true) &&
                !it.status.equals("Rejected", true) &&
                !it.status.equals("Reversed", true)
        }
    }
    val totalEarned = remember(validCredits) { validCredits.sumOf { it.commissionEarned } }
    val withdrawnOrPending = remember(withdrawals) {
        withdrawals.filter { !it.status.equals("Rejected", true) }.sumOf { it.amount }
    }
    val availableBalance = (totalEarned - withdrawnOrPending).coerceAtLeast(0.0)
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
        RoleTopBar(title = "Referrals & Payouts", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!referralsEnabled) {
                CustomerEmptyState(
                    icon = Icons.Outlined.CardGiftcard,
                    title = "Referrals currently disabled",
                    subtitle = "Admin has temporarily paused the referral program."
                )
            } else {
                ForestPromoBanner(
                    title = "Earn ₹${commissionRate.toInt()} per customer renewal",
                    actionText = "Share Partner Code",
                    onActionClick = {
                        if (referralCode.isNotBlank()) {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Join Balaji Tiffin using my referral number: $referralCode")
                            }
                            context.startActivity(Intent.createChooser(intent, "Share referral number"))
                        }
                    }
                )
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Your Referral Code (Mobile Number)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = referralCode.ifBlank { "Add mobile in Profile" },
                                style = if (referralCode.isNotBlank()) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (referralCode.isNotBlank()) DeepForest else StatusWarnFg
                            )
                        }
                        if (referralCode.isNotBlank()) {
                            OutlinedEmeraldPill(
                                text = if (copied) "Copied" else "Copy",
                                icon = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                onClick = {
                                    clipboard.setText(AnnotatedString(referralCode))
                                    copied = true
                                }
                            )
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
                                Text("Available Balance", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                Text("₹${"%.0f".format(availableBalance)}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = DeepForest)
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
                            modifier = Modifier.fillMaxWidth().testTag("partner_withdraw_upi_input")
                        )
                        OutlinedTextField(
                            value = withdrawAmount,
                            onValueChange = { incoming -> withdrawAmount = incoming.filter { it.isDigit() || it == '.' } },
                            label = { Text("Amount (₹) — Min ₹50") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("partner_withdraw_amount_input")
                        )
                        SolidEmeraldButton(
                            text = if (isBusy) "Submitting..." else "Request UPI Withdrawal",
                            icon = Icons.Outlined.AccountBalanceWallet,
                            enabled = !isBusy && availableBalance >= 50.0,
                            onClick = {
                                onRequestWithdrawal(withdrawUpi, withdrawAmount, availableBalance) {
                                    withdrawAmount = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("partner_withdraw_submit_button")
                        )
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
                        icon = Icons.Outlined.CardGiftcard,
                        title = "No referrals yet",
                        subtitle = "Share your code with customers — unki profile aur active plan status yahan turant dikhega."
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
                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(head.referredUserName.ifBlank { "Customer" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    val contact = listOf(head.referredUserPhone, head.referredUserEmail).filter { it.isNotBlank() }.joinToString(" · ")
                                    if (contact.isNotBlank()) {
                                        Text(contact, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                    }
                                    Text("$renewalCount renewals · Earned ₹${"%.0f".format(earnedFromUser)}", style = MaterialTheme.typography.bodySmall, color = if (earnedFromUser > 0) EmeraldDarkText else MaterialTheme.colorScheme.onSurfaceVariant)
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
        }
    }
}

@Composable
fun PartnerNotificationsScreen(
    userId: String,
    notifications: List<AppNotification>,
    announcements: List<Announcement>,
    onMarkRead: (AppNotification) -> Unit,
    onBack: () -> Unit,
    readReceiptIds: Set<String> = emptySet(),
    onMarkAllRead: () -> Unit = {}
) {
    var filterMode by remember { mutableStateOf(0) }
    val locallyRead = remember { mutableStateListOf<String>() }
    fun isNotifRead(n: AppNotification): Boolean =
        (n.userId == userId && n.isRead) || readReceiptIds.contains(n.id) || locallyRead.contains(n.id)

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
                FilterChip(selected = filterMode == idx, onClick = { filterMode = idx }, label = { Text(label) })
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (announcements.isNotEmpty() && filterMode == 0) {
                Text("Announcements", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                announcements.sortedByDescending { it.createdAt }.forEach { ann ->
                    HairlineCard(modifier = Modifier.fillMaxWidth(), containerColor = EmeraldSoft) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(ann.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DeepForest)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(ann.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            Text("Alerts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (filtered.isEmpty()) {
                CustomerEmptyState(
                    icon = Icons.Outlined.NotificationsNone,
                    title = if (filterMode == 1) "All caught up!" else "No notifications yet",
                    subtitle = "Dispatch alerts and Admin notices will appear here."
                )
            } else {
                filtered.forEach { n ->
                    val read = isNotifRead(n)
                    HairlineCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (!read) EmeraldPrimary else MaterialTheme.colorScheme.outline,
                        onClick = if (!read) ({
                            if (!locallyRead.contains(n.id)) locallyRead.add(n.id)
                            onMarkRead(n)
                        }) else null
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                SoftTag(
                                    text = if (read) "Read" else "Unread",
                                    backgroundColor = if (read) MaterialTheme.colorScheme.surfaceVariant else TagMintBg,
                                    contentColor = if (read) InkTertiary else TagMintFg
                                )
                            }
                            Text(n.body, style = MaterialTheme.typography.bodySmall)
                            Text(CustomerRepository.formatShortDate(n.createdAt), style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PartnerSupportScreen(
    tickets: List<SupportTicket>,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onSubmitTicket: (category: String, description: String) -> Unit,
    onOpenAi: () -> Unit,
    onBack: () -> Unit
) {
    val categories = listOf("Delivery", "Verification", "Payout", "Account")
    var category by remember { mutableStateOf(categories.first()) }
    var description by remember { mutableStateOf("") }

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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val ctx = LocalContext.current
            HairlineCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary.copy(alpha = 0.45f)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Contact Support", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        SoftTag("WhatsApp Only", TagMintBg, TagMintFg)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Chat, contentDescription = "WhatsApp Only", tint = EmeraldPrimary)
                        Column {
                            Text("WhatsApp (Only Message)", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            Text(com.example.util.SupportConstants.WHATSAPP_DISPLAY, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Email, contentDescription = "Support Email", tint = EmeraldPrimary)
                        Column {
                            Text("Email", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            Text(com.example.util.SupportConstants.SUPPORT_EMAIL, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            modifier = Modifier.weight(1f).testTag("partner_support_whatsapp_button")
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
                            modifier = Modifier.testTag("partner_support_email_button")
                        )
                    }
                }
            }
            ForestPromoBanner(
                title = "Need quick help with routes or tiffin rules?",
                actionText = "Ask AI Assistant",
                onActionClick = onOpenAi
            )
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Raise Support Ticket", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Describe your issue") },
                        minLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("partner_ticket_input")
                    )
                    SolidEmeraldButton(
                        text = if (isBusy) "Submitting..." else "Submit Ticket",
                        enabled = !isBusy && description.trim().length >= 4,
                        onClick = {
                            onSubmitTicket(category, description)
                            description = ""
                        },
                        modifier = Modifier.fillMaxWidth().testTag("partner_ticket_submit")
                    )
                }
            }
            tickets.sortedByDescending { it.createdAt }.forEach { t ->
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(t.category, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusChip(t.status)
                        }
                        Text(t.description, style = MaterialTheme.typography.bodySmall)
                        if (t.adminReply.isNotBlank()) {
                            Text("Admin: ${t.adminReply}", style = MaterialTheme.typography.bodySmall, color = EmeraldDarkText, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PartnerProfileScreen(
    email: String,
    userProfile: UserProfile?,
    partnerProfile: DeliveryPartnerProfile?,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onSaveProfile: (name: String, phone: String, photoUrl: String) -> Unit,
    onUpdateShiftPin: (pin: String) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    var name by remember(userProfile?.displayName, partnerProfile?.name) {
        mutableStateOf(partnerProfile?.name?.ifBlank { userProfile?.displayName.orEmpty() } ?: userProfile?.displayName.orEmpty())
    }
    var phone by remember(userProfile?.phone, partnerProfile?.phone) {
        mutableStateOf(partnerProfile?.phone?.ifBlank { userProfile?.phone.orEmpty() } ?: userProfile?.phone.orEmpty())
    }
    var photoUrl by remember(userProfile?.photoUrl, partnerProfile?.photoUrl) {
        mutableStateOf(partnerProfile?.photoUrl?.ifBlank { userProfile?.photoUrl.orEmpty() } ?: userProfile?.photoUrl.orEmpty())
    }
    var newPin by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(email, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Role: Delivery Partner", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusChip(partnerProfile?.status ?: "Active")
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Mobile Number") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedEmeraldPill(
                            text = if (photoUrl.isBlank()) "Pick Photo" else "Change Photo",
                            icon = Icons.Outlined.PhotoLibrary,
                            onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        )
                        Text(
                            text = if (photoUrl.isBlank()) "No photo selected" else "URI saved locally (no Storage)",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkTertiary
                        )
                    }
                    SolidEmeraldButton(
                        text = if (isBusy) "Saving..." else "Save Profile",
                        enabled = !isBusy && name.trim().length >= 2,
                        onClick = { onSaveProfile(name, phone, photoUrl) },
                        modifier = Modifier.fillMaxWidth().testTag("partner_profile_save")
                    )
                }
            }

            if (partnerProfile?.shiftPinEnabled == true) {
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Shift PIN Setup (Admin Enabled)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Stored securely as a SHA-256 hash. Never stored in plaintext.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                            label = { Text("4–6 Digit Shift PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        SolidEmeraldButton(
                            text = "Update Shift PIN",
                            enabled = !isBusy && newPin.length in 4..6,
                            onClick = {
                                onUpdateShiftPin(newPin)
                                newPin = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            SolidEmeraldButton(
                text = "Log Out",
                icon = Icons.AutoMirrored.Outlined.Logout,
                containerColor = ErrorRed,
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().testTag("partner_logout_button")
            )
        }
    }
}
