package com.nishan.shubhampowerconnect

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Chat lists and the open conversation, held in one StateFlow. */
data class ChatState(
    val admins: List<ChatAdmin> = emptyList(),
    val conversations: List<ChatConversation> = emptyList(),
    val conversationId: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val listLoading: Boolean = false,
    val listError: String? = null,
    val messagesLoading: Boolean = false,
    val messagesError: String? = null,
    val sending: Boolean = false,
    val busyAdminId: String? = null,
)

/**
 * Repository for chat lists, messages and realtime line updates. Screens read
 * [state]; the server authorization rules stay in [ChatApi]. Actions return an
 * [AppResult] so every screen handles failures the same way.
 */
object ChatRepository {
    private val _state = MutableStateFlow(ChatState())
    val state: StateFlow<ChatState> = _state.asStateFlow()

    /** Loads the chat home: admins for a customer, conversations for an admin. */
    suspend fun loadHome(uid: String, isAdmin: Boolean) {
        _state.update { it.copy(listLoading = true, listError = null) }
        val result = if (isAdmin) {
            appResultOf("Could not load the chat list.") {
                val conversations = listChatConversations(uid)
                _state.update {
                    it.copy(conversations = conversations, listLoading = false, listError = null)
                }
            }
        } else {
            appResultOf("Could not load the chat list.") {
                val admins = listChatAdmins(uid)
                _state.update { it.copy(admins = admins, listLoading = false, listError = null) }
            }
        }
        if (result is AppResult.Failure) {
            _state.update {
                it.copy(
                    listLoading = false,
                    listError = result.error.message,
                )
            }
        }
    }

    /** Starts or reopens the chat with an admin and returns its id. */
    suspend fun openWithAdmin(uid: String, adminId: String): AppResult<String> {
        _state.update { it.copy(busyAdminId = adminId, listError = null) }
        val result = appResultOf("Could not open the chat.") {
            startConversation(uid, adminId)
        }
        if (result is AppResult.Failure) {
            _state.update { it.copy(listError = result.error.message) }
        }
        _state.update { it.copy(busyAdminId = null) }
        return result
    }

    /** Refreshes conversations so the chat header can show the partner name. */
    suspend fun loadConversations(uid: String) {
        val result = appResultOf("Could not load the conversations.") {
            listChatConversations(uid)
        }
        if (result is AppResult.Success) {
            _state.update { it.copy(conversations = result.value) }
        }
    }

    /** Switches the open conversation and clears the old lines. */
    fun openConversation(conversationId: String) {
        _state.update { current ->
            if (current.conversationId == conversationId) {
                current
            } else {
                current.copy(
                    conversationId = conversationId,
                    messages = emptyList(),
                    messagesLoading = true,
                    messagesError = null,
                    sending = false,
                )
            }
        }
    }

    /**
     * Reloads the lines of [conversationId]. Lines from the other person are
     * marked read, then the list is reloaded once so the send ticks are fresh.
     */
    suspend fun refreshMessages(uid: String, conversationId: String) {
        if (conversationId.isBlank()) return
        val result = appResultOf("Could not load the messages.") {
            val fresh = listChatMessages(uid, conversationId)
            if (fresh.any { it.senderId != uid && it.readAt == 0L }) {
                appResultOf("Could not mark the chat as read.") {
                    markChatRead(uid, conversationId)
                }
                listChatMessages(uid, conversationId)
            } else {
                fresh
            }
        }
        when (result) {
            is AppResult.Success -> _state.update { current ->
                if (current.conversationId != conversationId) {
                    current
                } else {
                    current.copy(
                        messages = result.value,
                        messagesLoading = false,
                        messagesError = null,
                    )
                }
            }
            is AppResult.Failure -> _state.update { current ->
                if (current.conversationId != conversationId) {
                    current
                } else {
                    current.copy(
                        messagesLoading = false,
                        messagesError = if (current.messages.isEmpty()) {
                            result.error.message
                        } else {
                            current.messagesError
                        },
                    )
                }
            }
        }
    }

    /** Adds a realtime line unless it is already in the list. */
    fun appendMessage(conversationId: String, line: ChatMessage) {
        _state.update { current ->
            if (current.conversationId != conversationId || current.messages.any { it.id == line.id }) {
                current
            } else {
                current.copy(messages = current.messages + line)
            }
        }
    }

    /** Sends one line and reloads the thread. */
    suspend fun sendMessage(
        uid: String,
        conversationId: String,
        body: String,
    ): AppResult<Unit> {
        _state.update { it.copy(sending = true, messagesError = null) }
        val result = appResultOf("Could not send the message.") {
            sendChatMessage(uid, conversationId, body)
            val messages = listChatMessages(uid, conversationId)
            _state.update { current ->
                current.copy(messages = messages, sending = false, messagesError = null)
            }
        }
        if (result is AppResult.Failure) {
            _state.update {
                it.copy(
                    sending = false,
                    messagesError = result.error.message,
                )
            }
        }
        return result
    }

    /** Customer's latest chat id, or null when they have no chat yet. */
    suspend fun latestChatId(uid: String): AppResult<String?> =
        appResultOf("Could not load your chats.") {
            com.nishan.shubhampowerconnect.latestChatId(uid)
        }

    fun clear() {
        _state.value = ChatState()
    }
}
