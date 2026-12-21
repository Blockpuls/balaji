package com.example.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
fun AdminConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "Confirm",
    isDestructive: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmText,
                    color = if (isDestructive) ErrorRed else EmeraldDarkText,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminDashboardScreen(
    users: List<UserProfile>,
    partners: List<DeliveryPartnerProfile>,
    factories: List<Factory>,
    subscriptions: List<CustomerSubscription>,
    payments: List<PaymentRecord>,
    deliveries: List<DeliveryOrder>,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onOpenRoute: (AdminRoute) -> Unit,
    onOpenPreview: (String) -> Unit,
    onOpenAi: () -> Unit,
    onSignOut: () -> Unit
) {
    val today = remember { AdminRepository.todayDateString() }
    val customers = remember(users) { users.filter { it.role == "customer" } }
    val activeCustomers = remember(customers) { customers.count { it.accountStatus.equals("Active", true) } }
    val activeSubs = remember(subscriptions) { subscriptions.count { it.status.equals("Active", true) } }
    val pendingSubs = remember(subscriptions) { subscriptions.count { it.status.equals("Pending", true) } }
    val expiredSubs = remember(subscriptions) { subscriptions.count { it.status.equals("Expired", true) || it.status.equals("Cancelled", true) } }

    val todayOrders = remember(deliveries, today) { deliveries.filter { it.dateString.isBlank() || it.dateString == today } }
    val morningOrders = todayOrders.count { it.shift.equals("Morning", true) }
    val eveningOrders = todayOrders.count { it.shift.equals("Evening", true) }
    val pendingOrders = todayOrders.count { !it.status.equals("Completed", true) && !it.status.equals("Failed", true) }
    val completedOrders = todayOrders.count { it.status.equals("Completed", true) }
    val failedOrders = todayOrders.count { it.status.equals("Failed", true) }

    val activePartners = remember(partners) { partners.count { it.status.equals("Active", true) } }
    val suspendedPartners = remember(partners) { partners.count { it.status.equals("Suspended", true) || it.status.equals("Inactive", true) } }

    // Exclude Pending / Refunded records from actual collection
    val totalCollection = remember(payments) {
        payments.filter { it.status == "Approved" && it.type != "Refund" }.sumOf { it.amount }
    }
    val pendingPaymentsList = remember(payments) { payments.filter { it.status == "Pending" } }
    val pendingPaymentsAmount = remember(pendingPaymentsList) { pendingPaymentsList.sumOf { it.amount } }
    val todayRevenue = remember(payments, today) {
        payments.filter {
            it.status == "Approved" && it.type != "Refund" &&
                it.verifiedAt != null &&
                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(it.verifiedAt!!) == today
        }.sumOf { it.amount }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        RoleTopBar(
            title = "",
            actions = {
                IconButton(onClick = onOpenAi) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = "Admin AI", tint = EmeraldPrimary)
                }
                IconButton(onClick = onSignOut) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "Sign Out")
                }
            }
        )
        CustomerFeedbackBanner(banner, onDismissBanner)

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Balaji Super Admin", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Live Firestore ERP · 3 Authorized Admins", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SoftTag("LIVE", TagMintBg, TagMintFg)
        }

        Spacer(modifier = Modifier.height(14.dp))

        IconMetricStrip(
            items = listOf(
                MetricItem(Icons.Outlined.Groups, "${customers.size}", "Cust ($activeCustomers)"),
                MetricItem(Icons.Outlined.CardMembership, "$activeSubs", "Active Sub", EmeraldPrimary),
                MetricItem(Icons.Outlined.DeliveryDining, "${partners.size}", "Part ($activePartners)"),
                MetricItem(Icons.Outlined.PendingActions, "${pendingPaymentsList.size}", "Pend Pay", UrgentOrange),
                MetricItem(Icons.Outlined.CheckCircle, "$completedOrders", "Done", EmeraldPrimary)
            ),
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        ForestPromoBanner(
            title = "Collected: ₹${"%.0f".format(totalCollection)} · Today: ₹${"%.0f".format(todayRevenue)}",
            actionText = "Pending UTRs: ${pendingPaymentsList.size} (₹${"%.0f".format(pendingPaymentsAmount)}) — Review",
            onActionClick = { onOpenRoute(AdminRoute.PAYMENTS) },
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedEmeraldPill("Preview Customer", icon = Icons.Outlined.Visibility, onClick = { onOpenPreview("customer") })
            OutlinedEmeraldPill("Preview Partner", icon = Icons.Outlined.Visibility, onClick = { onOpenPreview("partner") })
            OutlinedEmeraldPill("Audit Logs", icon = Icons.Outlined.History, onClick = { onOpenRoute(AdminRoute.AUDIT_LOGS) })
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Live Operational Breakdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subscriptions (A / P / E)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$activeSubs / $pendingSubs / $expiredSubs", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Today Orders (AM / PM)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${todayOrders.size} ($morningOrders / $eveningOrders)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Deliveries (Done / Pend / Fail)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$completedOrders / $pendingOrders / $failedOrders", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Partners (Active / Susp)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$activePartners / $suspendedPartners", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (factories.isNotEmpty()) {
                Text("Factory-wise Performance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                factories.forEach { factory ->
                    val fCust = customers.count { it.factoryName.equals(factory.name, true) }
                    val fOrders = todayOrders.count { it.factoryId == factory.id || it.factory.equals(factory.name, true) }
                    val fDone = todayOrders.count { (it.factoryId == factory.id || it.factory.equals(factory.name, true)) && it.status.equals("Completed", true) }
                    HairlineCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenRoute(AdminRoute.FACTORIES) }) {
                        Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(factory.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("$fCust customers · $fDone/$fOrders deliveries today", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusChip(if (factory.active) "Active" else "Inactive")
                        }
                    }
                }
            }

            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 14.dp)) {
                    DetailNavigationRow(Icons.Outlined.Groups, "Customers", "${customers.size} registered", { onOpenRoute(AdminRoute.CUSTOMERS) })
                    DetailNavigationRow(Icons.Outlined.DeliveryDining, "Delivery Partners", "${partners.size} partners", { onOpenRoute(AdminRoute.PARTNERS) })
                    DetailNavigationRow(Icons.Outlined.Factory, "Factories", "${factories.size} configured", { onOpenRoute(AdminRoute.FACTORIES) })
                    DetailNavigationRow(Icons.Outlined.RestaurantMenu, "Plans & Subscriptions", "$activeSubs active subs", { onOpenRoute(AdminRoute.PLANS) })
                    DetailNavigationRow(Icons.Outlined.Payments, "Payments & Reports", "₹${"%.0f".format(totalCollection)} collected", { onOpenRoute(AdminRoute.PAYMENTS) }, showDivider = false)
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun AdminCustomersScreen(
    users: List<UserProfile>,
    factories: List<Factory>,
    subscriptions: List<CustomerSubscription>,
    payments: List<PaymentRecord>,
    deliveries: List<DeliveryOrder>,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onUpdateCustomer: (UserProfile, String, String, String, String, String, String, String) -> Unit,
    onConvertRole: (UserProfile, String) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(0) } // All, Active, Blocked/Deactivated
    var editingUser by remember { mutableStateOf<UserProfile?>(null) }
    var pendingBlockUser by remember { mutableStateOf<Pair<UserProfile, String>?>(null) }

    val customers = remember(users, query, statusFilter) {
        users.filter { u ->
            !Repository.SUPER_ADMIN_EMAILS.contains(u.email.trim().lowercase()) &&
                (statusFilter == 0 ||
                    (statusFilter == 1 && u.accountStatus.equals("Active", true)) ||
                    (statusFilter == 2 && !u.accountStatus.equals("Active", true))) &&
                (query.isBlank() ||
                    u.displayName.contains(query, true) ||
                    u.email.contains(query, true) ||
                    u.phone.contains(query, true) ||
                    u.uid.contains(query, true) ||
                    u.factoryName.contains(query, true))
        }
    }

    pendingBlockUser?.let { (u, newStatus) ->
        AdminConfirmDialog(
            title = "$newStatus Account?",
            message = "Change ${u.displayName.ifBlank { u.email }}'s account status to $newStatus? Backend rules enforce this immediately.",
            confirmText = newStatus,
            isDestructive = newStatus != "Active",
            onDismiss = { pendingBlockUser = null },
            onConfirm = {
                onUpdateCustomer(u, u.displayName, u.phone, u.address, u.factoryName, u.factoryGate, newStatus, "Admin status change")
                pendingBlockUser = null
            }
        )
    }

    editingUser?.let { u ->
        var name by remember { mutableStateOf(u.displayName) }
        var phone by remember { mutableStateOf(u.phone) }
        var address by remember { mutableStateOf(u.address) }
        var factoryName by remember { mutableStateOf(u.factoryName) }
        var gate by remember { mutableStateOf(u.factoryGate) }
        AlertDialog(
            onDismissRequest = { editingUser = null },
            title = { Text("Edit Customer", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true)
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true)
                    OutlinedTextField(value = factoryName, onValueChange = { factoryName = it }, label = { Text("Factory") }, singleLine = true)
                    OutlinedTextField(value = gate, onValueChange = { gate = it }, label = { Text("Gate") }, singleLine = true)
                    Text("Subs: ${subscriptions.count { it.userId == u.uid }} · Payments: ${payments.count { it.userId == u.uid }} · Orders: ${deliveries.count { it.customerId == u.uid }}", style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateCustomer(u, name, phone, address, factoryName, gate, u.accountStatus, "Profile edit")
                    editingUser = null
                }) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editingUser = null }) { Text("Cancel") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Customers (${customers.size})", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        UnderlinedTabStrip(listOf("All", "Active", "Blocked"), statusFilter, { statusFilter = it })
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search name, phone, email, UID, factory") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("admin_customer_search")
            )
            if (customers.isEmpty()) {
                CustomerEmptyState(Icons.Outlined.Groups, "No matching customers", "Registered users appear here from Firestore.")
            } else {
                customers.forEach { u ->
                    val uSubs = subscriptions.count { it.userId == u.uid && it.status == "Active" }
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.displayName.ifBlank { "Customer" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                StatusChip(u.accountStatus)
                            }
                            Text("Role: ${u.role} · Factory: ${u.factoryName.ifBlank { "-" }} ${u.factoryGate} · Active subs: $uSubs", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                OutlinedEmeraldPill("Edit", icon = Icons.Outlined.Edit, onClick = { editingUser = u })
                                if (u.accountStatus == "Active") {
                                    OutlinedEmeraldPill("Block", icon = Icons.Outlined.Block, accentColor = ErrorRed, borderColor = ErrorRed.copy(alpha = 0.4f), onClick = { pendingBlockUser = u to "Blocked" })
                                } else {
                                    OutlinedEmeraldPill("Activate", icon = Icons.Outlined.CheckCircle, onClick = { pendingBlockUser = u to "Active" })
                                }
                                val targetRole = if (u.role == "delivery_partner") "customer" else "delivery_partner"
                                OutlinedEmeraldPill(
                                    text = if (targetRole == "delivery_partner") "Make Partner" else "Make Customer",
                                    icon = Icons.Outlined.SwitchAccount,
                                    onClick = { if (!isBusy) onConvertRole(u, targetRole) }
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
fun AdminPartnersScreen(
    users: List<UserProfile>,
    partners: List<DeliveryPartnerProfile>,
    factories: List<Factory>,
    factoryRequests: List<FactoryRequest>,
    earnings: List<PartnerEarningRecord>,
    payouts: List<PartnerPayoutRecord>,
    deliveries: List<DeliveryOrder>,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onUpdatePartner: (String, String, Factory?, String, Double, Boolean, String, List<String>) -> Unit,
    onResetPin: (String) -> Unit,
    onAddEarning: (String, String, Int, Double, Double, String) -> Unit,
    onAddPayout: (String, Double, String, String, String) -> Unit,
    onResolveRequest: (String, String, String, String) -> Unit,
    onBack: () -> Unit,
    onApproveAddFactory: (FactoryRequest) -> Unit = {},
    onMatchExistingFactory: (FactoryRequest, Factory, String) -> Unit = { _, _, _ -> }
) {
    var tab by remember { mutableStateOf(0) }
    var editingPartner by remember { mutableStateOf<DeliveryPartnerProfile?>(null) }
    var payoutPartnerId by remember { mutableStateOf<String?>(null) }
    var earningPartnerId by remember { mutableStateOf<String?>(null) }
    var editRequestTarget by remember { mutableStateOf<FactoryRequest?>(null) }
    var matchRequestTarget by remember { mutableStateOf<FactoryRequest?>(null) }

    editingPartner?.let { p ->
        var status by remember { mutableStateOf(p.status) }
        var selectedFactoryIds by remember {
            mutableStateOf(
                buildSet {
                    addAll(p.assignedFactoryIds.filter { it.isNotBlank() })
                    if (p.assignedFactoryId.isNotBlank()) add(p.assignedFactoryId)
                }
            )
        }
        var routes by remember { mutableStateOf(p.assignedRoutes) }
        var rate by remember { mutableStateOf(if (p.perDeliveryRate > 0) p.perDeliveryRate.toString() else "0") }
        var pinEnabled by remember { mutableStateOf(p.shiftPinEnabled) }
        AlertDialog(
            onDismissRequest = { editingPartner = null },
            title = { Text("Manage ${p.name.ifBlank { "Partner" }}", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Active", "Suspended", "Pending").forEach { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s) })
                        }
                    }
                    Text("Assigned Factories (${selectedFactoryIds.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    factories.forEach { f ->
                        val checked = selectedFactoryIds.contains(f.id)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedFactoryIds = if (checked) selectedFactoryIds - f.id else selectedFactoryIds + f.id
                                }
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedFactoryIds = if (isChecked) selectedFactoryIds + f.id else selectedFactoryIds - f.id
                                }
                            )
                            Text(f.name, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedTextField(value = routes, onValueChange = { routes = it }, label = { Text("Assigned Routes") }, singleLine = true)
                    OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text("Per-Delivery Rate (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Enable Shift PIN", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = pinEnabled, onCheckedChange = { pinEnabled = it })
                    }
                    TextButton(onClick = { onResetPin(p.uid) }) {
                        Text("Reset Partner Shift PIN", color = ErrorRed)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val facList = selectedFactoryIds.toList()
                    val primaryFac = factories.firstOrNull { it.id in selectedFactoryIds }
                    onUpdatePartner(
                        p.uid,
                        status,
                        primaryFac,
                        routes,
                        rate.toDoubleOrNull() ?: 0.0,
                        pinEnabled,
                        "status=${p.status}, facs=${p.assignedFactoryIds.size.coerceAtLeast(if (p.assignedFactoryId.isNotBlank()) 1 else 0)}",
                        facList
                    )
                    editingPartner = null
                }) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editingPartner = null }) { Text("Cancel") } }
        )
    }

    payoutPartnerId?.let { pid ->
        var amt by remember { mutableStateOf("") }
        var period by remember { mutableStateOf("Weekly Payout") }
        var ref by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { payoutPartnerId = null },
            title = { Text("Record Payout", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text("Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = period, onValueChange = { period = it }, label = { Text("Period Label") })
                    OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Reference / UTR") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val value = amt.toDoubleOrNull() ?: 0.0
                    if (value > 0) onAddPayout(pid, value, period, "Paid", ref)
                    payoutPartnerId = null
                }) { Text("Record Paid", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { payoutPartnerId = null }) { Text("Cancel") } }
        )
    }

    earningPartnerId?.let { pid ->
        var count by remember { mutableStateOf("0") }
        var amt by remember { mutableStateOf("0") }
        var inc by remember { mutableStateOf("0") }
        var desc by remember { mutableStateOf("Daily delivery batch") }
        AlertDialog(
            onDismissRequest = { earningPartnerId = null },
            title = { Text("Record Partner Earning", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = count, onValueChange = { count = it }, label = { Text("Completed Deliveries") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text("Base Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = inc, onValueChange = { inc = it }, label = { Text("Incentive (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onAddEarning(pid, AdminRepository.todayDateString(), count.toIntOrNull() ?: 0, amt.toDoubleOrNull() ?: 0.0, inc.toDoubleOrNull() ?: 0.0, desc)
                    earningPartnerId = null
                }) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { earningPartnerId = null }) { Text("Cancel") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Delivery Partners", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        UnderlinedTabStrip(listOf("Partners (${partners.size})", "Requests (${factoryRequests.count { it.status == "Pending" }})"), tab, { tab = it })
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (tab == 0) {
                if (partners.isEmpty()) {
                    CustomerEmptyState(Icons.Outlined.DeliveryDining, "No Delivery Partners yet", "Promote a user from Customers to create a partner record.")
                } else {
                    partners.forEach { p ->
                        val done = deliveries.count { it.assignedPartnerId == p.uid && it.status.equals("Completed", true) }
                        val earned = earnings.filter { it.partnerId == p.uid }.sumOf { it.amount + it.incentiveAmount }
                        val paid = payouts.filter { it.partnerId == p.uid && it.status == "Paid" }.sumOf { it.amount }
                        val email = users.firstOrNull { it.uid == p.uid }?.email.orEmpty()
                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.name.ifBlank { "Partner" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(email.ifBlank { p.phone }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusChip(p.status)
                                }
                                Text("Factory: ${p.assignedFactoryName.ifBlank { "Unassigned" }} · Rate: ₹${"%.0f".format(p.perDeliveryRate)}/drop", style = MaterialTheme.typography.bodySmall)
                                Text("Completed: $done · Earned: ₹${"%.0f".format(earned)} · Paid: ₹${"%.0f".format(paid)}", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    OutlinedEmeraldPill("Manage", icon = Icons.Outlined.Settings, onClick = { editingPartner = p })
                                    OutlinedEmeraldPill("+ Earning", icon = Icons.Outlined.AddCard, onClick = { earningPartnerId = p.uid })
                                    OutlinedEmeraldPill("+ Payout", icon = Icons.Outlined.Payments, onClick = { payoutPartnerId = p.uid })
                                }
                            }
                        }
                    }
                }
            } else {
                if (factoryRequests.isEmpty()) {
                    CustomerEmptyState(Icons.Outlined.Assignment, "No factory requests", "Requests submitted by Customers & Delivery Partners appear here.")
                } else {
                    factoryRequests.sortedByDescending { it.createdAt }.forEach { req ->
                        val possibleDup = remember(req, factories) {
                            factories.firstOrNull { f ->
                                f.name.equals(req.factoryName.trim(), true) ||
                                    (req.address.isNotBlank() && f.address.contains(req.address.trim().take(10), true))
                            }
                        }
                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${req.requestType} · ${req.partnerName.ifBlank { if (req.requesterRole == "customer") "Customer" else "Partner" }} (${if (req.requesterRole == "customer") "Customer" else "Partner"})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    StatusChip(req.status)
                                }
                                Text(
                                    if (req.requestType == "Add Factory") "${req.factoryName} · ${req.address}, ${req.city} ${req.pinCode}"
                                    else "${req.factoryName} · Qty: ${req.requestedQty}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (req.contactPerson.isNotBlank() || req.contactPhone.isNotBlank()) {
                                    Text("Contact: ${listOf(req.contactPerson, req.contactPhone).filter { it.isNotBlank() }.joinToString(" · ")}", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText)
                                }
                                Text(req.reason.ifBlank { req.description }, style = MaterialTheme.typography.bodySmall)
                                if (req.requestType == "Add Factory" && possibleDup != null && req.status == "Pending") {
                                    SoftTag("Possible duplicate: ${possibleDup.name}", UrgentOrangeSoft, UrgentOrange)
                                }
                                if (req.status == "Pending" && !isBusy) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                        OutlinedEmeraldPill("Reject", accentColor = ErrorRed, borderColor = ErrorRed.copy(alpha = 0.4f), onClick = { onResolveRequest(req.id, req.requesterId.ifBlank { req.partnerId }, "Rejected", "Request declined by Admin.") })
                                        if (req.requestType == "Add Factory") {
                                            OutlinedEmeraldPill("Edit & Approve", icon = Icons.Outlined.Edit, onClick = { editRequestTarget = req })
                                            if (factories.isNotEmpty()) {
                                                OutlinedEmeraldPill("Match Existing", icon = Icons.Outlined.Link, onClick = { matchRequestTarget = req })
                                            }
                                        }
                                        SolidEmeraldButton(
                                            text = if (req.requestType == "Add Factory") "Approve to Master" else "Approve",
                                            height = 40.dp,
                                            onClick = {
                                                if (req.requestType == "Add Factory") onApproveAddFactory(req)
                                                else onResolveRequest(req.id, req.partnerId, "Approved", "Approved by Admin.")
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
    }

    editRequestTarget?.let { req ->
        var fName by remember { mutableStateOf(req.factoryName) }
        var fAddr by remember { mutableStateOf(req.address) }
        var fCity by remember { mutableStateOf(req.city.ifBlank { "Jaipur" }) }
        var fPin by remember { mutableStateOf(req.pinCode.ifBlank { "303007" }) }
        var fContact by remember { mutableStateOf(req.contactPerson.ifBlank { req.partnerName }) }
        var fPhone by remember { mutableStateOf(req.contactPhone) }
        AlertDialog(
            onDismissRequest = { editRequestTarget = null },
            title = { Text("Edit & Approve Factory", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Adds to Master List ONLY. Partner assignment must be done explicitly by Admin.", style = MaterialTheme.typography.labelSmall, color = UrgentOrange)
                    OutlinedTextField(value = fName, onValueChange = { fName = it }, label = { Text("Factory Name") }, singleLine = true)
                    OutlinedTextField(value = fAddr, onValueChange = { fAddr = it }, label = { Text("Address") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = fCity, onValueChange = { fCity = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = fPin, onValueChange = { fPin = it }, label = { Text("PIN") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = fContact, onValueChange = { fContact = it }, label = { Text("Contact Person") }, singleLine = true)
                    OutlinedTextField(value = fPhone, onValueChange = { fPhone = it }, label = { Text("Contact Number") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onApproveAddFactory(req.copy(factoryName = fName, address = fAddr, city = fCity, pinCode = fPin, contactPerson = fContact, contactPhone = fPhone))
                    editRequestTarget = null
                }) { Text("Approve to Master", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editRequestTarget = null }) { Text("Cancel") } }
        )
    }

    matchRequestTarget?.let { req ->
        var selectedId by remember { mutableStateOf(factories.firstOrNull()?.id.orEmpty()) }
        AlertDialog(
            onDismissRequest = { matchRequestTarget = null },
            title = { Text("Match to Existing Factory", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Request: ${req.factoryName}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    factories.forEach { f ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { selectedId = f.id }) {
                            RadioButton(selected = selectedId == f.id, onClick = { selectedId = f.id })
                            Text("${f.name} (${f.pinCode})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    factories.firstOrNull { it.id == selectedId }?.let { ef ->
                        onMatchExistingFactory(req, ef, "Matched duplicate request to ${ef.name}")
                    }
                    matchRequestTarget = null
                }) { Text("Match & Close", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { matchRequestTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AdminFactoriesScreen(
    factories: List<Factory>,
    users: List<UserProfile>,
    partners: List<DeliveryPartnerProfile>,
    deliveries: List<DeliveryOrder>,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onSaveFactory: (Factory) -> Unit,
    onDeleteFactory: (Factory) -> Unit,
    onBack: () -> Unit
) {
    var editing by remember { mutableStateOf<Factory?>(null) }
    var deleteTarget by remember { mutableStateOf<Factory?>(null) }

    editing?.let { f ->
        val ctx = androidx.compose.ui.platform.LocalContext.current
        var name by remember { mutableStateOf(f.name) }
        var location by remember { mutableStateOf(f.location) }
        var address by remember { mutableStateOf(f.address) }
        var city by remember { mutableStateOf(f.city.ifBlank { "Jaipur" }) }
        var pinCode by remember { mutableStateOf(f.pinCode.ifBlank { "303007" }) }
        var latText by remember { mutableStateOf(if (f.latitude != 0.0) f.latitude.toString() else "") }
        var lngText by remember { mutableStateOf(if (f.longitude != 0.0) f.longitude.toString() else "") }
        var contactName by remember { mutableStateOf(f.contactName) }
        var contactPhone by remember { mutableStateOf(f.contactPhone) }
        var collectionPoint by remember { mutableStateOf(f.collectionPoint.ifBlank { "Main Gate Collection Point" }) }
        var deliveryQrCode by remember { mutableStateOf(f.deliveryQrCode) }
        var active by remember { mutableStateOf(f.active) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (f.id.isBlank()) "Add Factory" else "Edit Factory", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Factory Name") }, singleLine = true)
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location / Area") }, singleLine = true)
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = pinCode, onValueChange = { pinCode = it }, label = { Text("PIN") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = latText, onValueChange = { latText = it }, label = { Text("Lat (opt)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = lngText, onValueChange = { lngText = it }, label = { Text("Lng (opt)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedEmeraldPill(
                        text = "Open Google Maps",
                        icon = Icons.Outlined.Map,
                        onClick = {
                            com.example.util.TimeAndUpiUtils.openInGoogleMaps(
                                ctx,
                                latText.toDoubleOrNull() ?: 26.8124,
                                lngText.toDoubleOrNull() ?: 75.5515,
                                name.ifBlank { "Bagru Industrial Area" }
                            )
                        }
                    )
                    OutlinedTextField(value = contactName, onValueChange = { contactName = it }, label = { Text("Contact Name") }, singleLine = true)
                    OutlinedTextField(value = contactPhone, onValueChange = { contactPhone = it }, label = { Text("Contact Phone") }, singleLine = true)
                    OutlinedTextField(value = collectionPoint, onValueChange = { collectionPoint = it }, label = { Text("Collection Point") }, singleLine = true)
                    OutlinedTextField(value = deliveryQrCode, onValueChange = { deliveryQrCode = it.uppercase() }, label = { Text("Bulk Delivery QR/Code (optional)") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Active")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveFactory(
                        f.copy(
                            name = name, location = location, address = address,
                            city = city, pinCode = pinCode,
                            latitude = latText.toDoubleOrNull() ?: 0.0,
                            longitude = lngText.toDoubleOrNull() ?: 0.0,
                            contactName = contactName, contactPhone = contactPhone,
                            collectionPoint = collectionPoint, deliveryQrCode = deliveryQrCode,
                            active = active
                        )
                    )
                    editing = null
                }) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { f ->
        AdminConfirmDialog(
            title = "Delete ${f.name}?",
            message = "Deletion is only permitted if no customers, partners, or delivery records reference this factory.",
            confirmText = "Try Delete",
            isDestructive = true,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                onDeleteFactory(f)
                deleteTarget = null
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Factories", showBack = true, onBackClick = onBack, actions = {
            IconButton(onClick = { editing = Factory() }) { Icon(Icons.Outlined.Add, contentDescription = "Add Factory") }
        })
        CustomerFeedbackBanner(banner, onDismissBanner)
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SolidEmeraldButton("Add New Factory", icon = Icons.Outlined.AddBusiness, onClick = { editing = Factory() }, modifier = Modifier.fillMaxWidth())
            if (factories.isEmpty()) {
                CustomerEmptyState(Icons.Outlined.Factory, "No factories configured", "Add your first factory above to assign customers and delivery partners.")
            } else {
                factories.forEach { f ->
                    val fCust = users.count { it.factoryId == f.id || it.factoryName.equals(f.name, true) }
                    val fPartners = partners.count { it.assignedFactoryId == f.id || f.id in it.assignedFactoryIds }
                    val fAm = deliveries.count { (it.factoryId == f.id || it.factory.equals(f.name, true)) && it.shift.equals("Morning", true) }
                    val fPm = deliveries.count { (it.factoryId == f.id || it.factory.equals(f.name, true)) && it.shift.equals("Evening", true) }
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(f.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                StatusChip(if (f.active) "Active" else "Inactive")
                            }
                            Text(listOf(f.location, f.address).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Customers: $fCust · Partners: $fPartners · AM/PM Orders: $fAm/$fPm", style = MaterialTheme.typography.bodySmall)
                            Text("Bulk QR/Code: ${com.example.util.DispatchUtils.factoryBulkCode(f)} · ${f.collectionPoint.ifBlank { "Main Gate Collection Point" }}", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedEmeraldPill("Edit", icon = Icons.Outlined.Edit, onClick = { editing = f })
                                OutlinedEmeraldPill("Delete", icon = Icons.Outlined.Delete, accentColor = ErrorRed, borderColor = ErrorRed.copy(alpha = 0.4f), onClick = { deleteTarget = f })
                            }
                        }
                    }
                }
            }
        }
    }
}
