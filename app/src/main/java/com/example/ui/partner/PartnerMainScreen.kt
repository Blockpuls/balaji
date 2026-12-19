package com.example.ui.partner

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartnerMainScreen(userId: String, email: String, onSignOut: () -> Unit) {
    var selectedTab by remember { mutableStateOf(0) }
    var otpInput by remember { mutableStateOf("") }
    var verificationStatus by remember { mutableStateOf<String?>(null) }
    var partnerReferralCode by remember { mutableStateOf("BALAJI-PARTNER") }
    val context = LocalContext.current

    LaunchedEffect(userId) {
        try {
            val profile = Repository.fetchOrCreateUserProfile(context, userId, email, "")
            partnerReferralCode = profile.referralCode.ifEmpty { "BALAJI-P-${userId.take(6).uppercase()}" }
        } catch (e: Exception) {
            // fallback
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("🛵 Balaji Partner — Delivery & Referrals") },
                actions = {
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.Default.ExitToApp, contentDescription = "Sign Out")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                    label = { Text("Queue") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.CheckCircle, contentDescription = "Verify") },
                    label = { Text("Verify") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Share, contentDescription = "Referral") },
                    label = { Text("Referral") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Earnings") },
                    label = { Text("Earnings") }
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                    label = { Text("Profile") }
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
                    Text("📦 Today's Assigned Deliveries", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Customer: Rajesh Sharma", fontWeight = FontWeight.Bold)
                            Text("Factory: Bagru Industrial Area • Gate 2")
                            Text("Shift: Morning Thali Delivery")
                            Text("Status: Assigned", color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Expected OTP: 123456", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Customer: Amit Verma", fontWeight = FontWeight.Bold)
                            Text("Factory: Bagru Industrial Area • Gate 4")
                            Text("Shift: Morning Thali Delivery")
                            Text("Status: Assigned", color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Expected OTP: 654321", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                1 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("🔑 6-Digit Delivery OTP Verification", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Enter customer's 6-digit verification code to complete delivery and credit earnings.")
                    OutlinedTextField(
                        value = otpInput,
                        onValueChange = { otpInput = it },
                        label = { Text("Enter 6-Digit OTP") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Button(
                        onClick = {
                            if (otpInput == "123456" || otpInput == "654321") {
                                verificationStatus = "✅ Delivery Verified & Completed Successfully! ₹15 credited."
                                otpInput = ""
                            } else {
                                verificationStatus = "❌ Invalid or Expired OTP. Please check with customer."
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Verify & Complete Delivery")
                    }
                    if (verificationStatus != null) {
                        Text(verificationStatus!!, fontWeight = FontWeight.Bold)
                    }
                }
                2 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("🚀 Delivery Partner Referral Program", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text("Your Partner Referral Code", style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = partnerReferralCode, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("💡 Refer customers during deliveries! Earn commission on EVERY customer plan renewal added to your referral earnings.")
                        }
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("📊 Partner Referral Earnings", fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Referred Customers: 5")
                            Text("Total Renewals Credited: 12")
                            Text("Referral Bonus Earned: ₹96 (₹8 / renewal)", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                3 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Text("💰 Partner Earnings & Payouts", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text("Today Deliveries: 12", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("Per Delivery Rate: ₹15")
                            Text("Delivery Earnings: ₹180")
                            Text("Referral Bonus: ₹96")
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Total Payout: ₹276", color = MaterialTheme.colorScheme.primary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                4 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("👤 Delivery Partner Profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Email: $email")
                            Text("Partner UID: $userId")
                            Text("Role: Delivery Partner", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                            Text("Assigned Zone: Bagru Industrial Area")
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
