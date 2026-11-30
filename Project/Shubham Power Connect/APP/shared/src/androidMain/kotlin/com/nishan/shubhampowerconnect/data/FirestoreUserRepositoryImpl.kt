package com.nishan.shubhampowerconnect.data

import com.google.firebase.firestore.FirebaseFirestore
import com.nishan.shubhampowerconnect.model.User
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreUserRepositoryImpl(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : UserRepository {

    override suspend fun getUserProfile(uid: String): User? {
        return try {
            val snapshot = firestore.collection(FirestoreCollections.USERS)
                .document(uid)
                .get()
                .await()
            snapshot.toObject(User::class.java)
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun saveUserProfile(user: User): Boolean {
        return try {
            firestore.collection(FirestoreCollections.USERS)
                .document(user.uid)
                .set(user)
                .await()
            true
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun checkVatExists(vatNumber: String): Boolean {
        return try {
            val query = firestore.collection(FirestoreCollections.USERS)
                .whereEqualTo("vatNumber", vatNumber)
                .get()
                .await()
            !query.isEmpty
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun checkPhoneExists(phoneNumber: String): Boolean {
        return try {
            val query = firestore.collection(FirestoreCollections.USERS)
                .whereEqualTo("phoneNumber", phoneNumber)
                .get()
                .await()
            !query.isEmpty
        } catch (e: Exception) {
            false
        }
    }

    override fun observeAllCustomers(): Flow<List<User>> = callbackFlow {
        val listener = firestore.collection(FirestoreCollections.USERS)
            .whereEqualTo("role", "CUSTOMER")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val users = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(User::class.java)
                } ?: emptyList()
                trySend(users)
            }
        awaitClose { listener.remove() }
    }
}
