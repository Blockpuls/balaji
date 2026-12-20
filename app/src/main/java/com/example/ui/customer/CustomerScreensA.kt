package com.example.ui.customer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlin.math.abs

@Composable
fun CustomerFeedbackBanner(banner: ActionBanner?, onDismiss: () -> Unit) {
    if (banner == null) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (banner.isError) ErrorRedSoft else TagMintBg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = banner.text,
            color = if (banner.isError) ErrorRed else TagMintFg,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onDismiss) {
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Dismiss",
                tint = if (banner.isError) ErrorRed else TagMintFg,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun CustomerEmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    HairlineCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = InkTertiary,
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun StatusChip(status: String) {
    val (bg, fg) = when (status.lowercase()) {
        "active", "approved", "verified", "completed", "resolved", "credited" -> TagMintBg to TagMintFg
        "rejected", "failed", "expired", "debit" -> ErrorRedSoft to ErrorRed
        "in progress", "picked up", "out for delivery", "accepted" -> TagLavenderBg to TagLavenderFg
        else -> UrgentOrangeSoft to UrgentOrange
    }
    SoftTag(text = status.ifBlank { "Pending" }, backgroundColor = bg, contentColor = fg)
}

/** Deterministic read-only visual matrix representing the customer's server-assigned verification code */
@Composable
fun DeliveryQrCodeView(code: String, modifier: Modifier = Modifier) {
    val seed = remember(code) { code.ifBlank { "000000" } }
    Box(
        modifier = modifier
            .size(120.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(PureWhite)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val grid = 9
            val cell = size.width / grid
            for (r in 0 until grid) {
                for (c in 0 until grid) {
                    val isCorner = (r < 3 && c < 3) || (r < 3 && c >= grid - 3) || (r >= grid - 3 && c < 3)
                    val cornerOuter = isCorner && (r % 6 == 0 || r % 6 == 2 || c % 6 == 0 || c % 6 == 2)
                    val cornerCenter = (r == 1 && c == 1) || (r == 1 && c == grid - 2) || (r == grid - 2 && c == 1)
                    val hash = abs((seed + "$r:$c").hashCode())
                    val fill = if (isCorner) (cornerOuter || cornerCenter) else (hash % 2 == 0)
                    if (fill) {
                        drawRect(
                            color = DeepForest,
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell * 0.92f, cell * 0.92f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerSubscriptionsScreen(
    plans: List<SubscriptionPlan>,
    subscriptions: List<CustomerSubscription>,
    onBack: () -> Unit,
    onSelectPlanToPay: (SubscriptionPlan) -> Unit
) {
    var tabIndex by remember { mutableStateOf(0) }
    val statusFilter = when (tabIndex) {
        1 -> "Active"
        2 -> "Pending"
        3 -> "Expired"
        4 -> "Rejected"
        else -> null
    }
    val filteredSubs = if (statusFilter == null) subscriptions else subscriptions.filter {
        it.status.equals(statusFilter, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "My Subscriptions", showBack = true, onBackClick = onBack)
        UnderlinedTabStrip(
            tabs = listOf("Plans", "Active", "Pending", "Expired", "Rejected"),
            selectedIndex = tabIndex,
            onTabSelected = { tabIndex = it }
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (tabIndex == 0) {
                ForestPromoBanner(
                    title = "Admin-Verified Subscriptions Only",
                    actionText = "Select an active plan to submit payment proof",
                    onActionClick = {}
                )
                if (plans.isEmpty()) {
                    CustomerEmptyState(
                        Icons.Outlined.RestaurantMenu,
                        "No published plans yet",
                        "Plans enabled by Admin in Firestore (tiffin_plans) will appear here automatically."
                    )
                } else {
                    plans.forEach { plan ->
                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(EmeraldSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (plan.photoUrl.startsWith("http://", true) || plan.photoUrl.startsWith("https://", true)) {
                                        AsyncImage(
                                            model = plan.photoUrl,
                                            contentDescription = plan.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Outlined.RestaurantMenu, contentDescription = null, tint = EmeraldDarkText, modifier = Modifier.size(34.dp))
                                            Text("Fresh Home-Style Tiffin", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        VegBadge()
                                        Text(
                                            text = plan.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (plan.badge.isNotBlank()) {
                                        SoftTag(plan.badge, TagMintBg, TagMintFg)
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                if (plan.description.isNotBlank()) {
                                    Text(plan.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (plan.mealDetails.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(plan.mealDetails, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${plan.durationDays} days · ${plan.shift} shift · ${plan.morningTiming}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkTertiary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "₹${plan.price.toInt()}",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    SolidEmeraldButton(
                                        text = "Select & Pay",
                                        height = 42.dp,
                                        onClick = { onSelectPlanToPay(plan) },
                                        modifier = Modifier.testTag("select_plan_${plan.id}")
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (filteredSubs.isEmpty()) {
                    CustomerEmptyState(
                        Icons.Outlined.EventNote,
                        "No $statusFilter subscriptions",
                        "Once Admin verifies your payment, your active subscription appears here."
                    )
                } else {
                    filteredSubs.forEach { sub ->
                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(sub.planName.ifBlank { "Tiffin Plan" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    StatusChip(sub.status)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Shift: ${sub.shift} · Remaining: ${sub.remainingMeals} / ${sub.totalMeals} meals · Consumed: ${sub.consumedMeals}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (sub.balanceAmount > 0 || sub.endDateString.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Balance: ₹${sub.balanceAmount.toInt()}" +
                                            if (sub.endDateString.isNotBlank()) " · Ends: ${sub.endDateString}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldDarkText,
                                        fontWeight = FontWeight.SemiBold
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

@Composable
fun CustomerTodayTiffinScreen(
    deliveries: List<DeliveryOrder>,
    activeSub: CustomerSubscription?,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    onViewPlans: () -> Unit = {}
) {
    val today = remember { CustomerRepository.todayDateString() }
    val todaysOrders = deliveries.filter {
        it.dateString == today || !it.status.equals("Completed", ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(
            title = "Today's Tiffin",
            showBack = true,
            onBackClick = onBack,
            actions = {
                IconButton(onClick = onOpenHistory) {
                    Icon(Icons.Outlined.History, contentDescription = "Delivery History")
                }
            }
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeSub != null) {
                ForestPromoBanner(
                    title = "${activeSub.planName} · ${activeSub.remainingMeals} meals left",
                    actionText = "Consumed: ${activeSub.consumedMeals} · Status: ${activeSub.status}",
                    onActionClick = onOpenHistory
                )
            } else {
                ForestPromoBanner(
                    title = "No Active Subscription",
                    actionText = CustomerRepository.NO_ACTIVE_SUBSCRIPTION_MSG,
                    onActionClick = onViewPlans
                )
                SolidEmeraldButton(
                    text = "View Tiffin Plans",
                    icon = Icons.Outlined.RestaurantMenu,
                    onClick = onViewPlans,
                    modifier = Modifier.fillMaxWidth().testTag("today_view_plans_button")
                )
            }

            if (todaysOrders.isEmpty()) {
                CustomerEmptyState(
                    Icons.Outlined.LunchDining,
                    "No delivery scheduled yet",
                    "Today's Morning/Evening delivery assignments and your 6-digit verification code will sync here automatically from Admin & Delivery Partner."
                )
            } else {
                todaysOrders.forEach { order ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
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
                                    VegBadge()
                                    Text("${order.shift} Shift", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                StatusChip(order.status)
                            }
                            if (order.mealDetails.isNotBlank()) {
                                Text(order.mealDetails, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                text = "Location: ${order.factory.ifBlank { "Assigned workplace" }} ${order.gate}".trim(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (order.partnerName.isNotBlank()) {
                                Text(
                                    text = "Partner: ${order.partnerName}" +
                                        if (order.partnerPhone.isNotBlank()) " · ${order.partnerPhone}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldDarkText,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            if (order.verificationCode.isNotBlank() && !order.status.equals("Completed", true)) {
                                val shiftOpen = com.example.util.TimeAndUpiUtils.isShiftQrOpen(order.shift)
                                val shiftEligible = order.subscriptionActive && !order.holidayApproved && !order.codeExpired
                                SoftTag(
                                    text = when {
                                        order.holidayApproved -> "Holiday Approved — QR Disabled"
                                        !order.subscriptionActive -> "Subscription Inactive"
                                        order.codeExpired -> "Code Expired"
                                        else -> com.example.util.TimeAndUpiUtils.shiftAvailabilityLabel(order.shift)
                                    },
                                    backgroundColor = if (shiftOpen && shiftEligible) TagMintBg else StatusWarnBg,
                                    contentColor = if (shiftOpen && shiftEligible) TagMintFg else StatusWarnFg
                                )
                                if (shiftOpen && shiftEligible) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                if (order.groupCode.isNotBlank()) "Shared Group Code (Qty ${order.quantity})" else "Delivery Verification Code",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = InkTertiary
                                            )
                                            Text(
                                                text = order.groupCode.ifBlank { order.verificationCode },
                                                style = MaterialTheme.typography.displaySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = DeepForest
                                            )
                                            Text(
                                                "Show code or QR only to your assigned delivery partner.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        DeliveryQrCodeView(code = order.groupCode.ifBlank { order.verificationCode })
                                    }
                                } else {
                                    Text(
                                        text = if (!shiftEligible) "This delivery code is blocked due to subscription/holiday status."
                                        else "Security rule: Morning QR/OTP opens after 4:00 AM IST, Evening after 1:00 PM IST.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else if (order.status.equals("Completed", true)) {
                                Text(
                                    text = "Delivered · Verified at ${CustomerRepository.formatShortDate(order.completedAt)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TagMintFg,
                                    fontWeight = FontWeight.SemiBold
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
fun CustomerDeliveryHistoryScreen(
    deliveries: List<DeliveryOrder>,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Delivery History", showBack = true, onBackClick = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val completedCount = deliveries.count { it.status.equals("Completed", true) }
            IconMetricStrip(
                items = listOf(
                    MetricItem(Icons.Outlined.Inventory2, "${deliveries.size}", "Total"),
                    MetricItem(Icons.Outlined.CheckCircle, "$completedCount", "Completed", EmeraldPrimary),
                    MetricItem(Icons.Outlined.Schedule, "${deliveries.size - completedCount}", "Other")
                )
            )
            if (deliveries.isEmpty()) {
                CustomerEmptyState(
                    Icons.Outlined.History,
                    "No delivery history yet",
                    "Completed and past delivery records from Firestore will be listed here."
                )
            } else {
                deliveries.forEach { order ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${order.shift} · ${order.dateString.ifBlank { CustomerRepository.formatShortDate(order.date) }}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusChip(order.status)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${order.factory} ${order.gate}".trim(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (order.partnerName.isNotBlank()) {
                                Text("Delivered by: ${order.partnerName}", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerPaymentsScreen(
    config: CustomerFeatureConfig,
    selectedPlan: SubscriptionPlan?,
    payments: List<PaymentRecord>,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onClearSelectedPlan: () -> Unit,
    onSubmitPayment: (SubscriptionPlan?, String, String, String, () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    var amountInput by remember(selectedPlan) {
        mutableStateOf(selectedPlan?.price?.toInt()?.toString() ?: "")
    }
    var utrInput by remember { mutableStateOf("") }
    var proofUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> proofUri = uri }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Payments & UPI", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Submit Payment Request", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        SoftTag("Manual UPI", TagMintBg, TagMintFg)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "UPI ID: ${config.upiId.ifBlank { "Configured by Admin" }}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = DeepForest
                            )
                            Text(
                                text = "Account: ${config.upiAccountName.ifBlank { "Balaji Tiffin" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = config.paymentInstructions.ifBlank {
                                    "Pay via any UPI app and enter the exact UTR reference. Subscription activates only after Admin verifies the payment."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (selectedPlan != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SoftTag("Plan: ${selectedPlan.name} (${selectedPlan.durationDays}d)", TagLavenderBg, TagLavenderFg)
                            Text(
                                "Change",
                                color = EmeraldDarkText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable(onClick = onClearSelectedPlan)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Amount (₹)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_amount_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = utrInput,
                        onValueChange = { utrInput = it },
                        label = { Text("UTR / Transaction Reference") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_utr_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedEmeraldPill(
                        text = if (proofUri != null) "Screenshot Attached ✓" else "Attach Payment Screenshot",
                        icon = Icons.Outlined.UploadFile,
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )

                    SolidEmeraldButton(
                        text = if (isBusy) "Submitting..." else "Submit Payment Request",
                        enabled = !isBusy,
                        height = 50.dp,
                        onClick = {
                            onSubmitPayment(
                                selectedPlan,
                                amountInput,
                                utrInput,
                                proofUri?.toString().orEmpty()
                            ) {
                                utrInput = ""
                                proofUri = null
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("submit_utr_button")
                    )
                }
            }

            Text("PAYMENT HISTORY & RECEIPTS", style = MaterialTheme.typography.labelSmall, color = InkTertiary, fontWeight = FontWeight.Bold)
            if (payments.isEmpty()) {
                CustomerEmptyState(
                    Icons.Outlined.ReceiptLong,
                    "No payment requests yet",
                    "Submitted UPI references and their Admin verification status will appear here."
                )
            } else {
                payments.forEach { pay ->
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("₹${pay.amount.toInt()} · ${pay.planName.ifBlank { "Plan Payment" }}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusChip(pay.status)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("UTR: ${pay.utr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Date: ${CustomerRepository.formatShortDate(pay.createdAt)}", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            if (pay.rejectionReason.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ErrorRedSoft)
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = "Rejection reason: ${pay.rejectionReason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ErrorRed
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
