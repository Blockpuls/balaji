package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.Repository
import com.example.ui.ai.AiAssistantScreen
import com.example.ui.components.*
import com.example.ui.customer.CustomerEmptyState
import com.example.ui.theme.*

enum class AdminRoute {
    DASHBOARD,
    CUSTOMERS,
    PARTNERS,
    FACTORIES,
    PLANS,
    SUBSCRIPTIONS,
    PAYMENTS,
    DELIVERIES,
    FOOD_MENU,
    HOLIDAYS,
    REFERRALS,
    REVIEWS,
    SUPPORT,
    REPORTS,
    SETTINGS,
    PAYMENT_SETTINGS,
    AUDIT_LOGS,
    DISPATCH,
    UPI_ROTATION,
    UNIVERSAL_CODES,
    NOTIFICATIONS,
    MORE,
    PREVIEW_CUSTOMER,
    PREVIEW_PARTNER
}

@Composable
fun AdminMainScreen(userId: String, email: String, onSignOut: () -> Unit) {
    // Defense-in-depth guard: reject unauthorized access even if navigated directly
    if (!Repository.SUPER_ADMIN_EMAILS.contains(email.trim().lowercase())) {
        Column(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            CustomerEmptyState(
                icon = Icons.Outlined.Block,
                title = "Access Denied",
                subtitle = "This account is not authorized for the Super Admin console."
            )
            Spacer(modifier = Modifier.height(16.dp))
            SolidEmeraldButton("Sign Out", onClick = onSignOut, containerColor = ErrorRed, modifier = Modifier.fillMaxWidth())
        }
        return
    }

    val context = LocalContext.current
    val vm: AdminViewModel = viewModel(
        key = "admin_$userId",
        factory = AdminViewModel.Factory(context)
    )

    val users by vm.users.collectAsStateWithLifecycle()
    val partners by vm.partners.collectAsStateWithLifecycle()
    val factories by vm.factories.collectAsStateWithLifecycle()
    val plans by vm.plans.collectAsStateWithLifecycle()
    val subscriptions by vm.subscriptions.collectAsStateWithLifecycle()
    val payments by vm.payments.collectAsStateWithLifecycle()
    val deliveries by vm.deliveries.collectAsStateWithLifecycle()
    val verificationLogs by vm.verificationLogs.collectAsStateWithLifecycle()
    val factoryRequests by vm.factoryRequests.collectAsStateWithLifecycle()
    val partnerEarnings by vm.partnerEarnings.collectAsStateWithLifecycle()
    val partnerPayouts by vm.partnerPayouts.collectAsStateWithLifecycle()
    val menuItems by vm.menuItems.collectAsStateWithLifecycle()
    val leaveRequests by vm.leaveRequests.collectAsStateWithLifecycle()
    val holidays by vm.holidays.collectAsStateWithLifecycle()
    val referrals by vm.referrals.collectAsStateWithLifecycle()
    val referralWithdrawals by vm.referralWithdrawals.collectAsStateWithLifecycle()
    val walletTx by vm.walletTransactions.collectAsStateWithLifecycle()
    val reviews by vm.reviews.collectAsStateWithLifecycle()
    val tickets by vm.supportTickets.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val featureConfig by vm.featureConfig.collectAsStateWithLifecycle()
    val referralSettings by vm.referralSettings.collectAsStateWithLifecycle()
    val referralRate by vm.referralRate.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val upiAccounts by vm.upiAccounts.collectAsStateWithLifecycle()
    val upiAdminMeta by vm.upiAdminMeta.collectAsStateWithLifecycle()
    val universalCodes by vm.universalCodes.collectAsStateWithLifecycle()
    val activeDispatchCode by vm.activeDispatchCode.collectAsStateWithLifecycle()
    val localDispatchCode by vm.localDispatchCode.collectAsStateWithLifecycle()
    val dispatchCodeError by vm.dispatchCodeError.collectAsStateWithLifecycle()
    val dispatchBatches by vm.dispatchBatches.collectAsStateWithLifecycle()
    val kitchenEntries by vm.kitchenEntries.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val banner by vm.banner.collectAsStateWithLifecycle()

    var currentRoute by remember { mutableStateOf(AdminRoute.DASHBOARD) }
    var showAiScreen by remember { mutableStateOf(false) }

    val adminBusinessContext = remember(
        users, partners, factories, subscriptions, payments, deliveries, leaveRequests, factoryRequests, tickets, plans
    ) {
        val today = com.example.util.TimeAndUpiUtils.todayIstDateString()
        val customers = users.filter { it.role != "super_admin" && it.role != "delivery_partner" }
        val activeSubUsers = subscriptions.filter { it.status.equals("Active", true) }.map { it.userId }.distinct()
        val pendingSubs = subscriptions.count { it.status.equals("Pending", true) }
        val expiredSubs = subscriptions.count { it.status.equals("Expired", true) || it.status.equals("Cancelled", true) }
        val todayOrders = deliveries.filter { it.dateString == today || it.dateString.isBlank() }
        val morningOrders = todayOrders.filter { it.shift.equals("Morning", true) }
        val eveningOrders = todayOrders.filter { it.shift.equals("Evening", true) }
        val pendingPayments = payments.filter { it.status.equals("Pending", true) }
        val approvedPayments = payments.filter { it.status.equals("Approved", true) }
        val todayCollection = approvedPayments.filter {
            val d = it.verifiedAt ?: it.createdAt
            d != null && com.example.util.TimeAndUpiUtils.todayIstDateString(d.time) == today
        }.sumOf { it.amount }
        val totalCollection = approvedPayments.sumOf { it.amount }
        val factoryBreakdown = factories.joinToString("; ") { f ->
            val count = customers.count { it.factoryId == f.id || (f.name.isNotBlank() && it.factoryName.equals(f.name, true)) }
            "${f.name}: $count customers"
        }.ifBlank { "No factories listed yet" }
        val pendingLeaves = leaveRequests.count { it.status.equals("Pending", true) }
        val approvedLeaves = leaveRequests.count { it.status.equals("Approved", true) }
        val pendingPaymentLines = pendingPayments.take(10).joinToString("; ") { p ->
            val name = users.firstOrNull { it.uid == p.userId }?.displayName?.ifBlank { p.userId.take(8) } ?: p.userId.take(8)
            "$name ₹${"%.0f".format(p.amount)} (${p.planName}, UTR: ${p.utr})"
        }.ifBlank { "None" }
        """
            Date (IST): $today
            Total Customers: ${customers.size}
            Active Subscription Customers: ${activeSubUsers.size}
            Pending Subscriptions: $pendingSubs | Expired/Cancelled: $expiredSubs
            Active Delivery Partners: ${partners.count { it.status.equals("Active", true) }} / ${partners.size}
            Published Plans: ${plans.count { it.active }} active (${plans.size} total)
            Today's Tiffin Orders: ${todayOrders.size}
            Morning Shift: ${morningOrders.count { it.status.equals("Completed", true) }} delivered, ${morningOrders.count { !it.status.equals("Completed", true) }} pending (total ${morningOrders.size})
            Evening Shift: ${eveningOrders.count { it.status.equals("Completed", true) }} delivered, ${eveningOrders.count { !it.status.equals("Completed", true) }} pending (total ${eveningOrders.size})
            Pending Payments: ${pendingPayments.size} (Total ₹${"%.0f".format(pendingPayments.sumOf { it.amount })}) -> $pendingPaymentLines
            Today's Approved Collection (IST): ₹${"%.0f".format(todayCollection)}
            Total Approved Collection (All Time): ₹${"%.0f".format(totalCollection)}
            Holiday/Leave Requests: $pendingLeaves pending, $approvedLeaves approved
            Factory Requests Pending: ${factoryRequests.count { it.status.equals("Pending", true) }}
            Open Support Tickets: ${tickets.count { it.status.equals("Pending", true) }}
            Factories Customer Breakdown: $factoryBreakdown
        """.trimIndent()
    }

    if (showAiScreen) {
        BackHandler { showAiScreen = false }
        AiAssistantScreen(
            role = "admin",
            onBackClick = { showAiScreen = false },
            businessContext = adminBusinessContext
        )
        return
    }

    if (currentRoute != AdminRoute.DASHBOARD) {
        BackHandler { currentRoute = AdminRoute.DASHBOARD }
    }

    val navItems = remember {
        listOf(
            NavTabItem("ERP", Icons.Outlined.Dashboard, Icons.Filled.Dashboard, "admin_nav_erp"),
            NavTabItem("Users", Icons.Outlined.Groups, Icons.Filled.Groups, "admin_nav_users"),
            NavTabItem("Payments", Icons.Outlined.Payments, Icons.Filled.Payments, "admin_nav_payments"),
            NavTabItem("Orders", Icons.Outlined.LocalShipping, Icons.Filled.LocalShipping, "admin_nav_orders"),
            NavTabItem("More", Icons.Outlined.GridView, Icons.Filled.GridView, "admin_nav_more")
        )
    }
    val selectedIdx = when (currentRoute) {
        AdminRoute.DASHBOARD -> 0
        AdminRoute.CUSTOMERS -> 1
        AdminRoute.PAYMENTS -> 2
        AdminRoute.DELIVERIES -> 3
        else -> 4
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            CleanRoleBottomBar(
                items = navItems,
                selectedIndex = selectedIdx,
                onSelect = { idx ->
                    vm.clearBanner()
                    currentRoute = when (idx) {
                        0 -> AdminRoute.DASHBOARD
                        1 -> AdminRoute.CUSTOMERS
                        2 -> AdminRoute.PAYMENTS
                        3 -> AdminRoute.DELIVERIES
                        else -> AdminRoute.MORE
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            when (currentRoute) {
                AdminRoute.DASHBOARD -> AdminDashboardScreen(
                    users = users,
                    partners = partners,
                    factories = factories,
                    subscriptions = subscriptions,
                    payments = payments,
                    deliveries = deliveries,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onOpenRoute = { vm.clearBanner(); currentRoute = it },
                    onOpenPreview = { mode -> currentRoute = if (mode == "customer") AdminRoute.PREVIEW_CUSTOMER else AdminRoute.PREVIEW_PARTNER },
                    onOpenAi = { showAiScreen = true },
                    onSignOut = onSignOut
                )
                AdminRoute.CUSTOMERS -> AdminCustomersScreen(
                    users = users,
                    factories = factories,
                    subscriptions = subscriptions,
                    payments = payments,
                    deliveries = deliveries,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onUpdateCustomer = { u, name, phone, addr, fac, gate, status, reason ->
                        vm.updateCustomer(u.uid, name, phone, addr, fac, gate, status, u.accountStatus, reason)
                    },
                    onConvertRole = { u, newRole -> vm.convertRole(u.uid, u.email, newRole, u.role) },
                    onBack = { currentRoute = AdminRoute.DASHBOARD }
                )
                AdminRoute.PARTNERS -> AdminPartnersScreen(
                    users = users,
                    partners = partners,
                    factories = factories,
                    factoryRequests = factoryRequests,
                    earnings = partnerEarnings,
                    payouts = partnerPayouts,
                    deliveries = deliveries,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onUpdatePartner = { pid, status, fac, routes, rate, pinEn, prev, facIds ->
                        vm.updatePartner(pid, status, fac, routes, rate, pinEn, prev, assignedFactoryIds = facIds)
                    },
                    onResetPin = vm::resetPartnerPin,
                    onAddEarning = vm::addPartnerEarning,
                    onAddPayout = vm::addPartnerPayout,
                    onResolveRequest = vm::resolveFactoryRequest,
                    onBack = { currentRoute = AdminRoute.MORE },
                    onApproveAddFactory = vm::approveFactoryAddRequest,
                    onMatchExistingFactory = vm::matchFactoryRequestToExisting
                )
                AdminRoute.FACTORIES -> AdminFactoriesScreen(
                    factories = factories,
                    users = users,
                    partners = partners,
                    deliveries = deliveries,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onSaveFactory = vm::saveFactory,
                    onDeleteFactory = vm::deleteFactory,
                    onBack = { currentRoute = AdminRoute.MORE }
                )
                AdminRoute.PLANS -> AdminPlansScreen(
                    plans = plans,
                    subscriptions = subscriptions,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onSavePlan = vm::savePlan,
                    onBack = { currentRoute = AdminRoute.MORE }
                )
                AdminRoute.SUBSCRIPTIONS -> AdminSubscriptionsScreen(
                    users = users,
                    plans = plans,
                    subscriptions = subscriptions,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onCreateManual = vm::createManualSubscription,
                    onUpdateSubscription = vm::updateSubscription,
                    onBack = { currentRoute = AdminRoute.MORE }
                )
                AdminRoute.PAYMENTS -> AdminPaymentsScreen(
                    users = users,
                    payments = payments,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onApprove = vm::approvePayment,
                    onReject = vm::rejectPayment,
                    onRefund = vm::refundPayment,
                    onAddManual = vm::addManualPayment,
                    onBack = { currentRoute = AdminRoute.DASHBOARD },
                    plans = plans
                )
                AdminRoute.DELIVERIES -> AdminDeliveriesScreen(
                    deliveries = deliveries,
                    logs = verificationLogs,
                    partners = partners,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onCorrectDelivery = vm::correctDelivery,
                    onBack = { currentRoute = AdminRoute.DASHBOARD }
                )
                AdminRoute.FOOD_MENU -> AdminMenuScreen(
                    menuItems = menuItems,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onSaveMenu = vm::saveMenuItem,
                    onPublishAnnouncement = vm::publishAnnouncement,
                    onBack = { currentRoute = AdminRoute.MORE }
                )
                AdminRoute.HOLIDAYS -> AdminHolidaysScreen(
                    leaveRequests = leaveRequests,
                    holidays = holidays,
                    users = users,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onResolveLeave = vm::resolveLeave,
                    onPublishHoliday = vm::publishCommonHoliday,
                    onBack = { currentRoute = AdminRoute.MORE }
                )
                AdminRoute.REFERRALS -> AdminReferralsWalletScreen(
                    referrals = referrals,
                    walletTx = walletTx,
                    users = users,
                    referralRate = referralRate,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onUpdateReferral = vm::updateReferralStatus,
                    onAdjustWallet = vm::adjustWallet,
                    onBack = { currentRoute = AdminRoute.MORE },
                    referralSettings = referralSettings,
                    onSaveReferralSettings = vm::saveReferralSettings,
                    withdrawals = referralWithdrawals,
                    onMarkWithdrawalPaid = vm::markWithdrawalPaid,
                    onRejectWithdrawal = vm::rejectWithdrawal
                )
                AdminRoute.REVIEWS -> AdminReviewsScreen(
                    reviews = reviews,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onModerate = vm::moderateReview,
                    onBack = { currentRoute = AdminRoute.MORE },
                    onCreateOfficial = vm::createOfficialReview,
                    onRemove = vm::removeReview
                )
                AdminRoute.SUPPORT -> AdminSupportScreen(
                    tickets = tickets,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onResolve = vm::resolveTicket,
                    onBack = { currentRoute = AdminRoute.MORE }
                )
                AdminRoute.REPORTS -> AdminReportsScreen(
                    payments = payments,
                    deliveries = deliveries,
                    earnings = partnerEarnings,
                    referrals = referrals,
                    onBack = { currentRoute = AdminRoute.MORE }
                )
                AdminRoute.SETTINGS -> AdminSettingsScreen(
                    config = featureConfig,
                    referralRate = referralRate,
                    email = email,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onSaveConfig = vm::saveAppConfig,
                    onBack = { currentRoute = AdminRoute.MORE }
                )
                AdminRoute.PAYMENT_SETTINGS -> AdminPaymentSettingsScreen(
                    config = featureConfig,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onSavePaymentSettings = vm::savePaymentSettings,
                    onBack = { currentRoute = AdminRoute.MORE }
                )
                AdminRoute.AUDIT_LOGS -> AdminAuditLogsScreen(
                    logs = auditLogs,
                    onBack = { currentRoute = AdminRoute.MORE }
                )
                AdminRoute.DISPATCH -> AdminDispatchScreen(
                    activeDispatchCode = localDispatchCode ?: activeDispatchCode,
                    factories = factories,
                    partners = partners,
                    users = users,
                    subscriptions = subscriptions,
                    leaveRequests = leaveRequests,
                    holidays = holidays,
                    dispatchBatches = dispatchBatches,
                    kitchenEntries = kitchenEntries,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onRotateCode = { vm.rotateDispatchCode() },
                    onEnsureFreshCode = vm::ensureFreshDispatchCode,
                    onSaveReadyQty = vm::saveFactoryReadyQty,
                    onTransferFactory = vm::transferFactory,
                    onToggleFactoryDisabled = vm::togglePartnerFactoryDisabled,
                    onNotifyCustomers = vm::notifyCustomersForBatch,
                    onBack = { currentRoute = AdminRoute.MORE },
                    dispatchCodeError = dispatchCodeError
                )
                AdminRoute.UPI_ROTATION -> AdminUpiManagerScreen(
                    upiAccounts = upiAccounts,
                    adminMeta = upiAdminMeta,
                    payments = payments,
                    isBusy = isBusy,
                    onSaveUpi = vm::saveUpiAccount,
                    onBack = { currentRoute = AdminRoute.MORE }
                )
                AdminRoute.UNIVERSAL_CODES -> AdminUniversalCodesScreen(
                    codes = universalCodes,
                    users = users,
                    factories = factories,
                    isBusy = isBusy,
                    onCreateCode = vm::saveUniversalCode,
                    onUpdateStatus = vm::updateUniversalCodeStatus,
                    onBack = { currentRoute = AdminRoute.MORE }
                )
                AdminRoute.NOTIFICATIONS -> AdminNotificationsScreen(
                    adminUid = userId,
                    notifications = notifications,
                    onMarkRead = { vm.markNotificationRead(userId, it) },
                    onMarkAllRead = { vm.markAllNotificationsRead(userId, it) },
                    onBack = { currentRoute = AdminRoute.MORE }
                )
                AdminRoute.PREVIEW_CUSTOMER -> AdminRolePreviewScreen(
                    mode = "customer",
                    plans = plans,
                    menuItems = menuItems,
                    deliveries = deliveries,
                    onBack = { currentRoute = AdminRoute.DASHBOARD }
                )
                AdminRoute.PREVIEW_PARTNER -> AdminRolePreviewScreen(
                    mode = "partner",
                    plans = plans,
                    menuItems = menuItems,
                    deliveries = deliveries,
                    onBack = { currentRoute = AdminRoute.DASHBOARD }
                )
                AdminRoute.MORE -> AdminMoreMenuScreen(
                    pendingRequests = factoryRequests.count { it.status == "Pending" },
                    pendingTickets = tickets.count { it.status == "Pending" },
                    pendingHolidays = leaveRequests.count { it.status == "Pending" },
                    onOpenRoute = { vm.clearBanner(); currentRoute = it },
                    onOpenAi = { showAiScreen = true },
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@Composable
private fun AdminMoreMenuScreen(
    pendingRequests: Int,
    pendingTickets: Int,
    pendingHolidays: Int,
    onOpenRoute: (AdminRoute) -> Unit,
    onOpenAi: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "All Admin Menus")
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 14.dp)) {
                    DetailNavigationRow(Icons.Outlined.LocalShipping, "Dispatch & Bulk Batches", "Random code, live counts & drops", { onOpenRoute(AdminRoute.DISPATCH) })
                    DetailNavigationRow(Icons.Outlined.DeliveryDining, "Delivery Partners", if (pendingRequests > 0) "$pendingRequests factory req pending" else "Assignments, earnings & PIN", { onOpenRoute(AdminRoute.PARTNERS) })
                    DetailNavigationRow(Icons.Outlined.Factory, "Factories", "Create, edit & safe delete", { onOpenRoute(AdminRoute.FACTORIES) })
                    DetailNavigationRow(Icons.Outlined.RestaurantMenu, "Plans", "Tiffin plans & pricing", { onOpenRoute(AdminRoute.PLANS) })
                    DetailNavigationRow(Icons.Outlined.CardMembership, "Subscriptions", "Manual create, extend & cancel", { onOpenRoute(AdminRoute.SUBSCRIPTIONS) })
                    DetailNavigationRow(Icons.Outlined.MenuBook, "Food Menu", "Daily & special menus", { onOpenRoute(AdminRoute.FOOD_MENU) })
                    DetailNavigationRow(Icons.Outlined.EventBusy, "Holidays", if (pendingHolidays > 0) "$pendingHolidays leave req pending" else "Requests & common notices", { onOpenRoute(AdminRoute.HOLIDAYS) }, showDivider = false)
                }
            }
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 14.dp)) {
                    DetailNavigationRow(Icons.Outlined.CardGiftcard, "Referral Management", "Lifetime rates, stats & payouts", { onOpenRoute(AdminRoute.REFERRALS) })
                    DetailNavigationRow(Icons.Outlined.Reviews, "Reviews", "Reply, hide & restore", { onOpenRoute(AdminRoute.REVIEWS) })
                    DetailNavigationRow(Icons.Outlined.SupportAgent, "Support Tickets", if (pendingTickets > 0) "$pendingTickets pending tickets" else "Customer & Partner support", { onOpenRoute(AdminRoute.SUPPORT) })
                    DetailNavigationRow(Icons.Outlined.Assessment, "Reports & Finance", "Daily/Weekly/Monthly CSV", { onOpenRoute(AdminRoute.REPORTS) })
                    DetailNavigationRow(Icons.Outlined.QrCode, "Payment Settings", "UPI ID, merchant name & default QR", { onOpenRoute(AdminRoute.PAYMENT_SETTINGS) })
                    DetailNavigationRow(Icons.Outlined.QrCode2, "UPI Rotation & Stats", "Multiple UPI IDs (10-min rotation)", { onOpenRoute(AdminRoute.UPI_ROTATION) })
                    DetailNavigationRow(Icons.Outlined.ConfirmationNumber, "Universal Codes", "Cross-factory beneficiary codes", { onOpenRoute(AdminRoute.UNIVERSAL_CODES) })
                    DetailNavigationRow(Icons.Outlined.Notifications, "Notifications", "Filter Read/Unread & Mark All Read", { onOpenRoute(AdminRoute.NOTIFICATIONS) })
                    DetailNavigationRow(Icons.Outlined.Settings, "App Settings", "Contact, flags & holiday rules", { onOpenRoute(AdminRoute.SETTINGS) })
                    DetailNavigationRow(Icons.Outlined.History, "Audit Logs", "Immutable Admin history", { onOpenRoute(AdminRoute.AUDIT_LOGS) })
                    DetailNavigationRow(Icons.Outlined.AutoAwesome, "Admin AI Assistant", "Query business status", onOpenAi, showDivider = false)
                }
            }
            com.example.util.ThemeModeToggleCard()
            SolidEmeraldButton(text = "Log Out", icon = Icons.AutoMirrored.Outlined.Logout, containerColor = ErrorRed, onClick = onSignOut, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
