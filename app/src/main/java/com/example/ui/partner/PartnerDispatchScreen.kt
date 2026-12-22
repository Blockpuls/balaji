package com.example.ui.partner

import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.customer.ActionBanner
import com.example.ui.customer.CustomerEmptyState
import com.example.ui.customer.CustomerFeedbackBanner
import com.example.ui.customer.StatusChip
import com.example.ui.theme.*
import com.example.util.DispatchUtils

@Composable
fun PartnerDispatchScreen(
    userProfile: UserProfile?,
    partnerProfile: DeliveryPartnerProfile?,
    factories: List<Factory>,
    factoryOrders: List<DeliveryOrder>,
    dispatchBatches: List<DispatchBatch>,
    unlockedDispatchCode: String,
    isActivePartner: Boolean,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onValidateCode: (String) -> Unit,
    onClearUnlockedCode: () -> Unit,
    onConfirmBatch: (session: String, entries: List<DispatchBatchFactoryItem>, allowExtraQty: Boolean) -> Unit,
    onCompleteFactoryDelivery: (
        batchId: String,
        factory: Factory,
        verificationCode: String,
        deliveredQty: Int,
        shortReason: String,
        method: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onBack: () -> Unit
) {
    var tabIndex by remember { mutableStateOf(0) }
    var session by remember { mutableStateOf("Morning") }
    var countSession by remember { mutableStateOf("Morning") }
    var codeInput by remember { mutableStateOf("") }
    var allowExtraQty by remember { mutableStateOf(false) }

    val today = remember { PartnerRepository.todayDateString() }
    val partnerName = remember(partnerProfile, userProfile) {
        partnerProfile?.name?.ifBlank { userProfile?.displayName.orEmpty() }
            ?: userProfile?.displayName.orEmpty().ifBlank { "Delivery Partner" }
    }

    val enabledIds = remember(partnerProfile) { DispatchUtils.enabledFactoryIds(partnerProfile) }
    val disabledIds = remember(partnerProfile) {
        partnerProfile?.disabledFactoryIds?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
    }
    val assignedFactories = remember(factories, enabledIds) {
        factories.filter { it.id in enabledIds }.sortedBy { it.name.lowercase() }
    }
    val factoryMap = remember(factories) { factories.associateBy { it.id } }

    val dispatchStats = remember(assignedFactories, factoryOrders, dispatchBatches, today, session) {
        DispatchUtils.computePartnerFactoryStats(
            assignedFactories = assignedFactories,
            factoryOrders = factoryOrders,
            dispatchBatches = dispatchBatches,
            dateString = today,
            session = session
        )
    }
    val countStats = remember(assignedFactories, factoryOrders, dispatchBatches, today, countSession) {
        DispatchUtils.computePartnerFactoryStats(
            assignedFactories = assignedFactories,
            factoryOrders = factoryOrders,
            dispatchBatches = dispatchBatches,
            dateString = today,
            session = countSession
        )
    }

    // Track selected factories & received qty inputs across session switches
    val selectedFactoryIds = remember(session, unlockedDispatchCode) { mutableStateMapOf<String, Boolean>() }
    val receivedQtyTexts = remember(session, unlockedDispatchCode) { mutableStateMapOf<String, String>() }

    // Pre-populate defaults when stats load or session changes
    LaunchedEffect(dispatchStats, session, unlockedDispatchCode) {
        if (unlockedDispatchCode.isNotBlank()) {
            dispatchStats.forEach { st ->
                val defaultExpected = if (st.remainingTiffins > 0) st.remainingTiffins else st.totalRequiredTiffins
                if (st.factoryId !in receivedQtyTexts) {
                    receivedQtyTexts[st.factoryId] = if (defaultExpected > 0) defaultExpected.toString() else "0"
                }
                if (st.factoryId !in selectedFactoryIds) {
                    selectedFactoryIds[st.factoryId] = defaultExpected > 0
                }
            }
        }
    }

    // Factory Bulk Drop completion dialog state
    var pendingDrop by remember { mutableStateOf<Pair<DispatchBatch, DispatchBatchFactoryItem>?>(null) }

    pendingDrop?.let { (batch, item) ->
        val factory = factoryMap[item.factoryId] ?: Factory(
            id = item.factoryId,
            name = item.factoryName,
            collectionPoint = item.collectionPoint
        )
        FactoryBulkDropDialog(
            batch = batch,
            item = item,
            factory = factory,
            isBusy = isBusy,
            onDismiss = { pendingDrop = null },
            onConfirm = { code, delivered, reason, method ->
                onCompleteFactoryDelivery(batch.id, factory, code, delivered, reason, method) {
                    pendingDrop = null
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Bulk Dispatch", showBack = true, onBackClick = onBack)
        if (partnerProfile != null && !isActivePartner) {
            PartnerSuspensionBanner(partnerProfile.status)
        }
        CustomerFeedbackBanner(banner, onDismissBanner)
        UnderlinedTabStrip(
            tabs = listOf("New Dispatch", "My Batches (${dispatchBatches.size})", "Factory Counts"),
            selectedIndex = tabIndex,
            onTabSelected = { tabIndex = it }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (tabIndex) {
                0 -> {
                    if (disabledIds.isNotEmpty()) {
                        HairlineCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = UrgentOrangeSoft,
                            borderColor = UrgentOrange.copy(alpha = 0.4f)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Info, contentDescription = null, tint = UrgentOrange)
                                Text(
                                    text = "${disabledIds.size} factory temporarily disabled by Admin. Sirf active assigned factories dikhai ja rahi hain.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = UrgentOrange
                                )
                            }
                        }
                    }

                    if (assignedFactories.isEmpty()) {
                        CustomerEmptyState(
                            icon = Icons.Outlined.Factory,
                            title = "No active assigned factories",
                            subtitle = "Admin dwara factory assign hone ke baad hi aap bulk dispatch batch bana sakte hain."
                        )
                    } else if (unlockedDispatchCode.isBlank()) {
                        // Step 1: One-Time Dispatch Code Verification
                        HairlineCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = EmeraldPrimary.copy(alpha = 0.5f)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Outlined.Key, contentDescription = null, tint = EmeraldPrimary)
                                    Text(
                                        text = "Step 1: Verify Dispatch Code",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Admin se mila one-time 8-character random Dispatch Code daalein. Confirm Dispatch hote hi yeh code turant expire ho jayega.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = codeInput,
                                    onValueChange = { codeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12) },
                                    label = { Text("Admin Dispatch Code *") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("partner_dispatch_code_input")
                                )
                                SolidEmeraldButton(
                                    text = if (isBusy) "Checking Code..." else "Verify Dispatch Code",
                                    icon = Icons.Outlined.VerifiedUser,
                                    enabled = isActivePartner && !isBusy && codeInput.length >= 4,
                                    onClick = { onValidateCode(codeInput.trim()) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("partner_verify_dispatch_code_btn")
                                )
                            }
                        }

                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Your Active Assigned Factories (${assignedFactories.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                assignedFactories.forEach { fac ->
                                    Text(
                                        text = "• ${fac.name} (${fac.collectionPoint.ifBlank { "Main Gate" }})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        // Step 2: Unlocked Batch Creation & Quantity Entry
                        HairlineCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = TagMintBg,
                            borderColor = EmeraldPrimary.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Code Verified · Ready to Dispatch",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TagMintFg
                                    )
                                    Text(
                                        text = "Code ${DispatchUtils.maskDispatchCode(unlockedDispatchCode)} · Single-use atomic lock",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TagMintFg
                                    )
                                }
                                TextButton(onClick = onClearUnlockedCode) {
                                    Text("Cancel", color = ErrorRed, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Partner", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                        Text(partnerName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Date / Time (IST)", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                        Text(
                                            DispatchUtils.formatDateTime(System.currentTimeMillis()),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text("Session", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Morning", "Evening").forEach { s ->
                                        FilterChip(
                                            selected = session == s,
                                            onClick = { session = s },
                                            label = { Text(s) }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Allow extra qty (above expected)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Switch(
                                        checked = allowExtraQty,
                                        onCheckedChange = { allowExtraQty = it }
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Select Assigned Factories & Enter Received Qty",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        var totalExpected = 0
                        var totalReceived = 0
                        var validationError: String? = null
                        val builtEntries = mutableListOf<DispatchBatchFactoryItem>()

                        dispatchStats.forEach { st ->
                            val fac = factoryMap[st.factoryId]
                            val expected = if (st.remainingTiffins > 0) st.remainingTiffins else st.totalRequiredTiffins
                            val isSelected = selectedFactoryIds[st.factoryId] == true
                            val rawText = receivedQtyTexts[st.factoryId].orEmpty()
                            val parsedQty = rawText.toIntOrNull()
                            val qtyVal = parsedQty ?: -1

                            val hasNegative = rawText.startsWith("-") || (parsedQty != null && parsedQty < 0)
                            val overExpected = parsedQty != null && parsedQty > expected && !allowExtraQty && isSelected
                            val shortage = if (parsedQty != null && parsedQty in 0 until expected) expected - parsedQty else 0

                            if (isSelected) {
                                when {
                                    hasNegative -> validationError = "${st.factoryName}: Negative quantity allowed nahi hai."
                                    parsedQty == null -> validationError = "${st.factoryName}: Valid number daalein."
                                    overExpected -> validationError = "${st.factoryName}: Received ($parsedQty) > Expected ($expected). Extra allow switch ON karein ya kam karein."
                                    parsedQty > 0 -> {
                                        totalExpected += expected
                                        totalReceived += parsedQty
                                        builtEntries.add(
                                            DispatchBatchFactoryItem(
                                                factoryId = st.factoryId,
                                                factoryName = st.factoryName,
                                                collectionPoint = fac?.collectionPoint?.ifBlank { "Main Gate Collection Point" }
                                                    ?: "Main Gate Collection Point",
                                                expectedQty = expected,
                                                receivedQty = parsedQty,
                                                shortageQty = (expected - parsedQty).coerceAtLeast(0),
                                                deliveryStatus = "OUT_FOR_DELIVERY"
                                            )
                                        )
                                    }
                                }
                            }

                            HairlineCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = when {
                                    overExpected || (isSelected && hasNegative) -> ErrorRed
                                    isSelected -> EmeraldPrimary.copy(alpha = 0.6f)
                                    else -> MaterialTheme.colorScheme.outline
                                }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Checkbox(
                                                checked = isSelected,
                                                onCheckedChange = { selectedFactoryIds[st.factoryId] = it }
                                            )
                                            Column {
                                                Text(st.factoryName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text(
                                                    "Required: ${st.totalRequiredTiffins} · Dispatched: ${st.dispatchedTiffins} · Remaining: ${st.remainingTiffins}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        SoftTag(
                                            text = "Exp: $expected",
                                            backgroundColor = SubtleSurface,
                                            contentColor = InkSecondary
                                        )
                                    }

                                    if (isSelected) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = rawText,
                                                onValueChange = { incoming ->
                                                    receivedQtyTexts[st.factoryId] = incoming.filter { ch -> ch.isDigit() }
                                                },
                                                label = { Text("Received Qty") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (qtyVal == 0) {
                                                SoftTag("Skipped (0)", UrgentOrangeSoft, UrgentOrange)
                                            } else if (overExpected) {
                                                SoftTag("Exceeds!", ErrorRedSoft, ErrorRed)
                                            } else if (shortage > 0) {
                                                SoftTag("Short: $shortage", UrgentOrangeSoft, UrgentOrange)
                                            } else if (parsedQty != null && parsedQty > 0) {
                                                SoftTag("OK", TagMintBg, TagMintFg)
                                            }
                                        }
                                        if (shortage > 0 && !overExpected) {
                                            Text(
                                                text = "⚠ Shortage warning: $shortage tiffin kam receive hue hain.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = UrgentOrange,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val totalShortage = (totalExpected - totalReceived).coerceAtLeast(0)
                        HairlineCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = SubtleSurface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Factories", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                    Text("${builtEntries.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Expected", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                    Text("$totalExpected", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Received", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                    Text("$totalReceived", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Shortage", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                    Text(
                                        "$totalShortage",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (totalShortage > 0) UrgentOrange else InkSecondary
                                    )
                                }
                            }
                        }

                        if (validationError != null) {
                            Text(
                                text = validationError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        SolidEmeraldButton(
                            text = if (isBusy) "Creating Batch..." else "Confirm Dispatch ($totalReceived Tiffins)",
                            icon = Icons.Outlined.LocalShipping,
                            enabled = isActivePartner && !isBusy && validationError == null && builtEntries.isNotEmpty(),
                            onClick = { onConfirmBatch(session, builtEntries, allowExtraQty) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("partner_confirm_dispatch_btn")
                        )
                    }
                }

                1 -> {
                    // My Batches (Multiple Batches per Day)
                    if (dispatchBatches.isEmpty()) {
                        CustomerEmptyState(
                            icon = Icons.Outlined.Inventory2,
                            title = "No dispatch batches yet",
                            subtitle = "Admin Dispatch Code verify karke aap ek din me multiple batches (Batch 01, 02, 03...) le sakte hain."
                        )
                    } else {
                        dispatchBatches.sortedByDescending { it.dispatchTimeMillis }.forEach { batch ->
                            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = batch.batchCode.ifBlank { "BATCH" },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${batch.session} · ${DispatchUtils.formatDateTime(batch.dispatchTimeMillis)} · Code ${batch.dispatchCodeMasked}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusChip(batch.status.replace('_', ' '))
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Exp: ${batch.totalExpected}", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                        Text("Rec: ${batch.totalReceived}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        Text("Del: ${batch.totalDelivered}", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText, fontWeight = FontWeight.Bold)
                                        Text(
                                            "Short: ${batch.totalShortage}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (batch.totalShortage > 0) UrgentOrange else InkTertiary
                                        )
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                    batch.items.forEach { item ->
                                        val isDelivered = item.deliveryStatus.equals("DELIVERED", ignoreCase = true)
                                        Surface(
                                            color = if (isDelivered) TagMintBg.copy(alpha = 0.45f) else SubtleSurface,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(item.factoryName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                                        Text(
                                                            item.collectionPoint.ifBlank { "Main Gate Collection Point" },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    StatusChip(if (isDelivered) "Delivered" else "Out For Delivery")
                                                }
                                                Text(
                                                    text = if (isDelivered) {
                                                        "Delivered: ${item.deliveredQty}/${item.receivedQty}" +
                                                            (if (item.missingQty > 0) " · Missing: ${item.missingQty} (${item.shortReason})" else "") +
                                                            " · ${DispatchUtils.formatDateTime(item.deliveredAtMillis)}"
                                                    } else {
                                                        "Expected: ${item.expectedQty} · Dispatched: ${item.receivedQty}"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (item.missingQty > 0) UrgentOrange else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (!isDelivered) {
                                                    SolidEmeraldButton(
                                                        text = "Complete Factory Drop",
                                                        icon = Icons.Outlined.QrCodeScanner,
                                                        enabled = isActivePartner && !isBusy,
                                                        height = 40.dp,
                                                        onClick = { pendingDrop = batch to item },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag("complete_drop_${batch.id}_${item.factoryId}")
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // Factory Counts (live per-factory)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Morning", "Evening").forEach { s ->
                            FilterChip(
                                selected = countSession == s,
                                onClick = { countSession = s },
                                label = { Text(s) }
                            )
                        }
                    }

                    if (countStats.isEmpty()) {
                        CustomerEmptyState(
                            icon = Icons.Outlined.Factory,
                            title = "No active factories assigned",
                            subtitle = "Assigned factory counts will appear here automatically."
                        )
                    } else {
                        countStats.forEach { st ->
                            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(st.factoryName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        SoftTag("Active: ${st.activeCustomers}", TagMintBg, TagMintFg)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        CountMiniMetric("Morning", "${st.morningQty}")
                                        CountMiniMetric("Evening", "${st.eveningQty}")
                                        CountMiniMetric("Holiday/Paused", "${st.holidayPausedCustomers}")
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        CountMiniMetric("Required", "${st.totalRequiredTiffins}")
                                        CountMiniMetric("Dispatched", "${st.dispatchedTiffins}")
                                        CountMiniMetric("Delivered", "${st.deliveredTiffins}")
                                        CountMiniMetric("Remaining", "${st.remainingTiffins}", highlight = st.remainingTiffins > 0)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CountMiniMetric(label: String, value: String, highlight: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (highlight) UrgentOrange else MaterialTheme.colorScheme.onSurface
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
    }
}

@Composable
private fun FactoryBulkDropDialog(
    batch: DispatchBatch,
    item: DispatchBatchFactoryItem,
    factory: Factory,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (verificationCode: String, deliveredQty: Int, shortReason: String, method: String) -> Unit
) {
    var deliveredText by remember(item.factoryId) { mutableStateOf(item.receivedQty.toString()) }
    var codeInput by remember(item.factoryId) { mutableStateOf("") }
    var shortReason by remember(item.factoryId) { mutableStateOf("") }
    var usedScanner by remember { mutableStateOf(false) }

    val deliveredQty = deliveredText.toIntOrNull() ?: -1
    val missingQty = if (deliveredQty in 0..item.receivedQty) item.receivedQty - deliveredQty else 0
    val qtyValid = deliveredQty in 0..item.receivedQty
    val reasonValid = missingQty == 0 || shortReason.trim().length >= 3
    val canSubmit = !isBusy && qtyValid && reasonValid && codeInput.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Complete Factory Drop", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${item.factoryName} · ${batch.batchCode}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Collection Point: ${item.collectionPoint.ifBlank { factory.collectionPoint }}\nExpected: ${item.expectedQty} · Dispatched: ${item.receivedQty}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { incoming ->
                        if (incoming.contains('\n') || incoming.contains('\r')) {
                            usedScanner = true
                            codeInput = incoming.replace("\n", "").replace("\r", "").trim().uppercase()
                        } else {
                            codeInput = incoming.uppercase()
                        }
                    },
                    label = { Text("4-Digit Code / Factory QR *") },
                    supportingText = { Text("Active ${com.example.util.TimeAndUpiUtils.currentAmPmShift()} 4-digit code, Factory QR (${DispatchUtils.factoryBulkCode(factory).take(4)}****), ya order code dalein.") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("partner_factory_drop_code_input")
                )
                OutlinedTextField(
                    value = deliveredText,
                    onValueChange = { deliveredText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Delivered Qty (max ${item.receivedQty}) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!qtyValid && deliveredText.isNotEmpty()) {
                    Text(
                        "Delivered qty 0 se ${item.receivedQty} ke beech honi chahiye.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ErrorRed
                    )
                }
                if (missingQty > 0) {
                    SoftTag("Missing / Short: $missingQty Tiffins", UrgentOrangeSoft, UrgentOrange)
                    OutlinedTextField(
                        value = shortReason,
                        onValueChange = { shortReason = it },
                        label = { Text("Short / Missing Reason (Required) *") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2
                    )
                }
                Text(
                    text = "Confirm Drop hone par Batch, matching Customer Deliveries, Meal Count aur Admin CRM sab real-time me update honge.",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkTertiary
                )
            }
        },
        confirmButton = {
            SolidEmeraldButton(
                text = if (isBusy) "Saving..." else "Confirm Drop",
                enabled = canSubmit,
                onClick = {
                    onConfirm(
                        codeInput.trim(),
                        deliveredQty,
                        shortReason.trim(),
                        if (usedScanner) "QR" else "CODE"
                    )
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
