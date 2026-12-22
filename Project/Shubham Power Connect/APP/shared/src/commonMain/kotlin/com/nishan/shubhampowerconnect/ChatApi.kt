package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.realtime.broadcastFlow
import io.github.jan.supabase.realtime.channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Chat between a customer and an admin. A conversation has exactly two
 * participants, and the server only lets those two read it or post to it.
 */

/** An admin a customer can start a chat with. */
@Serializable
data class ChatAdmin(
    @SerialName("admin_id") val adminId: String = "",
    @SerialName("representative_name") val representativeName: String = "",
    @SerialName("phone_number") val phoneNumber: String = "",
    /** Lines of this admin the customer has not read yet. */
    val unread: Long = 0,
)

/** One chat of the signed-in user with the other person and its last line. */
@Serializable
data class ChatConversation(
    @SerialName("conversation_id") val conversationId: String = "",
    @SerialName("partner_id") val partnerId: String = "",
    @SerialName("partner_name") val partnerName: String = "",
    @SerialName("partner_phone") val partnerPhone: String = "",
    @SerialName("last_message") val lastMessage: String = "",
    @SerialName("last_message_at") val lastMessageAt: Long = 0,
    /** Lines of the other person this user has not read yet. */
    val unread: Long = 0,
)

/** One line in a chat. */
@Serializable
data class ChatMessage(
    val id: String = "",
    @SerialName("sender_id") val senderId: String = "",
    val body: String = "",
    @SerialName("created_at") val createdAt: Long = 0,
    /** 0 while the other person has not read this line yet. */
    @SerialName("read_at") val readAt: Long = 0,
)

/** Chat conversations fetched per page; the server also caps each call at 100. */
const val CHAT_CONVERSATION_PAGE_SIZE = 20

/** Messages fetched per page; the server also caps each call at 100. */
const val CHAT_MESSAGE_PAGE_SIZE = 50

@Serializable
private data class ChatUserParams(
    @SerialName("p_user_id") val userId: String,
)

@Serializable
private data class ChatListParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_limit") val limit: Int,
    @SerialName("p_offset") val offset: Int,
)

@Serializable
private data class ChatPartnerParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_partner_id") val partnerId: String,
)

@Serializable
private data class ChatConversationParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_conversation_id") val conversationId: String,
)

@Serializable
private data class ChatMessagesParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_conversation_id") val conversationId: String,
    @SerialName("p_limit") val limit: Int,
    @SerialName("p_offset") val offset: Int,
)

@Serializable
private data class ChatSendParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_conversation_id") val conversationId: String,
    @SerialName("p_body") val body: String,
)

@Serializable
private data class ChatConversationId(
    @SerialName("conversation_id") val conversationId: String = "",
)

/** The active admins the customer can write to. */
suspend fun listChatAdmins(uid: String): List<ChatAdmin> =
    chatCall("Could not load the admins.") {
        supabase.postgrest
            .rpc("chat_admins", ChatUserParams(uid))
            .decodeList<ChatAdmin>()
    }

/** One page of [uid]'s chats, newest first. */
suspend fun listChatConversations(
    uid: String,
    limit: Int = CHAT_CONVERSATION_PAGE_SIZE,
    offset: Int = 0,
): List<ChatConversation> =
    chatCall("Could not load your chats.") {
        supabase.postgrest
            .rpc("chat_conversations", ChatListParams(uid, limit, offset))
            .decodeList<ChatConversation>()
    }

/** Id of the chat with [partnerId], created on first use. */
suspend fun startConversation(uid: String, partnerId: String): String {
    if (partnerId.isBlank()) {
        throw IllegalArgumentException("Choose who to chat with.")
    }
    val rows = chatCall("Could not open the chat.") {
        supabase.postgrest
            .rpc("start_conversation", ChatPartnerParams(userId = uid, partnerId = partnerId))
            .decodeList<ChatConversationId>()
    }
    return rows.firstOrNull()?.conversationId
        ?: throw IllegalStateException("Could not open the chat.")
}

/** The newest [limit] messages of one chat, shown oldest first. */
suspend fun listChatMessages(
    uid: String,
    conversationId: String,
    limit: Int = CHAT_MESSAGE_PAGE_SIZE,
    offset: Int = 0,
): List<ChatMessage> =
    chatCall("Could not load the messages.") {
        supabase.postgrest
            .rpc(
                "chat_messages",
                ChatMessagesParams(uid, conversationId, limit, offset),
            )
            .decodeList<ChatMessage>()
    }

/** Sends one message to an existing chat. */
suspend fun sendChatMessage(uid: String, conversationId: String, body: String) {
    val text = body.trim()
    if (text.isEmpty()) {
        throw IllegalArgumentException("Type a message first.")
    }
    chatCall("Could not send the message.") {
        supabase.postgrest.rpc(
            "send_chat_message",
            ChatSendParams(userId = uid, conversationId = conversationId, body = text),
        )
    }
}

/** Id of the newest chat of [uid], or null when there is none yet. */
suspend fun latestChatId(uid: String): String? =
    listChatConversations(uid).firstOrNull()?.conversationId

/** Marks the other person's lines in this chat as read. */
suspend fun markChatRead(uid: String, conversationId: String) {
    if (conversationId.isBlank()) return
    chatCall("Could not update the read marks.") {
        supabase.postgrest.rpc(
            "mark_messages_read",
            ChatConversationParams(userId = uid, conversationId = conversationId),
        )
    }
}

/**
 * New lines of one chat, pushed by Supabase Realtime the moment the database
 * stores them. The database sends each line to the channel named after the
 * chat, so only open chats are followed. The caller must cancel collection to
 * leave the channel.
 */
fun chatMessageFlow(conversationId: String): Flow<ChatMessage> = flow {
    if (conversationId.isBlank()) throw IllegalArgumentException("Open the chat first.")
    val channel = supabase.channel("chat:$conversationId")
    val lines = channel.broadcastFlow<ChatMessage>("new_message")
    channel.subscribe()
    try {
        emitAll(lines)
    } finally {
        channel.unsubscribe()
    }
}

private suspend fun <T> chatCall(fallback: String, block: suspend () -> T): T =
    try {
        block()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, fallback))
    }
