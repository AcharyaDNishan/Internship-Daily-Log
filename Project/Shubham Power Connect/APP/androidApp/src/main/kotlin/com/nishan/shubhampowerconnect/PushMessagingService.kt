package com.nishan.shubhampowerconnect

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Receives push messages and saves new FCM tokens.
 *
 * The system shows a notification message by itself when the app is closed.
 * Messages that reach this service (the app is open, or the message has only
 * data) are shown here, so the bar always gets the notification.
 */
class PushMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        registerAndroidPushTokenForSavedUser(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title
            ?: message.data["title"].orEmpty()
        val body = message.notification?.body
            ?: message.data["body"].orEmpty()
        showPushNotification(
            context = applicationContext,
            title = title,
            body = body.ifBlank { "You have a new notification." },
            data = message.data,
        )
    }

    override fun onDeletedMessages() {
        // A few pushes were dropped while the device was offline. The app reads
        // the full list from the database, so no extra work is needed here.
    }
}
