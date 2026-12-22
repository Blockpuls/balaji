package com.example.ui.customer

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
import android.widget.Toast
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.PlanPhotoImage
import com.example.util.TimeAndUpiUtils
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
    approvedReviews: List<FoodReview> = emptyList(),
    onOpenReviews: () -> Unit = {},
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

    val visibleReviews = remember(approvedReviews) {
        approvedReviews.filter { !it.hidden && !it.removed }
    }
    val avgRating = remember(visibleReviews) {
        if (visibleReviews.isEmpty()) 0.0 else visibleReviews.map { it.rating }.average()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RoleTopBar(title = "Tiffin Plans", showBack = true, onBackClick = onBack)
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (tabIndex == 0) {
                if (plans.isEmpty()) {
                    CustomerEmptyState(
                        Icons.Outlined.RestaurantMenu,
                        "No published plans yet",
                        "Plans enabled by Admin will appear here automatically."
                    )
                } else {
                    plans.forEach { plan ->
                        val shiftsPerDay = when {
                            plan.morningAvailable && plan.eveningAvailable && plan.shift.equals("Both", true) -> 2
                            else -> 1
                        }
                        val deliveries30 = 30 * shiftsPerDay
                        val perDayPrice = TimeAndUpiUtils.calculateMonthlyDayWisePrice(plan.price, 1)
                        val shiftLabel = when {
                            plan.shift.equals("Morning", true) -> "Morning Only"
                            plan.shift.equals("Evening", true) -> "Evening Only"
                            else -> "Morning / Evening / Both"
                        }
                        val mealBullets = remember(plan.mealDetails, plan.description) {
                            val raw = listOf(plan.mealDetails, plan.description)
                                .joinToString("\n")
                            raw.split("\n", ",", "•", "+")
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                                .distinct()
                                .take(6)
                        }

                        // Reference Image Card Design (1005914446 & 1005914447)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // Large full-width hero food photo with bottom-left review pill
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp)
                                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                                        .background(EmeraldSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PlanPhotoImage(
                                        photoValue = plan.photoUrl,
                                        contentDescription = plan.name,
                                        showPlaceholderLabel = true
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                        shape = RoundedCornerShape(20.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(12.dp)
                                            .clickable { onOpenReviews() }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Star,
                                                contentDescription = null,
                                                tint = Color(0xFFD99B00),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = if (visibleReviews.isNotEmpty())
                                                    "${"%.1f".format(avgRating)} (${visibleReviews.size} reviews)"
                                                else "Pure Veg · Fresh",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    if (plan.badge.isNotBlank()) {
                                        Surface(
                                            color = EmeraldPrimary,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(12.dp)
                                        ) {
                                            Text(
                                                text = plan.badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Plan Name & 30-Day Price Row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            VegBadge()
                                            Text(
                                                text = plan.name,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = TimeAndUpiUtils.formatInr(plan.price),
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = DeepForest
                                            )
                                            Text(
                                                text = "30 Days",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldDarkText
                                            )
                                        }
                                    }

                                    // Subtitle: Days · Deliveries · Daily Rate · Shift
                                    Text(
                                        text = "30 Days · $deliveries30 Deliveries · $shiftLabel · ${TimeAndUpiUtils.formatInr(perDayPrice)}/day",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                                    // Checkmark Meal Details List
                                    if (mealBullets.isNotEmpty()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            mealBullets.forEach { item ->
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.CheckCircle,
                                                        contentDescription = null,
                                                        tint = EmeraldPrimary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = item,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    // Reviews & Photos Button (warm tinted pill matching Reference Image)
                                    Surface(
                                        color = Color(0xFFF6EED9),
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD5BF83)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onOpenReviews() }
                                            .testTag("plan_reviews_${plan.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Star,
                                                contentDescription = null,
                                                tint = Color(0xFFC58B00),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Reviews & Photos",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF5D4600)
                                            )
                                        }
                                    }

                                    // Primary Solid Green Choose Button
                                    SolidEmeraldButton(
                                        text = "Choose (${TimeAndUpiUtils.formatInr(plan.price)} / 30d)",
                                        height = 50.dp,
                                        onClick = { onSelectPlanToPay(plan) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("select_plan_${plan.id}")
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
    onViewPlans: () -> Unit = {},
    userId: String = "",
    profile: UserProfile? = null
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
                val effectiveUid = userId.ifBlank { profile?.uid.orEmpty() }
                if (activeSub != null && effectiveUid.isNotBlank()) {
                    val todayIst = remember { com.example.util.TimeAndUpiUtils.todayIstDateString() }
                    val clipboard = LocalClipboardManager.current
                    val ctx = LocalContext.current
                    val planShifts = remember(activeSub.shift) {
                        when {
                            activeSub.shift.equals("Morning", ignoreCase = true) -> listOf("Morning")
                            activeSub.shift.equals("Evening", ignoreCase = true) -> listOf("Evening")
                            else -> listOf("Morning", "Evening")
                        }
                    }
                    planShifts.forEach { shift ->
                        val otp = remember(effectiveUid, todayIst, shift) {
                            com.example.util.OfflineCodeVerifier.generateCustomerDailyOtp(effectiveUid, todayIst, shift)
                        }
                        val qrToken = remember(effectiveUid, todayIst, shift) {
                            com.example.util.OfflineCodeVerifier.generateCustomerSignedToken(effectiveUid, todayIst, shift)
                        }
                        HairlineCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = EmeraldPrimary.copy(alpha = 0.45f)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("$shift Delivery Code", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    SoftTag("ACTIVE PLAN", TagMintBg, TagMintFg)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Delivery Verify Code (QR / Manual)", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                        Text(
                                            text = qrToken,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = DeepForest
                                        )
                                        Text(
                                            text = "6-Digit OTP: $otp",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EmeraldDarkText,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        OutlinedEmeraldPill(
                                            text = "Copy Code",
                                            icon = Icons.Outlined.ContentCopy,
                                            onClick = {
                                                clipboard.setText(AnnotatedString(qrToken))
                                                Toast.makeText(ctx, "Delivery code copied: $qrToken", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.testTag("copy_delivery_code_$shift")
                                        )
                                        Text(
                                            text = "Delivery Partner ko yeh code ya QR dikhayein — offline bhi verify hoga.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    DeliveryQrCodeView(code = qrToken)
                                }
                            }
                        }
                    }
                } else if (activeSub == null) {
                    CustomerEmptyState(
                        Icons.Outlined.Lock,
                        "Active Plan Required",
                        "Delivery code aur QR keval Active Tiffin Plan wale customers ke liye generate hota hai. Kripya pehle apna plan activate karein."
                    )
                } else {
                    CustomerEmptyState(
                        Icons.Outlined.LunchDining,
                        "No delivery scheduled yet",
                        "Today's Morning/Evening delivery assignments will sync here automatically."
                    )
                }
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
                                if (activeSub == null) {
                                    SoftTag(
                                        text = "Active Plan Required — Code Hidden",
                                        backgroundColor = StatusWarnBg,
                                        contentColor = StatusWarnFg
                                    )
                                } else {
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
                    SolidEmeraldButton(
                        text = if (isBusy) "Submitting..." else "Submit UTR for Verification",
                        enabled = !isBusy,
                        height = 50.dp,
                        onClick = {
                            onSubmitPayment(
                                selectedPlan,
                                amountInput,
                                utrInput,
                                ""
                            ) {
                                utrInput = ""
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
