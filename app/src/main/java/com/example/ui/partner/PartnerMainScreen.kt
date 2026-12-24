package com.example.ui.partner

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
import com.example.ui.ai.AiAssistantScreen
import com.example.ui.components.*
import com.example.ui.theme.*

enum class PartnerRoute {
    DASHBOARD,
    MY_FACTORY,
    DISPATCH,
    MORNING,
    EVENING,
    CUSTOMERS,
    VERIFY,
    PENDING,
    COMPLETED,
    HISTORY,
    FACTORY_REQUESTS,
    EARNINGS,
    PAYOUTS,
    REFERRALS,
    NOTIFICATIONS,
    SUPPORT,
    PROFILE,
    MORE
}

@Composable
fun PartnerMainScreen(userId: String, email: String, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val vm: PartnerViewModel = viewModel(
        key = "partner_$userId",
        factory = PartnerViewModel.Factory(userId = userId, context = context)
    )

    val userProfile by vm.userProfile.collectAsStateWithLifecycle()
    val partnerProfile by vm.partnerProfile.collectAsStateWithLifecycle()
    val isActivePartner by vm.isActivePartner.collectAsStateWithLifecycle()
    val featureConfig by vm.featureConfig.collectAsStateWithLifecycle()
    val referralRate by vm.referralRate.collectAsStateWithLifecycle()
    val orders by vm.allOrders.collectAsStateWithLifecycle()
    val verificationLogs by vm.verificationLogs.collectAsStateWithLifecycle()
    val factoryRequests by vm.factoryRequests.collectAsStateWithLifecycle()
    val earnings by vm.earnings.collectAsStateWithLifecycle()
    val payouts by vm.payouts.collectAsStateWithLifecycle()
    val referrals by vm.referrals.collectAsStateWithLifecycle()
    val referralWithdrawals by vm.referralWithdrawals.collectAsStateWithLifecycle()
    val supportTickets by vm.supportTickets.collectAsStateWithLifecycle()
    val announcements by vm.announcements.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val notificationReads by vm.notificationReads.collectAsStateWithLifecycle()
    val factories by vm.factories.collectAsStateWithLifecycle()
    val dispatchBatches by vm.dispatchBatches.collectAsStateWithLifecycle()
    val factoryOrders by vm.factoryOrders.collectAsStateWithLifecycle()
    val unlockedDispatchCode by vm.unlockedDispatchCode.collectAsStateWithLifecycle()
    val selectedFactoryId by vm.selectedFactoryId.collectAsStateWithLifecycle()
    val rapidResult by vm.rapidResult.collectAsStateWithLifecycle()
    val selectedOrderId by vm.selectedOrderId.collectAsStateWithLifecycle()
    val selectedShiftFilter by vm.selectedShiftFilter.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val banner by vm.banner.collectAsStateWithLifecycle()

    var currentRoute by remember { mutableStateOf(PartnerRoute.DASHBOARD) }
    var showAiScreen by remember { mutableStateOf(false) }

    val readReceiptIds = remember(notificationReads) { notificationReads.map { it.notificationId }.toSet() }
    val unreadNotifications = remember(notifications, userId, readReceiptIds) {
        notifications.count { !(it.userId == userId && it.isRead) && !readReceiptIds.contains(it.id) }
    }
    val partnerReferralCode = remember(userProfile?.phone, partnerProfile?.phone) {
        val raw = partnerProfile?.phone?.ifBlank { userProfile?.phone.orEmpty() } ?: userProfile?.phone.orEmpty()
        com.example.util.TimeAndUpiUtils.normalizePhone10(raw)
    }

    if (showAiScreen) {
        BackHandler { showAiScreen = false }
        val partnerContext = remember(partnerProfile, orders) {
            val today = com.example.util.TimeAndUpiUtils.todayIstDateString()
            val todayOrders = orders.filter { it.dateString == today || it.dateString.isBlank() }
            """
                Partner Status: ${partnerProfile?.status ?: "Unknown"}
                Assigned Factory: ${partnerProfile?.assignedFactoryName.orEmpty().ifBlank { "None" }}
                Today ($today) Assigned Orders: ${todayOrders.size}
                Morning: ${todayOrders.count { it.shift.equals("Morning", true) && it.status.equals("Completed", true) }} done / ${todayOrders.count { it.shift.equals("Morning", true) }} total
                Evening: ${todayOrders.count { it.shift.equals("Evening", true) && it.status.equals("Completed", true) }} done / ${todayOrders.count { it.shift.equals("Evening", true) }} total
            """.trimIndent()
        }
        AiAssistantScreen(
            role = "delivery_partner",
            onBackClick = { showAiScreen = false },
            businessContext = partnerContext
        )
        return
    }

    if (currentRoute != PartnerRoute.DASHBOARD) {
        BackHandler {
            currentRoute = PartnerRoute.DASHBOARD
        }
    }

    val navItems = remember {
        listOf(
            NavTabItem("Home", Icons.Outlined.Home, Icons.Filled.Home, "partner_nav_home"),
            NavTabItem("Morning", Icons.Outlined.WbSunny, Icons.Filled.WbSunny, "partner_nav_morning"),
            NavTabItem("Evening", Icons.Outlined.NightsStay, Icons.Filled.NightsStay, "partner_nav_evening"),
            NavTabItem("Verify", Icons.Outlined.VerifiedUser, Icons.Filled.VerifiedUser, "partner_nav_verify"),
            NavTabItem("More", Icons.Outlined.GridView, Icons.Filled.GridView, "partner_nav_more")
        )
    }
    val selectedBottomIndex = when (currentRoute) {
        PartnerRoute.DASHBOARD -> 0
        PartnerRoute.MORNING -> 1
        PartnerRoute.EVENING -> 2
        PartnerRoute.VERIFY -> 3
        else -> 4
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            CleanRoleBottomBar(
                items = navItems,
                selectedIndex = selectedBottomIndex,
                onSelect = { idx ->
                    vm.clearBanner()
                    currentRoute = when (idx) {
                        0 -> PartnerRoute.DASHBOARD
                        1 -> PartnerRoute.MORNING
                        2 -> PartnerRoute.EVENING
                        3 -> {
                            vm.selectOrderForVerification(null, null)
                            PartnerRoute.VERIFY
                        }
                        else -> PartnerRoute.MORE
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
        ) {
            when (currentRoute) {
                PartnerRoute.DASHBOARD -> PartnerDashboardScreen(
                    userProfile = userProfile,
                    partnerProfile = partnerProfile,
                    orders = orders,
                    earnings = earnings,
                    unreadNotifications = unreadNotifications,
                    referralRate = referralRate,
                    banner = banner,
                    isActivePartner = isActivePartner,
                    onDismissBanner = vm::clearBanner,
                    onOpenRoute = {
                        vm.clearBanner()
                        currentRoute = it
                    },
                    onVerifyOrder = { order ->
                        vm.clearBanner()
                        vm.selectOrderForVerification(order.id, order.shift)
                        currentRoute = PartnerRoute.VERIFY
                    },
                    onOpenAi = { showAiScreen = true },
                    onSignOut = onSignOut
                )
                PartnerRoute.MY_FACTORY -> PartnerFactoryScreen(
                    partnerProfile = partnerProfile,
                    factories = factories,
                    orders = orders,
                    onOpenDispatch = { currentRoute = PartnerRoute.DISPATCH },
                    onOpenRequests = { currentRoute = PartnerRoute.FACTORY_REQUESTS },
                    onBack = { currentRoute = PartnerRoute.DASHBOARD }
                )
                PartnerRoute.DISPATCH -> PartnerDispatchScreen(
                    userProfile = userProfile,
                    partnerProfile = partnerProfile,
                    factories = factories,
                    factoryOrders = factoryOrders,
                    dispatchBatches = dispatchBatches,
                    unlockedDispatchCode = unlockedDispatchCode,
                    isActivePartner = isActivePartner,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onValidateCode = vm::validateDispatchCode,
                    onClearUnlockedCode = vm::clearUnlockedDispatchCode,
                    onConfirmBatch = { session, entries, allowExtra ->
                        vm.confirmDispatchBatch(session, entries, allowExtra)
                    },
                    onCompleteFactoryDelivery = { batchId, factory, code, qty, reason, method, onOk ->
                        vm.completeFactoryBulkDelivery(batchId, factory, code, qty, reason, method, onOk)
                    },
                    onBack = { currentRoute = PartnerRoute.DASHBOARD }
                )
                PartnerRoute.MORNING -> PartnerShiftDeliveriesScreen(
                    shift = "Morning",
                    orders = orders,
                    isActivePartner = isActivePartner,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onVerifyOrder = { order ->
                        vm.selectOrderForVerification(order.id, "Morning")
                        currentRoute = PartnerRoute.VERIFY
                    },
                    onBack = { currentRoute = PartnerRoute.DASHBOARD }
                )
                PartnerRoute.EVENING -> PartnerShiftDeliveriesScreen(
                    shift = "Evening",
                    orders = orders,
                    isActivePartner = isActivePartner,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onVerifyOrder = { order ->
                        vm.selectOrderForVerification(order.id, "Evening")
                        currentRoute = PartnerRoute.VERIFY
                    },
                    onBack = { currentRoute = PartnerRoute.DASHBOARD }
                )
                PartnerRoute.CUSTOMERS -> PartnerCustomerListScreen(
                    orders = orders,
                    onBack = { currentRoute = PartnerRoute.MORE }
                )
                PartnerRoute.VERIFY -> if (selectedOrderId == null) {
                    PartnerRapidScannerScreen(
                        partnerProfile = partnerProfile,
                        factories = factories,
                        selectedFactoryId = selectedFactoryId,
                        logs = verificationLogs,
                        rapidResult = rapidResult,
                        isBusy = isBusy,
                        onSelectFactory = vm::selectFactory,
                        onVerifyCode = vm::verifyRapidCode,
                        onClearResult = vm::clearRapidResult,
                        onBack = { currentRoute = PartnerRoute.DASHBOARD }
                    )
                } else {
                    PartnerVerifyScreen(
                        orders = orders,
                        selectedOrderId = selectedOrderId,
                        expectedShift = selectedShiftFilter,
                        isActivePartner = isActivePartner,
                        isBusy = isBusy,
                        banner = banner,
                        onDismissBanner = vm::clearBanner,
                        onSelectOrder = { vm.selectOrderForVerification(it, selectedShiftFilter) },
                        onVerify = { orderId, code, shift ->
                            vm.verifyDelivery(orderId, code, shift)
                        },
                        onBack = { vm.selectOrderForVerification(null, null); currentRoute = PartnerRoute.DASHBOARD }
                    )
                }
                PartnerRoute.PENDING -> PartnerFilteredOrdersScreen(
                    title = "Pending Deliveries",
                    orders = orders,
                    isCompletedFilter = false,
                    isActivePartner = isActivePartner,
                    onVerifyOrder = { order ->
                        vm.selectOrderForVerification(order.id, order.shift)
                        currentRoute = PartnerRoute.VERIFY
                    },
                    onBack = { currentRoute = PartnerRoute.MORE }
                )
                PartnerRoute.COMPLETED -> PartnerFilteredOrdersScreen(
                    title = "Completed Deliveries",
                    orders = orders,
                    isCompletedFilter = true,
                    isActivePartner = isActivePartner,
                    onVerifyOrder = {},
                    onBack = { currentRoute = PartnerRoute.MORE }
                )
                PartnerRoute.HISTORY -> PartnerHistoryScreen(
                    orders = orders,
                    logs = verificationLogs,
                    onBack = { currentRoute = PartnerRoute.MORE }
                )
                PartnerRoute.FACTORY_REQUESTS -> PartnerFactoryRequestsScreen(
                    requests = factoryRequests,
                    isActivePartner = isActivePartner,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onSubmit = { type, qty, desc -> vm.submitFactoryRequest(type, qty, desc) },
                    onBack = { currentRoute = PartnerRoute.MORE },
                    onSubmitAddFactory = { name, addr, city, pin, phone, lat, lng, contactPerson, reason ->
                        vm.submitFactoryAddRequest(
                            factoryName = name,
                            address = addr,
                            city = city,
                            pinCode = pin,
                            contactPhone = phone,
                            latitude = lat,
                            longitude = lng,
                            contactPerson = contactPerson,
                            reason = reason
                        )
                    }
                )
                PartnerRoute.EARNINGS -> PartnerEarningsScreen(
                    partnerProfile = partnerProfile,
                    earnings = earnings,
                    onBack = { currentRoute = PartnerRoute.MORE }
                )
                PartnerRoute.PAYOUTS -> PartnerPayoutsScreen(
                    payouts = payouts,
                    earnings = earnings,
                    onBack = { currentRoute = PartnerRoute.MORE }
                )
                PartnerRoute.REFERRALS -> PartnerReferralsScreen(
                    referralCode = partnerReferralCode,
                    commissionRate = referralRate,
                    referrals = referrals,
                    referralsEnabled = featureConfig.referralsEnabled,
                    onBack = { currentRoute = PartnerRoute.MORE },
                    withdrawals = referralWithdrawals,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onRequestWithdrawal = vm::requestReferralWithdrawal
                )
                PartnerRoute.NOTIFICATIONS -> PartnerNotificationsScreen(
                    userId = userId,
                    notifications = notifications,
                    announcements = announcements,
                    onMarkRead = vm::markNotificationRead,
                    onBack = { currentRoute = PartnerRoute.MORE },
                    readReceiptIds = readReceiptIds,
                    onMarkAllRead = vm::markAllNotificationsRead
                )
                PartnerRoute.SUPPORT -> PartnerSupportScreen(
                    tickets = supportTickets,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onSubmitTicket = { cat, desc -> vm.submitSupportTicket(cat, desc) },
                    onOpenAi = { showAiScreen = true },
                    onBack = { currentRoute = PartnerRoute.MORE }
                )
                PartnerRoute.PROFILE -> PartnerProfileScreen(
                    email = email,
                    userProfile = userProfile,
                    partnerProfile = partnerProfile,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onSaveProfile = vm::updateProfile,
                    onUpdateShiftPin = { pin -> vm.updateShiftPin(pin) },
                    onSignOut = onSignOut,
                    onBack = { currentRoute = PartnerRoute.MORE }
                )
                PartnerRoute.MORE -> PartnerMoreMenuScreen(
                    unreadNotifications = unreadNotifications,
                    partnerStatus = partnerProfile?.status,
                    onOpenRoute = {
                        vm.clearBanner()
                        currentRoute = it
                    },
                    onOpenAi = { showAiScreen = true },
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@Composable
private fun PartnerMoreMenuScreen(
    unreadNotifications: Int,
    partnerStatus: String?,
    onOpenRoute: (PartnerRoute) -> Unit,
    onOpenAi: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "All Partner Menus")
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!partnerStatus.isNullOrBlank() && !partnerStatus.equals("Active", true)) {
                PartnerSuspensionBanner(partnerStatus)
            }

            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 14.dp)) {
                    DetailNavigationRow(Icons.Outlined.Factory, "My Assigned Factory", "Assigned factories & timings", { onOpenRoute(PartnerRoute.MY_FACTORY) })
                    DetailNavigationRow(Icons.Outlined.LocalShipping, "Bulk Dispatch & Factory Drop", "Code verify, batches & drop confirm", { onOpenRoute(PartnerRoute.DISPATCH) })
                    DetailNavigationRow(Icons.Outlined.Group, "Customer List", "Assigned route customers", { onOpenRoute(PartnerRoute.CUSTOMERS) })
                    DetailNavigationRow(Icons.Outlined.PendingActions, "Pending Deliveries", "All incomplete drops", { onOpenRoute(PartnerRoute.PENDING) })
                    DetailNavigationRow(Icons.Outlined.TaskAlt, "Completed Deliveries", "Verified drops", { onOpenRoute(PartnerRoute.COMPLETED) })
                    DetailNavigationRow(Icons.Outlined.History, "Delivery History", "Orders & verification audit logs", { onOpenRoute(PartnerRoute.HISTORY) })
                    DetailNavigationRow(Icons.Outlined.AssignmentLate, "Factory Requests", "Shortages & new factory requests", { onOpenRoute(PartnerRoute.FACTORY_REQUESTS) }, showDivider = false)
                }
            }

            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 14.dp)) {
                    DetailNavigationRow(Icons.Outlined.AccountBalanceWallet, "Earnings", "Recorded delivery earnings", { onOpenRoute(PartnerRoute.EARNINGS) })
                    DetailNavigationRow(Icons.Outlined.Payments, "Incentives & Payouts", "Settlement records from Admin", { onOpenRoute(PartnerRoute.PAYOUTS) })
                    DetailNavigationRow(Icons.Outlined.CardGiftcard, "Referrals", "Earn per customer renewal", { onOpenRoute(PartnerRoute.REFERRALS) })
                    DetailNavigationRow(Icons.Outlined.Notifications, "Notifications", if (unreadNotifications > 0) "$unreadNotifications unread" else "Alerts & announcements", { onOpenRoute(PartnerRoute.NOTIFICATIONS) })
                    DetailNavigationRow(Icons.Outlined.SupportAgent, "Help & Support", "Raise ticket with Admin", { onOpenRoute(PartnerRoute.SUPPORT) })
                    DetailNavigationRow(Icons.Outlined.AutoAwesome, "AI Route Help", "Ask in Hindi or English", onOpenAi)
                    DetailNavigationRow(Icons.Outlined.PersonOutline, "My Profile", "Edit details & Shift PIN", { onOpenRoute(PartnerRoute.PROFILE) }, showDivider = false)
                }
            }

            com.example.util.ThemeModeToggleCard()

            SolidEmeraldButton(
                text = "Log Out",
                icon = Icons.AutoMirrored.Outlined.Logout,
                containerColor = ErrorRed,
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
