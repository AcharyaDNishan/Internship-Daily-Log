package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Maroon = Color(0xFF93051B)

/**
 * Time under a chat line, in Nepal time: "14:05" for today, "5 Dec 14:05" for
 * older lines.
 */
internal fun chatTimeLabel(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val local = epochMillis + ORDER_TIMEZONE_OFFSET_MS
    val minutes = (local % DAY_MILLIS) / 60_000L
    val clock = "${(minutes / 60).toString().padStart(2, '0')}:" +
        (minutes % 60).toString().padStart(2, '0')
    val today = (getCurrentTimeMillis() + ORDER_TIMEZONE_OFFSET_MS) / DAY_MILLIS
    return if (local / DAY_MILLIS == today) clock else "${formatInvoiceDate(local)} $clock"
}

/** Read mark after the time: none for a received line, one tick for sent, two for read. */
private fun readSuffix(isMine: Boolean, readAt: Long): String = when {
    !isMine -> ""
    readAt > 0L -> "  \u2713\u2713 read"
    else -> "  \u2713 sent"
}

/** One row of the chat list, for either side of the app. */
private data class ChatListItem(
    val conversationId: String,
    val title: String,
    val subtitle: String,
    val unread: Long = 0,
)

/**
 * Chat home. A customer sees the admins they can write to. An admin sees the
 * customers who have written to them.
 */
@Composable
fun ChatHomeScreen(
    modifier: Modifier = Modifier,
    uid: String = "",
    isAdmin: Boolean = false,
    back: () -> Unit = {},
    onOpenChat: (String) -> Unit = {},
) {
    var items by remember { mutableStateOf<List<ChatListItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var busyId by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    val scope = rememberCoroutineScope()

    LaunchedEffect(uid, isAdmin, reloadKey) {
        isLoading = true
        errorMessage = null
        try {
            items = if (isAdmin) {
                listChatConversations(uid).map { chat ->
                    ChatListItem(
                        conversationId = chat.conversationId,
                        title = chat.partnerName.takeIf { it.isNotBlank() } ?: chat.partnerPhone,
                        subtitle = chat.lastMessage.ifBlank { "No messages yet." },
                        unread = chat.unread,
                    )
                }
            } else {
                listChatAdmins(uid).map { admin ->
                    ChatListItem(
                        conversationId = admin.adminId,
                        title = admin.representativeName.takeIf { it.isNotBlank() } ?: "Admin",
                        subtitle = admin.phoneNumber,
                        unread = admin.unread,
                    )
                }
            }
        } catch (e: Exception) {
            errorMessage = e.message ?: "Could not load the chat list."
        } finally {
            isLoading = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(16.dp)
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                text = if (isAdmin) "Customer Messages" else "Message an Admin",
                fontWeight = FontWeight.SemiBold,
                fontSize = 26.sp,
                modifier = Modifier.padding(5.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Back",
                    fontSize = 15.sp,
                    color = Color.Red,
                    modifier = Modifier
                        .padding(top = 10.dp, end = 5.dp)
                        .clickable(onClick = back)
                )
            }
        }
        Text(
            text = if (isAdmin) {
                "Select a customer to answer."
            } else {
                "Select an admin to start a chat."
            },
            fontSize = 14.sp,
            color = Color.Gray,
            modifier = Modifier.padding(start = 5.dp, bottom = 12.dp)
        )

        val error = errorMessage
        if (error != null) {
            Text(
                text = error,
                color = Color.Red,
                fontSize = 13.sp,
                modifier = Modifier.padding(5.dp)
            )
            Text(
                text = "Retry",
                color = Maroon,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                modifier = Modifier
                    .padding(5.dp)
                    .clickable { reloadKey++ }
            )
            Spacer(Modifier.height(8.dp))
        }

        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Maroon)
            }
        } else if (error == null && items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (isAdmin) {
                        "No customer has written to you yet."
                    } else {
                        "No admin can be messaged yet."
                    },
                    fontSize = 14.sp,
                    color = Color.Gray
                )
            }
        } else if (error == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items, key = { it.conversationId }) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = busyId == null) {
                                if (isAdmin) {
                                    onOpenChat(item.conversationId)
                                } else {
                                    scope.launch {
                                        busyId = item.conversationId
                                        try {
                                            val id = startConversation(uid, item.conversationId)
                                            onOpenChat(id)
                                        } catch (e: Exception) {
                                            errorMessage = e.message ?: "Could not open the chat."
                                        } finally {
                                            busyId = null
                                        }
                                    }
                                }
                            },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF7F2F3))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = item.subtitle,
                                    fontSize = 13.sp,
                                    color = Color.Gray,
                                    maxLines = 1
                                )
                            }
                            if (busyId == item.conversationId) {
                                CircularProgressIndicator(
                                    color = Maroon,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else if (item.unread > 0) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .background(Maroon, CircleShape)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (item.unread > 99) "99+" else item.unread.toString(),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            } else {
                                Text(
                                    text = if (isAdmin) "Open" else "Chat",
                                    color = Maroon,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * One chat. New lines appear on their own: the screen asks the server for the
 * messages every few seconds.
 */
@Composable
fun ChatScreen(
    modifier: Modifier = Modifier,
    uid: String = "",
    conversationId: String = "",
    back: () -> Unit = {},
) {
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var partnerName by remember { mutableStateOf("Chat") }
    var input by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSending by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var retryKey by remember { mutableStateOf(0) }

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(conversationId) {
        try {
            val chat = listChatConversations(uid)
                .firstOrNull { it.conversationId == conversationId }
            if (chat != null) {
                partnerName = chat.partnerName.takeIf { it.isNotBlank() } ?: chat.partnerPhone
            }
        } catch (e: Exception) {
            // The header keeps the default name; the messages below still load.
        }
    }

    // Supabase Realtime pushes each new line, so it shows without a refresh.
    // The loop below stays as a fallback for a dropped connection.
    LaunchedEffect(conversationId) {
        try {
            chatMessageFlow(conversationId).collect { line ->
                if (messages.none { it.id == line.id }) {
                    messages = messages + line
                }
            }
        } catch (e: Exception) {
            // The loop below still brings the lines in.
        }
    }

    LaunchedEffect(conversationId, retryKey) {
        isLoading = true
        while (true) {
            try {
                val fresh = listChatMessages(uid, conversationId)
                // Tell the server the other person's lines are now on screen,
                // then reload once so the ticks on my own lines are current.
                if (fresh.any { it.senderId != uid && it.readAt == 0L }) {
                    markChatRead(uid, conversationId)
                    messages = listChatMessages(uid, conversationId)
                } else {
                    messages = fresh
                }
                errorMessage = null
            } catch (e: Exception) {
                if (messages.isEmpty()) {
                    errorMessage = e.message ?: "Could not load the messages."
                }
            } finally {
                isLoading = false
            }
            delay(3000)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "< Back",
                color = Color.Red,
                fontSize = 15.sp,
                modifier = Modifier.clickable(onClick = back)
            )
            Spacer(Modifier.width(16.dp))
            Text(
                text = partnerName,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                maxLines = 1
            )
        }

        val error = errorMessage
        // With lines already on screen, a failed refresh only adds a small note.
        if (error != null && messages.isNotEmpty()) {
            Text(
                text = error,
                color = Color.Red,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        if (messages.isEmpty() && isLoading) {
            // First load: nothing is known yet, so show a spinner.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Maroon)
            }
            Spacer(Modifier.height(16.dp))
        } else if (messages.isEmpty() && error != null) {
            // First load failed: say why, and let the user ask again.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = error,
                    color = Color.Red,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Retry",
                    color = Maroon,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    modifier = Modifier.clickable { retryKey++ }
                )
            }
        } else
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Text(
                        text = "No messages yet. Say hello.",
                        fontSize = 14.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
            }
            items(messages, key = { it.id }) { message ->
                val isMine = message.senderId == uid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                ) {
                    Column(horizontalAlignment = if (isMine) Alignment.End else Alignment.Start) {
                        Box(
                            modifier = Modifier
                                .background(
                                    color = if (isMine) Maroon else Color(0xFFF0E4E7),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = message.body,
                                color = if (isMine) Color.White else Color(0xFF2A0A10),
                                fontSize = 15.sp
                            )
                        }
                        Text(
                            text = chatTimeLabel(message.createdAt) + readSuffix(isMine, message.readAt),
                            fontSize = 11.sp,
                            color = Color.Gray,
                            modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Type a message") },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val text = input.trim()
                    if (text.isEmpty() || isSending) return@Button
                    scope.launch {
                        isSending = true
                        try {
                            sendChatMessage(uid, conversationId, text)
                            input = ""
                            messages = listChatMessages(uid, conversationId)
                            errorMessage = null
                        } catch (e: Exception) {
                            errorMessage = e.message ?: "Could not send the message."
                        } finally {
                            isSending = false
                        }
                    }
                },
                enabled = input.isNotBlank() && !isSending,
                colors = ButtonDefaults.buttonColors(containerColor = Maroon)
            ) {
                Text("Send", color = Color.White)
            }
        }
    }
}
