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
    val conversationsHasMore: Boolean = false,
    val conversationsLoadingMore: Boolean = false,
    val conversationsLoadMoreError: String? = null,
    val messagesLoading: Boolean = false,
    val messagesError: String? = null,
    val messagesHasMore: Boolean = false,
    val messagesLoadingOlder: Boolean = false,
    val sending: Boolean = false,
    val busyAdminId: String? = null,
)

private fun mergeMessages(
    old: List<ChatMessage>,
    fresh: List<ChatMessage>,
): List<ChatMessage> = (old + fresh)
    .associateBy { it.id }
    .values
    .sortedWith(compareBy<ChatMessage>({ it.createdAt }, { it.id }))

/**
 * Repository for chat lists, messages and realtime line updates. Screens read
 * [state]; the server authorization rules stay in [ChatApi]. Actions return an
 * [AppResult] so every screen handles failures the same way.
 */
object ChatRepository {
    private val _state = MutableStateFlow(ChatState())
    val state: StateFlow<ChatState> = _state.asStateFlow()
    private var conversationOffset = 0

    /** Loads the first page of the chat home: admins or recent conversations. */
    suspend fun loadHome(uid: String, isAdmin: Boolean) {
        conversationOffset = 0
        _state.update {
            it.copy(
                listLoading = true,
                listError = null,
                conversationsLoadingMore = false,
                conversationsHasMore = false,
                conversationsLoadMoreError = null,
            )
        }
        val result = if (isAdmin) {
            appResultOf("Could not load the chat list.") {
                val conversations =
                    listChatConversations(uid, CHAT_CONVERSATION_PAGE_SIZE, 0)
                conversationOffset = conversations.size
                _state.update {
                    it.copy(
                        conversations = conversations,
                        conversationsHasMore = conversations.size >= CHAT_CONVERSATION_PAGE_SIZE,
                        listLoading = false,
                        listError = null,
                    )
                }
            }
        } else {
            appResultOf("Could not load the chat list.") {
                val admins = listChatAdmins(uid)
                _state.update {
                    it.copy(
                        admins = admins,
                        conversationsHasMore = false,
                        listLoading = false,
                        listError = null,
                    )
                }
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

    /** Fetches the next page of conversations and appends it. */
    suspend fun loadMoreConversations(uid: String) {
        val state = _state.value
        if (state.listLoading || state.conversationsLoadingMore || !state.conversationsHasMore) return
        _state.update {
            it.copy(conversationsLoadingMore = true, conversationsLoadMoreError = null)
        }
        val result = appResultOf("Could not load the chat list.") {
            listChatConversations(uid, CHAT_CONVERSATION_PAGE_SIZE, conversationOffset)
        }
        when (result) {
            is AppResult.Success -> {
                conversationOffset += result.value.size
                _state.update { current ->
                    val known = current.conversations.mapTo(mutableSetOf()) { it.conversationId }
                    val added = result.value.filter { known.add(it.conversationId) }
                    current.copy(
                        conversations = current.conversations + added,
                        conversationsLoadingMore = false,
                        conversationsHasMore =
                            result.value.size >= CHAT_CONVERSATION_PAGE_SIZE,
                        conversationsLoadMoreError = null,
                    )
                }
            }
            is AppResult.Failure -> _state.update {
                it.copy(
                    conversationsLoadingMore = false,
                    conversationsLoadMoreError = result.error.message,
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

    /** Refreshes loaded conversations so the chat header can show the partner name. */
    suspend fun loadConversations(uid: String) {
        val limit = maxOf(
            CHAT_CONVERSATION_PAGE_SIZE,
            _state.value.conversations.size.coerceAtMost(100),
        )
        val result = appResultOf("Could not load the conversations.") {
            listChatConversations(uid, limit, 0)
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
                    messagesHasMore = false,
                    messagesLoadingOlder = false,
                    sending = false,
                )
            }
        }
    }

    /**
     * Reloads the newest page of [conversationId] and merges it with older
     * lines already on screen. Lines from the other person are marked read.
     */
    suspend fun refreshMessages(uid: String, conversationId: String) {
        if (conversationId.isBlank()) return
        val result = appResultOf("Could not load the messages.") {
            val fresh = listChatMessages(uid, conversationId, CHAT_MESSAGE_PAGE_SIZE, 0)
            if (fresh.any { it.senderId != uid && it.readAt == 0L }) {
                appResultOf("Could not mark the chat as read.") {
                    markChatRead(uid, conversationId)
                }
                listChatMessages(uid, conversationId, CHAT_MESSAGE_PAGE_SIZE, 0)
            } else {
                fresh
            }
        }
        when (result) {
            is AppResult.Success -> _state.update { current ->
                if (current.conversationId != conversationId) {
                    current
                } else {
                    val hadOlder = current.messages.size > CHAT_MESSAGE_PAGE_SIZE
                    current.copy(
                        messages = mergeMessages(current.messages, result.value),
                        messagesLoading = false,
                        messagesError = null,
                        messagesHasMore = if (hadOlder) {
                            current.messagesHasMore
                        } else {
                            result.value.size >= CHAT_MESSAGE_PAGE_SIZE
                        },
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

    /** Fetches the next older page of messages and puts it above the list. */
    suspend fun loadOlderMessages(uid: String, conversationId: String) {
        val state = _state.value
        if (conversationId.isBlank() || state.conversationId != conversationId) return
        if (state.messagesLoadingOlder || !state.messagesHasMore) return
        _state.update { it.copy(messagesLoadingOlder = true) }
        val offset = state.messages.size
        val result = appResultOf("Could not load older messages.") {
            listChatMessages(uid, conversationId, CHAT_MESSAGE_PAGE_SIZE, offset)
        }
        when (result) {
            is AppResult.Success -> _state.update { current ->
                if (current.conversationId != conversationId) {
                    current
                } else {
                    current.copy(
                        messages = mergeMessages(current.messages, result.value),
                        messagesLoadingOlder = false,
                        messagesHasMore = result.value.size >= CHAT_MESSAGE_PAGE_SIZE,
                    )
                }
            }
            is AppResult.Failure -> _state.update { current ->
                if (current.conversationId != conversationId) {
                    current
                } else {
                    current.copy(
                        messagesLoadingOlder = false,
                        messagesError = result.error.message,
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
                current.copy(messages = mergeMessages(current.messages, listOf(line)))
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
            refreshMessages(uid, conversationId)
            _state.update { current -> current.copy(sending = false, messagesError = null) }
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
        conversationOffset = 0
        _state.value = ChatState()
    }
}
