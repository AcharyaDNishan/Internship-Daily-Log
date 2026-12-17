package com.nishan.shubhampowerconnect

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Where a notification tap should take the user. */
data class NotificationTarget(
    val kind: String,
    val orderId: String = "",
    val conversationId: String = "",
)

/**
 * Holds the screen asked for by a notification tap until the app is ready to
 * open it. Both the push tap and the in-app notification list use this.
 */
object NotificationNavigation {
    var pending by mutableStateOf<NotificationTarget?>(null)
        private set

    fun onTap(kind: String, orderId: String = "", conversationId: String = "") {
        val normalized = kind.trim().uppercase()
        val target = when (normalized) {
            "ORDER" -> if (orderId.isNotBlank()) {
                NotificationTarget(normalized, orderId = orderId, conversationId = conversationId)
            } else {
                null
            }
            "CHAT" -> if (conversationId.isNotBlank()) {
                NotificationTarget(normalized, orderId = orderId, conversationId = conversationId)
            } else {
                null
            }
            else -> null
        }
        if (target != null) pending = target
    }

    fun consume(): NotificationTarget? {
        val target = pending
        pending = null
        return target
    }
}
