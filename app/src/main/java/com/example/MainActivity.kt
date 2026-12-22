package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.ai.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.data.Repository
import com.example.ui.admin.AdminMainScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.customer.CustomerMainScreen
import com.example.ui.partner.PartnerMainScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.LocalThemeController
import com.example.util.ThemeController
import com.example.util.ThemePrefs
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            var isDarkMode by remember { mutableStateOf(ThemePrefs.isDarkMode(this)) }
            val themeController = remember(isDarkMode) {
                ThemeController(
                    isDarkMode = isDarkMode,
                    onSetDarkMode = { enabled ->
                        isDarkMode = enabled
                        ThemePrefs.setDarkMode(this, enabled)
                    }
                )
            }
            CompositionLocalProvider(LocalThemeController provides themeController) {
                MyApplicationTheme(darkTheme = isDarkMode) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        MainAppRouter()
                    }
                }
            }
        }
    }
}

@Composable
fun MainAppRouter() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val currentUser = Firebase.auth.currentUser

    var currentUid by remember { mutableStateOf(currentUser?.uid) }
    var currentEmail by remember { mutableStateOf(currentUser?.email ?: "") }
    var userRole by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(currentUid) {
        if (currentUid != null) {
            isLoading = true
            try {
                val profile = Repository.fetchOrCreateUserProfile(context, currentUid!!, currentEmail, "")
                userRole = profile.role
            } catch (e: Exception) {
                userRole = "customer"
            } finally {
                isLoading = false
            }
        } else {
            isLoading = false
        }
    }

    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else if (currentUid == null) {
        AuthScreen(onLoginSuccess = { uid, email, role ->
            currentUid = uid
            currentEmail = email
            userRole = role
        })
    } else {
        val emailLower = currentEmail.trim().lowercase()
        val isVerified = currentUser?.isEmailVerified != false
        val isSuperAdmin = isVerified && Repository.SUPER_ADMIN_EMAILS.contains(emailLower)

        if (isSuperAdmin) {
            AdminMainScreen(userId = currentUid!!, email = currentEmail, onSignOut = {
                Firebase.auth.signOut()
                currentUid = null
                userRole = null
            })
        } else if (userRole == "delivery_partner") {
            PartnerMainScreen(userId = currentUid!!, email = currentEntityEmailOrNull(currentEmail), onSignOut = {
                Firebase.auth.signOut()
                currentUid = null
                userRole = null
            })
        } else {
            CustomerMainScreen(userId = currentUid!!, email = currentEmail, onSignOut = {
                Firebase.auth.signOut()
                currentUid = null
                userRole = null
            })
        }
    }
}

private fun currentEntityEmailOrNull(email: String): String = email
