package com.nishan.shubhampowerconnect.data

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.nishan.shubhampowerconnect.model.Brand
import com.nishan.shubhampowerconnect.model.Category
import com.nishan.shubhampowerconnect.model.DeliverySettings
import com.nishan.shubhampowerconnect.model.Grade
import kotlinx.coroutines.tasks.await

object FirestoreInitializer {

    private const val TAG = "FirestoreInitializer"

    const val BOOTSTRAP_MARKER_DOCUMENT = "bootstrap"
    private const val SEED_BRAND_ID = "brand_1"
    private const val SEED_CATEGORY_ID = "cat_1"
    private const val SEED_GRADE_ID = "grade_1"

    /**
     * Creates the initial Firestore documents the first time the app runs.
     *
     * Firestore collections only exist once they contain a document, so this seeds one
     * document per starter collection and writes a bootstrap marker in the same atomic
     * batch. The marker makes the operation run exactly once, and the security rules only
     * accept the seed documents while that marker is being created.
     */
    suspend fun initializeFirestoreCollections(
        firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
    ): Boolean {
        return try {
            val markerRef = firestore
                .collection(FirestoreCollections.META)
                .document(BOOTSTRAP_MARKER_DOCUMENT)

            if (markerRef.get().await().exists()) {
                return true
            }

            val batch = firestore.batch()

            batch.set(
                firestore.collection(FirestoreCollections.DELIVERY_SETTINGS).document("default"),
                DeliverySettings(
                    settingId = "default",
                    deliveryRatePerKm = 50.0,
                    businessLatitude = 27.7172,
                    businessLongitude = 85.3240,
                    updatedBy = "system",
                    updatedAt = System.currentTimeMillis()
                )
            )

            batch.set(
                firestore.collection(FirestoreCollections.BRANDS).document(SEED_BRAND_ID),
                Brand(
                    brandId = SEED_BRAND_ID,
                    brandName = "Shubham Power",
                    countryOfOrigin = "Nepal",
                    isActive = true,
                    createdAt = System.currentTimeMillis()
                )
            )

            batch.set(
                firestore.collection(FirestoreCollections.CATEGORIES).document(SEED_CATEGORY_ID),
                Category(
                    categoryId = SEED_CATEGORY_ID,
                    categoryName = "Lubricants & Engine Oil",
                    isBrandExclusive = false,
                    isActive = true
                )
            )

            batch.set(
                firestore.collection(FirestoreCollections.GRADES).document(SEED_GRADE_ID),
                Grade(
                    gradeId = SEED_GRADE_ID,
                    gradeName = "Grade A1",
                    isBrandExclusive = false,
                    isActive = true
                )
            )

            batch.set(
                markerRef,
                mapOf(
                    "initialized" to true,
                    "initializedAt" to System.currentTimeMillis(),
                    "version" to 1
                )
            )

            batch.commit().await()
            Log.i(TAG, "Firestore bootstrap completed.")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Firestore bootstrap failed.", e)
            false
        }
    }
}
