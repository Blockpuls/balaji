package com.example.ui.admin

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.customer.ActionBanner
import com.example.ui.customer.CustomerEmptyState
import com.example.ui.customer.CustomerFeedbackBanner
import com.example.ui.customer.DeliveryQrCodeView
import com.example.ui.customer.StatusChip
import com.example.ui.theme.*
import com.example.util.TimeAndUpiUtils
import java.util.Calendar

@Composable
fun AdminMenuScreen(
    menuItems: List<DailyMenuItem>,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onSaveMenu: (DailyMenuItem) -> Unit,
    onPublishAnnouncement: (String, String, String) -> Unit,
    onBack: () -> Unit
) {
    var editing by remember { mutableStateOf<DailyMenuItem?>(null) }
    var showAnnouncement by remember { mutableStateOf(false) }

    editing?.let { m ->
        var dayLabel by remember { mutableStateOf(m.dayLabel) }
        var category by remember { mutableStateOf(m.planCategory) }
        var lunch by remember { mutableStateOf(m.lunchItems) }
        var dinner by remember { mutableStateOf(m.dinnerItems) }
        var dateString by remember { mutableStateOf(m.dateString) }
        var special by remember { mutableStateOf(m.isSpecial) }
        var holidayMenu by remember { mutableStateOf(m.isHolidayMenu) }
        var published by remember { mutableStateOf(m.published) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (m.id.isBlank()) "Add Food Menu" else "Edit Menu", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dayLabel, onValueChange = { dayLabel = it }, label = { Text("Day Label (e.g. Monday)") })
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Plan Category") })
                    OutlinedTextField(value = lunch, onValueChange = { lunch = it }, label = { Text("Morning / Lunch Items") })
                    OutlinedTextField(value = dinner, onValueChange = { dinner = it }, label = { Text("Evening / Dinner Items") })
                    OutlinedTextField(value = dateString, onValueChange = { dateString = it }, label = { Text("Schedule Date (YYYY-MM-DD, optional)") })
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Special Menu"); Switch(checked = special, onCheckedChange = { special = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Holiday Menu"); Switch(checked = holidayMenu, onCheckedChange = { holidayMenu = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Published"); Switch(checked = published, onCheckedChange = { published = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveMenu(m.copy(dayLabel = dayLabel, planCategory = category, lunchItems = lunch, dinnerItems = dinner, dateString = dateString, isSpecial = special, isHolidayMenu = holidayMenu, published = published))
                    editing = null
                }) { Text("Save Menu", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }

    if (showAnnouncement) {
        var title by remember { mutableStateOf("") }
        var msg by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("ALL") }
        AlertDialog(
            onDismissRequest = { showAnnouncement = false },
            title = { Text("Send Announcement", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") })
                    OutlinedTextField(value = msg, onValueChange = { msg = it }, label = { Text("Message") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ALL", "PARTNERS").forEach { t ->
                            FilterChip(selected = target == t, onClick = { target = t }, label = { Text(t) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onPublishAnnouncement(title, msg, target); showAnnouncement = false }) {
                    Text("Publish", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { showAnnouncement = false }) { Text("Cancel") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Food Menu", showBack = true, onBackClick = onBack, actions = {
            IconButton(onClick = { showAnnouncement = true }) { Icon(Icons.Outlined.Campaign, contentDescription = "Announce") }
            IconButton(onClick = { editing = DailyMenuItem() }) { Icon(Icons.Outlined.Add, contentDescription = "Add Menu") }
        })
        CustomerFeedbackBanner(banner, onDismissBanner)
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SolidEmeraldButton("Add Menu", icon = Icons.Outlined.Add, onClick = { editing = DailyMenuItem() }, modifier = Modifier.weight(1f))
                OutlinedEmeraldPill("Announce", icon = Icons.Outlined.Campaign, onClick = { showAnnouncement = true })
            }
            if (menuItems.isEmpty()) {
                CustomerEmptyState(Icons.Outlined.MenuBook, "No menu items yet", "Published menus sync to the Customer app.")
            } else {
                menuItems.sortedBy { it.sortOrder }.forEach { m ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${m.dayLabel} · ${m.planCategory}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusChip(if (m.published) "Active" else "Hidden")
                            }
                            if (m.lunchItems.isNotBlank()) Text("Morning: ${m.lunchItems}", style = MaterialTheme.typography.bodySmall)
                            if (m.dinnerItems.isNotBlank()) Text("Evening: ${m.dinnerItems}", style = MaterialTheme.typography.bodySmall)
                            OutlinedEmeraldPill("Edit", icon = Icons.Outlined.Edit, onClick = { editing = m })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminHolidaysScreen(
    leaveRequests: List<LeaveRequest>,
    holidays: List<HolidayRecord>,
    users: List<UserProfile>,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onResolveLeave: (LeaveRequest, String, String) -> Unit,
    onPublishHoliday: (HolidayRecord) -> Unit,
    onBack: () -> Unit
) {
    var tab by remember { mutableStateOf(0) }
    var showAddHoliday by remember { mutableStateOf(false) }

    if (showAddHoliday) {
        var title by remember { mutableStateOf("") }
        var dateStr by remember { mutableStateOf(AdminRepository.todayDateString()) }
        var reason by remember { mutableStateOf("") }
        var rule by remember { mutableStateOf("Extend subscription by 1 meal") }
        AlertDialog(
            onDismissRequest = { showAddHoliday = false },
            title = { Text("Publish Common Holiday", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Holiday Title") })
                    OutlinedTextField(value = dateStr, onValueChange = { dateStr = it }, label = { Text("Date (YYYY-MM-DD)") })
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason / Notice") })
                    OutlinedTextField(value = rule, onValueChange = { rule = it }, label = { Text("Meal Adjustment Rule") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onPublishHoliday(HolidayRecord(title = title, dateString = dateStr, reason = reason, mealAdjustmentRule = rule))
                    showAddHoliday = false
                }) { Text("Publish", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAddHoliday = false }) { Text("Cancel") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Holidays", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        UnderlinedTabStrip(listOf("Requests (${leaveRequests.count { it.status == "Pending" }})", "Notices (${holidays.size})"), tab, { tab = it })
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (tab == 0) {
                if (leaveRequests.isEmpty()) {
                    CustomerEmptyState(Icons.Outlined.EventBusy, "No leave requests", "Customer holiday requests appear here.")
                } else {
                    leaveRequests.sortedByDescending { it.createdAt }.forEach { req ->
                        val cust = users.firstOrNull { it.uid == req.userId }?.displayName?.ifBlank { req.userId.take(10) } ?: req.userId.take(10)
                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("$cust · ${req.startDate}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    StatusChip(req.status)
                                }
                                Text("${req.shift} shift · ${req.reason}", style = MaterialTheme.typography.bodySmall)
                                if (req.status == "Pending") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedEmeraldPill("Reject", accentColor = ErrorRed, borderColor = ErrorRed.copy(alpha = 0.4f), onClick = { onResolveLeave(req, "Rejected", "Rejected by Admin") })
                                        SolidEmeraldButton("Approve", height = 40.dp, onClick = { onResolveLeave(req, "Approved", "Approved; delivery eligibility updated.") })
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                SolidEmeraldButton("Publish Holiday Notice", icon = Icons.Outlined.Add, onClick = { showAddHoliday = true }, modifier = Modifier.fillMaxWidth())
                holidays.sortedByDescending { it.createdAt }.forEach { h ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("${h.title} · ${h.dateString}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${h.reason} (${h.mealAdjustmentRule})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminReferralsWalletScreen(
    referrals: List<ReferralRecord>,
    walletTx: List<WalletTransaction>,
    users: List<UserProfile>,
    referralRate: Double,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onUpdateReferral: (ReferralRecord, String) -> Unit,
    onAdjustWallet: (String, String, Double, String) -> Unit,
    onBack: () -> Unit,
    referralSettings: ReferralSettings = ReferralSettings(),
    onSaveReferralSettings: (ReferralSettings) -> Unit = {},
    withdrawals: List<ReferralWithdrawal> = emptyList(),
    onMarkWithdrawalPaid: (ReferralWithdrawal, String) -> Unit = { _, _ -> },
    onRejectWithdrawal: (ReferralWithdrawal, String) -> Unit = { _, _ -> }
) {
    var tab by remember { mutableStateOf(0) } // 0 Referrals, 1 Withdrawals, 2 Wallet Ledger
    var statusFilter by remember { mutableStateOf(0) } // 0 All, 1 Pending, 2 Approved, 3 Paid, 4 Reversed
    var showAdjust by remember { mutableStateOf(false) }
    var payWithdrawalTarget by remember { mutableStateOf<ReferralWithdrawal?>(null) }
    var rejectWithdrawalTarget by remember { mutableStateOf<ReferralWithdrawal?>(null) }
    val pendingWithdrawalsCount = remember(withdrawals) { withdrawals.count { it.status.equals("Pending", true) } }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    var enabled by remember(referralSettings.enabled) { mutableStateOf(referralSettings.enabled) }
    var r30 by remember(referralSettings.rate30Days) { mutableStateOf(referralSettings.rate30Days.toInt().toString()) }
    var r15 by remember(referralSettings.rate15Days) { mutableStateOf(referralSettings.rate15Days.toInt().toString()) }
    var r7 by remember(referralSettings.rate7Days) { mutableStateOf(referralSettings.rate7Days.toInt().toString()) }
    var r3 by remember(referralSettings.rate3Days) { mutableStateOf(referralSettings.rate3Days.toInt().toString()) }
    var r1 by remember(referralSettings.rate1Day) { mutableStateOf(referralSettings.rate1Day.toInt().toString()) }

    val totalReferredCustomers = remember(referrals, users) {
        val fromRecords = referrals.map { it.referredUserId }.filter { it.isNotBlank() }.toSet()
        val fromUsers = users.filter { it.referredBy.isNotBlank() }.map { it.uid }.toSet()
        (fromRecords + fromUsers).size
    }
    val pendingSum = remember(referrals) {
        referrals.filter { it.status.equals("Pending", true) }.sumOf { it.commissionEarned }
    }
    val approvedSum = remember(referrals) {
        referrals.filter { it.status.equals("Approved", true) || it.status.equals("Credited", true) }
            .sumOf { it.commissionEarned }
    }
    val paidSum = remember(referrals) {
        referrals.filter { it.status.equals("Paid", true) }.sumOf { it.commissionEarned }
    }
    val referrerSummaries = remember(referrals, users) {
        referrals.groupBy { it.referrerId }.map { (refId, list) ->
            val u = users.firstOrNull { it.uid == refId }
            val name = u?.displayName?.ifBlank { u.email.ifBlank { refId.take(10) } } ?: refId.take(10)
            val role = list.firstOrNull()?.referrerType ?: u?.role ?: "customer"
            Triple(
                name to role,
                list.map { it.referredUserId }.filter { it.isNotBlank() }.distinct().size,
                Triple(
                    list.filter { it.status.equals("Approved", true) || it.status.equals("Credited", true) }.sumOf { it.commissionEarned },
                    list.filter { it.status.equals("Paid", true) }.sumOf { it.commissionEarned },
                    list.filter { !it.status.equals("Rejected", true) && !it.status.equals("Reversed", true) }.sumOf { it.commissionEarned }
                )
            )
        }.sortedByDescending { it.third.third }
    }
    val filterLabels = listOf("All", "Pending", "Approved", "Paid", "Reversed")
    val filteredReferrals = remember(referrals, statusFilter) {
        referrals.filter { r ->
            when (statusFilter) {
                1 -> r.status.equals("Pending", true)
                2 -> r.status.equals("Approved", true) || r.status.equals("Credited", true)
                3 -> r.status.equals("Paid", true)
                4 -> r.status.equals("Reversed", true) || r.status.equals("Rejected", true)
                else -> true
            }
        }.sortedByDescending { it.createdAt }
    }

    if (showAdjust) {
        var uid by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("CREDIT") }
        var amt by remember { mutableStateOf("") }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdjust = false },
            title = { Text("Audited Wallet Adjustment", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = uid, onValueChange = { uid = it }, label = { Text("User UID") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("CREDIT", "DEBIT").forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) }) }
                    }
                    OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text("Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = amt.toDoubleOrNull() ?: 0.0
                    if (uid.isNotBlank() && v > 0 && reason.trim().length >= 3) {
                        onAdjustWallet(uid.trim(), type, v, reason)
                        showAdjust = false
                    }
                }) { Text("Apply", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAdjust = false }) { Text("Cancel") } }
        )
    }

    payWithdrawalTarget?.let { w ->
        var utrInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { payWithdrawalTarget = null },
            title = { Text("Mark Withdrawal Paid", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${w.userName} (${if (w.userRole == "delivery_partner") "Partner" else "Customer"})", fontWeight = FontWeight.SemiBold)
                    Text("Amount: ${TimeAndUpiUtils.formatInr(w.amount)} · UPI: ${w.upiId}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = utrInput,
                        onValueChange = { utrInput = it },
                        label = { Text("Enter UTR / Transaction Ref *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_withdrawal_utr_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = utrInput.trim().length >= 4,
                    onClick = {
                        onMarkWithdrawalPaid(w, utrInput.trim())
                        payWithdrawalTarget = null
                    }
                ) { Text("Mark Paid", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { payWithdrawalTarget = null }) { Text("Cancel") } }
        )
    }

    rejectWithdrawalTarget?.let { w ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectWithdrawalTarget = null },
            title = { Text("Reject Withdrawal", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Rejection Reason *") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = reason.trim().length >= 3,
                    onClick = {
                        onRejectWithdrawal(w, reason.trim())
                        rejectWithdrawalTarget = null
                    }
                ) { Text("Reject", color = ErrorRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { rejectWithdrawalTarget = null }) { Text("Cancel") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Referral Management", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        UnderlinedTabStrip(
            listOf(
                "Referrals (${referrals.size})",
                "Withdrawals ($pendingWithdrawalsCount)",
                "Wallet (${walletTx.size})"
            ),
            tab,
            { tab = it }
        )
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (tab == 0) {
                // Lifetime Referral Commission Settings Card
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Lifetime Referral System", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Referrer earns on every approved booking & renewal forever.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = enabled,
                                onCheckedChange = { enabled = it },
                                modifier = Modifier.testTag("referral_system_toggle")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = r30, onValueChange = { r30 = it },
                                label = { Text("30 Days (₹)") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f).testTag("ref_rate_30")
                            )
                            OutlinedTextField(
                                value = r15, onValueChange = { r15 = it },
                                label = { Text("15 Days (₹)") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f).testTag("ref_rate_15")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = r7, onValueChange = { r7 = it },
                                label = { Text("7 Days (₹)") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f).testTag("ref_rate_7")
                            )
                            OutlinedTextField(
                                value = r3, onValueChange = { r3 = it },
                                label = { Text("3 Days (₹)") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f).testTag("ref_rate_3")
                            )
                            OutlinedTextField(
                                value = r1, onValueChange = { r1 = it },
                                label = { Text("1 Day (₹)") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f).testTag("ref_rate_1")
                            )
                        }
                        Text(
                            "Note: Updating rates affects future approved payments only. Previous commission records are never modified.",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkTertiary
                        )
                        SolidEmeraldButton(
                            text = "Save Referral Rates",
                            icon = Icons.Outlined.Save,
                            onClick = {
                                val next = referralSettings.copy(
                                    enabled = enabled,
                                    rate30Days = (r30.toDoubleOrNull() ?: referralSettings.rate30Days).coerceAtLeast(0.0),
                                    rate15Days = (r15.toDoubleOrNull() ?: referralSettings.rate15Days).coerceAtLeast(0.0),
                                    rate7Days = (r7.toDoubleOrNull() ?: referralSettings.rate7Days).coerceAtLeast(0.0),
                                    rate3Days = (r3.toDoubleOrNull() ?: referralSettings.rate3Days).coerceAtLeast(0.0),
                                    rate1Day = (r1.toDoubleOrNull() ?: referralSettings.rate1Day).coerceAtLeast(0.0)
                                )
                                onSaveReferralSettings(
                                    next.copy(
                                        commissionPerRenewal = next.rate30Days,
                                        partnerCommissionPerRenewal = next.rate30Days
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("save_referral_rates_button")
                        )
                    }
                }

                // KPI Summary Strip
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HairlineCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Referred Users", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$totalReferredCustomers", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = DeepForest)
                        }
                    }
                    HairlineCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Pending", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(TimeAndUpiUtils.formatInr(pendingSum), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = UrgentOrange)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HairlineCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Approved / Due", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(TimeAndUpiUtils.formatInr(approvedSum), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                        }
                    }
                    HairlineCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Paid Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(TimeAndUpiUtils.formatInr(paidSum), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DeepForest)
                        }
                    }
                }

                // Per-Referrer Earnings Summary
                if (referrerSummaries.isNotEmpty()) {
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Referrer Earnings Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            referrerSummaries.take(20).forEach { (identity, custCount, totals) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${identity.first} (${if (identity.second == "delivery_partner") "Partner" else "Customer"})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text("$custCount referred · Approved ${TimeAndUpiUtils.formatInr(totals.first)} · Paid ${TimeAndUpiUtils.formatInr(totals.second)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(TimeAndUpiUtils.formatInr(totals.third), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                                }
                            }
                        }
                    }
                }

                // Status Filter Chips
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filterLabels.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = statusFilter == idx,
                            onClick = { statusFilter = idx },
                            label = { Text(label) }
                        )
                    }
                }

                if (filteredReferrals.isEmpty()) {
                    CustomerEmptyState(Icons.Outlined.CardGiftcard, "No ${filterLabels[statusFilter].lowercase()} referral records", "Lifetime commission entries appear here on every approved booking & renewal.")
                } else {
                    filteredReferrals.forEach { r ->
                        val referrerUser = users.firstOrNull { it.uid == r.referrerId }
                        val referrerName = referrerUser?.displayName?.ifBlank { r.referrerId.take(10) } ?: r.referrerId.take(10)
                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${r.referredUserName.ifBlank { "Customer" }} · ${TimeAndUpiUtils.formatInr(r.commissionEarned)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusChip(r.status)
                                }
                                Text(
                                    "Referrer: $referrerName (${if (r.referrerType == "delivery_partner") "Partner" else "Customer"}) · ${r.durationDays}d plan · Renewal #${r.renewalCount}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (r.planName.isNotBlank()) {
                                    Text("Plan: ${r.planName} · Payment: ${r.paymentId.take(10)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (r.paidAt != null) {
                                    Text("Paid on: ${CustomerRepository.formatShortDate(r.paidAt)}", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (r.status.equals("Pending", true)) {
                                        OutlinedEmeraldPill("Reject", accentColor = ErrorRed, borderColor = ErrorRed.copy(alpha = 0.4f), onClick = { onUpdateReferral(r, "Rejected") })
                                        SolidEmeraldButton("Approve", height = 40.dp, onClick = { onUpdateReferral(r, "Approved") })
                                    } else if (r.status.equals("Approved", true) || r.status.equals("Credited", true)) {
                                        SolidEmeraldButton("Mark as Paid", icon = Icons.Outlined.CheckCircle, height = 40.dp, onClick = { onUpdateReferral(r, "Paid") })
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (tab == 1) {
                if (withdrawals.isEmpty()) {
                    CustomerEmptyState(
                        Icons.Outlined.AccountBalanceWallet,
                        "No withdrawal requests yet",
                        "Customer aur Delivery Partner ki ₹50+ UPI withdrawal requests yahan dikhengi."
                    )
                } else {
                    withdrawals.sortedWith(compareBy<ReferralWithdrawal>({ !it.status.equals("Pending", true) }).thenByDescending { it.createdAt })
                        .forEach { w ->
                            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${w.userName.ifBlank { "User" }} · ${TimeAndUpiUtils.formatInr(w.amount)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusChip(w.status)
                                    }
                                    Text(
                                        "${if (w.userRole == "delivery_partner") "Delivery Partner" else "Customer"}" +
                                            if (w.userPhone.isNotBlank()) " · ${w.userPhone}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("UPI: ${w.upiId}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = DeepForest, modifier = Modifier.weight(1f))
                                        OutlinedEmeraldPill(
                                            text = "Copy UPI",
                                            icon = Icons.Outlined.ContentCopy,
                                            onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(w.upiId)) }
                                        )
                                    }
                                    Text("Requested: ${CustomerRepository.formatShortDate(w.createdAt)}", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                    if (w.status.equals("Paid", true)) {
                                        Text("UTR: ${w.utr}", style = MaterialTheme.typography.bodySmall, color = EmeraldDarkText, fontWeight = FontWeight.Bold)
                                        if (w.paidAt != null) {
                                            Text("Paid on: ${CustomerRepository.formatShortDate(w.paidAt)}", style = MaterialTheme.typography.labelSmall, color = TagMintFg)
                                        }
                                    } else if (w.status.equals("Rejected", true) && w.rejectionReason.isNotBlank()) {
                                        Text("Rejected: ${w.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                                    } else if (w.status.equals("Pending", true)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedEmeraldPill(
                                                text = "Reject",
                                                accentColor = ErrorRed,
                                                borderColor = ErrorRed.copy(alpha = 0.4f),
                                                onClick = { rejectWithdrawalTarget = w }
                                            )
                                            SolidEmeraldButton(
                                                text = "Mark Paid (UTR)",
                                                icon = Icons.Outlined.CheckCircle,
                                                height = 40.dp,
                                                onClick = { payWithdrawalTarget = w },
                                                modifier = Modifier.testTag("admin_mark_withdrawal_paid")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                }
            } else {
                ForestPromoBanner(
                    "Active 30d Referral Rate: ${TimeAndUpiUtils.formatInr(referralSettings.rate30Days.takeIf { it > 0 } ?: referralRate)}",
                    "Manual wallet credit or debit (fully audited)",
                    onActionClick = { showAdjust = true }
                )
                SolidEmeraldButton("Adjust Customer Wallet", icon = Icons.Outlined.AccountBalanceWallet, onClick = { showAdjust = true }, modifier = Modifier.fillMaxWidth())
                walletTx.sortedByDescending { it.createdAt }.forEach { tx ->
                    val name = users.firstOrNull { it.uid == tx.userId }?.displayName ?: tx.userId.take(10)
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("$name · ${tx.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(tx.referenceId, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            }
                            Text("${if (tx.type == "CREDIT") "+" else "-"}${TimeAndUpiUtils.formatInr(tx.amount)}", fontWeight = FontWeight.Bold, color = if (tx.type == "CREDIT") EmeraldDarkText else ErrorRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminReviewsScreen(
    reviews: List<FoodReview>,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onModerate: (FoodReview, String, Boolean, String) -> Unit,
    onBack: () -> Unit,
    onCreateOfficial: (String, Int, String) -> Unit = { _, _, _ -> },
    onRemove: (FoodReview, String) -> Unit = { _, _ -> }
) {
    var filterTab by remember { mutableStateOf(0) }
    var replyTarget by remember { mutableStateOf<FoodReview?>(null) }
    var removeTarget by remember { mutableStateOf<FoodReview?>(null) }
    var showOfficialDialog by remember { mutableStateOf(false) }
    val filtered = reviews.filter { filterTab == 0 || (filterTab == 1 && it.category.equals("Food", true)) || (filterTab == 2 && it.category.equals("Service", true)) }

    if (showOfficialDialog) {
        AdminOfficialReviewDialog(
            onDismiss = { showOfficialDialog = false },
            onPublish = onCreateOfficial
        )
    }

    replyTarget?.let { rev ->
        var reply by remember { mutableStateOf(rev.adminReply) }
        AlertDialog(
            onDismissRequest = { replyTarget = null },
            title = { Text("Reply to Review", fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(value = reply, onValueChange = { reply = it }, label = { Text("Admin Reply") }) },
            confirmButton = { TextButton(onClick = { onModerate(rev, "Approved", false, reply); replyTarget = null }) { Text("Save Reply", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { replyTarget = null }) { Text("Cancel") } }
        )
    }

    removeTarget?.let { rev ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text("Remove Review (Audited)", fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Removal Reason *") }) },
            confirmButton = {
                TextButton(
                    enabled = reason.trim().length >= 3,
                    onClick = { onRemove(rev, reason); removeTarget = null }
                ) { Text("Remove", fontWeight = FontWeight.Bold, color = ErrorRed) }
            },
            dismissButton = { TextButton(onClick = { removeTarget = null }) { Text("Cancel") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(
            title = "Reviews",
            showBack = true,
            onBackClick = onBack,
            actions = {
                TextButton(onClick = { showOfficialDialog = true }) {
                    Text("+ Official", fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                }
            }
        )
        CustomerFeedbackBanner(banner, onDismissBanner)
        UnderlinedTabStrip(listOf("All", "Food", "Service"), filterTab, { filterTab = it })
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (filtered.isEmpty()) CustomerEmptyState(Icons.Outlined.Reviews, "No reviews yet", "Customer food & service reviews appear here.")
            else filtered.sortedByDescending { it.createdAt }.forEach { rev ->
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${rev.userName} · ${"★".repeat(rev.rating)} (${rev.category})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            StatusChip(if (rev.removed) "Removed" else if (rev.hidden) "Hidden" else rev.status)
                        }
                        if (rev.isOfficialAdminReview) {
                            SoftTag("Official Admin Review", TagMintBg, TagMintFg)
                        }
                        Text(rev.comment, style = MaterialTheme.typography.bodySmall)
                        if (rev.removedReason.isNotBlank()) Text("Removed reason: ${rev.removedReason}", style = MaterialTheme.typography.labelSmall, color = ErrorRed)
                        if (rev.adminReply.isNotBlank()) Text("Admin: ${rev.adminReply}", style = MaterialTheme.typography.bodySmall, color = EmeraldDarkText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedEmeraldPill("Reply / Approve", onClick = { replyTarget = rev })
                            OutlinedEmeraldPill(if (rev.hidden) "Restore" else "Hide", onClick = { onModerate(rev, if (rev.hidden) "Approved" else "Hidden", !rev.hidden, rev.adminReply) })
                            if (!rev.removed) {
                                OutlinedEmeraldPill("Remove", accentColor = ErrorRed, onClick = { removeTarget = rev })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminSupportScreen(
    tickets: List<SupportTicket>,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onResolve: (SupportTicket, String, String) -> Unit,
    onBack: () -> Unit
) {
    var statusTab by remember { mutableStateOf(0) }
    var replyTarget by remember { mutableStateOf<SupportTicket?>(null) }
    val filtered = tickets.filter { statusTab == 0 || (statusTab == 1 && it.status == "Pending") || (statusTab == 2 && it.status == "Resolved") }

    replyTarget?.let { t ->
        var reply by remember { mutableStateOf(t.adminReply) }
        AlertDialog(
            onDismissRequest = { replyTarget = null },
            title = { Text("Respond to Ticket", fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(value = reply, onValueChange = { reply = it }, label = { Text("Reply / Resolution") }) },
            confirmButton = { TextButton(onClick = { onResolve(t, "Resolved", reply); replyTarget = null }) { Text("Resolve", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { onResolve(t, "Rejected", reply); replyTarget = null }) { Text("Reject", color = ErrorRed) } }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Support Tickets", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        UnderlinedTabStrip(listOf("All", "Pending", "Resolved"), statusTab, { statusTab = it })
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (filtered.isEmpty()) CustomerEmptyState(Icons.Outlined.SupportAgent, "No support tickets", "Customer & Partner tickets sync here.")
            else filtered.sortedByDescending { it.createdAt }.forEach { t ->
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${t.category} · ${t.userId.take(8)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusChip(t.status)
                        }
                        Text(t.description, style = MaterialTheme.typography.bodySmall)
                        if (t.adminReply.isNotBlank()) Text("Reply: ${t.adminReply}", style = MaterialTheme.typography.bodySmall, color = EmeraldDarkText)
                        OutlinedEmeraldPill("Respond", icon = Icons.Outlined.Reply, onClick = { replyTarget = t })
                    }
                }
            }
        }
    }
}

@Composable
fun AdminReportsScreen(
    payments: List<PaymentRecord>,
    deliveries: List<DeliveryOrder>,
    earnings: List<PartnerEarningRecord>,
    referrals: List<ReferralRecord>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var rangeTab by remember { mutableStateOf(0) } // Daily, Weekly, Monthly
    val cutoffMillis = remember(rangeTab) {
        val cal = Calendar.getInstance()
        when (rangeTab) {
            0 -> cal.add(Calendar.DAY_OF_YEAR, -1)
            1 -> cal.add(Calendar.DAY_OF_YEAR, -7)
            else -> cal.add(Calendar.DAY_OF_YEAR, -30)
        }
        cal.timeInMillis
    }
    val rangePayments = remember(payments, cutoffMillis) { payments.filter { (it.createdAt?.time ?: Long.MAX_VALUE) >= cutoffMillis } }
    val collected = rangePayments.filter { it.status == "Approved" && it.type != "Refund" }.sumOf { it.amount }
    val pending = rangePayments.filter { it.status == "Pending" }.sumOf { it.amount }
    val refunded = rangePayments.filter { it.status == "Refunded" && it.type == "Refund" }.sumOf { it.amount }
    val partnerCost = earnings.sumOf { it.amount + it.incentiveAmount }
    val referralSum = referrals.sumOf { it.commissionEarned }
    val completedDrops = deliveries.count { it.status.equals("Completed", true) }
    val pendingDrops = deliveries.count { !it.status.equals("Completed", true) && !it.status.equals("Failed", true) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Reports & Finance", showBack = true, onBackClick = onBack, actions = {
            IconButton(onClick = {
                val report = "Balaji Tiffin Report\nCollected: ₹$collected\nPending: ₹$pending\nRefunded: ₹$refunded\nPartner Cost: ₹$partnerCost\nReferrals: ₹$referralSum\nDrops Done/Pending: $completedDrops/$pendingDrops\n\n" + AdminRepository.buildPaymentsCsv(rangePayments)
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, report)
                }, "Export Report"))
            }) { Icon(Icons.Outlined.Download, contentDescription = "Export") }
        })
        UnderlinedTabStrip(listOf("Daily", "Weekly", "Monthly"), rangeTab, { rangeTab = it })
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Verified Financial Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    DetailNavigationRow(Icons.Outlined.CheckCircle, "Collected Revenue (Approved only)", "₹${"%.2f".format(collected)}", {})
                    DetailNavigationRow(Icons.Outlined.PendingActions, "Pending Requests (Unverified)", "₹${"%.2f".format(pending)}", {})
                    DetailNavigationRow(Icons.Outlined.CurrencyExchange, "Refunded Total", "₹${"%.2f".format(refunded)}", {})
                    DetailNavigationRow(Icons.Outlined.DeliveryDining, "Recorded Partner Earnings", "₹${"%.2f".format(partnerCost)}", {})
                    DetailNavigationRow(Icons.Outlined.CardGiftcard, "Referral Commissions", "₹${"%.2f".format(referralSum)}", {})
                    DetailNavigationRow(Icons.Outlined.Inventory2, "Deliveries (Completed / Pending)", "$completedDrops / $pendingDrops", {}, showDivider = false)
                }
            }
        }
    }
}

@Composable
fun AdminSettingsScreen(
    config: CustomerFeatureConfig,
    referralRate: Double,
    email: String,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onSaveConfig: (CustomerFeatureConfig, Double) -> Unit,
    onBack: () -> Unit
) {
    var upiId by remember(config.upiId) { mutableStateOf(config.upiId) }
    var upiName by remember(config.upiAccountName) { mutableStateOf(config.upiAccountName) }
    var contact by remember(config.contactPhone) { mutableStateOf(config.contactPhone) }
    var whatsapp by remember(config.whatsappNumber) { mutableStateOf(config.whatsappNumber.ifBlank { com.example.util.SupportConstants.WHATSAPP_RAW }) }
    var supportEmail by remember(config.supportEmail) { mutableStateOf(config.supportEmail.ifBlank { com.example.util.SupportConstants.SUPPORT_EMAIL }) }
    var instructions by remember(config.paymentInstructions) { mutableStateOf(config.paymentInstructions) }
    var holidayRules by remember(config.holidayRules) { mutableStateOf(config.holidayRules) }
    var rateText by remember(referralRate) { mutableStateOf(referralRate.toInt().toString()) }
    var holidaysEnabled by remember(config.holidaysEnabled) { mutableStateOf(config.holidaysEnabled) }
    var referralsEnabled by remember(config.referralsEnabled) { mutableStateOf(config.referralsEnabled) }
    var walletEnabled by remember(config.walletEnabled) { mutableStateOf(config.walletEnabled) }
    var reviewsEnabled by remember(config.reviewsEnabled) { mutableStateOf(config.reviewsEnabled) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "App Settings", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Business & Payment Config", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("UPI ID") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = upiName, onValueChange = { upiName = it }, label = { Text("UPI Account Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Contact Phone") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = whatsapp, onValueChange = { whatsapp = it }, label = { Text("WhatsApp Number (WhatsApp Only)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = supportEmail, onValueChange = { supportEmail = it }, label = { Text("Support Email") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("Payment Instructions") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = holidayRules, onValueChange = { holidayRules = it }, label = { Text("Holiday Rules") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Legacy 30d Referral Rate (₹)") },
                        supportingText = { Text("Edit all duration-wise rates (30d/15d/7d/3d/1d) in Referral Management.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Feature Flags (Syncs Live)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Holidays Enabled"); Switch(holidaysEnabled, { holidaysEnabled = it }) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Referrals Enabled"); Switch(referralsEnabled, { referralsEnabled = it }) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Wallet Enabled"); Switch(walletEnabled, { walletEnabled = it }) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Reviews Enabled"); Switch(reviewsEnabled, { reviewsEnabled = it }) }
                }
            }
            SolidEmeraldButton("Save Settings", icon = Icons.Outlined.Save, onClick = {
                onSaveConfig(
                    config.copy(
                        upiId = upiId, upiAccountName = upiName, contactPhone = contact, whatsappNumber = whatsapp,
                        supportEmail = supportEmail,
                        paymentInstructions = instructions, holidayRules = holidayRules,
                        holidaysEnabled = holidaysEnabled, referralsEnabled = referralsEnabled,
                        walletEnabled = walletEnabled, reviewsEnabled = reviewsEnabled
                    ),
                    rateText.toDoubleOrNull() ?: referralRate
                )
            }, modifier = Modifier.fillMaxWidth())
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Authorized Super Admins (Read-Only)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Repository.SUPER_ADMIN_EMAILS.forEach { adminEmail ->
                        Text("• $adminEmail ${if (adminEmail.equals(email, true)) "(You)" else ""}", style = MaterialTheme.typography.bodySmall, color = EmeraldDarkText)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminAuditLogsScreen(logs: List<AdminAuditLog>, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Admin Audit Logs", showBack = true, onBackClick = onBack)
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (logs.isEmpty()) CustomerEmptyState(Icons.Outlined.History, "No audit entries yet", "Every sensitive Admin action is recorded immutably here.")
            else logs.sortedByDescending { it.createdAt }.forEach { log ->
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.actionType, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DeepForest)
                            SoftTag("IMMUTABLE", TagMintBg, TagMintFg)
                        }
                        Text("${log.adminEmail} · ${log.targetCollection}/${log.targetId.take(10)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (log.previousValue.isNotBlank() || log.newValue.isNotBlank()) {
                            Text("${log.previousValue} → ${log.newValue}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (log.reason.isNotBlank()) Text("Reason: ${log.reason}", style = MaterialTheme.typography.bodySmall, color = UrgentOrange)
                        Text(CustomerRepository.formatShortDate(log.createdAt), style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminRolePreviewScreen(
    mode: String,
    plans: List<SubscriptionPlan>,
    menuItems: List<DailyMenuItem>,
    deliveries: List<DeliveryOrder>,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Preview: ${if (mode == "customer") "Customer" else "Partner"}", showBack = true, onBackClick = onBack)
        Row(
            modifier = Modifier.fillMaxWidth().background(UrgentOrangeSoft).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Visibility, contentDescription = "Read only", tint = UrgentOrange)
            Text("READ-ONLY PREVIEW MODE — Actions and data mutations are disabled. Your Super Admin role is unchanged.", style = MaterialTheme.typography.labelSmall, color = UrgentOrange, fontWeight = FontWeight.Bold)
        }
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (mode == "customer") {
                Text("Active Plans Visible to Customers (${plans.count { it.active }})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                plans.filter { it.active }.forEach { p ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("₹${"%.0f".format(p.price)} · ${p.durationDays} days · ${p.shift}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Text("Published Menu Items (${menuItems.count { it.published }})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                menuItems.filter { it.published }.forEach { m ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("${m.dayLabel} (${m.planCategory})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Lunch: ${m.lunchItems} | Dinner: ${m.dinnerItems}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            } else {
                Text("Assigned Deliveries Preview (${deliveries.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                deliveries.take(10).forEach { o ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("${o.customerName} · ${o.shift}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${o.factory} ${o.gate} · Status: ${o.status}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPaymentSettingsScreen(
    config: CustomerFeatureConfig,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onSavePaymentSettings: (String, String, String, String) -> Unit,
    onBack: () -> Unit
) {
    var upiId by remember(config.upiId) { mutableStateOf(config.upiId.ifBlank { TimeAndUpiUtils.DEFAULT_UPI_ID }) }
    var merchantName by remember(config.upiAccountName) { mutableStateOf(config.upiAccountName.ifBlank { TimeAndUpiUtils.DEFAULT_MERCHANT_NAME }) }
    var defaultQrUrl by remember(config.defaultQrUrl) { mutableStateOf(config.defaultQrUrl) }
    var instructions by remember(config.paymentInstructions) { mutableStateOf(config.paymentInstructions) }

    val trimmedUpi = upiId.trim()
    val trimmedQr = defaultQrUrl.trim()
    val usesCustomUrl = trimmedQr.startsWith("https://", true) || trimmedQr.startsWith("http://", true)
    val usesBuiltInQr = !usesCustomUrl && trimmedUpi.equals(TimeAndUpiUtils.DEFAULT_UPI_ID, ignoreCase = true)

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Payment Settings", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Live Customer QR Preview", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .size(190.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            usesCustomUrl -> AsyncImage(
                                model = trimmedQr,
                                contentDescription = "Custom Payment QR Preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                            usesBuiltInQr -> Image(
                                painter = painterResource(id = R.drawable.default_payment_qr),
                                contentDescription = "Built-in Default Payment QR",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                            trimmedUpi.contains("@") -> DeliveryQrCodeView(
                                code = TimeAndUpiUtils.buildUpiPaymentUri(
                                    trimmedUpi,
                                    merchantName.ifBlank { TimeAndUpiUtils.DEFAULT_MERCHANT_NAME },
                                    0.0,
                                    "Balaji Tiffin"
                                ).toString(),
                                modifier = Modifier.fillMaxSize()
                            )
                            else -> Text("Enter valid UPI ID", style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                        }
                    }
                    Text(
                        when {
                            usesCustomUrl -> "Source: Custom HTTPS QR Image"
                            usesBuiltInQr -> "Source: Built-in Default QR (${TimeAndUpiUtils.DEFAULT_UPI_ID})"
                            else -> "Source: Auto-generated Dynamic QR for $trimmedUpi"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldDarkText
                    )
                }
            }

            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("UPI Payment Configuration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it },
                        label = { Text("UPI ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("payment_settings_upi_id")
                    )
                    OutlinedTextField(
                        value = merchantName,
                        onValueChange = { merchantName = it },
                        label = { Text("Merchant Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("payment_settings_merchant_name")
                    )
                    OutlinedTextField(
                        value = defaultQrUrl,
                        onValueChange = { defaultQrUrl = it },
                        label = { Text("Default Payment QR Image URL (optional)") },
                        supportingText = { Text("Leave blank to use built-in QR (for default UPI) or dynamic QR.") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("payment_settings_qr_url")
                    )
                    if (defaultQrUrl.isNotBlank()) {
                        OutlinedEmeraldPill(
                            text = "Use Built-in Default QR",
                            icon = Icons.Outlined.RestartAlt,
                            onClick = { defaultQrUrl = "" },
                            modifier = Modifier.testTag("reset_default_qr_button")
                        )
                    }
                    OutlinedTextField(
                        value = instructions,
                        onValueChange = { instructions = it },
                        label = { Text("Payment Instructions (shown to customers)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Changes sync immediately to the Customer UPI Checkout page. Duplicate UTR reuse is blocked globally.",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkTertiary
                    )
                    SolidEmeraldButton(
                        text = if (isBusy) "Saving..." else "Save Payment Settings",
                        icon = Icons.Outlined.Save,
                        enabled = !isBusy,
                        onClick = { onSavePaymentSettings(upiId, merchantName, defaultQrUrl, instructions) },
                        modifier = Modifier.fillMaxWidth().testTag("save_payment_settings_button")
                    )
                }
            }
        }
    }
}
