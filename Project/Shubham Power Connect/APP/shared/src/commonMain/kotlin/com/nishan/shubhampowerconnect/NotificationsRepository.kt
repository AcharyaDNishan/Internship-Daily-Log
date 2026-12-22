package com.nishan.shubhampowerconnect

import kotlinx.coroutines.flow.Flow

/** Repository for the signed-in user's notifications and unread count. */
object NotificationsRepository {
    suspend fun list(
        uid: String,
        limit: Int = NOTIFICATION_PAGE_SIZE,
        offset: Int = 0,
    ): AppResult<List<AppNotification>> =
        appResultOf("Could not load your notifications.") {
            com.nishan.shubhampowerconnect.listNotifications(uid, limit, offset)
        }

    suspend fun markRead(uid: String, notificationId: String): AppResult<Unit> =
        appResultOf("Could not update the notification.") {
            com.nishan.shubhampowerconnect.markNotificationRead(uid, notificationId)
        }

    suspend fun markAllRead(uid: String): AppResult<Unit> =
        appResultOf("Could not update the notifications.") {
            com.nishan.shubhampowerconnect.markAllNotificationsRead(uid)
        }

    suspend fun unreadCount(uid: String): AppResult<Long> =
        appResultOf("Could not load the unread count.") {
            com.nishan.shubhampowerconnect.unreadNotificationCount(uid)
        }

    fun notificationsFlow(uid: String): Flow<AppNotification> =
        com.nishan.shubhampowerconnect.notificationFlow(uid)
}
