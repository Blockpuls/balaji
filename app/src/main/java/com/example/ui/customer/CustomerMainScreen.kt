package com.example.ui.customer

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
fun CustomerMainScreen(userId: String, email: String, onSignOut: () -> Unit) {
    var selectedTab by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var utrInput by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("2500") }
    var paymentMessage by remember { mutableStateOf<String?>(null) }
    var referralCode by remember { mutableStateOf("BALAJI-CUSTOMER") }

    LaunchedEffect(userId) {
        try {
            val profile = Repository.fetchOrCreateUserProfile(context, userId, email, "")
            referralCode = profile.referralCode.ifEmpty { "BALAJI-${userId.take(6).uppercase()}" }
        } catch (e: Exception) {
            // fallback
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("🍛 Balaji Tiffin — Customer Portal") },
                actions = {
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.Default.ExitToApp, contentDescription = "Sign Out")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                    label = { Text("Home") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Restaurant, contentDescription = "Tiffin") },
                    label = { Text("Tiffin") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Payment, contentDescription = "Payments") },
                    label = { Text("Pay") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Share, contentDescription = "Referral") },
                    label = { Text("Referral") }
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
                    icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                    label = { Text("Profile") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (selectedTab) {
                0 -> CustomerHomeScreen()
                1 -> CustomerTiffinScreen()
                2 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("💳 Manual UPI Payment & UTR Submission", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Scan UPI QR or pay to: balajitiffin@upi", fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("After paying, enter UTR transaction reference below for Admin verification.")
                        }
                    }
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Amount (₹)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = utrInput,
                        onValueChange = { utrInput = it },
                        label = { Text("UTR / Transaction Reference Number") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Button(
                        onClick = {
                            if (utrInput.isBlank()) return@Button
                            scope.launch {
                                try {
                                    Repository.createPayment(context, userId, amountInput.toDoubleOrNull() ?: 2500.0, utrInput)
                                    paymentMessage = "UTR submitted successfully! Waiting for Admin approval."
                                    utrInput = ""
                                } catch (e: Exception) {
                                    paymentMessage = "Failed: ${e.localizedMessage}"
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Submit Payment UTR")
                    }
                    if (paymentMessage != null) {
                        Text(paymentMessage!!, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
                3 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("🎁 Customer Referral & Earning Rewards", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text("Your Unique Referral Code", style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = referralCode, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("💡 Share this code with friends, colleagues, or other customers. Earn commission on EVERY plan renewal automatically!")
                        }
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("📊 Referral Earnings Summary", fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Total Referred Users: 3")
                            Text("Total Renewals Credited: 5")
                            Text("Total Commission Earned: ₹40 (₹8 / renewal)", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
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
                    Text("👤 Customer Profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Email: $email", style = MaterialTheme.typography.bodyLarge)
                            Text("UID: $userId", style = MaterialTheme.typography.bodySmall)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Role: Customer", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("Factory: Bagru Industrial Area, Gate 1")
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

@Composable
fun CustomerHomeScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("🌟 Welcome to Balaji Tiffin!", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Active Subscription: 30-Day Pure Veg Thali Plan")
                Text("Remaining Meals: 24 / 30")
                Text("Next Delivery: Today, Evening Shift (7:00 PM)")
            }
        }

        Text("📋 Today's Special Menu (Bagru Kitchen)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("• Shahi Paneer / Dal Makhani", fontWeight = FontWeight.SemiBold)
                Text("• Butter Tawa Roti (4 pcs)")
                Text("• Basmati Jeera Rice")
                Text("• Fresh Salad & Raita")
            }
        }

        Text("🚀 Quick Actions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(onClick = { }, modifier = Modifier.weight(1f)) {
                Text("Renew Plan")
            }
            OutlinedButton(onClick = { }, modifier = Modifier.weight(1f)) {
                Text("Apply Leave")
            }
        }
    }
}

@Composable
fun CustomerTiffinScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("🥗 Subscription & Tiffin Calendar", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Plan: 30-Day Monthly Thali (Both Shifts)", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Status: Active & Delivered Daily")
                Text("Delivered so far: 6 meals")
                Text("Remaining: 24 meals")
            }
        }
    }
}
