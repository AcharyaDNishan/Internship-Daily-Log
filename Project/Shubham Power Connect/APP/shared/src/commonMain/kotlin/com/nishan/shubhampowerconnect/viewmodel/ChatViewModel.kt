package com.nishan.shubhampowerconnect.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nishan.shubhampowerconnect.data.ChatRepository
import com.nishan.shubhampowerconnect.model.AppRole
import com.nishan.shubhampowerconnect.model.ChatMessage
import com.nishan.shubhampowerconnect.model.Conversation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ChatViewModel(
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val _currentConversation = MutableStateFlow<Conversation?>(null)
    val currentConversation: StateFlow<Conversation?> = _currentConversation.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    fun loadConversation(orderId: String, customerId: String) {
        viewModelScope.launch {
            val conv = chatRepository.getOrCreateConversation(orderId, customerId)
            _currentConversation.value = conv

            chatRepository.observeMessages(conv.conversationId).collect { msgList ->
                _messages.value = msgList
            }
        }
    }

    fun sendMessage(
        text: String,
        senderId: String,
        senderName: String,
        senderRole: AppRole
    ) {
        val conv = _currentConversation.value ?: return
        if (text.isBlank()) return

        viewModelScope.launch {
            val message = ChatMessage(
                conversationId = conv.conversationId,
                senderId = senderId,
                senderName = senderName,
                senderRole = senderRole,
                messageText = text.trim(),
                timestamp = 0L
            )
            chatRepository.sendMessage(message)
        }
    }
}
