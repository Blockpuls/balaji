package com.example.ui.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.*
import com.example.ui.theme.*

data class TiffinPlanOption(
    val id: String,
    val title: String,
    val desc: String,
    val price: Int,
    val badge: String,
    val isMintBadge: Boolean = true
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectTiffinModalSheet(
    plans: List<TiffinPlanOption>,
    selectedPlanId: String,
    onSelectPlan: (String) -> Unit,
    quantity: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onDismiss: () -> Unit,
    onProceedToCreateSubscription: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = null
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Visual hero banner mimicking reference bottom sheet photo top
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(DeepForest, EmeraldDarkText, EmeraldPrimary)
                        )
                    )
                    .padding(20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .minimumInteractiveComponentSize()
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(PureWhite.copy(alpha = 0.92f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = InkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                    SoftTag(
                        text = "Pure Veg · Home Style",
                        backgroundColor = PureWhite.copy(alpha = 0.2f),
                        contentColor = PureWhite,
                        icon = Icons.Outlined.Eco
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Fresh Balaji Thali",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                    Text(
                        text = "Cooked daily in Bagru Central Kitchen",
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.85f)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "Select tiffin",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(14.dp))

                plans.forEachIndexed { idx, plan ->
                    val isSelected = plan.id == selectedPlanId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPlan(plan.id) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        VegBadge(modifier = Modifier.padding(top = 3.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = plan.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = plan.desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            SoftTag(
                                text = plan.badge,
                                backgroundColor = if (plan.isMintBadge) TagMintBg else TagBerryBg,
                                contentColor = if (plan.isMintBadge) TagMintFg else TagBerryFg
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "₹${plan.price}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = 2.dp,
                                        color = if (isSelected) EmeraldPrimary else StrongBorder,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(EmeraldPrimary)
                                    )
                                }
                            }
                        }
                    }
                    if (idx < plans.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuantityStepperPill(
                        quantity = quantity,
                        onDecrement = onDecrement,
                        onIncrement = onIncrement
                    )
                    SolidEmeraldButton(
                        text = "Create subscription",
                        onClick = onProceedToCreateSubscription,
                        height = 50.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateSubscriptionFullSheet(
    plan: TiffinPlanOption,
    quantity: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onDismiss: () -> Unit,
    onConfirmGoToPay: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMeal by remember { mutableStateOf("Lunch") }
    var selectedDuration by remember { mutableStateOf("1 month") }
    var selectedDays by remember { mutableStateOf(setOf(0, 1, 2, 3, 4)) }
    var activePreset by remember { mutableStateOf("Weekdays") }

    val totalAmount = when (selectedDuration) {
        "7 Days" -> plan.price * 7 * quantity
        "15 Days" -> plan.price * 15 * quantity
        "1 month" -> plan.price * 28 * quantity
        "2 months" -> plan.price * 56 * quantity
        else -> plan.price * 10 * quantity
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = null
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            RoleTopBar(
                title = "Create subscription",
                showBack = true,
                onBackClick = onDismiss
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Selected Tiffin Summary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VegBadge()
                            Text(
                                text = plan.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = plan.desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        SoftTag(
                            text = plan.badge,
                            backgroundColor = if (plan.isMintBadge) TagMintBg else TagBerryBg,
                            contentColor = if (plan.isMintBadge) TagMintFg else TagBerryFg
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    QuantityStepperPill(
                        quantity = quantity,
                        onDecrement = onDecrement,
                        onIncrement = onIncrement
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                // Select meal radio row
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.RoomService,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Select meal",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        listOf("Lunch", "Dinner", "Both").forEach { meal ->
                            val isSelected = selectedMeal == meal
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { selectedMeal = meal }
                                    .padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .border(
                                            2.dp,
                                            if (isSelected) EmeraldPrimary else StrongBorder,
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(EmeraldPrimary)
                                        )
                                    }
                                }
                                Text(
                                    text = meal,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                // Select deliveries radio cards
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Select deliveries",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    SelectablePlanCard(
                        title = "7 Days",
                        priceText = "₹${plan.price * 7}",
                        selected = selectedDuration == "7 Days",
                        onClick = { selectedDuration = "7 Days" }
                    )
                    SelectablePlanCard(
                        title = "15 Days",
                        priceText = "₹${plan.price * 15}",
                        selected = selectedDuration == "15 Days",
                        onClick = { selectedDuration = "15 Days" }
                    )
                    SelectablePlanCard(
                        title = "1 month",
                        priceText = "₹${plan.price * 28}",
                        originalPrice = "₹${plan.price * 30}",
                        promoBadge = "2 FREE meals",
                        offerHint = "Referral bonus applies on every renewal",
                        selected = selectedDuration == "1 month",
                        onClick = { selectedDuration = "1 month" }
                    )
                    SelectablePlanCard(
                        title = "2 months",
                        priceText = "₹${plan.price * 56}",
                        originalPrice = "₹${plan.price * 60}",
                        promoBadge = "3 FREE meals + Cashback",
                        offerHint = "Best value for regular factory orders",
                        selected = selectedDuration == "2 months",
                        onClick = { selectedDuration = "2 months" }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                // Repeat on section matching exact reference dark circles
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Repeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Repeat on",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    DayOfWeekRepeatSelector(
                        selectedDays = selectedDays,
                        activePreset = activePreset,
                        onToggleDay = { idx ->
                            selectedDays = if (selectedDays.contains(idx)) {
                                if (selectedDays.size > 1) selectedDays - idx else selectedDays
                            } else {
                                selectedDays + idx
                            }
                            activePreset = "Custom"
                        },
                        onPresetSelected = { preset ->
                            activePreset = preset
                            selectedDays = when (preset) {
                                "Daily" -> setOf(0, 1, 2, 3, 4, 5, 6)
                                "Weekdays" -> setOf(0, 1, 2, 3, 4)
                                else -> setOf(5, 6)
                            }
                        }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                DetailNavigationRow(
                    icon = Icons.Outlined.Event,
                    label = "Starting from",
                    value = "Tomorrow",
                    onClick = {}
                )
                DetailNavigationRow(
                    icon = Icons.Outlined.ReceiptLong,
                    label = "Delivery instructions",
                    value = "Hand it to me at Factory Gate",
                    onClick = {},
                    showDivider = false
                )
            }

            // Sticky Bottom Checkout CTA
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "₹$totalAmount",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$selectedDuration · $selectedMeal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SolidEmeraldButton(
                            text = "Proceed to Pay",
                            onClick = { onConfirmGoToPay(totalAmount.toString()) },
                            height = 50.dp
                        )
                    }
                }
            }
        }
    }
}
