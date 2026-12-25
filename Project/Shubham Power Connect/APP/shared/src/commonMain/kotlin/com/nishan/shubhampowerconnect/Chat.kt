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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Maroon = Color(0xFFD71935)

/**
 * Time under a chat line, in Nepal time: "14:05" for today, "5 Dec 14:05" for
 * older lines.
 */
internal fun chatTimeLabel(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val local = epochMillis + localTimezoneOffsetMs(epochMillis)
    val minutes = (local % DAY_MILLIS) / 60_000L
    val clock = "${(minutes / 60).toString().padStart(2, '0')}:" +
        (minutes % 60).toString().padStart(2, '0')
    val now = getCurrentTimeMillis()
    val today = (now + localTimezoneOffsetMs(now)) / DAY_MILLIS
    return if (local / DAY_MILLIS == today) clock else "${formatInvoiceDate(local)} $clock"
}

/** Read mark after the time: none for a received line, one tick for sent, two for read. */
private fun readSuffix(isMine: Boolean, readAt: Long): String = when {
    !isMine -> ""
    readAt > 0L -> "  \u2713\u2713 read"
    else -> "  \u2713 sent"
}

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
    val viewModel: ChatHomeViewModel =
        viewModel(key = "chathome-$uid-$isAdmin") { ChatHomeViewModel(uid, isAdmin) }
    val state by viewModel.uiState.collectAsState()
    val items = state.items
    val isLoading = state.isLoading
    val errorMessage = state.errorMessage
    val busyId = state.busyId

    LaunchedEffect(state.openConversationId) {
        val id = state.openConversationId ?: return@LaunchedEffect
        viewModel.consumeOpenConversation()
        onOpenChat(id)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth, 16.dp), vertical = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                text = if (isAdmin) "Customer Messages" else "Message an Admin",
                fontWeight = FontWeight.SemiBold,
                fontSize = 26.sp, lineHeight = 39.sp,
                modifier = Modifier.padding(8.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Back",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    color = Color(0xFFB91C1C),
                    modifier = Modifier
                        .padding(top = 12.dp, end = 8.dp)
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
            fontSize = 14.sp, lineHeight = 21.sp,
            color = Color(0xFF6B7280),
            modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)
        )

        val error = errorMessage
        if (error != null) {
            Text(
                text = error,
                color = Color(0xFFB91C1C),
                fontSize = 13.sp, lineHeight = 19.5.sp,
                modifier = Modifier.padding(8.dp)
            )
            Text(
                text = "Retry",
                color = Maroon,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp, lineHeight = 21.sp,
                modifier = Modifier
                    .padding(8.dp)
                    .clickable { viewModel.reload() }
            )
            Spacer(Modifier.height(8.dp))
        }

        if (isLoading) {
            ListSkeleton(rows = 5, contentPadding = 0.dp)
        } else if (error == null && items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (isAdmin) {
                        "No customer has written to you yet."
                    } else {
                        "No admin can be messaged yet."
                    },
                    fontSize = 14.sp, lineHeight = 21.sp,
                    color = Color(0xFF6B7280)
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
                                viewModel.openItem(item)
                            },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5))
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
                                    fontSize = 16.sp, lineHeight = 24.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = item.subtitle,
                                    fontSize = 13.sp, lineHeight = 19.5.sp,
                                    color = Color(0xFF6B7280),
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
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (item.unread > 99) "99+" else item.unread.toString(),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp, lineHeight = 18.sp
                                    )
                                }
                            } else {
                                Text(
                                    text = if (isAdmin) "Open" else "Chat",
                                    color = Maroon,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp, lineHeight = 21.sp
                                )
                            }
                        }
                    }
                }
                if (isAdmin && (
                        state.hasMoreConversations ||
                            state.isLoadingMoreConversations ||
                            state.loadMoreError != null
                        )
                ) {
                    item(key = "load-more") {
                        LoadMoreFooter(
                            isLoading = state.isLoadingMoreConversations,
                            errorMessage = state.loadMoreError,
                            onLoadMore = { viewModel.loadMoreConversations() },
                        )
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
    val draftStorage = rememberDraftStorage()
    val viewModel: ChatRoomViewModel =
        viewModel(key = "chatroom-$uid-$conversationId") {
            ChatRoomViewModel(uid, conversationId, draftStorage)
        }
    val state by viewModel.uiState.collectAsState()
    val messages = state.messages
    val errorMessage = state.errorMessage
    val isSending = state.isSending
    val isLoading = state.isLoading
    val partnerName = state.partnerName
    val input = state.input
    val hasMoreMessages = state.hasMoreMessages
    val isLoadingOlder = state.isLoadingOlder
    val listState = rememberLazyListState()

    // Scroll only when the newest line changes, not when older pages load.
    LaunchedEffect(messages.lastOrNull()?.id) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .imePadding()
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "< Back",
                color = Color(0xFFB91C1C),
                fontSize = 15.sp, lineHeight = 22.5.sp,
                modifier = Modifier.clickable(onClick = back)
            )
            Spacer(Modifier.width(16.dp))
            Text(
                text = partnerName,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp, lineHeight = 30.sp,
                maxLines = 1
            )
        }

        val error = errorMessage
        // With lines already on screen, a failed refresh only adds a small note.
        if (error != null && messages.isNotEmpty()) {
            Text(
                text = error,
                color = Color(0xFFB91C1C),
                fontSize = 13.sp, lineHeight = 19.5.sp,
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
                    color = Color(0xFFB91C1C),
                    fontSize = 14.sp, lineHeight = 21.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Retry",
                    color = Maroon,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp, lineHeight = 21.sp,
                    modifier = Modifier                    .clickable { viewModel.retry() }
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
            if (hasMoreMessages || isLoadingOlder) {
                item(key = "load-older") {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isLoadingOlder) {
                            CircularProgressIndicator(
                                color = Maroon,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            TextButton(onClick = { viewModel.loadOlder() }) {
                                Text("Load earlier messages", color = Maroon)
                            }
                        }
                    }
                }
            }
            if (messages.isEmpty()) {
                item {
                    Text(
                        text = "No messages yet. Say hello.",
                        fontSize = 14.sp, lineHeight = 21.sp,
                        color = Color(0xFF6B7280),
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
                                    color = if (isMine) Maroon else Color(0xFFF5F5F5),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = message.body,
                                color = if (isMine) Color.White else Color(0xFF212121),
                                fontSize = 15.sp, lineHeight = 22.5.sp
                            )
                        }
                        Text(
                            text = chatTimeLabel(message.createdAt) + readSuffix(isMine, message.readAt),
                            fontSize = 11.sp, lineHeight = 16.5.sp,
                            color = Color(0xFF6B7280),
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp)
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
                onValueChange = viewModel::onInputChange,
                placeholder = { Text("Type a message") },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { viewModel.send() },
                enabled = input.isNotBlank() && !isSending,
                colors = ButtonDefaults.buttonColors(containerColor = Maroon)
            ) {
                Text("Send", color = Color.White)
            }
        }
    }
}
