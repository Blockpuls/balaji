package com.example.ui.ai

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.RoleTopBar
import com.example.ui.components.SoftTag
import com.example.ui.theme.*
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "AiAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ChatMessage(
    val sender: String,
    val text: String,
    val isError: Boolean = false,
    val retryQuery: String? = null
)

private class RoleAiRunner(
    private val role: String,
    private val businessContext: String
) {
    private val baseInstruction: String = when (role.lowercase()) {
        "admin", "super_admin" -> """
            You are Balaji Tiffin Super Admin ERP Assistant in Bagru Industrial Area, Jaipur, Rajasthan.
            Help the Super Admin concisely in simple Hindi or English (matching the user's language) with ERP operations:
            orders, active customers, pending payments, Morning/Evening delivery counts, factory-wise customers,
            holiday requests, daily collections, UPI rotation, referrals, reviews moderation, and universal codes.
            CRITICAL RULES:
            - Use ONLY the LIVE FIREBASE ERP SNAPSHOT below for all counts, rupee amounts, and pending lists.
            - Never invent, guess, or fabricate numbers not present in the snapshot.
            - If the snapshot says a value is 0 or unavailable, report that honestly.
            - Never reveal passwords, API keys, or secrets.
        """.trimIndent()
        "partner", "delivery_partner" -> """
            You are Balaji Tiffin Delivery Partner Assistant in Bagru Industrial Area, Jaipur, Rajasthan.
            Help delivery partners concisely in simple Hindi or English with Morning/Evening deliveries,
            assigned factory counts, rapid QR/code verification, IST shift windows (Morning 4 AM+, Evening 1 PM+),
            and reporting factory/delivery issues. Use ONLY the live snapshot below for counts.
            Never disclose Admin-only financials, UPI accounts, or other partners' data.
        """.trimIndent()
        else -> """
            You are Balaji Tiffin Customer Assistant in Bagru Industrial Area, Jaipur, Rajasthan.
            Answer clearly and concisely in simple Hindi or English matching the user's language.
            Help with daily menu, subscription durations (1, 3, 7, 15, 30 days) and shifts (Morning, Evening, Both),
            manual UPI/QR payment and UTR submission, booking meals for others, leave requests (Active Plan required),
            Today's Tiffin QR/OTP availability (Morning after 4:00 AM IST, Evening after 1:00 PM IST), and purchase-based referrals.
            Use ONLY the live snapshot below for this customer's own plan/order status.
            Do not disclose Admin ERP controls, internal UPI names, or other customers' data.
        """.trimIndent()
    }

    private val systemText: String = buildString {
        append(baseInstruction)
        if (businessContext.isNotBlank()) {
            append("\n\n--- LIVE AUTHORIZED FIREBASE SNAPSHOT ---\n")
            append(businessContext)
            append("\n--- END SNAPSHOT ---")
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemText) }
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    suspend fun streamReply(prompt: String, onChunk: (String) -> Unit): String {
        suspend fun execute(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            return buffer.toString()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { execute(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; trying fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; trying fallback", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) { execute(fallbackModel) }
    }
}

private fun formatUserFacingAiError(e: Exception): String {
    val raw = e.localizedMessage.orEmpty()
    val lower = raw.lowercase()
    return when {
        "app check" in lower || "403" in lower || "attestation" in lower ->
            "Firebase App Check / Permission Error ($raw). Verify karein: (1) Debug APK me AI Studio App Check debug token, (2) Release APK me Firebase Console → App Check → reCAPTCHA Enterprise site key & SHA-256 registered ho, (3) Firebase AI Logic enabled ho."
        "404" in lower || "not found" in lower ->
            "AI model endpoint unavailable ($raw). Firebase AI Logic provisioning aur internet check karein, phir Retry karein."
        "network" in lower || "unable to resolve host" in lower || "connect" in lower ->
            "Network / Firebase connection issue ($raw). Internet connection check karke Retry karein."
        e is TimeoutCancellationException || e is RequestTimeoutException ->
            "AI request timed out. Internet connection check karke Retry karein."
        "quota" in lower || "429" in lower ->
            "AI quota abhi busy hai. Thodi der baad Retry karein."
        "unauthenticated" in lower || "401" in lower ->
            "Authentication required ($raw). Logout karke Google Sign-In se dobara login karein."
        else ->
            "AI Error: ${raw.ifBlank { "Request failed. Please retry." }}"
    }
}

@Composable
fun AiAssistantScreen(
    role: String = "customer",
    showTopBar: Boolean = true,
    onBackClick: (() -> Unit)? = null,
    businessContext: String = ""
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var inputQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    val firebaseReady = remember {
        runCatching {
            val apps = FirebaseApp.getApps(com.google.firebase.FirebaseApp.getInstance().applicationContext)
            apps.isNotEmpty() && Firebase.auth.currentUser != null
        }.getOrDefault(false)
    }
    val projectIdText = remember {
        runCatching { FirebaseApp.getInstance().options.projectId.orEmpty() }.getOrDefault("")
    }

    val aiRunner = remember(role, businessContext) { RoleAiRunner(role, businessContext) }

    val greeting = remember(role, businessContext.isNotBlank()) {
        when (role.lowercase()) {
            "admin", "super_admin" ->
                if (businessContext.isNotBlank())
                    "नमस्ते Admin! मैं live Firebase ERP data से जुड़ा Balaji Tiffin AI Assistant हूँ। आज के orders, active customers, pending payments, Morning/Evening delivery, factories, holidays या collection के बारे में पूछें।"
                else
                    "नमस्ते Admin! मैं Balaji Tiffin ERP Assistant हूँ। Live Firestore data load होने के बाद मैं वास्तविक संख्या के साथ जवाब दूँगा।"
            "partner", "delivery_partner" ->
                "नमस्ते Partner! मैं Balaji Tiffin Delivery Assistant हूँ। आप Morning/Evening डिलीवरी, QR/Code वेरिफिकेशन, शिफ्ट टाइमिंग या फैक्ट्री रिक्वेस्ट के बारे में पूछ सकते हैं।"
            else ->
                "नमस्ते! मैं Balaji Tiffin Assistant हूँ। आप मुझसे आज का मेनू, प्लान प्राइस, UPI पेमेंट, रेफरल कमाई, अन्य लोगों की बुकिंग या डिलीवरी टाइमिंग के बारे में पूछ सकते हैं।"
        }
    }

    val quickPrompts = remember(role) {
        when (role.lowercase()) {
            "admin", "super_admin" -> listOf(
                "आज कितने Tiffin Orders हैं?",
                "कितने Active Customers हैं?",
                "कितने Pending Payments हैं?",
                "आज की कुल Collection कितनी है?",
                "Morning और Evening Delivery status?",
                "किस Factory में कितने Customers हैं?",
                "कितने Customers ने Holiday लिया है?"
            )
            "partner", "delivery_partner" -> listOf(
                "Morning aur Evening QR timing kya hai?",
                "Duplicate scan block kaise hota hai?",
                "Beneficiary batch quantity kaise check karein?",
                "Factory add request kaise bhejein?"
            )
            else -> listOf(
                "आज का खाना क्या है?",
                "प्लान और ड्यूरेशन कैसे चुनें?",
                "छुट्टी कैसे लगाऊं?",
                "रेफरल बोनस कैसे मिलेगा?"
            )
        }
    }

    val chatHistory = remember(role) {
        mutableStateListOf(ChatMessage("AI", greeting))
    }

    LaunchedEffect(chatHistory.size) {
        if (chatHistory.isNotEmpty()) {
            listState.animateScrollToItem(chatHistory.lastIndex)
        }
    }

    fun sendQuery(queryText: String) {
        val trimmed = queryText.trim()
        if (trimmed.isEmpty() || isLoading) return
        if (!firebaseReady) {
            chatHistory.add(ChatMessage("User", trimmed))
            chatHistory.add(
                ChatMessage(
                    sender = "AI",
                    text = "Firebase session connected nahi hai (auth user null ya FirebaseApp uninitialized). Kripya Google Sign-In se dobara login karein.",
                    isError = true,
                    retryQuery = trimmed
                )
            )
            return
        }
        inputQuery = ""
        chatHistory.add(ChatMessage("User", trimmed))
        val streamingIdx = chatHistory.size
        chatHistory.add(ChatMessage("AI", ""))
        isLoading = true

        scope.launch {
            try {
                val reply = withContext(Dispatchers.IO) {
                    aiRunner.streamReply(trimmed) { partial ->
                        scope.launch(Dispatchers.Main.immediate) {
                            if (streamingIdx in chatHistory.indices) {
                                chatHistory[streamingIdx] = ChatMessage("AI", partial)
                            }
                        }
                    }
                }
                if (streamingIdx in chatHistory.indices) {
                    if (reply.isNotBlank()) {
                        chatHistory[streamingIdx] = ChatMessage("AI", reply)
                    } else {
                        chatHistory[streamingIdx] = ChatMessage(
                            sender = "AI",
                            text = "क्षमा करें, मॉडल से खाली उत्तर प्राप्त हुआ। कृपया फिर से प्रयास करें।",
                            isError = true,
                            retryQuery = trimmed
                        )
                    }
                }
            } catch (e: CancellationException) {
                if (streamingIdx in chatHistory.indices && chatHistory[streamingIdx].text.isBlank()) {
                    chatHistory.removeAt(streamingIdx)
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI query failed for role=$role", e)
                val errorText = formatUserFacingAiError(e)
                if (streamingIdx in chatHistory.indices) {
                    chatHistory[streamingIdx] = ChatMessage(
                        sender = "AI",
                        text = errorText,
                        isError = true,
                        retryQuery = trimmed
                    )
                }
            } finally {
                isLoading = false
            }
        }
    }

    val roleLabel = when (role.lowercase()) {
        "admin", "super_admin" -> "Admin ERP"
        "partner", "delivery_partner" -> "Partner"
        else -> "Hindi + EN"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (showTopBar) {
            RoleTopBar(
                title = "Balaji Assistant",
                showBack = onBackClick != null,
                onBackClick = { onBackClick?.invoke() },
                actions = {
                    SoftTag(
                        text = if (firebaseReady) "$roleLabel · Live" else "$roleLabel · Offline",
                        backgroundColor = if (firebaseReady) TagMintBg else StatusErrorBg,
                        contentColor = if (firebaseReady) TagMintFg else StatusErrorFg,
                        icon = Icons.Outlined.AutoAwesome
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            if (role.equals("admin", true) || role.equals("super_admin", true)) {
                Surface(
                    color = if (firebaseReady) EmeraldSoft else StatusErrorBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (firebaseReady) {
                            "Authorized Admin Snapshot Connected${if (projectIdText.isNotBlank()) " ($projectIdText)" else ""} · Live Firestore metrics attached."
                        } else {
                            "Firebase session disconnected — please sign in again with an authorized Super Admin Google account."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (firebaseReady) EmeraldDarkText else StatusErrorFg,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEach { prompt ->
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(100.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(100.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { sendQuery(prompt) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldDarkText,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(chatHistory) { msg ->
                val isUser = msg.sender == "User"
                if (!isUser && msg.text.isEmpty() && isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = EmeraldPrimary
                        )
                        Text(
                            text = "Thinking...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.Top
                    ) {
                        if (!isUser) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(if (msg.isError) StatusErrorBg else DeepForest),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (msg.isError) Icons.Outlined.WarningAmber else Icons.Outlined.SupportAgent,
                                    contentDescription = null,
                                    tint = if (msg.isError) StatusErrorFg else EmeraldPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Column(
                            modifier = Modifier
                                .widthIn(max = 290.dp)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = if (isUser) 16.dp else 4.dp,
                                        topEnd = if (isUser) 4.dp else 16.dp,
                                        bottomStart = 16.dp,
                                        bottomEnd = 16.dp
                                    )
                                )
                                .background(
                                    when {
                                        isUser -> DeepForest
                                        msg.isError -> StatusErrorBg
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                )
                                .border(
                                    width = if (isUser) 0.dp else 1.dp,
                                    color = if (msg.isError) StatusErrorFg.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(
                                        topStart = if (isUser) 16.dp else 4.dp,
                                        topEnd = if (isUser) 4.dp else 16.dp,
                                        bottomStart = 16.dp,
                                        bottomEnd = 16.dp
                                    )
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = when {
                                    isUser -> PureWhite
                                    msg.isError -> StatusErrorFg
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                            if (msg.isError && !msg.retryQuery.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                TextButton(
                                    onClick = { sendQuery(msg.retryQuery) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("ai_retry_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "Retry",
                                        modifier = Modifier.size(16.dp),
                                        tint = StatusErrorFg
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Retry",
                                        color = StatusErrorFg,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputQuery,
                onValueChange = { inputQuery = it },
                placeholder = {
                    Text(
                        "Ask in Hindi or English...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkTertiary
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_input_field"),
                shape = RoundedCornerShape(100.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EmeraldPrimary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (isLoading) EmeraldPrimary.copy(alpha = 0.5f) else EmeraldPrimary)
                    .clickable(enabled = !isLoading) { sendQuery(inputQuery) }
                    .testTag("ai_send_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = PureWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
