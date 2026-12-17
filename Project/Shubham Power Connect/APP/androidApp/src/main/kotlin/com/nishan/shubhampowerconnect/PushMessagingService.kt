package com.nishan.shubhampowerconnect

import com.google.firebase.messaging.FirebaseMessagingService

/** Receives a new FCM token and saves it for the signed-in user. */
class PushMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        registerAndroidPushTokenForSavedUser(applicationContext, token)
    }
}
