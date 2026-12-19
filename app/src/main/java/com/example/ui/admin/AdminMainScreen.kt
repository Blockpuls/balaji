package com.example.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Repository
import com.example.ui.ai.AiAssistantScreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminMainScreen(userId: String, email: String, onSignOut: () -> Unit) {
    var selectedTab by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var targetUserUid by remember { mutableStateOf("") }
    var conversionMsg by remember { mutableStateOf<String?>(null) }
    var commissionInput by remember { mutableStateOf("8.0") }
    var commissionStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            val currentRate = Repository.getReferralSettings(context)
            commissionInput = currentRate.toString()
        } catch (e: Exception) {
            // fallback
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("👑 Balaji Tiffin — Super Admin ERP") },
                actions = {
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.Default.ExitToApp, contentDescription = "Sign Out")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                    label = { Text("ERP") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.People, contentDescription = "Roles") },
                    label = { Text("Convert") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Share, contentDescription = "Referrals") },
                    label = { Text("Referral") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.CheckCircle, contentDescription = "Payments") },
                    label = { Text("Approvals") }
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Default.SmartToy, contentDescription = "AI") },
                    label = { Text("AI") }
                )
                NavigationBarItem(
                    selected = selectedTab == 5,
                    onClick = { selectedTab = 5 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (selectedTab) {
                0 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("📊 Central Kitchen & Business ERP Dashboard", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Card(modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Morning Meals", style = MaterialTheme.typography.bodySmall)
                                Text("480", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Card(modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Evening Meals", style = MaterialTheme.typography.bodySmall)
                                Text("520", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Total Active Customers: 1,000", fontWeight = FontWeight.Bold)
                            Text("Active Delivery Partners: 15")
                            Text("Pending UTR Approvals: 3")
                            Text("Monthly Gross Revenue: ₹7,50,000")
                        }
                    }
                }
                1 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("🔄 Dynamic User Role Conversion System", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Convert any customer into a Delivery Partner or vice versa without losing account history.")
                    OutlinedTextField(
                        value = targetUserUid,
                        onValueChange = { targetUserUid = it },
                        label = { Text("Customer UID / Email") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Button(
                        onClick = {
                            if (targetUserUid.isBlank()) return@Button
                            scope.launch {
                                try {
                                    Repository.updateUserRole(context, targetUserUid, "delivery_partner")
                                    conversionMsg = "Successfully converted user $targetUserUid to Delivery Partner!"
                                    targetUserUid = ""
                                } catch (e: Exception) {
                                    conversionMsg = "Error: ${e.localizedMessage}"
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Convert to Delivery Partner")
                    }
                    if (conversionMsg != null) {
                        Text(conversionMsg!!, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
                2 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("🤝 Referral Program & Renewal Commission Control", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Configure Referral Commission Rate", fontWeight = FontWeight.Bold)
                            Text("Set the cash bonus credited to Customers and Delivery Partners on EVERY successful plan renewal.")
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = commissionInput,
                                onValueChange = { commissionInput = it },
                                label = { Text("Commission Amount per Renewal (₹)") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    val rate = commissionInput.toDoubleOrNull() ?: 8.0
                                    scope.launch {
                                        try {
                                            Repository.updateReferralSettings(context, rate)
                                            commissionStatus = "✅ Referral commission updated successfully to ₹$rate per renewal!"
                                        } catch (e: Exception) {
                                            commissionStatus = "❌ Failed: ${e.localizedMessage}"
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Referral Settings")
                            }
                            if (commissionStatus != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(commissionStatus!!, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                3 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("✅ UPI Payment UTR Approvals", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("User: customer@test.com", fontWeight = FontWeight.Bold)
                            Text("Amount: ₹2,500 • UTR: 4291839210")
                            Text("Status: Pending Verification", color = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { }) { Text("Approve") }
                                OutlinedButton(onClick = { }) { Text("Reject") }
                            }
                        }
                    }
                }
                4 -> AiAssistantScreen()
                5 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("⚙️ Business Settings & Admin Profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Super Admin Email: $email")
                            Text("Kitchen Location: Bagru Industrial Area, Jaipur, Rajasthan")
                            Text("Permanent Admin Access: SECURED")
                        }
                    }
                    Button(onClick = onSignOut, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                        Text("Log Out")
                    }
                }
            }
        }
    }
}
