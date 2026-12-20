package com.example.ui.ai

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.SupportAgent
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
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatMessage(val sender: String, val text: String)

@Composable
fun AiAssistantScreen(
    showTopBar: Boolean = true,
    onBackClick: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    var inputQuery by remember { mutableStateOf("") }
    val chatHistory = remember {
        mutableStateListOf(
            ChatMessage(
                "AI",
                "नमस्ते! मैं Balaji Tiffin Assistant हूँ। आप मुझसे आज का मेनू, प्लान प्राइस, रेफरल कमाई या डिलीवरी टाइमिंग के बारे में पूछ सकते हैं।"
            )
        )
    }
    var isLoading by remember { mutableStateOf(false) }

    val model = remember {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    val quickPrompts = listOf(
        "आज का खाना क्या है?",
        "मंथली प्लान कितने का है?",
        "छुट्टी कैसे लगाऊं?",
        "रेफरल बोनस कैसे मिलेगा?"
    )

    fun sendQuery(queryText: String) {
        val trimmed = queryText.trim()
        if (trimmed.isEmpty() || isLoading) return
        inputQuery = ""
        chatHistory.add(ChatMessage("User", trimmed))
        isLoading = true

        scope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    model.generateContent(
                        "You are Balaji Tiffin assistant in Bagru Industrial Area, Jaipur. Answer clearly and concisely in simple Hindi or English matching the user's query. Query: $trimmed"
                    )
                }
                val reply = response.text ?: "क्षमा करें, उत्तर प्राप्त नहीं हुआ।"
                chatHistory.add(ChatMessage("AI", reply))
            } catch (e: Exception) {
                Log.e("AiAssistant", "AI query failed", e)
                chatHistory.add(ChatMessage("AI", "Error: ${e.localizedMessage ?: "AI request failed."}"))
            } finally {
                isLoading = false
            }
        }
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
                        text = "Hindi + EN",
                        backgroundColor = TagMintBg,
                        contentColor = TagMintFg,
                        icon = Icons.Outlined.AutoAwesome
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }

        // Quick prompt pills row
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
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(chatHistory) { msg ->
                val isUser = msg.sender == "User"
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
                                .background(DeepForest),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SupportAgent,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Box(
                        modifier = Modifier
                            .widthIn(max = 280.dp)
                            .clip(
                                RoundedCornerShape(
                                    topStart = if (isUser) 16.dp else 4.dp,
                                    topEnd = if (isUser) 4.dp else 16.dp,
                                    bottomStart = 16.dp,
                                    bottomEnd = 16.dp
                                )
                            )
                            .background(if (isUser) DeepForest else MaterialTheme.colorScheme.surface)
                            .border(
                                width = if (isUser) 0.dp else 1.dp,
                                color = MaterialTheme.colorScheme.outline,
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
                            color = if (isUser) PureWhite else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            if (isLoading) {
                item {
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
                    .background(EmeraldPrimary)
                    .clickable { sendQuery(inputQuery) }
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
