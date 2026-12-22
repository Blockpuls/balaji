package com.example.ui.customer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.*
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.*
import com.example.ui.ai.AiAssistantScreen
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.PlanPhotoImage

private enum class CustomerRoute {
    HOME, SUBSCRIPTIONS, TODAY_TIFFIN, DELIVERY_HISTORY,
    PROFILE, HOLIDAY, PAYMENTS, REFERRAL, REVIEWS,
    SUPPORT, NOTIFICATIONS, MENU, MORE, AI_ASSISTANT
}

@Composable
fun CustomerMainScreen(userId: String, email: String, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val vm: CustomerViewModel = viewModel(
        key = "customer_$userId",
        factory = CustomerViewModel.Factory(userId, context)
    )

    val profile by vm.profile.collectAsStateWithLifecycle()
    val config by vm.featureConfig.collectAsStateWithLifecycle()
    val referralSettings by vm.referralSettings.collectAsStateWithLifecycle()
    val referralRate by vm.referralRate.collectAsStateWithLifecycle()
    val approvedReviews by vm.approvedReviews.collectAsStateWithLifecycle()
    val activePlans by vm.activePlans.collectAsStateWithLifecycle()
    val subscriptions by vm.subscriptions.collectAsStateWithLifecycle()
    val payments by vm.payments.collectAsStateWithLifecycle()
    val deliveries by vm.deliveries.collectAsStateWithLifecycle()
    val leaveRequests by vm.leaveRequests.collectAsStateWithLifecycle()
    val supportTickets by vm.supportTickets.collectAsStateWithLifecycle()
    val referrals by vm.referrals.collectAsStateWithLifecycle()
    val referralWithdrawals by vm.referralWithdrawals.collectAsStateWithLifecycle()
    val walletTx by vm.walletTransactions.collectAsStateWithLifecycle()
    val myReviews by vm.myReviews.collectAsStateWithLifecycle()
    val announcements by vm.announcements.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val menuItems by vm.menuItems.collectAsStateWithLifecycle()
    val factories by vm.factories.collectAsStateWithLifecycle()
    val upiAccounts by vm.upiAccounts.collectAsStateWithLifecycle()
    val notificationReads by vm.notificationReads.collectAsStateWithLifecycle()
    val myFactoryRequests by vm.myFactoryRequests.collectAsStateWithLifecycle()
    val myUniversalCodes by vm.myUniversalCodes.collectAsStateWithLifecycle()
    val factoryDispatchBatches by vm.factoryDispatchBatches.collectAsStateWithLifecycle()
    val selectedPlan by vm.selectedPlan.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val banner by vm.banner.collectAsStateWithLifecycle()
    val localReferredBy by vm.localReferredBy.collectAsStateWithLifecycle()

    var route by remember { mutableStateOf(CustomerRoute.HOME) }
    var referralCheckSettled by remember { mutableStateOf(false) }
    LaunchedEffect(profile) {
        if (profile != null) {
            referralCheckSettled = true
        } else {
            kotlinx.coroutines.delay(1200)
            referralCheckSettled = true
        }
    }
    val hasAppliedReferral = !profile?.referredBy.isNullOrBlank() || localReferredBy.isNotBlank()
    if (referralCheckSettled && !hasAppliedReferral) {
        CustomerMandatoryReferralGate(
            email = email,
            isBusy = isBusy,
            banner = banner,
            onDismissBanner = vm::clearBanner,
            onApplyReferral = { code -> vm.applyReferralCode(code) },
            onSignOut = onSignOut
        )
        return
    }
    val activeSub = remember(subscriptions) {
        subscriptions.firstOrNull { CustomerRepository.isSubscriptionTrulyActive(it) }
    }
    val readReceiptIds = remember(notificationReads) { notificationReads.map { it.notificationId }.toSet() }
    val unreadCount = notifications.count { !it.isRead && !readReceiptIds.contains(it.id) }

    if (route != CustomerRoute.HOME) {
        BackHandler {
            route = if (route in listOf(
                    CustomerRoute.DELIVERY_HISTORY, CustomerRoute.PROFILE,
                    CustomerRoute.HOLIDAY, CustomerRoute.REFERRAL,
                    CustomerRoute.REVIEWS, CustomerRoute.SUPPORT,
                    CustomerRoute.NOTIFICATIONS, CustomerRoute.MENU,
                    CustomerRoute.AI_ASSISTANT
                )
            ) CustomerRoute.MORE else CustomerRoute.HOME
        }
    }

    val bottomItems = remember {
        listOf(
            NavTabItem("Home", Icons.Outlined.Storefront, Icons.Filled.Storefront, "cust_nav_home"),
            NavTabItem("Today", Icons.Outlined.LunchDining, Icons.Filled.LunchDining, "cust_nav_today"),
            NavTabItem("Plans", Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth, "cust_nav_plans"),
            NavTabItem("Pay", Icons.Outlined.ReceiptLong, Icons.Filled.ReceiptLong, "cust_nav_pay"),
            NavTabItem("More", Icons.Outlined.Menu, Icons.Filled.Menu, "cust_nav_more")
        )
    }

    val bottomIndex = when (route) {
        CustomerRoute.HOME -> 0
        CustomerRoute.TODAY_TIFFIN -> 1
        CustomerRoute.SUBSCRIPTIONS -> 2
        CustomerRoute.PAYMENTS -> 3
        else -> 4
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (route != CustomerRoute.AI_ASSISTANT) {
                CleanRoleBottomBar(
                    items = bottomItems,
                    selectedIndex = bottomIndex,
                    onSelect = { idx ->
                        vm.clearBanner()
                        route = when (idx) {
                            0 -> CustomerRoute.HOME
                            1 -> CustomerRoute.TODAY_TIFFIN
                            2 -> CustomerRoute.SUBSCRIPTIONS
                            3 -> CustomerRoute.PAYMENTS
                            else -> CustomerRoute.MORE
                        }
                    }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
        ) {
            when (route) {
                CustomerRoute.HOME -> CustomerDashboardHome(
                    profile = profile,
                    activeSub = activeSub,
                    activePlans = activePlans,
                    deliveries = deliveries,
                    factoryDispatchBatches = factoryDispatchBatches,
                    announcements = announcements,
                    config = config,
                    unreadCount = unreadCount,
                    onOpenRoute = { vm.clearBanner(); route = it },
                    onSelectPlan = { plan ->
                        vm.selectPlan(plan)
                        vm.clearBanner()
                        route = CustomerRoute.PAYMENTS
                    },
                    onSignOut = onSignOut
                )
                CustomerRoute.SUBSCRIPTIONS -> CustomerSubscriptionsScreen(
                    plans = activePlans,
                    subscriptions = subscriptions,
                    approvedReviews = approvedReviews,
                    onOpenReviews = { vm.clearBanner(); route = CustomerRoute.REVIEWS },
                    onBack = { route = CustomerRoute.HOME },
                    onSelectPlanToPay = { plan ->
                        vm.selectPlan(plan)
                        route = CustomerRoute.PAYMENTS
                    }
                )
                CustomerRoute.TODAY_TIFFIN -> CustomerTodayTiffinScreen(
                    deliveries = deliveries,
                    activeSub = activeSub,
                    onBack = { route = CustomerRoute.HOME },
                    onOpenHistory = { route = CustomerRoute.DELIVERY_HISTORY },
                    onViewPlans = { route = CustomerRoute.SUBSCRIPTIONS },
                    userId = userId,
                    profile = profile
                )
                CustomerRoute.DELIVERY_HISTORY -> CustomerDeliveryHistoryScreen(
                    deliveries = deliveries,
                    onBack = { route = CustomerRoute.MORE }
                )
                CustomerRoute.PROFILE -> CustomerProfileEditScreen(
                    profile = profile,
                    email = email,
                    userId = userId,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onSave = vm::updateProfile,
                    onBack = { route = CustomerRoute.MORE },
                    factories = factories,
                    myFactoryRequests = myFactoryRequests,
                    onLocationCaptured = vm::saveCustomerLocation,
                    onSubmitFactoryRequest = { n, a, c, p, ph, lat, lng, cp, rsn, onOk ->
                        vm.submitFactoryRequest(n, a, c, p, ph, lat, lng, onOk, cp, rsn)
                    }
                )
                CustomerRoute.HOLIDAY -> CustomerHolidayScreen(
                    config = config,
                    requests = leaveRequests,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onSubmit = vm::submitLeave,
                    onBack = { route = CustomerRoute.MORE },
                    activeSub = activeSub,
                    onViewPlans = { vm.clearBanner(); route = CustomerRoute.SUBSCRIPTIONS }
                )
                CustomerRoute.PAYMENTS -> CustomerExtendedCheckoutScreen(
                    config = config,
                    selectedPlan = selectedPlan,
                    activePlans = activePlans,
                    factories = factories,
                    upiAccounts = upiAccounts,
                    universalCodes = myUniversalCodes,
                    payments = payments,
                    profile = profile,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onSelectPlan = vm::selectPlan,
                    onSubmitExtendedPayment = vm::submitExtendedPayment,
                    onBack = { route = CustomerRoute.HOME }
                )
                CustomerRoute.REFERRAL -> CustomerReferralWalletScreen(
                    profile = profile,
                    config = config,
                    commissionRate = referralRate,
                    referrals = referrals,
                    walletTx = walletTx,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onApplyCode = vm::applyReferralCode,
                    onBack = { route = CustomerRoute.MORE },
                    referralSettings = referralSettings,
                    withdrawals = referralWithdrawals,
                    onRequestWithdrawal = vm::requestReferralWithdrawal
                )
                CustomerRoute.REVIEWS -> CustomerReviewsScreen(
                    config = config,
                    reviews = myReviews,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onSubmit = vm::submitReview,
                    onBack = { route = CustomerRoute.MORE }
                )
                CustomerRoute.SUPPORT -> CustomerSupportScreen(
                    tickets = supportTickets,
                    isBusy = isBusy,
                    banner = banner,
                    onDismissBanner = vm::clearBanner,
                    onSubmit = vm::submitTicket,
                    onBack = { route = CustomerRoute.MORE }
                )
                CustomerRoute.NOTIFICATIONS -> CustomerNotificationsScreen(
                    notifications = notifications,
                    announcements = announcements,
                    onMarkRead = vm::markRead,
                    onBack = { route = CustomerRoute.MORE },
                    readReceiptIds = readReceiptIds,
                    onMarkAllRead = vm::markAllRead
                )
                CustomerRoute.MENU -> CustomerMenuFirestoreScreen(
                    menuItems = menuItems,
                    onBack = { route = CustomerRoute.HOME }
                )
                CustomerRoute.MORE -> CustomerMoreMenuScreen(
                    profile = profile,
                    email = email,
                    config = config,
                    unreadCount = unreadCount,
                    onOpenRoute = { vm.clearBanner(); route = it },
                    onSignOut = onSignOut
                )
                CustomerRoute.AI_ASSISTANT -> {
                    val custContext = remember(profile, activeSub, payments, deliveries) {
                        val today = com.example.util.TimeAndUpiUtils.todayIstDateString()
                        val pendingPayCount = payments.count { it.status.equals("Pending", true) }
                        val todayOrderCount = deliveries.count { it.dateString == today }
                        """
                            Customer: ${profile?.displayName.orEmpty().ifBlank { "Customer" }}
                            Active Plan: ${activeSub?.planName ?: "None (No active subscription)"}
                            Meals Remaining: ${activeSub?.remainingMeals ?: 0}
                            Pending Payments: $pendingPayCount
                            Today's Scheduled Deliveries ($today): $todayOrderCount
                            Wallet Balance: ₹${"%.0f".format(profile?.walletBalance ?: 0.0)}
                            Referral Earnings: ₹${"%.0f".format(profile?.referralEarnings ?: 0.0)}
                        """.trimIndent()
                    }
                    AiAssistantScreen(
                        role = "customer",
                        onBackClick = { route = CustomerRoute.MORE },
                        businessContext = custContext
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomerDashboardHome(
    profile: UserProfile?,
    activeSub: CustomerSubscription?,
    activePlans: List<SubscriptionPlan>,
    deliveries: List<DeliveryOrder>,
    factoryDispatchBatches: List<DispatchBatch>,
    announcements: List<Announcement>,
    config: CustomerFeatureConfig,
    unreadCount: Int,
    onOpenRoute: (CustomerRoute) -> Unit,
    onSelectPlan: (SubscriptionPlan) -> Unit,
    onSignOut: () -> Unit
) {
    val displayName = profile?.displayName?.ifBlank { "Customer" } ?: "Customer"
    val remaining = activeSub?.remainingMeals ?: 0
    val consumed = activeSub?.consumedMeals ?: 0
    val completedDeliveries = deliveries.count { it.status.equals("Completed", true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        RoleTopBar(
            title = "",
            actions = {
                Box {
                    IconButton(onClick = { onOpenRoute(CustomerRoute.NOTIFICATIONS) }) {
                        Icon(Icons.Outlined.NotificationsNone, contentDescription = "Notifications")
                    }
                    if (unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 8.dp, end = 8.dp)
                                .size(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(UrgentOrange)
                        )
                    }
                }
                IconButton(onClick = { onOpenRoute(CustomerRoute.AI_ASSISTANT) }) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = "AI Assistant", tint = EmeraldPrimary)
                }
                IconButton(onClick = onSignOut) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "Logout")
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Balaji Tiffin", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "Hi, $displayName · ${profile?.factoryName?.ifBlank { "Bagru Industrial Area" } ?: "Bagru"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (activeSub != null) "Active · ${activeSub.planName}" else "No active subscription yet",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (activeSub != null) EmeraldDarkText else UrgentOrange
                )
            }
            SolidEmeraldButton(
                text = "+ Plans",
                height = 44.dp,
                onClick = { onOpenRoute(CustomerRoute.SUBSCRIPTIONS) },
                modifier = Modifier.testTag("subscribe_pill_button")
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        IconMetricStrip(
            items = listOf(
                MetricItem(Icons.Outlined.LunchDining, "$remaining", "Left"),
                MetricItem(Icons.Outlined.CheckCircle, "$consumed", "Used"),
                MetricItem(Icons.Outlined.LocalShipping, "$completedDeliveries", "Delivered"),
                MetricItem(
                    Icons.Outlined.AccountBalanceWallet,
                    if (config.walletEnabled) "₹${(profile?.walletBalance ?: 0.0).toInt()}" else "Off",
                    "Wallet"
                ),
                MetricItem(Icons.Outlined.Notifications, "$unreadCount", "Alerts", if (unreadCount > 0) UrgentOrange else null)
            ),
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MenuShowcaseTile(
                title = "Today's\nTiffin",
                subtitle = "Code & QR",
                icon = Icons.Outlined.QrCode2,
                gradientColors = listOf(DeepForest, EmeraldDarkText),
                darkOverlayText = true,
                onClick = { onOpenRoute(CustomerRoute.TODAY_TIFFIN) }
            )
            MenuShowcaseTile(
                title = "Menu",
                subtitle = "Weekly",
                icon = Icons.Outlined.MenuBook,
                gradientColors = listOf(Color(0xFFE07A2F), Color(0xFFB35318)),
                onClick = { onOpenRoute(CustomerRoute.MENU) }
            )
            if (config.holidaysEnabled) {
                MenuShowcaseTile(
                    title = "Holiday",
                    subtitle = "Pause",
                    icon = Icons.Outlined.EventBusy,
                    gradientColors = listOf(Color(0xFF0F7B46), EmeraldPrimary),
                    onClick = { onOpenRoute(CustomerRoute.HOLIDAY) }
                )
            }
            if (config.referralsEnabled || config.walletEnabled) {
                MenuShowcaseTile(
                    title = "Rewards",
                    subtitle = "Referral",
                    icon = Icons.Outlined.CardGiftcard,
                    gradientColors = listOf(Color(0xFF4C1D95), Color(0xFF6D28D9)),
                    onClick = { onOpenRoute(CustomerRoute.REFERRAL) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            announcements.firstOrNull()?.let { ann ->
                ForestPromoBanner(
                    title = ann.title,
                    actionText = ann.message,
                    onActionClick = { onOpenRoute(CustomerRoute.NOTIFICATIONS) }
                )
            }

            // Live Factory Bulk Dispatch Status for this Customer's factory
            val todayIst = remember { com.example.util.TimeAndUpiUtils.todayIstDateString() }
            val myFactoryId = profile?.factoryId.orEmpty()
            val todayBatchItem = remember(factoryDispatchBatches, myFactoryId, todayIst) {
                factoryDispatchBatches
                    .filter { it.dateString == todayIst && (myFactoryId.isBlank() || myFactoryId in it.factoryIds) }
                    .sortedByDescending { it.dispatchTimeMillis }
                    .firstNotNullOfOrNull { batch ->
                        val facItem = batch.items.firstOrNull { myFactoryId.isBlank() || it.factoryId == myFactoryId }
                        if (facItem != null) batch to facItem else null
                    }
            }
            if (todayBatchItem != null) {
                val (batch, facItem) = todayBatchItem
                val deliveredAtFactory = facItem.deliveryStatus.equals("DELIVERED", ignoreCase = true)
                val stepLabel = if (deliveredAtFactory) "Delivered at Factory" else "Dispatched"
                HairlineCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = if (deliveredAtFactory) TagMintBg.copy(alpha = 0.6f) else SubtleSurface,
                    borderColor = if (deliveredAtFactory) EmeraldPrimary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (deliveredAtFactory) Icons.Outlined.CheckCircle else Icons.Outlined.LocalShipping,
                                    contentDescription = null,
                                    tint = if (deliveredAtFactory) EmeraldDarkText else UrgentOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${batch.session} Tiffin · ${facItem.factoryName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            StatusChip(stepLabel)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SoftTag("1. Meal Prepared ✓", TagMintBg, TagMintFg)
                            SoftTag("2. Dispatched ✓", TagMintBg, TagMintFg)
                            SoftTag(
                                text = if (deliveredAtFactory) "3. At Factory ✓" else "3. En Route",
                                backgroundColor = if (deliveredAtFactory) TagMintBg else UrgentOrangeSoft,
                                contentColor = if (deliveredAtFactory) TagMintFg else UrgentOrange
                            )
                        }
                        Text(
                            text = if (deliveredAtFactory) {
                                "Batch ${batch.batchCode} · ${facItem.collectionPoint.ifBlank { "Main Gate" }} par pahunch gaya (${com.example.util.DispatchUtils.formatDateTime(facItem.deliveredAtMillis)})."
                            } else {
                                "Batch ${batch.batchCode} partner ke saath factory ke liye nikal chuka hai."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Note: Factory Delivered का अर्थ है टिफ़िन फ़ैक्टरी कलेक्शन पॉइंट पर पहुँच गए हैं, व्यक्तिगत कलेक्शन अलग है।",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkTertiary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Available Plans", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "See all",
                    color = EmeraldDarkText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onOpenRoute(CustomerRoute.SUBSCRIPTIONS) }
                )
            }

            if (activePlans.isEmpty()) {
                CustomerEmptyState(
                    Icons.Outlined.RestaurantMenu,
                    "No published plans right now",
                    "Only Admin-enabled plans from Firestore appear here. Pull updates automatically once published."
                )
            } else {
                activePlans.take(3).forEach { plan ->
                    HairlineCard(modifier = Modifier.fillMaxWidth(), onClick = { onSelectPlan(plan) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(EmeraldSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                PlanPhotoImage(
                                    photoValue = plan.photoUrl,
                                    contentDescription = plan.name
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VegBadge()
                                    Text(plan.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    "${plan.durationDays} days · ${plan.shift}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedEmeraldPill(text = "₹${plan.price.toInt()}", onClick = { onSelectPlan(plan) })
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CustomerMenuFirestoreScreen(
    menuItems: List<DailyMenuItem>,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Weekly Menu", showBack = true, onBackClick = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (menuItems.isEmpty()) {
                CustomerEmptyState(
                    Icons.Outlined.MenuBook,
                    "Menu not published yet",
                    "Daily Morning & Evening meal items configured by Admin will display here."
                )
            } else {
                menuItems.sortedBy { it.sortOrder }.forEach { item ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SoftTag(item.dayLabel.ifBlank { "Today" }, TagMintBg, TagMintFg)
                                Text(item.planCategory, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            }
                            if (item.lunchItems.isNotBlank()) {
                                Text("LUNCH: ${item.lunchItems}", style = MaterialTheme.typography.bodyMedium)
                            }
                            if (item.dinnerItems.isNotBlank()) {
                                Text("DINNER: ${item.dinnerItems}", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerMoreMenuScreen(
    profile: UserProfile?,
    email: String,
    config: CustomerFeatureConfig,
    unreadCount: Int,
    onOpenRoute: (CustomerRoute) -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Customer Menu")
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HairlineCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenRoute(CustomerRoute.PROFILE) }) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(DeepForest),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = profile?.displayName?.firstOrNull()?.uppercase() ?: email.firstOrNull()?.uppercase() ?: "B",
                            color = EmeraldPrimary,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile?.displayName?.ifBlank { email } ?: email, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SoftTag("Edit", TagMintBg, TagMintFg)
                }
            }

            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 14.dp)) {
                    DetailNavigationRow(Icons.Outlined.Storefront, "Home", "Dashboard & active plans", { onOpenRoute(CustomerRoute.HOME) })
                    DetailNavigationRow(Icons.Outlined.CalendarMonth, "My Subscription", "Active, Pending, Expired & Plans", { onOpenRoute(CustomerRoute.SUBSCRIPTIONS) })
                    DetailNavigationRow(Icons.Outlined.LunchDining, "Today's Tiffin", "Daily delivery status & QR/Code", { onOpenRoute(CustomerRoute.TODAY_TIFFIN) })
                    DetailNavigationRow(Icons.Outlined.History, "Delivery History", "All previous delivery records", { onOpenRoute(CustomerRoute.DELIVERY_HISTORY) })
                    DetailNavigationRow(Icons.Outlined.PersonOutline, "My Profile", "Name, phone, address, factory & gate", { onOpenRoute(CustomerRoute.PROFILE) })
                    if (config.holidaysEnabled) {
                        DetailNavigationRow(Icons.Outlined.EventBusy, "Holiday / Pause", "Request pause & view rules", { onOpenRoute(CustomerRoute.HOLIDAY) })
                    }
                    DetailNavigationRow(Icons.Outlined.ReceiptLong, "Payments", "UPI instructions, UTR & receipts", { onOpenRoute(CustomerRoute.PAYMENTS) })
                    if (config.referralsEnabled || config.walletEnabled) {
                        DetailNavigationRow(Icons.Outlined.CardGiftcard, "Referral & Rewards", "Code, wallet balance & history", { onOpenRoute(CustomerRoute.REFERRAL) })
                    }
                    if (config.reviewsEnabled) {
                        DetailNavigationRow(Icons.Outlined.RateReview, "Reviews", "Rate food & service", { onOpenRoute(CustomerRoute.REVIEWS) })
                    }
                    DetailNavigationRow(Icons.Outlined.SupportAgent, "Help & Support", "Complaints & Admin replies", { onOpenRoute(CustomerRoute.SUPPORT) })
                    DetailNavigationRow(
                        Icons.Outlined.NotificationsNone,
                        "Notifications",
                        if (unreadCount > 0) "$unreadCount unread alerts" else "Announcements & updates",
                        { onOpenRoute(CustomerRoute.NOTIFICATIONS) }
                    )
                    DetailNavigationRow(Icons.Outlined.AutoAwesome, "AI Assistant", "Ask in Hindi or English", { onOpenRoute(CustomerRoute.AI_ASSISTANT) }, showDivider = false)
                }
            }

            com.example.util.ThemeModeToggleCard()

            SolidEmeraldButton(
                text = "Logout",
                icon = Icons.AutoMirrored.Outlined.Logout,
                containerColor = ErrorRed,
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().testTag("customer_logout_button")
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CustomerMandatoryReferralGate(
    email: String,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onApplyReferral: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var referralInput by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HairlineCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = EmeraldPrimary.copy(alpha = 0.5f)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CardGiftcard,
                        contentDescription = "Referral Code Required",
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                    Column {
                        Text(
                            text = "Referral Code Required",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = "Aage badhne aur app features use karne ke liye referral code dalna zaroori (mandatory) hai.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CustomerFeedbackBanner(banner, onDismissBanner)
                OutlinedTextField(
                    value = referralInput,
                    onValueChange = { referralInput = it.uppercase() },
                    label = { Text("Enter Referral Code *") },
                    placeholder = { Text("e.g., BT1234") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mandatory_referral_input")
                )
                SolidEmeraldButton(
                    text = if (isBusy) "Verifying..." else "Verify & Continue",
                    icon = Icons.Outlined.CheckCircle,
                    enabled = !isBusy && referralInput.trim().length >= 4,
                    onClick = { onApplyReferral(referralInput.trim()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mandatory_referral_submit")
                )
                OutlinedEmeraldPill(
                    text = "Sign Out",
                    icon = Icons.AutoMirrored.Outlined.Logout,
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mandatory_referral_logout")
                )
            }
        }
    }
}
