package com.nishan.shubhampowerconnect.data

import com.google.firebase.firestore.FirebaseFirestore
import com.nishan.shubhampowerconnect.model.DeliverySettings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreDeliveryRepositoryImpl(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : DeliveryRepository {

    override fun observeDeliverySettings(): Flow<DeliverySettings?> = callbackFlow {
        val listener = firestore.collection(FirestoreCollections.DELIVERY_SETTINGS)
            .document("default")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                trySend(snapshot?.toObject(DeliverySettings::class.java))
            }
        awaitClose { listener.remove() }
    }

    override suspend fun getDeliverySettings(): DeliverySettings? {
        return try {
            val snapshot = firestore.collection(FirestoreCollections.DELIVERY_SETTINGS)
                .document("default")
                .get()
                .await()
            snapshot.toObject(DeliverySettings::class.java)
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun updateDeliveryRate(ratePerKm: Double, adminUid: String): Boolean {
        return try {
            val settings = DeliverySettings(
                settingId = "default",
                deliveryRatePerKm = ratePerKm,
                updatedBy = adminUid,
                updatedAt = System.currentTimeMillis()
            )
            firestore.collection(FirestoreCollections.DELIVERY_SETTINGS)
                .document("default")
                .set(settings)
                .await()
            true
        } catch (e: Exception) {
            false
        }
    }

    override fun calculateDeliveryCharge(distanceKm: Double, ratePerKm: Double): Double {
        return (distanceKm * ratePerKm).let { kotlin.math.round(it * 100) / 100.0 }
    }
}
