package com.example.ui.admin

import android.content.Intent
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.customer.ActionBanner
import com.example.ui.customer.CustomerEmptyState
import com.example.ui.customer.CustomerFeedbackBanner
import com.example.ui.customer.StatusChip
import com.example.ui.theme.*
import com.example.util.DispatchUtils
import com.example.util.TimeAndUpiUtils

@Composable
fun AdminDispatchScreen(
    activeDispatchCode: DispatchCodeRecord?,
    factories: List<Factory>,
    partners: List<DeliveryPartnerProfile>,
    users: List<UserProfile>,
    subscriptions: List<CustomerSubscription>,
    leaveRequests: List<LeaveRequest>,
    holidays: List<HolidayRecord>,
    dispatchBatches: List<DispatchBatch>,
    kitchenEntries: List<KitchenProduction>,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onRotateCode: () -> Unit,
    onEnsureFreshCode: () -> Unit,
    onSaveReadyQty: (factoryId: String, dateString: String, session: String, readyQty: Int) -> Unit,
    onTransferFactory: (Factory, String, String) -> Unit,
    onToggleFactoryDisabled: (DeliveryPartnerProfile, String, Boolean) -> Unit,
    onNotifyCustomers: (factoryId: String, factoryName: String, session: String, stage: String, batchCode: String) -> Unit,
    onBack: () -> Unit,
    dispatchCodeError: String? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(0) } // 0 Live Counting, 1 Batches, 2 Partners & Transfer, 3 Shortages
    var session by remember { mutableStateOf("Morning") }
    val today = remember { TimeAndUpiUtils.todayIstDateString() }

    // Check once on open and whenever an existing code becomes used/inactive
    LaunchedEffect(Unit) {
        onEnsureFreshCode()
    }
    LaunchedEffect(activeDispatchCode?.used, activeDispatchCode?.active) {
        if (activeDispatchCode != null && (activeDispatchCode.used || !activeDispatchCode.active)) {
            onEnsureFreshCode()
        }
    }

    var readyEditTarget by remember { mutableStateOf<FactoryDailyStats?>(null) }
    var transferTarget by remember { mutableStateOf<Triple<Factory, DeliveryPartnerProfile, String>?>(null) }
    var detailBatch by remember { mutableStateOf<DispatchBatch?>(null) }

    val readyMap = remember(kitchenEntries, today, session) {
        val prefix = "${today}_${session.lowercase()}_"
        kitchenEntries.filter { it.id.startsWith(prefix) }
            .associate { entry ->
                entry.id.removePrefix(prefix) to entry.totalMeals
            }
    }

    val factoryStats = remember(factories, users, subscriptions, leaveRequests, holidays, dispatchBatches, readyMap, today, session) {
        DispatchUtils.computeAdminFactoryStats(
            factories = factories.filter { it.active },
            users = users,
            subscriptions = subscriptions,
            leaveRequests = leaveRequests,
            holidays = holidays,
            dispatchBatches = dispatchBatches,
            readyQtyByFactory = readyMap,
            dateString = today,
            session = session
        )
    }

    val activeBatches = remember(dispatchBatches) {
        dispatchBatches.filter { it.status != "DELIVERED" }.sortedByDescending { it.dispatchTimeMillis }
    }
    val completedBatches = remember(dispatchBatches) {
        dispatchBatches.filter { it.status == "DELIVERED" }.sortedByDescending { it.dispatchTimeMillis }
    }
    val shortageEntries = remember(dispatchBatches) {
        dispatchBatches.flatMap { batch ->
            batch.items.filter { it.shortageQty > 0 || it.missingQty > 0 }
                .map { batch to it }
        }.sortedByDescending { it.first.dispatchTimeMillis }
    }

    readyEditTarget?.let { st ->
        var qtyInput by remember { mutableStateOf(st.readyTiffins.toString()) }
        AlertDialog(
            onDismissRequest = { readyEditTarget = null },
            title = { Text("Update Ready Quantity", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${st.factoryName} · $session ($today)", style = MaterialTheme.typography.bodySmall)
                    Text("Required Tiffins: ${st.totalRequiredTiffins}", style = MaterialTheme.typography.labelMedium, color = EmeraldDarkText)
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { if (it.all(Char::isDigit)) qtyInput = it },
                        label = { Text("Ready Tiffins") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveReadyQty(st.factoryId, today, session, qtyInput.toIntOrNull() ?: 0)
                    readyEditTarget = null
                }) { Text("Save Ready Qty", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { readyEditTarget = null }) { Text("Cancel") } }
        )
    }

    transferTarget?.let { (factory, fromPartner, _) ->
        val candidates = partners.filter { it.uid != fromPartner.uid }
        var targetId by remember { mutableStateOf(candidates.firstOrNull()?.uid.orEmpty()) }
        AlertDialog(
            onDismissRequest = { transferTarget = null },
            title = { Text("Transfer ${factory.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("From: ${fromPartner.name.ifBlank { fromPartner.uid.take(8) }}", style = MaterialTheme.typography.bodySmall)
                    if (candidates.isEmpty()) {
                        Text("No other delivery partners available.", color = ErrorRed)
                    } else {
                        candidates.forEach { cp ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = targetId == cp.uid, onClick = { targetId = cp.uid })
                                Text("${cp.name.ifBlank { cp.uid.take(8) }} (${cp.status})", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = targetId.isNotBlank(),
                    onClick = {
                        onTransferFactory(factory, fromPartner.uid, targetId)
                        transferTarget = null
                    }
                ) { Text("Transfer", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { transferTarget = null }) { Text("Cancel") } }
        )
    }

    detailBatch?.let { b ->
        AlertDialog(
            onDismissRequest = { detailBatch = null },
            title = { Text("Batch ${b.batchCode}", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Partner: ${b.partnerName} · ${b.session} · ${b.dateString}", style = MaterialTheme.typography.bodySmall)
                    Text("Status: ${b.status} · Code: ${b.dispatchCodeMasked}", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText)
                    Text("Time: ${DispatchUtils.formatDateTime(b.dispatchTimeMillis)}", style = MaterialTheme.typography.labelSmall)
                    Text("Totals: Exp ${b.totalExpected} | Rec ${b.totalReceived} | Short ${b.totalShortage} | Deliv ${b.totalDelivered}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    HorizontalDivider()
                    b.items.forEach { it ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(it.factoryName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                StatusChip(it.deliveryStatus)
                            }
                            Text("Exp: ${it.expectedQty} · Rec: ${it.receivedQty} · Short: ${it.shortageQty} · Deliv: ${it.deliveredQty} · Missing: ${it.missingQty}", style = MaterialTheme.typography.labelSmall)
                            if (it.shortReason.isNotBlank()) Text("Reason: ${it.shortReason}", style = MaterialTheme.typography.labelSmall, color = ErrorRed)
                            if (it.deliveredAtMillis > 0L) Text("Delivered: ${DispatchUtils.formatDateTime(it.deliveredAtMillis)} (${it.verificationMethod})", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = {
                                    onNotifyCustomers(it.factoryId, it.factoryName, b.session, it.deliveryStatus, b.batchCode)
                                }) {
                                    Text("Notify Factory Customers", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = { TextButton(onClick = { detailBatch = null }) { Text("Close") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Live Dispatch Center", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        UnderlinedTabStrip(
            listOf("Live Count", "Batches (${dispatchBatches.size})", "Allocations", "Shortages (${shortageEntries.size})"),
            tab,
            { tab = it }
        )
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Current Active Random One-Time Dispatch Code Card (Admin ONLY)
            HairlineCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = EmeraldPrimary.copy(alpha = 0.55f),
                containerColor = EmeraldSoft.copy(alpha = 0.55f)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isCodeUsable = activeDispatchCode != null &&
                        activeDispatchCode.activeCode.isNotBlank() &&
                        activeDispatchCode.active &&
                        !activeDispatchCode.used &&
                        (activeDispatchCode.expiresAtMillis == 0L || activeDispatchCode.expiresAtMillis > System.currentTimeMillis())
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Active One-Time Dispatch Code", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = DeepForest)
                            Text(
                                text = when {
                                    isCodeUsable -> activeDispatchCode!!.activeCode
                                    dispatchCodeError != null -> "Not Generated"
                                    else -> "Generating..."
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (dispatchCodeError != null && !isCodeUsable) ErrorRed else DeepForest,
                                letterSpacing = if (isCodeUsable) 3.sp else 0.sp,
                                modifier = Modifier.testTag("admin_active_dispatch_code")
                            )
                        }
                        SoftTag(
                            text = if (dispatchCodeError != null && !isCodeUsable) "ERROR" else "ONE-TIME",
                            backgroundColor = if (dispatchCodeError != null && !isCodeUsable) ErrorRedSoft else TagMintBg,
                            contentColor = if (dispatchCodeError != null && !isCodeUsable) ErrorRed else TagMintFg
                        )
                    }
                    if (dispatchCodeError != null) {
                        Text(
                            text = dispatchCodeError,
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorRed,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = buildString {
                            append("Expires: ${DispatchUtils.formatDateTime(activeDispatchCode?.expiresAtMillis ?: 0L)}")
                            append(" · Single batch only · Auto-rotates after use.")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldDarkText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedEmeraldPill(
                            text = if (copied) "Copied" else "Copy",
                            icon = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                            onClick = {
                                val code = activeDispatchCode?.activeCode.orEmpty()
                                if (code.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(code))
                                    copied = true
                                }
                            }
                        )
                        OutlinedEmeraldPill(
                            text = "Share",
                            icon = Icons.Outlined.Share,
                            onClick = {
                                val code = activeDispatchCode?.activeCode.orEmpty()
                                if (code.isNotBlank()) {
                                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Balaji Tiffin Dispatch Code (One-time use): $code")
                                    }, "Share Dispatch Code"))
                                }
                            }
                        )
                        SolidEmeraldButton(
                            text = if (isBusy) "..." else "New Code",
                            icon = Icons.Outlined.Refresh,
                            enabled = !isBusy,
                            height = 40.dp,
                            onClick = { copied = false; onRotateCode() },
                            modifier = Modifier.weight(1f).testTag("admin_rotate_dispatch_code")
                        )
                    }
                }
            }

            when (tab) {
                0 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf("Morning", "Evening").forEach { s ->
                            FilterChip(selected = session == s, onClick = { session = s }, label = { Text("$s Session") })
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Text(today, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                    }
                    val totalReq = factoryStats.sumOf { it.totalRequiredTiffins }
                    val totalReady = factoryStats.sumOf { it.readyTiffins }
                    val totalDisp = factoryStats.sumOf { it.dispatchedTiffins }
                    val totalRem = factoryStats.sumOf { it.remainingTiffins }
                    IconMetricStrip(
                        items = listOf(
                            MetricItem(Icons.Outlined.Inventory2, "$totalReq", "Required"),
                            MetricItem(Icons.Outlined.Restaurant, "$totalReady", "Ready", EmeraldPrimary),
                            MetricItem(Icons.Outlined.LocalShipping, "$totalDisp", "Dispatched", TagLavenderFg),
                            MetricItem(Icons.Outlined.Schedule, "$totalRem", "Remaining", UrgentOrange)
                        )
                    )
                    if (factoryStats.isEmpty()) {
                        CustomerEmptyState(Icons.Outlined.Factory, "No active factories", "Add factories first from Factory Management.")
                    } else {
                        factoryStats.forEach { st ->
                            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(st.factoryName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        SoftTag("${st.activeCustomers} Active Cust", TagMintBg, TagMintFg)
                                    }
                                    Text("Morning: ${st.morningQty} · Evening: ${st.eveningQty} · Holiday/Paused: ${st.holidayPausedCustomers}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Req: ${st.totalRequiredTiffins}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Text("Ready: ${st.readyTiffins}", style = MaterialTheme.typography.labelMedium, color = EmeraldDarkText, fontWeight = FontWeight.Bold)
                                        Text("Disp: ${st.dispatchedTiffins}", style = MaterialTheme.typography.labelMedium, color = TagLavenderFg, fontWeight = FontWeight.Bold)
                                        Text("Rem: ${st.remainingTiffins}", style = MaterialTheme.typography.labelMedium, color = if (st.remainingTiffins > 0) UrgentOrange else EmeraldDarkText, fontWeight = FontWeight.Bold)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedEmeraldPill("Set Ready Qty", icon = Icons.Outlined.Edit, onClick = { readyEditTarget = st })
                                        OutlinedEmeraldPill("Notify Prepared", icon = Icons.Outlined.NotificationsActive, onClick = {
                                            onNotifyCustomers(st.factoryId, st.factoryName, session, "PREPARED", "${today}_${session}")
                                        })
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    Text("Active Batches (${activeBatches.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (activeBatches.isEmpty()) {
                        CustomerEmptyState(Icons.Outlined.LocalShipping, "No active batches", "Batches created with valid dispatch codes appear here live.")
                    } else {
                        activeBatches.forEach { b ->
                            AdminDispatchBatchCard(b, onClick = { detailBatch = b })
                        }
                    }
                    Text("Completed Batches (${completedBatches.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    completedBatches.forEach { b ->
                        AdminDispatchBatchCard(b, onClick = { detailBatch = b })
                    }
                }
                2 -> {
                    if (partners.isEmpty()) {
                        CustomerEmptyState(Icons.Outlined.DeliveryDining, "No partners configured", "Promote a user to Delivery Partner first.")
                    } else {
                        partners.forEach { p ->
                            val assignedIds = buildSet {
                                addAll(p.assignedFactoryIds.filter { it.isNotBlank() })
                                if (p.assignedFactoryId.isNotBlank()) add(p.assignedFactoryId)
                            }.toList()
                            val disabledSet = p.disabledFactoryIds.toSet()
                            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(p.name.ifBlank { "Partner" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${assignedIds.size} assigned · ${assignedIds.count { it !in disabledSet }} enabled", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText)
                                        }
                                        StatusChip(p.status)
                                    }
                                    if (assignedIds.isEmpty()) {
                                        Text("No factories assigned yet.", style = MaterialTheme.typography.bodySmall, color = InkTertiary)
                                    } else {
                                        assignedIds.forEach { fid ->
                                            val fac = factories.firstOrNull { it.id == fid } ?: return@forEach
                                            val isDisabled = fid in disabledSet
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (isDisabled) ErrorRedSoft.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(fac.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                                    Text(if (isDisabled) "Temporarily Disabled" else "Active Assignment", style = MaterialTheme.typography.labelSmall, color = if (isDisabled) ErrorRed else EmeraldDarkText)
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    TextButton(onClick = { onToggleFactoryDisabled(p, fid, !isDisabled) }) {
                                                        Text(if (isDisabled) "Enable" else "Disable", style = MaterialTheme.typography.labelSmall, color = if (isDisabled) EmeraldDarkText else UrgentOrange)
                                                    }
                                                    TextButton(onClick = { transferTarget = Triple(fac, p, fid) }) {
                                                        Text("Transfer", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    if (shortageEntries.isEmpty()) {
                        CustomerEmptyState(Icons.Outlined.CheckCircle, "No shortages reported", "Any short dispatch or missing delivery quantities appear here.")
                    } else {
                        shortageEntries.forEach { (batch, item) ->
                            HairlineCard(modifier = Modifier.fillMaxWidth(), borderColor = ErrorRed.copy(alpha = 0.4f)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${item.factoryName} · ${batch.batchCode}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        SoftTag("SHORT", ErrorRedSoft, ErrorRed)
                                    }
                                    Text("Partner: ${batch.partnerName} · ${batch.session} · ${batch.dateString}", style = MaterialTheme.typography.bodySmall)
                                    Text("Expected: ${item.expectedQty} | Dispatched: ${item.receivedQty} (Short: ${item.shortageQty}) | Delivered: ${item.deliveredQty} (Missing: ${item.missingQty})", style = MaterialTheme.typography.labelSmall, color = ErrorRed, fontWeight = FontWeight.SemiBold)
                                    if (item.shortReason.isNotBlank()) Text("Reason: ${item.shortReason}", style = MaterialTheme.typography.bodySmall)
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
private fun AdminDispatchBatchCard(batch: DispatchBatch, onClick: () -> Unit) {
    HairlineCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${batch.batchCode} · ${batch.session}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                StatusChip(batch.status)
            }
            Text("Partner: ${batch.partnerName} · ${batch.items.size} factories · ${DispatchUtils.formatDateTime(batch.dispatchTimeMillis)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Expected: ${batch.totalExpected} · Dispatched: ${batch.totalReceived} · Short: ${batch.totalShortage} · Delivered: ${batch.totalDelivered}", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText, fontWeight = FontWeight.SemiBold)
        }
    }
}
