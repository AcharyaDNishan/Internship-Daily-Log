package com.nishan.shubhampowerconnect.data

import com.google.firebase.firestore.FirebaseFirestore
import com.nishan.shubhampowerconnect.model.Order
import com.nishan.shubhampowerconnect.model.OrderStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreOrderRepositoryImpl(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : OrderRepository {

    override suspend fun createOrder(order: Order): Boolean {
        return try {
            val docRef = if (order.orderId.isEmpty()) {
                firestore.collection(FirestoreCollections.ORDERS).document()
            } else {
                firestore.collection(FirestoreCollections.ORDERS).document(order.orderId)
            }
            val toSave = order.copy(
                orderId = docRef.id,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            docRef.set(toSave).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun getOrderById(orderId: String): Order? {
        return try {
            val snapshot = firestore.collection(FirestoreCollections.ORDERS)
                .document(orderId)
                .get()
                .await()
            snapshot.toObject(Order::class.java)
        } catch (e: Exception) {
            null
        }
    }

    override fun observeOrdersForCustomer(customerId: String): Flow<List<Order>> = callbackFlow {
        val listener = firestore.collection(FirestoreCollections.ORDERS)
            .whereEqualTo("customerId", customerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val orders = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Order::class.java)
                }?.sortedByDescending { it.createdAt } ?: emptyList()
                trySend(orders)
            }
        awaitClose { listener.remove() }
    }

    override fun observeAllOrders(): Flow<List<Order>> = callbackFlow {
        val listener = firestore.collection(FirestoreCollections.ORDERS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val orders = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Order::class.java)
                }?.sortedByDescending { it.createdAt } ?: emptyList()
                trySend(orders)
            }
        awaitClose { listener.remove() }
    }

    override suspend fun updateOrderStatus(orderId: String, status: OrderStatus): Boolean {
        return try {
            val updates = mutableMapOf<String, Any>(
                "orderStatus" to status.name,
                "updatedAt" to System.currentTimeMillis()
            )
            if (status == OrderStatus.DELIVERED) {
                updates["deliveredAt"] = System.currentTimeMillis()
            }
            firestore.collection(FirestoreCollections.ORDERS)
                .document(orderId)
                .update(updates)
                .await()
            true
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun confirmDelivery(orderId: String): Boolean {
        return try {
            val now = System.currentTimeMillis()
            val updates = mapOf<String, Any>(
                "orderStatus" to OrderStatus.COMPLETED.name,
                "customerConfirmedAt" to now,
                "updatedAt" to now
            )
            firestore.collection(FirestoreCollections.ORDERS)
                .document(orderId)
                .update(updates)
                .await()
            true
        } catch (e: Exception) {
            false
        }
    }
}
