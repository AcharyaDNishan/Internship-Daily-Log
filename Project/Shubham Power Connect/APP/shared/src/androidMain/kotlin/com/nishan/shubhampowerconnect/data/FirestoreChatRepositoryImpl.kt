package com.nishan.shubhampowerconnect.data

import com.google.firebase.firestore.FirebaseFirestore
import com.nishan.shubhampowerconnect.model.ChatMessage
import com.nishan.shubhampowerconnect.model.Conversation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreChatRepositoryImpl(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ChatRepository {

    override suspend fun getOrCreateConversation(orderId: String, customerId: String): Conversation {
        return try {
            val query = firestore.collection(FirestoreCollections.CONVERSATIONS)
                .whereEqualTo("orderId", orderId)
                .get()
                .await()

            if (!query.isEmpty) {
                query.documents.first().toObject(Conversation::class.java) ?: Conversation(
                    conversationId = query.documents.first().id,
                    orderId = orderId,
                    customerId = customerId
                )
            } else {
                val docRef = firestore.collection(FirestoreCollections.CONVERSATIONS).document()
                val newConv = Conversation(
                    conversationId = docRef.id,
                    orderId = orderId,
                    customerId = customerId,
                    createdAt = System.currentTimeMillis()
                )
                docRef.set(newConv).await()
                newConv
            }
        } catch (e: Exception) {
            Conversation(orderId = orderId, customerId = customerId)
        }
    }

    override fun observeMessages(conversationId: String): Flow<List<ChatMessage>> = callbackFlow {
        val listener = firestore.collection(FirestoreCollections.MESSAGES)
            .whereEqualTo("conversationId", conversationId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val messages = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(ChatMessage::class.java)
                }?.sortedBy { it.timestamp } ?: emptyList()
                trySend(messages)
            }
        awaitClose { listener.remove() }
    }

    override suspend fun sendMessage(message: ChatMessage): Boolean {
        return try {
            val docRef = if (message.messageId.isEmpty()) {
                firestore.collection(FirestoreCollections.MESSAGES).document()
            } else {
                firestore.collection(FirestoreCollections.MESSAGES).document(message.messageId)
            }
            val toSave = message.copy(
                messageId = docRef.id,
                timestamp = System.currentTimeMillis()
            )
            docRef.set(toSave).await()
            true
        } catch (e: Exception) {
            false
        }
    }
}
