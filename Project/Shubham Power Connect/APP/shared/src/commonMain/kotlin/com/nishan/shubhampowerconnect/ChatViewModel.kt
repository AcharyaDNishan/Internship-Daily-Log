package com.nishan.shubhampowerconnect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One row of the chat list, for either side of the app. */
data class ChatListItem(
    val conversationId: String,
    val title: String,
    val subtitle: String,
    val unread: Long = 0,
)

/** Chat home list state and the conversation chosen to open. */
data class ChatHomeUiState(
    val items: List<ChatListItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val hasMoreConversations: Boolean = false,
    val isLoadingMoreConversations: Boolean = false,
    val loadMoreError: String? = null,
    val busyId: String? = null,
    val openConversationId: String? = null,
)

/**
 * Chat home state. A customer sees the admins they can write to; an admin
 * sees the customers who have written to them.
 */
class ChatHomeViewModel(
    private val uid: String,
    private val isAdmin: Boolean,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ChatHomeUiState())
    val uiState: StateFlow<ChatHomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            ChatRepository.state.collect { chat ->
                val items = if (isAdmin) {
                    chat.conversations.map { conversation ->
                        ChatListItem(
                            conversationId = conversation.conversationId,
                            title = conversation.partnerName.takeIf { it.isNotBlank() }
                                ?: conversation.partnerPhone,
                            subtitle = conversation.lastMessage.ifBlank { "No messages yet." },
                            unread = conversation.unread,
                        )
                    }
                } else {
                    chat.admins.map { admin ->
                        ChatListItem(
                            conversationId = admin.adminId,
                            title = admin.representativeName.takeIf { it.isNotBlank() } ?: "Admin",
                            subtitle = admin.phoneNumber,
                            unread = admin.unread,
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        items = items,
                        isLoading = chat.listLoading,
                        errorMessage = chat.listError,
                        hasMoreConversations = chat.conversationsHasMore,
                        isLoadingMoreConversations = chat.conversationsLoadingMore,
                        loadMoreError = chat.conversationsLoadMoreError,
                        busyId = chat.busyAdminId,
                    )
                }
            }
        }
        reload()
    }

    fun reload() {
        viewModelScope.launch { ChatRepository.loadHome(uid, isAdmin) }
    }

    fun loadMoreConversations() {
        viewModelScope.launch { ChatRepository.loadMoreConversations(uid) }
    }

    fun openItem(item: ChatListItem) {
        if (isAdmin) {
            _uiState.update { it.copy(openConversationId = item.conversationId) }
        } else {
            viewModelScope.launch {
                val id = ChatRepository.openWithAdmin(uid, item.conversationId).getOrNull()
                if (id != null) _uiState.update { it.copy(openConversationId = id) }
            }
        }
    }

    fun consumeOpenConversation() {
        _uiState.update { it.copy(openConversationId = null) }
    }
}

/** State of one open chat room, including the text typed in the input box. */
data class ChatRoomUiState(
    val messages: List<ChatMessage> = emptyList(),
    val errorMessage: String? = null,
    val isSending: Boolean = false,
    val isLoading: Boolean = false,
    val hasMoreMessages: Boolean = false,
    val isLoadingOlder: Boolean = false,
    val partnerName: String = "Chat",
    val input: String = "",
)

/**
 * One chat room. It follows [ChatRepository], listens for Realtime lines and
 * polls every few seconds as a fallback when Realtime drops.
 */
class ChatRoomViewModel(
    private val uid: String,
    private val conversationId: String,
    private val draftStorage: DraftStorage? = null,
) : ViewModel() {
    private val draftKey = "chat_input_${uid}_$conversationId"
    private val _uiState = MutableStateFlow(
        ChatRoomUiState(
            input = draftStorage?.let { DraftStore.loadText(it, draftKey) }.orEmpty()
        )
    )
    val uiState: StateFlow<ChatRoomUiState> = _uiState.asStateFlow()
    private var pollJob: Job? = null

    init {
        viewModelScope.launch {
            ChatRepository.openConversation(conversationId)
            ChatRepository.loadConversations(uid)
        }
        viewModelScope.launch {
            ChatRepository.state.collect { chat ->
                val partnerName = chat.conversations
                    .firstOrNull { it.conversationId == conversationId }
                    ?.let { it.partnerName.takeIf { name -> name.isNotBlank() } ?: it.partnerPhone }
                    ?: "Chat"
                _uiState.update {
                    it.copy(
                        messages = chat.messages,
                        errorMessage = chat.messagesError,
                        isSending = chat.sending,
                        isLoading = chat.messagesLoading,
                        hasMoreMessages = chat.messagesHasMore,
                        isLoadingOlder = chat.messagesLoadingOlder,
                        partnerName = partnerName,
                    )
                }
            }
        }
        // Supabase Realtime pushes each new line, so it shows without a refresh.
        viewModelScope.launch {
            try {
                chatMessageFlow(conversationId).collect { line ->
                    ChatRepository.appendMessage(conversationId, line)
                }
            } catch (_: Exception) {
                // The polling loop below still brings the lines in.
            }
        }
        startPolling()
    }

    fun onInputChange(value: String) {
        _uiState.update { it.copy(input = value) }
        draftStorage?.let { DraftStore.saveText(it, draftKey, value) }
    }

    fun retry() = startPolling()

    fun loadOlder() {
        viewModelScope.launch {
            ChatRepository.loadOlderMessages(uid, conversationId)
        }
    }

    fun send() {
        val text = _uiState.value.input.trim()
        if (text.isEmpty() || _uiState.value.isSending) return
        viewModelScope.launch {
            if (ChatRepository.sendMessage(uid, conversationId, text).isSuccess) {
                _uiState.update { it.copy(input = "") }
                draftStorage?.let { DraftStore.clear(it, draftKey) }
            }
        }
    }

    private fun startPolling() {
        pollJob?.cancel()
        ChatRepository.openConversation(conversationId)
        pollJob = viewModelScope.launch {
            while (true) {
                ChatRepository.refreshMessages(uid, conversationId)
                delay(3000)
            }
        }
    }
}
