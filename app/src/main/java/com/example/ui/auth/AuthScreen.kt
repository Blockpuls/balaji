package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.Repository
import com.example.ui.components.*
import com.example.ui.theme.*
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun AuthScreen(onLoginSuccess: (String, String, String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))

        // Clean top brand row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SoftTag(
                text = "Bagru Industrial Area",
                backgroundColor = TagMintBg,
                contentColor = TagMintFg,
                icon = Icons.Outlined.LocationOn
            )
            VegBadge(size = 18.dp)
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Hero identity mark
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(DeepForest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.LunchDining,
                contentDescription = "Balaji Tiffin",
                tint = EmeraldPrimary,
                modifier = Modifier.size(42.dp)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Balaji Tiffin",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "बालाजी टिफिन · Pure Veg Central Kitchen",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Signature 5-column trust strip matching reference photo
        IconMetricStrip(
            items = listOf(
                MetricItem(Icons.Outlined.StarOutline, "4.8", "Quality"),
                MetricItem(Icons.Outlined.Restaurant, "L / D", "Fresh"),
                MetricItem(Icons.Outlined.VerifiedUser, "Safety", "Hygienic"),
                MetricItem(Icons.Outlined.Groups, "1000+", "Members"),
                MetricItem(Icons.Outlined.FavoriteBorder, "Pure", "Veg")
            )
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Role ecosystem card styled with crisp hairline borders
        HairlineCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "One App · Three Portals",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Sign in with Google to automatically open your authorized portal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                AuthRoleRow(
                    icon = Icons.Outlined.RestaurantMenu,
                    title = "Customer Portal",
                    subtitle = "Plans, weekly menu, UPI & referrals",
                    badgeText = "Meals",
                    badgeBg = TagMintBg,
                    badgeFg = TagMintFg
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                AuthRoleRow(
                    icon = Icons.Outlined.DeliveryDining,
                    title = "Delivery Partner",
                    subtitle = "Route queue, 6-digit OTP & bonus",
                    badgeText = "Partner",
                    badgeBg = TagLavenderBg,
                    badgeFg = TagLavenderFg
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                AuthRoleRow(
                    icon = Icons.Outlined.AdminPanelSettings,
                    title = "Super Admin ERP",
                    subtitle = "Kitchen, approvals, roles & rates",
                    badgeText = "ERP",
                    badgeBg = TagBerryBg,
                    badgeFg = TagBerryFg
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        ForestPromoBanner(
            title = "Refer & earn on every plan renewal",
            actionText = "Customers & Partners both earn rewards",
            onActionClick = {}
        )

        Spacer(modifier = Modifier.height(24.dp))

        if (isLoading) {
            CircularProgressIndicator(
                color = EmeraldPrimary,
                modifier = Modifier.testTag("loading_spinner")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Verifying your account...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            SolidEmeraldButton(
                text = "Sign in with Google",
                icon = Icons.Outlined.AccountCircle,
                height = 54.dp,
                onClick = {
                    scope.launch {
                        isLoading = true
                        errorMessage = null
                        try {
                            val activity = context.findActivity()
                                ?: throw IllegalStateException("Context is not an Activity")
                            val credentialManager = CredentialManager.create(context)
                            val webClientId = context.getString(R.string.default_web_client_id)

                            val googleIdOption = GetSignInWithGoogleOption.Builder(webClientId)
                                .build()

                            val request = GetCredentialRequest.Builder()
                                .addCredentialOption(googleIdOption)
                                .build()

                            val result = credentialManager.getCredential(activity, request)
                            val credential = result.credential

                            if (credential is androidx.credentials.CustomCredential &&
                                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                            ) {
                                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                                val googleToken = googleIdTokenCredential.idToken
                                val firebaseCredential = GoogleAuthProvider.getCredential(googleToken, null)

                                val authResult = Firebase.auth.signInWithCredential(firebaseCredential).await()
                                val firebaseUser = authResult.user
                                if (firebaseUser != null) {
                                    val profile = Repository.fetchOrCreateUserProfile(
                                        context,
                                        firebaseUser.uid,
                                        firebaseUser.email.orEmpty(),
                                        firebaseUser.displayName.orEmpty()
                                    )
                                    onLoginSuccess(profile.uid, profile.email, profile.role)
                                }
                            }
                        } catch (e: GetCredentialCancellationException) {
                            Log.w("AuthScreen", "Sign-in cancelled by user", e)
                            errorMessage = "Sign-in was cancelled. Please select an account to continue."
                        } catch (e: Exception) {
                            Log.e("AuthScreen", "Sign-in failed", e)
                            errorMessage = e.localizedMessage ?: "Sign-in failed."
                        } finally {
                            isLoading = false
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("google_signin_button")
            )
        }

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ErrorRedSoft)
                    .padding(12.dp)
            ) {
                Text(
                    text = errorMessage!!,
                    color = ErrorRed,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Secure Firebase Authentication · Jaipur, Rajasthan",
            style = MaterialTheme.typography.labelSmall,
            color = InkTertiary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun AuthRoleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    badgeText: String,
    badgeBg: androidx.compose.ui.graphics.Color,
    badgeFg: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SoftTag(text = badgeText, backgroundColor = badgeBg, contentColor = badgeFg)
    }
}
