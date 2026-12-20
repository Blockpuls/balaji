package com.example.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.TimeAndUpiUtils
import kotlinx.coroutines.delay

@Composable
fun AdminUpiManagerScreen(
    upiAccounts: List<UpiAccount>,
    adminMeta: List<UpiAccountAdminMeta>,
    payments: List<PaymentRecord>,
    isBusy: Boolean,
    onSaveUpi: (id: String, internalName: String, upiId: String, accountName: String, qrUrl: String, active: Boolean, sequence: Int) -> Unit,
    onBack: () -> Unit
) {
    var editingId by remember { mutableStateOf("") }
    var internalName by remember { mutableStateOf("") }
    var upiId by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf("") }
    var qrUrl by remember { mutableStateOf("") }
    var sequence by remember { mutableStateOf("1") }
    var active by remember { mutableStateOf(true) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val activeSlot = TimeAndUpiUtils.pickActiveUpiForTimestamp(upiAccounts, nowMillis)
    val secsLeft = TimeAndUpiUtils.secondsRemainingInRotationWindow(nowMillis)
    val mm = (secsLeft / 60).toString().padStart(2, '0')
    val ss = (secsLeft % 60).toString().padStart(2, '0')

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "UPI Rotation & Dashboard", showBack = true, onBackClick = onBack)
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HairlineCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary.copy(alpha = 0.45f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Live 10-Min Sequential Slot", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            if (activeSlot != null) "${activeSlot.accountName} (${activeSlot.upiId}) · Seq #${activeSlot.sequence}"
                            else "No active UPI accounts configured",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldDarkText,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("Next rotation in $mm:$ss · ${upiAccounts.count { it.active }} active / ${upiAccounts.size} total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (editingId.isBlank()) "Add UPI Account" else "Edit UPI Account", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = internalName, onValueChange = { internalName = it }, label = { Text("Internal Label (Admin-Only)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("UPI ID (e.g. name@okaxis) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = accountName, onValueChange = { accountName = it }, label = { Text("Public Account Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = qrUrl, onValueChange = { qrUrl = it }, label = { Text("QR Image URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = sequence, onValueChange = { sequence = it }, label = { Text("Seq #") }, singleLine = true, modifier = Modifier.width(96.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            Text("Active", modifier = Modifier.padding(start = 8.dp))
                            Switch(checked = active, onCheckedChange = { active = it })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SolidEmeraldButton(
                                text = if (editingId.isBlank()) "Add UPI" else "Update UPI",
                                enabled = !isBusy && upiId.contains("@") && accountName.isNotBlank(),
                                onClick = {
                                    onSaveUpi(editingId, internalName, upiId, accountName, qrUrl, active, sequence.toIntOrNull() ?: (upiAccounts.size + 1))
                                    editingId = ""; internalName = ""; upiId = ""; accountName = ""; qrUrl = ""; sequence = "${upiAccounts.size + 1}"; active = true
                                },
                                modifier = Modifier.weight(1f).testTag("admin_save_upi_button")
                            )
                            if (editingId.isNotBlank()) {
                                OutlinedEmeraldPill(text = "Cancel", onClick = { editingId = ""; internalName = ""; upiId = ""; accountName = ""; qrUrl = ""; active = true })
                            }
                        }
                    }
                }
            }

            items(upiAccounts.sortedBy { it.sequence }) { acc ->
                val meta = adminMeta.firstOrNull { it.id == acc.id }
                val accPayments = payments.filter { it.assignedUpiDocId == acc.id || it.assignedUpiId == acc.upiId }
                val pending = accPayments.count { it.status == "Pending" }
                val approved = accPayments.count { it.status == "Approved" }
                val approvedTotal = accPayments.filter { it.status == "Approved" }.sumOf { it.amount }
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("#${acc.sequence} ${meta?.internalName?.ifBlank { acc.accountName } ?: acc.accountName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${acc.upiId} · Public: ${acc.accountName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            SoftTag(
                                text = if (acc.active) "Active" else "Paused",
                                backgroundColor = if (acc.active) TagMintBg else StatusWarnBg,
                                contentColor = if (acc.active) TagMintFg else StatusWarnFg
                            )
                        }
                        Text("Attempts: ${accPayments.size} · Pending: $pending · Approved: $approved · Total: ₹${"%.0f".format(approvedTotal)}", style = MaterialTheme.typography.labelSmall, color = EmeraldDarkText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedEmeraldPill(text = "Edit", onClick = {
                                editingId = acc.id
                                internalName = meta?.internalName.orEmpty()
                                upiId = acc.upiId
                                accountName = acc.accountName
                                qrUrl = acc.qrImageUrl
                                sequence = acc.sequence.toString()
                                active = acc.active
                            })
                            OutlinedEmeraldPill(text = if (acc.active) "Disable" else "Enable", onClick = {
                                onSaveUpi(acc.id, meta?.internalName.orEmpty(), acc.upiId, acc.accountName, acc.qrImageUrl, !acc.active, acc.sequence)
                            })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminUniversalCodesScreen(
    codes: List<UniversalCode>,
    users: List<UserProfile>,
    factories: List<Factory>,
    isBusy: Boolean,
    onCreateCode: (code: String, ownerUid: String, ownerName: String, factoryIds: List<String>, maxUses: Int, expiryDays: Int, note: String) -> Unit,
    onUpdateStatus: (codeId: String, active: Boolean, revoked: Boolean) -> Unit,
    onBack: () -> Unit
) {
    var codeText by remember { mutableStateOf("") }
    var ownerUid by remember { mutableStateOf("") }
    var maxUses by remember { mutableStateOf("5") }
    var expiryDays by remember { mutableStateOf("30") }
    var note by remember { mutableStateOf("") }
    val selectedFactories = remember { mutableStateListOf<String>() }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(title = "Universal Codes", showBack = true, onBackClick = onBack)
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Create Cross-Factory Universal Code", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = codeText, onValueChange = { codeText = it.uppercase() }, label = { Text("Code (e.g. UNI-BAGRU1) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Text("Assign Owner (Customer)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            users.filter { it.role == "customer" }.take(20).forEach { u ->
                                FilterChip(
                                    selected = ownerUid == u.uid,
                                    onClick = { ownerUid = u.uid },
                                    label = { Text(u.displayName.ifBlank { u.email.take(14) }) }
                                )
                            }
                        }
                        Text("Allowed Factories (empty = all)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            factories.forEach { f ->
                                val sel = selectedFactories.contains(f.id)
                                FilterChip(
                                    selected = sel,
                                    onClick = { if (sel) selectedFactories.remove(f.id) else selectedFactories.add(f.id) },
                                    label = { Text(f.name) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = maxUses, onValueChange = { maxUses = it }, label = { Text("Max Uses") }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            OutlinedTextField(value = expiryDays, onValueChange = { expiryDays = it }, label = { Text("Expiry Days") }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        }
                        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Approval Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        SolidEmeraldButton(
                            text = "Issue Universal Code",
                            enabled = !isBusy && codeText.trim().length >= 4,
                            onClick = {
                                val owner = users.firstOrNull { it.uid == ownerUid }
                                onCreateCode(
                                    codeText, ownerUid, owner?.displayName.orEmpty(),
                                    selectedFactories.toList(),
                                    maxUses.toIntOrNull() ?: 5,
                                    expiryDays.toIntOrNull() ?: 30,
                                    note
                                )
                                codeText = ""; note = ""; selectedFactories.clear()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            items(codes.sortedByDescending { it.createdAt }) { c ->
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(c.code, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            SoftTag(
                                text = when {
                                    c.revoked -> "Revoked"
                                    !c.active -> "Paused"
                                    else -> "Active"
                                },
                                backgroundColor = if (c.active && !c.revoked) TagMintBg else StatusErrorBg,
                                contentColor = if (c.active && !c.revoked) TagMintFg else StatusErrorFg
                            )
                        }
                        Text("Owner: ${c.ownerName.ifBlank { "Unassigned" }} · Used ${c.usedCount}/${c.maxUses}", style = MaterialTheme.typography.bodySmall)
                        if (c.note.isNotBlank()) Text(c.note, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!c.revoked) {
                                OutlinedEmeraldPill(text = if (c.active) "Pause" else "Activate", onClick = { onUpdateStatus(c.id, !c.active, false) })
                                OutlinedEmeraldPill(text = "Revoke", accentColor = StatusErrorFg, onClick = { onUpdateStatus(c.id, false, true) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminNotificationsScreen(
    adminUid: String,
    notifications: List<AppNotification>,
    onMarkRead: (AppNotification) -> Unit,
    onMarkAllRead: (Set<String>) -> Unit,
    onBack: () -> Unit
) {
    var filterMode by remember { mutableStateOf(0) } // 0 = All, 1 = Unread, 2 = Read
    val locallyRead = remember { mutableStateListOf<String>() }
    val filtered = remember(notifications, filterMode, locallyRead.size) {
        notifications.sortedByDescending { it.createdAt }.filter { n ->
            val read = n.isRead || locallyRead.contains(n.id)
            when (filterMode) {
                1 -> !read
                2 -> read
                else -> true
            }
        }
    }
    val unreadCount = notifications.count { !it.isRead && !locallyRead.contains(it.id) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        RoleTopBar(
            title = "Notifications ($unreadCount)",
            showBack = true,
            onBackClick = onBack,
            actions = {
                TextButton(onClick = {
                    val already = locallyRead.toSet()
                    onMarkAllRead(already)
                    notifications.forEach { if (!locallyRead.contains(it.id)) locallyRead.add(it.id) }
                }) {
                    Text("Mark All Read", fontWeight = FontWeight.Bold, color = EmeraldDarkText)
                }
            }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Unread", "Read").forEachIndexed { idx, label ->
                FilterChip(selected = filterMode == idx, onClick = { filterMode = idx }, label = { Text(label) })
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered) { n ->
                val isRead = n.isRead || locallyRead.contains(n.id)
                HairlineCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (isRead) MaterialTheme.colorScheme.outline else EmeraldPrimary
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            SoftTag(
                                text = if (isRead) "Read" else "Unread",
                                backgroundColor = if (isRead) MaterialTheme.colorScheme.surfaceVariant else TagMintBg,
                                contentColor = if (isRead) InkTertiary else TagMintFg
                            )
                        }
                        Text(n.body, style = MaterialTheme.typography.bodySmall)
                        if (!isRead) {
                            TextButton(
                                onClick = {
                                    if (!locallyRead.contains(n.id)) locallyRead.add(n.id)
                                    onMarkRead(n)
                                },
                                contentPadding = PaddingValues(0.dp)
                            ) { Text("Mark as Read", color = EmeraldDarkText, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminOfficialReviewDialog(
    onDismiss: () -> Unit,
    onPublish: (category: String, rating: Int, comment: String) -> Unit
) {
    var category by remember { mutableStateOf("Food") }
    var rating by remember { mutableStateOf(5) }
    var comment by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Official Admin Review", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Published as Balaji Tiffin (Official) — never edits customer reviews.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Food", "Service").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { star ->
                        IconButton(onClick = { rating = star }) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                contentDescription = "$star star",
                                tint = EmeraldPrimary
                            )
                        }
                    }
                }
                OutlinedTextField(value = comment, onValueChange = { comment = it }, label = { Text("Official Review Comment *") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            }
        },
        confirmButton = {
            SolidEmeraldButton(
                text = "Publish",
                enabled = comment.trim().length >= 3,
                onClick = { onPublish(category, rating, comment); onDismiss() }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
