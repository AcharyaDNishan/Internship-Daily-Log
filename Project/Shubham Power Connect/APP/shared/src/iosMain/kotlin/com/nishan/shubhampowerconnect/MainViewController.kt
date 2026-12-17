package com.nishan.shubhampowerconnect

import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val pushScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
private var apnsToken: String? = null

fun MainViewController() = ComposeUIViewController { App() }

/** Sends the stored APNs token to the database for the signed-in user. */
actual fun syncPushToken(uid: String) {
    if (uid.isBlank()) return
    val token = apnsToken ?: return
    pushScope.launch { registerDeviceToken(uid, PushPlatform.IOS, token) }
}

/** Called from Swift when APNs gives the app its device token. */
fun onIosPushToken(token: String) {
    if (token.isBlank()) return
    apnsToken = token
    val uid = savedIosSessionUid() ?: return
    syncPushToken(uid)
}

/** Called from Swift when the user taps a push notification. */
fun onIosNotificationTap(kind: String, orderId: String, conversationId: String) {
    NotificationNavigation.onTap(kind = kind, orderId = orderId, conversationId = conversationId)
}
