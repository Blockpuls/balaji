package com.example.ui.admin

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.customer.ActionBanner
import com.example.ui.customer.CustomerEmptyState
import com.example.ui.customer.CustomerFeedbackBanner
import com.example.ui.customer.StatusChip
import com.example.ui.theme.*

@Composable
fun AdminPlansScreen(
    plans: List<SubscriptionPlan>,
    subscriptions: List<CustomerSubscription>,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onSavePlan: (SubscriptionPlan) -> Unit,
    onBack: () -> Unit
) {
    var editing by remember { mutableStateOf<SubscriptionPlan?>(null) }

    editing?.let { p ->
        var name by remember { mutableStateOf(p.name) }
        var desc by remember { mutableStateOf(p.description) }
        var mealDetails by remember { mutableStateOf(p.mealDetails) }
        var price by remember { mutableStateOf(if (p.price > 0) p.price.toInt().toString() else "") }
        var days by remember { mutableStateOf(p.durationDays.toString()) }
        var meals by remember { mutableStateOf(if (p.totalMeals > 0) p.totalMeals.toString() else "") }
        var shift by remember { mutableStateOf(p.shift) }
        var custReward by remember { mutableStateOf(if (p.customerReferralReward > 0) p.customerReferralReward.toInt().toString() else "0") }
        var partnerReward by remember { mutableStateOf(if (p.partnerReferralReward > 0) p.partnerReferralReward.toInt().toString() else "0") }
        var mCustReward by remember { mutableStateOf(if (p.morningCustomerReward > 0) p.morningCustomerReward.toInt().toString() else "0") }
        var eCustReward by remember { mutableStateOf(if (p.eveningCustomerReward > 0) p.eveningCustomerReward.toInt().toString() else "0") }
        var mPartnerReward by remember { mutableStateOf(if (p.morningPartnerReward > 0) p.morningPartnerReward.toInt().toString() else "0") }
        var ePartnerReward by remember { mutableStateOf(if (p.eveningPartnerReward > 0) p.eveningPartnerReward.toInt().toString() else "0") }
        var holidayRules by remember { mutableStateOf(p.holidayRules) }
        var active by remember { mutableStateOf(p.active) }
        var photoUrlInput by remember { mutableStateOf(p.photoUrl) }
        var localPickedPlanUri by remember { mutableStateOf<Uri?>(null) }

        val planImagePicker = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) localPickedPlanUri = uri
        }

        val previewModel: Any? = localPickedPlanUri
            ?: photoUrlInput.trim().takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }

        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (p.id.isBlank()) "Create Tiffin Plan" else "Edit Plan", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Plan Photo Upload / Preview / Change / Remove Section
                    Text("Plan Image", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(EmeraldSoft)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewModel != null) {
                            AsyncImage(
                                model = previewModel,
                                contentDescription = "Tiffin plan preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Outlined.RestaurantMenu, contentDescription = null, tint = EmeraldDarkText, modifier = Modifier.size(32.dp))
                                Text("No plan image yet", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedEmeraldPill(
                            text = if (previewModel != null) "Change Image" else "Pick Image",
                            icon = Icons.Outlined.PhotoLibrary,
                            onClick = {
                                planImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        )
                        if (previewModel != null) {
                            OutlinedEmeraldPill(
                                text = "Remove",
                                icon = Icons.Outlined.DeleteOutline,
                                accentColor = ErrorRed,
                                borderColor = ErrorRed.copy(alpha = 0.4f),
                                onClick = {
                                    localPickedPlanUri = null
                                    photoUrlInput = ""
                                }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = photoUrlInput,
                        onValueChange = { photoUrlInput = it },
                        label = { Text("Plan Image HTTPS URL (Cross-device)") },
                        placeholder = { Text("https://...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (localPickedPlanUri != null) {
                        Surface(color = StatusWarnBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Firebase Storage configured nahi hai (protected app/build.gradle.kts). Gallery image sirf is device par preview ho rahi hai — sabhi devices par dikhane ke liye HTTPS Image URL paste karein ya Firebase Storage enable karein. Local path save nahi hoga.",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusWarnFg,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }

                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Plan Name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                    OutlinedTextField(value = mealDetails, onValueChange = { mealDetails = it }, label = { Text("Meal Details") })
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = days, onValueChange = { days = it }, label = { Text("Duration Days") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = meals, onValueChange = { meals = it }, label = { Text("Total Meals (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Morning", "Evening", "Both").forEach { s ->
                            FilterChip(selected = shift == s, onClick = { shift = s }, label = { Text(s) })
                        }
                    }
                    Text("Referral Rewards (₹ per Approved Purchase/Renewal)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = custReward, onValueChange = { custReward = it }, label = { Text("Cust (Both)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = partnerReward, onValueChange = { partnerReward = it }, label = { Text("Partner (Both)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = mCustReward, onValueChange = { mCustReward = it }, label = { Text("Cust AM") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = eCustReward, onValueChange = { eCustReward = it }, label = { Text("Cust PM") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = mPartnerReward, onValueChange = { mPartnerReward = it }, label = { Text("Part AM") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = ePartnerReward, onValueChange = { ePartnerReward = it }, label = { Text("Part PM") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = holidayRules, onValueChange = { holidayRules = it }, label = { Text("Holiday / Pause Rules") })
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Active in Customer App")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                    Text("Note: Editing a plan preserves existing paid subscription snapshots.", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    // Never save a raw local device content:// URI as a permanent cross-device URL
                    val safeRemotePhotoUrl = photoUrlInput.trim().takeIf {
                        it.startsWith("http://", true) || it.startsWith("https://", true)
                    }.orEmpty()
                    onSavePlan(
                        p.copy(
                            name = name, description = desc, mealDetails = mealDetails,
                            photoUrl = safeRemotePhotoUrl,
                            price = price.toDoubleOrNull() ?: 0.0,
                            durationDays = days.toIntOrNull() ?: 30,
                            totalMeals = meals.toIntOrNull() ?: 0,
                            shift = shift,
                            customerReferralReward = custReward.toDoubleOrNull() ?: 0.0,
                            partnerReferralReward = partnerReward.toDoubleOrNull() ?: 0.0,
                            morningCustomerReward = mCustReward.toDoubleOrNull() ?: 0.0,
                            eveningCustomerReward = eCustReward.toDoubleOrNull() ?: 0.0,
                            morningPartnerReward = mPartnerReward.toDoubleOrNull() ?: 0.0,
                            eveningPartnerReward = ePartnerReward.toDoubleOrNull() ?: 0.0,
                            holidayRules = holidayRules, active = active
                        )
                    )
                    editing = null
                }) { Text("Save Plan", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Tiffin Plans", showBack = true, onBackClick = onBack, actions = {
            IconButton(onClick = { editing = SubscriptionPlan() }) { Icon(Icons.Outlined.Add, contentDescription = "Add Plan") }
        })
        CustomerFeedbackBanner(banner, onDismissBanner)
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SolidEmeraldButton("Create New Plan", icon = Icons.Outlined.Add, onClick = { editing = SubscriptionPlan() }, modifier = Modifier.fillMaxWidth())
            if (plans.isEmpty()) {
                CustomerEmptyState(Icons.Outlined.RestaurantMenu, "No plans created yet", "Plans published here sync immediately to the Customer app.")
            } else {
                plans.forEach { p ->
                    val count = subscriptions.count { it.planId == p.id && it.status == "Active" }
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(EmeraldSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (p.photoUrl.startsWith("http://", true) || p.photoUrl.startsWith("https://", true)) {
                                        AsyncImage(
                                            model = p.photoUrl,
                                            contentDescription = p.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(Icons.Outlined.RestaurantMenu, contentDescription = null, tint = EmeraldDarkText)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        StatusChip(if (p.active) "Active" else "Inactive")
                                    }
                                    Text("₹${"%.0f".format(p.price)} · ${p.durationDays} days · ${p.shift} shift · $count active subs", style = MaterialTheme.typography.bodySmall, color = EmeraldDarkText, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (p.mealDetails.isNotBlank()) Text(p.mealDetails, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedEmeraldPill("Edit Plan", icon = Icons.Outlined.Edit, onClick = { editing = p })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminSubscriptionsScreen(
    users: List<UserProfile>,
    plans: List<SubscriptionPlan>,
    subscriptions: List<CustomerSubscription>,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onCreateManual: (String, SubscriptionPlan) -> Unit,
    onUpdateSubscription: (CustomerSubscription, String, Int, Int, String) -> Unit,
    onBack: () -> Unit
) {
    var statusTab by remember { mutableStateOf(0) }
    var showCreate by remember { mutableStateOf(false) }
    var cancelTarget by remember { mutableStateOf<CustomerSubscription?>(null) }
    val statusLabels = listOf("All", "Active", "Pending", "Expired")
    val filtered = remember(subscriptions, statusTab) {
        subscriptions.filter {
            statusTab == 0 || it.status.equals(statusLabels[statusTab], true) ||
                (statusTab == 3 && it.status.equals("Cancelled", true))
        }.sortedByDescending { it.updatedAt ?: it.startDate }
    }

    if (showCreate && plans.isNotEmpty() && users.isNotEmpty()) {
        var uid by remember { mutableStateOf(users.first().uid) }
        var planId by remember { mutableStateOf(plans.first().id) }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create Manual Subscription", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = uid, onValueChange = { uid = it }, label = { Text("Customer UID") }, singleLine = true)
                    Text("Select Plan:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    plans.forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = planId == p.id, onClick = { planId = p.id })
                            Text("${p.name} (₹${"%.0f".format(p.price)})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val p = plans.firstOrNull { it.id == planId }
                    if (p != null && uid.isNotBlank()) onCreateManual(uid.trim(), p)
                    showCreate = false
                }) { Text("Activate", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }

    cancelTarget?.let { sub ->
        AdminConfirmDialog(
            title = "Cancel Subscription?",
            message = "Cancel ${sub.planName} for user ${sub.userId.take(10)}...? This is audited and synced to the Customer app.",
            confirmText = "Cancel Sub",
            isDestructive = true,
            onDismiss = { cancelTarget = null },
            onConfirm = {
                onUpdateSubscription(sub, "Cancelled", 0, 0, "Cancelled by Admin")
                cancelTarget = null
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Subscriptions", showBack = true, onBackClick = onBack)
        CustomerFeedbackBanner(banner, onDismissBanner)
        UnderlinedTabStrip(statusLabels, statusTab, { statusTab = it })
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (plans.isNotEmpty() && users.isNotEmpty()) {
                SolidEmeraldButton("Create Manual Subscription", icon = Icons.Outlined.AddCard, onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth())
            }
            if (filtered.isEmpty()) {
                CustomerEmptyState(Icons.Outlined.CardMembership, "No subscriptions found", "Customer subscriptions appear here from Firestore.")
            } else {
                filtered.forEach { sub ->
                    val name = users.firstOrNull { it.uid == sub.userId }?.displayName?.ifBlank { sub.userId.take(10) } ?: sub.userId.take(10)
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("$name · ${sub.planName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusChip(sub.status)
                            }
                            Text("Meals: ${sub.remainingMeals}/${sub.totalMeals} · End: ${sub.endDateString.ifBlank { "-" }} · Snapshot: ₹${"%.0f".format(sub.planPrice.takeIf { it > 0 } ?: sub.balanceAmount)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedEmeraldPill("+7 Days / Meals", icon = Icons.Outlined.Update, onClick = {
                                    val mealBoost = if (sub.shift == "Both") 14 else 7
                                    onUpdateSubscription(sub, "Active", 7, mealBoost, "Extended by 7 days")
                                })
                                if (sub.status != "Cancelled") {
                                    OutlinedEmeraldPill("Cancel", icon = Icons.Outlined.Cancel, accentColor = ErrorRed, borderColor = ErrorRed.copy(alpha = 0.4f), onClick = { cancelTarget = sub })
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
fun AdminPaymentsScreen(
    users: List<UserProfile>,
    payments: List<PaymentRecord>,
    isBusy: Boolean,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onApprove: (PaymentRecord) -> Unit,
    onReject: (PaymentRecord, String) -> Unit,
    onRefund: (PaymentRecord, String) -> Unit,
    onAddManual: (String, Double, String, String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var filterTab by remember { mutableStateOf(0) }
    val filters = listOf("Pending", "Approved", "Rejected", "Refunded")
    val filtered = remember(payments, filterTab) {
        payments.filter { it.status.equals(filters[filterTab], true) }.sortedByDescending { it.createdAt }
    }
    var approveTarget by remember { mutableStateOf<PaymentRecord?>(null) }
    var rejectTarget by remember { mutableStateOf<PaymentRecord?>(null) }
    var refundTarget by remember { mutableStateOf<PaymentRecord?>(null) }
    var showManual by remember { mutableStateOf(false) }

    approveTarget?.let { p ->
        AdminConfirmDialog(
            title = "Approve Payment ₹${"%.0f".format(p.amount)}?",
            message = "Atomically verify UTR ${p.utr}, generate receipt, activate ${p.planName} subscription, and log to Admin Audit Logs.",
            confirmText = "Approve",
            onDismiss = { approveTarget = null },
            onConfirm = { onApprove(p); approveTarget = null }
        )
    }

    rejectTarget?.let { p ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Reject Payment", fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Rejection Reason (required)") }) },
            confirmButton = {
                TextButton(onClick = { if (reason.trim().length >= 3) { onReject(p, reason); rejectTarget = null } }) {
                    Text("Reject", color = ErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text("Cancel") } }
        )
    }

    refundTarget?.let { p ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { refundTarget = null },
            title = { Text("Record Refund", fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Refund Reason") }) },
            confirmButton = {
                TextButton(onClick = { if (reason.trim().length >= 3) { onRefund(p, reason); refundTarget = null } }) {
                    Text("Confirm Refund", color = ErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { refundTarget = null }) { Text("Cancel") } }
        )
    }

    if (showManual) {
        var uid by remember { mutableStateOf("") }
        var amt by remember { mutableStateOf("") }
        var ref by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("Cash / offline payment") }
        AlertDialog(
            onDismissRequest = { showManual = false },
            title = { Text("Add Manual Payment", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = uid, onValueChange = { uid = it }, label = { Text("Customer UID") })
                    OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text("Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Reference / Receipt ID") })
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Admin Note") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onAddManual(uid.trim(), amt.toDoubleOrNull() ?: 0.0, ref, note)
                    showManual = false
                }) { Text("Record", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showManual = false }) { Text("Cancel") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Payments", showBack = true, onBackClick = onBack, actions = {
            IconButton(onClick = {
                val csv = AdminRepository.buildPaymentsCsv(payments)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_TEXT, csv)
                    putExtra(Intent.EXTRA_SUBJECT, "Balaji Tiffin Payments Report")
                }
                context.startActivity(Intent.createChooser(intent, "Export Payments CSV"))
            }) { Icon(Icons.Outlined.Download, contentDescription = "Export CSV") }
        })
        CustomerFeedbackBanner(banner, onDismissBanner)
        UnderlinedTabStrip(
            listOf("Pending (${payments.count { it.status == "Pending" }})", "Approved", "Rejected", "Refunded"),
            filterTab,
            { filterTab = it }
        )
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SolidEmeraldButton("Add Manual Payment", icon = Icons.Outlined.Add, onClick = { showManual = true }, modifier = Modifier.fillMaxWidth())
            if (filtered.isEmpty()) {
                CustomerEmptyState(Icons.Outlined.Payments, "No ${filters[filterTab].lowercase()} payments", "Real customer payment submissions sync here automatically.")
            } else {
                filtered.forEach { p ->
                    val email = users.firstOrNull { it.uid == p.userId }?.email ?: p.userId.take(12)
                    HairlineCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(email, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                StatusChip(p.status)
                            }
                            Text("₹${"%.2f".format(p.amount)} · ${p.planName} · UTR: ${p.utr}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            if (p.receiptNumber.isNotBlank() || p.paymentMethod.isNotBlank()) Text("Method: ${p.paymentMethod.ifBlank { p.type }}" + if (p.receiptNumber.isNotBlank()) " · Receipt: ${p.receiptNumber}" else "", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText)
                            if (p.rejectionReason.isNotBlank()) Text("Reason: ${p.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                            if (p.proofNote.isNotBlank()) Text("Proof note: ${p.proofNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (p.screenshotNote.isNotBlank()) Text("Screenshot: ${p.screenshotNote}", style = MaterialTheme.typography.labelSmall, color = StatusWarnFg)
                            if (p.status == "Pending" && !isBusy) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedEmeraldPill("Reject", accentColor = ErrorRed, borderColor = ErrorRed.copy(alpha = 0.4f), onClick = { rejectTarget = p })
                                    SolidEmeraldButton("Approve", height = 40.dp, onClick = { approveTarget = p })
                                }
                            } else if (p.status == "Approved" && p.type != "Refund" && !isBusy) {
                                OutlinedEmeraldPill("Record Refund", icon = Icons.Outlined.CurrencyExchange, accentColor = ErrorRed, borderColor = ErrorRed.copy(alpha = 0.4f), onClick = { refundTarget = p })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminDeliveriesScreen(
    deliveries: List<DeliveryOrder>,
    logs: List<VerificationLog>,
    partners: List<DeliveryPartnerProfile>,
    banner: ActionBanner?,
    onDismissBanner: () -> Unit,
    onCorrectDelivery: (DeliveryOrder, String, String, String, Boolean, String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(0) } // 0 All, 1 Morning, 2 Evening, 3 Audit Logs
    var editOrder by remember { mutableStateOf<DeliveryOrder?>(null) }

    editOrder?.let { o ->
        var partnerId by remember { mutableStateOf(o.assignedPartnerId) }
        var status by remember { mutableStateOf(o.status) }
        var holiday by remember { mutableStateOf(o.holidayApproved) }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { editOrder = null },
            title = { Text("Audited Delivery Correction", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Verification history is never deleted. This correction is permanently logged.", style = MaterialTheme.typography.labelSmall, color = UrgentOrange)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("Assigned", "Completed", "Failed").forEach { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s) })
                        }
                    }
                    partners.forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = partnerId == p.uid, onClick = { partnerId = p.uid })
                            Text(p.name.ifBlank { p.uid.take(8) }, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Holiday Approved")
                        Switch(checked = holiday, onCheckedChange = { holiday = it })
                    }
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Mandatory Audit Reason") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val pName = partners.firstOrNull { it.uid == partnerId }?.name ?: o.partnerName
                    if (reason.trim().length >= 3) {
                        onCorrectDelivery(o, partnerId, pName, status, holiday, reason)
                        editOrder = null
                    }
                }) { Text("Apply Correction", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editOrder = null }) { Text("Cancel") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Deliveries & Audit", showBack = true, onBackClick = onBack, actions = {
            IconButton(onClick = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_TEXT, AdminRepository.buildOrdersCsv(deliveries))
                }
                context.startActivity(Intent.createChooser(intent, "Export Deliveries CSV"))
            }) { Icon(Icons.Outlined.Download, contentDescription = "Export CSV") }
        })
        CustomerFeedbackBanner(banner, onDismissBanner)
        UnderlinedTabStrip(listOf("All", "Morning", "Evening", "Logs (${logs.size})"), tab, { tab = it })
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (tab == 3) {
                if (logs.isEmpty()) {
                    CustomerEmptyState(Icons.Outlined.FactCheck, "No verification logs", "Partner OTP/QR verification attempts appear here immutably.")
                } else {
                    logs.sortedByDescending { it.createdAt }.forEach { l ->
                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Order ${l.deliveryOrderId.take(8)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    SoftTag(l.result, if (l.result == "SUCCESS") TagMintBg else ErrorRedSoft, if (l.result == "SUCCESS") TagMintFg else ErrorRed)
                                }
                                Text("Partner: ${l.partnerId.take(10)} · ${l.shift} · ${l.dateString}", style = MaterialTheme.typography.bodySmall)
                                if (l.failureReason.isNotBlank()) Text(l.failureReason, style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                            }
                        }
                    }
                }
            } else {
                val list = deliveries.filter {
                    when (tab) {
                        1 -> it.shift.equals("Morning", true)
                        2 -> it.shift.equals("Evening", true)
                        else -> true
                    }
                }.sortedByDescending { it.date }
                if (list.isEmpty()) {
                    CustomerEmptyState(Icons.Outlined.LocalShipping, "No deliveries found", "Delivery orders from Firestore will appear here.")
                } else {
                    list.forEach { o ->
                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${o.customerName} (${o.shift})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    StatusChip(o.status)
                                }
                                Text("${o.factory} ${o.gate} · Partner: ${o.partnerName.ifBlank { "Unassigned" }} · ${o.dateString}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                OutlinedEmeraldPill("Reassign / Correct", icon = Icons.Outlined.Edit, onClick = { editOrder = o })
                            }
                        }
                    }
                }
            }
        }
    }
}
