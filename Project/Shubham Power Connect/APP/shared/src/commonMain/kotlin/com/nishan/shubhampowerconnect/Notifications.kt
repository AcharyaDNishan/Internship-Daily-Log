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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val NotifyAccent = Color(0xFF93051B)

/** Unread count shared by all screens, so one badge stays in step everywhere. */
object NotificationStore {
    var unread by mutableStateOf(0L)
        private set

    /** Re-reads the count of [uid]. Keeps the old count when the call fails. */
    suspend fun refresh(uid: String) {
        if (uid.isBlank()) {
            unread = 0L
            return
        }
        // Keep the last known count when the call fails; the next refresh
        // will correct it.
        NotificationsRepository.unreadCount(uid).onSuccess { unread = it }
    }

    fun clear() {
        unread = 0L
    }
}

/** Bell button with an unread count badge. Tapping it opens the list. */
@Composable
fun NotificationBell(
    unread: Long,
    modifier: Modifier = Modifier,
    tint: Color = Color.Black,
    onClick: () -> Unit = {},
) {
    Box(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Notifications,
            contentDescription = "Notifications",
            tint = tint,
            modifier = Modifier.size(26.dp)
        )
        if (unread > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(NotifyAccent, CircleShape)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (unread > 99) "99+" else unread.toString(),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** List of notifications of the signed-in user. Tap one row to mark it read and open it. */
@Composable
fun NotificationsScreen(
    modifier: Modifier = Modifier,
    uid: String = "",
    back: () -> Unit = {},
    onOpen: (AppNotification) -> Unit = {}
) {
    val viewModel: NotificationsViewModel =
        viewModel(key = "notifications-$uid") { NotificationsViewModel(uid) }
    val state by viewModel.uiState.collectAsState()
    val items = state.items
    val isLoading = state.isLoading
    val errorMessage = state.errorMessage

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "< Back",
                color = Color.Red,
                modifier = Modifier
                    .clickable(onClick = back)
                    .padding(5.dp)
            )
            Text(
                text = "Notifications",
                fontWeight = FontWeight.SemiBold,
                fontSize = 26.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
            )
            if (items.any { !it.isRead }) {
                TextButton(onClick = { viewModel.markAllRead() }) {
                    Text("Mark all read", color = NotifyAccent)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = NotifyAccent)
                }
            }
            errorMessage != null && items.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = errorMessage ?: "",
                        color = Color.Red,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { viewModel.reload() }) {
                        Text("Retry", color = NotifyAccent)
                    }
                }
            }
            items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No notifications yet.",
                        color = Color.Gray,
                        textAlign = TextAlign.Center
                    )
                }
            }
            else -> {
                if (errorMessage != null) {
                    Text(
                        text = errorMessage ?: "",
                        color = Color.Red,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        NotificationRow(item = item, onTap = {
                            viewModel.markRead(item)
                            onOpen(item)
                        })
                    }
                    if (state.hasMore || state.isLoadingMore || state.loadMoreError != null) {
                        item(key = "load-more") {
                            LoadMoreFooter(
                                isLoading = state.isLoadingMore,
                                errorMessage = state.loadMoreError,
                                onLoadMore = { viewModel.loadMore() },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(item: AppNotification, onTap: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isRead) Color(0xFFF7F7F7) else Color(0xFFFFF0F3)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (!item.isRead) {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp, end = 8.dp)
                        .size(8.dp)
                        .background(NotifyAccent, CircleShape)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.title.ifBlank { "Notification" },
                    fontWeight = if (item.isRead) FontWeight.Normal else FontWeight.Bold,
                    fontSize = 16.sp
                )
                if (item.body.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.body,
                        fontSize = 14.sp,
                        color = Color(0xFF374151)
                    )
                }
                val time = chatTimeLabel(item.createdAt)
                if (time.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = time,
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            }
        }
    }
}
