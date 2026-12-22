package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.realtime.broadcastFlow
import io.github.jan.supabase.realtime.channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One notification of the signed-in user. */
@Serializable
data class AppNotification(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val kind: String = "",
    @SerialName("order_id") val orderId: String = "",
    @SerialName("conversation_id") val conversationId: String = "",
    @SerialName("is_read") val isRead: Boolean = false,
    @SerialName("created_at") val createdAt: Long = 0,
)

/** Notifications fetched per page; the server also caps each call at 100. */
const val NOTIFICATION_PAGE_SIZE = 20

@Serializable
private data class NotificationUserParams(
    @SerialName("p_user_id") val userId: String,
)

@Serializable
private data class NotificationPageParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_limit") val limit: Int,
    @SerialName("p_offset") val offset: Int,
)

@Serializable
private data class NotificationReadParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_notification_id") val notificationId: String,
)

/** One page of [uid]'s notifications, newest first. */
suspend fun listNotifications(
    uid: String,
    limit: Int = NOTIFICATION_PAGE_SIZE,
    offset: Int = 0,
): List<AppNotification> {
    if (uid.isBlank()) return emptyList()
    return notificationCall("Could not load your notifications.") {
        supabase.postgrest
            .rpc(
                "list_notifications",
                NotificationPageParams(userId = uid, limit = limit, offset = offset),
            )
            .decodeList<AppNotification>()
    }
}

/** Marks one notification of [uid] as read. */
suspend fun markNotificationRead(uid: String, notificationId: String) {
    if (uid.isBlank() || notificationId.isBlank()) return
    notificationCall("Could not update the notification.") {
        supabase.postgrest.rpc(
            "mark_notification_read",
            NotificationReadParams(userId = uid, notificationId = notificationId),
        )
    }
}

/** Marks every notification of [uid] as read. */
suspend fun markAllNotificationsRead(uid: String) {
    if (uid.isBlank()) return
    notificationCall("Could not update the notifications.") {
        supabase.postgrest.rpc(
            "mark_notifications_read",
            NotificationUserParams(uid),
        )
    }
}

/** Number of unread notifications of [uid]. */
suspend fun unreadNotificationCount(uid: String): Long {
    if (uid.isBlank()) return 0L
    return notificationCall("Could not count your notifications.") {
        supabase.postgrest
            .rpc("unread_notification_count", NotificationUserParams(uid))
            .decodeAs<Long>()
    }
}

/**
 * New notifications of [uid], pushed by Supabase Realtime the moment the
 * database stores them. The database sends each row to the channel named
 * after the user, so only that user follows it. The caller must cancel
 * collection to leave the channel.
 */
fun notificationFlow(uid: String): Flow<AppNotification> = flow {
    if (uid.isBlank()) return@flow
    val channel = supabase.channel("notify:$uid")
    val lines = channel.broadcastFlow<AppNotification>("new_notification")
    channel.subscribe()
    try {
        emitAll(lines)
    } finally {
        channel.unsubscribe()
    }
}

private suspend fun <T> notificationCall(fallback: String, block: suspend () -> T): T =
    try {
        block()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, fallback))
    }
