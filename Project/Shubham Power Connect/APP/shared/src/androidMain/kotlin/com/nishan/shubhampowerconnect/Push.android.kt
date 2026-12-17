package com.nishan.shubhampowerconnect

import android.content.Context
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val pushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
private var appContext: Context? = null

/** Keeps the app context so push code can read the saved session. */
fun initAndroidPush(context: Context) {
    appContext = context.applicationContext
}

/** Sends this device's FCM token to the database for the signed-in user. */
actual fun syncPushToken(uid: String) {
    if (uid.isBlank()) return
    val context = appContext ?: return
    FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
        val current = savedSessionUid(context) ?: uid
        if (token.isNotBlank()) registerAndroidPushToken(current, token)
    }
}

/** Reads the current FCM token at app start and saves it for the saved session. */
fun refreshAndroidPushTokenForSavedUser(context: Context) {
    appContext = context.applicationContext
    val uid = savedSessionUid(context) ?: return
    syncPushToken(uid)
}

/** Saves an Android FCM token for [uid]. Used at sign-in and on token refresh. */
fun registerAndroidPushToken(uid: String, token: String) {
    if (uid.isBlank() || token.isBlank()) return
    pushScope.launch { registerDeviceToken(uid, PushPlatform.ANDROID, token) }
}

/** Used by the messaging service when Firebase rotates the token. */
fun registerAndroidPushTokenForSavedUser(context: Context, token: String) {
    val uid = savedSessionUid(context) ?: return
    registerAndroidPushToken(uid, token)
}
