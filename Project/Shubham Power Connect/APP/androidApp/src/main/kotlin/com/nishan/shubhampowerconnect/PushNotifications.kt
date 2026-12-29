package com.nishan.shubhampowerconnect

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** One channel for every app notification, so the phone shows them the same way. */
const val PUSH_CHANNEL_ID = "notifications"

private const val PUSH_CHANNEL_NAME = "Notifications"

/** Creates the channel. Safe to call many times. */
fun ensurePushChannel(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    if (manager.getNotificationChannel(PUSH_CHANNEL_ID) != null) return
    val channel = NotificationChannel(
        PUSH_CHANNEL_ID,
        PUSH_CHANNEL_NAME,
        NotificationManager.IMPORTANCE_HIGH,
    )
    channel.description = "Order and chat updates"
    manager.createNotificationChannel(channel)
}

/**
 * Shows a push message in the notification bar. The app may be open or closed;
 * a tap opens the order or the chat carried in [data].
 */
fun showPushNotification(context: Context, title: String, body: String, data: Map<String, String>) {
    ensurePushChannel(context)
    val manager = context.getSystemService(NotificationManager::class.java) ?: return

    val kind = data["kind"].orEmpty()
    val orderId = data["order_id"].orEmpty()
    val conversationId = data["conversation_id"].orEmpty()

    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra("kind", kind)
        putExtra("order_id", orderId)
        putExtra("conversation_id", conversationId)
    }
    val pending = PendingIntent.getActivity(
        context,
        0,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = android.app.Notification.Builder(context, PUSH_CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title.ifBlank { "Shubham Power Connect" })
        .setContentText(body)
        .setStyle(android.app.Notification.BigTextStyle().bigText(body))
        .setAutoCancel(true)
        .setContentIntent(pending)
        .build()

    // The same order or chat replaces the earlier row instead of stacking up.
    val id = "$kind|$orderId|$conversationId".hashCode()
    try {
        manager.notify(id, notification)
    } catch (_: SecurityException) {
        // The user turned notifications off; nothing to show.
    }
}
