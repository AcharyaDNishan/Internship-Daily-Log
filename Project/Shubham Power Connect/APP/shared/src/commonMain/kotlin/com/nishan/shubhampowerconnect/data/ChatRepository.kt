package com.nishan.shubhampowerconnect.data

import com.nishan.shubhampowerconnect.model.ChatMessage
import com.nishan.shubhampowerconnect.model.Conversation
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    suspend fun getOrCreateConversation(orderId: String, customerId: String): Conversation
    fun observeMessages(conversationId: String): Flow<List<ChatMessage>>
    suspend fun sendMessage(message: ChatMessage): Boolean
}
