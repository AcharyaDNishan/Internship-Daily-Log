package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
data class ChatMessage(
    val messageId: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: AppRole = AppRole.CUSTOMER,
    val messageText: String = "",
    val timestamp: Long = 0L,
    val isRead: Boolean = false
)

@Serializable
data class Conversation(
    val conversationId: String = "",
    val orderId: String = "",
    val customerId: String = "",
    val adminId: String? = null,
    val status: String = "ACTIVE",
    val createdAt: Long = 0L
)
