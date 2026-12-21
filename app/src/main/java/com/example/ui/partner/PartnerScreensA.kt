package com.example.ui.partner

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.customer.ActionBanner
import com.example.ui.customer.CustomerEmptyState
import com.example.ui.customer.CustomerFeedbackBanner
import com.example.ui.customer.StatusChip
import com.example.ui.theme.*

@Composable
fun PartnerSuspensionBanner(status: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ErrorRedSoft)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Outlined.Block, contentDescription = "Account blocked", tint = ErrorRed)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Partner Account $status",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = ErrorRed
            )
            Text(
                text = "Delivery verification and factory requests are disabled until Admin reactivates your account.",
                style = MaterialTheme.typography.bodySmall,
                color = ErrorRed
            )
        }
    }
}

@Composable
fun PartnerOrderCard(
    order: DeliveryOrder,
    isActivePartner: Boolean,
    showVerifyAction: Boolean = true,
    onVerifyClick: () -> Unit
) {
    val context = LocalContext.current
    val isCompleted = order.status.equals("Completed", ignoreCase = true)
    val eligible = !isCompleted && order.subscriptionActive && !order.holidayApproved && !order.codeExpired

    HairlineCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    VegBadge()
                    Text(
                        text = listOf(order.factory, order.gate).filter { it.isNotBlank() }.joinToString(" · ")
                            .ifBlank { "Assigned Factory" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusChip(order.status.ifBlank { "Assigned" })
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = order.customerName.ifBlank { "Customer" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (order.customerAddress.isNotBlank()) {
                Text(
                    text = order.customerAddress,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (order.mealDetails.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = order.mealDetails,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
            if (order.instructions.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Note: ${order.instructions}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SoftTag(
                    text = order.shift.ifBlank { "Shift" },
                    backgroundColor = if (order.shift.equals("Morning", true)) UrgentOrangeSoft else TagLavenderBg,
                    contentColor = if (order.shift.equals("Morning", true)) UrgentOrange else TagLavenderFg
                )
                if (order.dateString.isNotBlank()) {
                    SoftTag(text = order.dateString, backgroundColor = SubtleSurface, contentColor = InkSecondary)
                }
                if (!order.subscriptionActive) {
                    SoftTag(text = "Inactive Sub", backgroundColor = ErrorRedSoft, contentColor = ErrorRed)
                } else if (order.holidayApproved) {
                    SoftTag(text = "On Holiday", backgroundColor = UrgentOrangeSoft, contentColor = UrgentOrange)
                } else if (order.codeExpired) {
                    SoftTag(text = "Code Expired", backgroundColor = ErrorRedSoft, contentColor = ErrorRed)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (order.customerPhone.isNotBlank()) {
                    OutlinedEmeraldPill(
                        text = "Call",
                        icon = Icons.Outlined.Call,
                        onClick = {
                            context.startActivity(
                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.customerPhone}"))
                            )
                        }
                    )
                } else {
                    Text(
                        text = if (order.completedAt != null) {
                            "Completed ${CustomerRepository.formatShortDate(order.completedAt)}"
                        } else "No phone on file",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (showVerifyAction && !isCompleted) {
                    SolidEmeraldButton(
                        text = "Verify",
                        icon = Icons.Outlined.VerifiedUser,
                        enabled = isActivePartner && eligible,
                        height = 42.dp,
                        onClick = onVerifyClick,
                        modifier = Modifier.testTag("verify_order_${order.id}")
                    )
                }
            }
        }
    }
}

@Composable
fun PartnerDashboardScreen(
    userProfile: UserProfile?,
    partnerProfile: DeliveryPartnerProfile?,
    orders: List<DeliveryOrder>,
    earnings: List<PartnerEarningRecord>,
    unreadNotifications: Int,
    referralRate: Double,
    banner: ActionBanner?,
    isActivePartner: Boolean,
    onDismissBanner: () -> Unit,
    onOpenRoute: (PartnerRoute) -> Unit,
    onVerifyOrder: (DeliveryOrder) -> Unit,
    onOpenAi: () -> Unit,
    onSignOut: () -> Unit
) {
    val today = remember { PartnerRepository.todayDateString() }
    val todayOrders = remember(orders, today) {
        orders.filter { it.dateString.isBlank() || it.dateString == today }
    }
    val morningPending = todayOrders.count { it.shift.equals("Morning", true) && !it.status.equals("Completed", true) }
    val eveningPending = todayOrders.count { it.shift.equals("Evening", true) && !it.status.equals("Completed", true) }
    val completedToday = todayOrders.count { it.status.equals("Completed", true) }
    val totalPending = todayOrders.count { !it.status.equals("Completed", true) }
    val totalEarnings = remember(earnings) { earnings.sumOf { it.amount + it.incentiveAmount } }
    val partnerName = partnerProfile?.name?.ifBlank { userProfile?.displayName.orEmpty() }
        ?: userProfile?.displayName.orEmpty().ifBlank { "Balaji Partner" }
    val factoryLabel = partnerProfile?.assignedFactoryName?.ifBlank { "Factory not assigned yet" }
        ?: "Factory not assigned yet"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        RoleTopBar(
            title = "",
            actions = {
                IconButton(onClick = { onOpenRoute(PartnerRoute.NOTIFICATIONS) }) {
                    BadgedBox(
                        badge = {
                            if (unreadNotifications > 0) {
                                Badge { Text("$unreadNotifications") }
                            }
                        }
                    ) {
                        Icon(Icons.Outlined.Notifications, contentDescription = "Notifications")
                    }
                }
                IconButton(onClick = onOpenAi) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = "AI Help", tint = EmeraldPrimary)
                }
                IconButton(onClick = onSignOut) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "Sign Out")
                }
            }
        )

        if (partnerProfile != null && !isActivePartner) {
            PartnerSuspensionBanner(partnerProfile.status)
        }
        CustomerFeedbackBanner(banner, onDismissBanner)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = partnerName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = factoryLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusChip(partnerProfile?.status ?: "Active")
        }

        Spacer(modifier = Modifier.height(16.dp))

        IconMetricStrip(
            items = listOf(
                MetricItem(Icons.Outlined.Inventory2, "${todayOrders.size}", "Today"),
                MetricItem(Icons.Outlined.WbSunny, "$morningPending", "Morning", UrgentOrange),
                MetricItem(Icons.Outlined.NightsStay, "$eveningPending", "Evening", TagLavenderFg),
                MetricItem(Icons.Outlined.CheckCircle, "$completedToday", "Done", EmeraldPrimary),
                MetricItem(Icons.Outlined.Schedule, "$totalPending", "Pending", UrgentOrange)
            ),
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        ForestPromoBanner(
            title = if (partnerProfile?.earningsConfigured == true || earnings.isNotEmpty()) {
                "Verified earnings: ₹${"%.0f".format(totalEarnings)} · Refer ₹${referralRate.toInt()}/renewal"
            } else {
                "Refer customers & earn ₹${referralRate.toInt()} per renewal"
            },
            actionText = "Open Partner Referrals",
            onActionClick = { onOpenRoute(PartnerRoute.REFERRALS) },
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 14.dp)) {
                    DetailNavigationRow(Icons.Outlined.Factory, "My Assigned Factory", factoryLabel, { onOpenRoute(PartnerRoute.MY_FACTORY) })
                    DetailNavigationRow(Icons.Outlined.LocalShipping, "Bulk Dispatch & Factory Drop", "Verify code, create batch & confirm drop", { onOpenRoute(PartnerRoute.DISPATCH) })
                    DetailNavigationRow(Icons.Outlined.WbSunny, "Morning Deliveries", "$morningPending pending today", { onOpenRoute(PartnerRoute.MORNING) })
                    DetailNavigationRow(Icons.Outlined.NightsStay, "Evening Deliveries", "$eveningPending pending today", { onOpenRoute(PartnerRoute.EVENING) })
                    DetailNavigationRow(Icons.Outlined.VerifiedUser, "Verify Delivery Code", "Atomic check & audit log", { onOpenRoute(PartnerRoute.VERIFY) })
                    DetailNavigationRow(Icons.Outlined.AssignmentLate, "Factory Requests", "Shortage & meal count issues", { onOpenRoute(PartnerRoute.FACTORY_REQUESTS) }, showDivider = false)
                }
            }

            Text(
                text = "Today's Pending Stops",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            val pendingStops = todayOrders.filter { !it.status.equals("Completed", true) }.take(5)
            if (pendingStops.isEmpty()) {
                CustomerEmptyState(
                    icon = Icons.Outlined.TaskAlt,
                    title = "No pending deliveries right now",
                    subtitle = "Assigned orders from Admin will appear here automatically."
                )
            } else {
                pendingStops.forEach { order ->
                    PartnerOrderCard(
                        order = order,
                        isActivePartner = isActivePartner,
                        onVerifyClick = { onVerifyOrder(order) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun PartnerFactoryScreen(
    partnerProfile: DeliveryPartnerProfile?,
    factories: List<Factory> = emptyList(),
    orders: List<DeliveryOrder>,
    onOpenDispatch: () -> Unit = {},
    onOpenRequests: () -> Unit,
    onBack: () -> Unit
) {
    val activeCustomers = remember(orders) { orders.map { it.customerId }.filter { it.isNotBlank() }.distinct().size }
    val enabledIds = remember(partnerProfile) { com.example.util.DispatchUtils.enabledFactoryIds(partnerProfile) }
    val disabledIds = remember(partnerProfile) {
        partnerProfile?.disabledFactoryIds?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
    }
    val assignedFactories = remember(factories, enabledIds) {
        factories.filter { it.id in enabledIds }.sortedBy { it.name.lowercase() }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "My Assigned Factories (${enabledIds.size})", showBack = true, onBackClick = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (disabledIds.isNotEmpty()) {
                HairlineCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = UrgentOrangeSoft,
                    borderColor = UrgentOrange.copy(alpha = 0.4f)
                ) {
                    Text(
                        text = "${disabledIds.size} factory temporarily disabled by Admin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = UrgentOrange,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (assignedFactories.isEmpty() && (partnerProfile == null || partnerProfile.assignedFactoryName.isBlank())) {
                CustomerEmptyState(
                    icon = Icons.Outlined.Factory,
                    title = "No factory assigned yet",
                    subtitle = "Your assigned factories and routes will appear here once configured by Admin."
                )
            } else if (assignedFactories.isNotEmpty()) {
                assignedFactories.forEach { fac ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(fac.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                StatusChip(if (fac.active) "Active" else "Paused")
                            }
                            Text(
                                text = listOf(fac.address, fac.city, fac.pinCode).filter { it.isNotBlank() }.joinToString(", ")
                                    .ifBlank { fac.location.ifBlank { "Address not configured" } },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text("Collection Point: ${fac.collectionPoint.ifBlank { "Main Gate Collection Point" }}", style = MaterialTheme.typography.bodySmall)
                            if (fac.contactName.isNotBlank() || fac.contactPhone.isNotBlank()) {
                                Text("Contact: ${listOf(fac.contactName, fac.contactPhone).filter { it.isNotBlank() }.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (partnerProfile != null) {
                    HairlineCard(modifier = Modifier.fillMaxWidth(), containerColor = SubtleSurface) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Shift Timings & Routes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Assigned Routes: ${partnerProfile.assignedRoutes.ifBlank { "Not specified" }}", style = MaterialTheme.typography.bodySmall)
                            Text("Morning Shift: ${partnerProfile.morningTiming}", style = MaterialTheme.typography.bodySmall)
                            Text("Evening Shift: ${partnerProfile.eveningTiming}", style = MaterialTheme.typography.bodySmall)
                            Text("Assigned Customers (Orders): $activeCustomers", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else if (partnerProfile != null) {
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(partnerProfile.assignedFactoryName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            StatusChip(partnerProfile.status)
                        }
                        Text(
                            text = partnerProfile.assignedFactoryLocation.ifBlank { "Location not configured" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("Assigned Routes: ${partnerProfile.assignedRoutes.ifBlank { "Not specified" }}", style = MaterialTheme.typography.bodySmall)
                        Text("Morning Shift: ${partnerProfile.morningTiming}", style = MaterialTheme.typography.bodySmall)
                        Text("Evening Shift: ${partnerProfile.eveningTiming}", style = MaterialTheme.typography.bodySmall)
                        Text("Assigned Customers: $activeCustomers", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            SolidEmeraldButton(
                text = "Open Bulk Dispatch & Factory Drop",
                icon = Icons.Outlined.LocalShipping,
                onClick = onOpenDispatch,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedEmeraldPill(
                text = "Submit Factory Request",
                icon = Icons.Outlined.AddTask,
                onClick = onOpenRequests,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun PartnerShiftDeliveriesScreen(
    shift: String,
    orders: List<DeliveryOrder>,
    isActivePartner: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onVerifyOrder: (DeliveryOrder) -> Unit,
    onBack: () -> Unit
) {
    var statusTab by remember { mutableStateOf(0) }
    val today = remember { PartnerRepository.todayDateString() }
    val shiftOrders = remember(orders, shift, today, statusTab) {
        orders.filter {
            it.shift.equals(shift, ignoreCase = true) &&
                (it.dateString.isBlank() || it.dateString == today) &&
                when (statusTab) {
                    1 -> !it.status.equals("Completed", true)
                    2 -> it.status.equals("Completed", true)
                    else -> true
                }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "$shift Delivery", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        UnderlinedTabStrip(
            tabs = listOf("All", "Pending", "Completed"),
            selectedIndex = statusTab,
            onTabSelected = { statusTab = it }
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (shiftOrders.isEmpty()) {
                CustomerEmptyState(
                    icon = if (shift.equals("Morning", true)) Icons.Outlined.WbSunny else Icons.Outlined.NightsStay,
                    title = "No $shift deliveries found",
                    subtitle = "Only $shift shift orders assigned to your account are shown here."
                )
            } else {
                shiftOrders.forEach { order ->
                    PartnerOrderCard(
                        order = order,
                        isActivePartner = isActivePartner,
                        onVerifyClick = { onVerifyOrder(order) }
                    )
                }
            }
        }
    }
}

@Composable
fun PartnerCustomerListScreen(
    orders: List<DeliveryOrder>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val customers = remember(orders, query) {
        orders.groupBy { it.customerId.ifBlank { it.customerName } }
            .values
            .map { it.first() }
            .filter {
                query.isBlank() ||
                    it.customerName.contains(query, true) ||
                    it.gate.contains(query, true) ||
                    it.factory.contains(query, true)
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Customer List", showBack = true, onBackClick = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search assigned customers or gate") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("partner_customer_search")
            )
            if (customers.isEmpty()) {
                CustomerEmptyState(
                    icon = Icons.Outlined.Group,
                    title = "No assigned customers",
                    subtitle = "Customers assigned through your delivery orders will appear here."
                )
            } else {
                customers.forEach { item ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(item.customerName.ifBlank { "Customer" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                SoftTag(
                                    text = if (item.subscriptionActive) "Sub Active" else "Sub Inactive",
                                    backgroundColor = if (item.subscriptionActive) TagMintBg else ErrorRedSoft,
                                    contentColor = if (item.subscriptionActive) TagMintFg else ErrorRed
                                )
                            }
                            Text(
                                text = listOf(item.factory, item.gate).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.customerAddress.isNotBlank()) {
                                Text(item.customerAddress, style = MaterialTheme.typography.bodySmall)
                            }
                            if (item.customerPhone.isNotBlank()) {
                                OutlinedEmeraldPill(
                                    text = "Call ${item.customerPhone}",
                                    icon = Icons.Outlined.Call,
                                    onClick = {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${item.customerPhone}")))
                                    }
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
fun PartnerVerifyScreen(
    orders: List<DeliveryOrder>,
    selectedOrderId: String?,
    expectedShift: String?,
    isActivePartner: Boolean,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onSelectOrder: (String?) -> Unit,
    onVerify: (orderId: String, code: String, shift: String?) -> Unit,
    onBack: () -> Unit
) {
    val eligibleOrders = remember(orders, expectedShift) {
        orders.filter {
            !it.status.equals("Completed", true) &&
                (expectedShift.isNullOrBlank() || it.shift.equals(expectedShift, true))
        }
    }
    val activeOrder = remember(eligibleOrders, selectedOrderId) {
        eligibleOrders.firstOrNull { it.id == selectedOrderId } ?: eligibleOrders.firstOrNull()
    }
    var codeInput by remember(activeOrder?.id) { mutableStateOf("") }
    val verifyContext = LocalContext.current
    DisposableEffect(Unit) {
        val window = (verifyContext as? android.app.Activity)?.window
        window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Verify Delivery", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HairlineCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = UrgentOrangeSoft,
                borderColor = UrgentOrange.copy(alpha = 0.4f)
            ) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.QrCodeScanner, contentDescription = "QR info", tint = UrgentOrange)
                    Text(
                        text = "Screen Awake ON. CameraX locked in protected Gradle config — USB/Bluetooth QR wedge scanner ya manual code entry se atomically verify karein.",
                        style = MaterialTheme.typography.bodySmall,
                        color = UrgentOrange
                    )
                }
            }

            if (activeOrder == null) {
                CustomerEmptyState(
                    icon = Icons.Outlined.VerifiedUser,
                    title = "No pending orders to verify",
                    subtitle = "Assigned pending deliveries for today will appear here."
                )
            } else {
                if (eligibleOrders.size > 1) {
                    Text("Select Order", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    eligibleOrders.forEach { order ->
                        HairlineCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = if (order.id == activeOrder.id) EmeraldPrimary else MaterialTheme.colorScheme.outline,
                            borderWidth = if (order.id == activeOrder.id) 1.6.dp else 1.dp,
                            onClick = { onSelectOrder(order.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(order.customerName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                    Text("${order.shift} · ${order.gate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusChip(order.status)
                            }
                        }
                    }
                }

                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Verifying: ${activeOrder.customerName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${activeOrder.shift} Shift · ${activeOrder.factory} ${activeOrder.gate} · ${activeOrder.dateString.ifBlank { "Today" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SoftTag(
                                text = if (activeOrder.subscriptionActive) "Sub OK" else "Sub Inactive",
                                backgroundColor = if (activeOrder.subscriptionActive) TagMintBg else ErrorRedSoft,
                                contentColor = if (activeOrder.subscriptionActive) TagMintFg else ErrorRed
                            )
                            SoftTag(
                                text = if (!activeOrder.holidayApproved) "No Holiday" else "Holiday Approved",
                                backgroundColor = if (!activeOrder.holidayApproved) TagMintBg else UrgentOrangeSoft,
                                contentColor = if (!activeOrder.holidayApproved) TagMintFg else UrgentOrange
                            )
                            SoftTag(
                                text = if (!activeOrder.codeExpired) "Code Active" else "Expired",
                                backgroundColor = if (!activeOrder.codeExpired) TagMintBg else ErrorRedSoft,
                                contentColor = if (!activeOrder.codeExpired) TagMintFg else ErrorRed
                            )
                        }
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it },
                            label = { Text("Daily Delivery Code / QR Token") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("partner_verify_code_input")
                        )
                        SolidEmeraldButton(
                            text = if (isBusy) "Verifying..." else "Verify & Complete Delivery",
                            icon = Icons.Outlined.VerifiedUser,
                            enabled = isActivePartner && !isBusy && codeInput.isNotBlank(),
                            onClick = { onVerify(activeOrder.id, codeInput, expectedShift ?: activeOrder.shift) },
                            modifier = Modifier.fillMaxWidth().testTag("partner_verify_submit")
                        )
                    }
                }
            }
        }
    }
}
