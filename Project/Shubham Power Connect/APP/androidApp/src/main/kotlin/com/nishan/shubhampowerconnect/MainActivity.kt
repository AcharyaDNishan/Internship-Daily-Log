package com.nishan.shubhampowerconnect

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        initAndroidPush(applicationContext)
        refreshAndroidPushTokenForSavedUser(applicationContext)
        ensurePushChannel(applicationContext)
        askNotificationPermission()
        handleNotificationIntent(intent)
        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    // FCM puts the notification data into the launch intent. Read it once and
    // clear it, so a later activity restart does not open the same screen again.
    private fun handleNotificationIntent(intent: Intent?) {
        val extras = intent?.extras ?: return
        val kind = extras.getString("kind").orEmpty()
        if (kind.isBlank()) return
        NotificationNavigation.onTap(
            kind = kind,
            orderId = extras.getString("order_id").orEmpty(),
            conversationId = extras.getString("conversation_id").orEmpty(),
        )
        intent.removeExtra("kind")
        intent.removeExtra("order_id")
        intent.removeExtra("conversation_id")
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
    }
}
