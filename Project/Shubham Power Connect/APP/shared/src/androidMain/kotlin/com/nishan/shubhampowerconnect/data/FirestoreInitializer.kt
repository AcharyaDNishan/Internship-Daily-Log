package com.nishan.shubhampowerconnect.data

import com.google.firebase.firestore.FirebaseFirestore
import com.nishan.shubhampowerconnect.model.Brand
import com.nishan.shubhampowerconnect.model.Category
import com.nishan.shubhampowerconnect.model.DeliverySettings
import com.nishan.shubhampowerconnect.model.Grade
import kotlinx.coroutines.tasks.await

object FirestoreInitializer {

    suspend fun initializeFirestoreCollections(firestore: FirebaseFirestore = FirebaseFirestore.getInstance()): Boolean {
        return try {
            // 1. Initialize default Delivery Settings
            val deliverySettingsDoc = firestore.collection(FirestoreCollections.DELIVERY_SETTINGS).document("default")
            val existingSettings = deliverySettingsDoc.get().await()
            if (!existingSettings.exists()) {
                val defaultSettings = DeliverySettings(
                    settingId = "default",
                    deliveryRatePerKm = 50.0,
                    businessLatitude = 27.7172,
                    businessLongitude = 85.3240,
                    updatedBy = "system",
                    updatedAt = System.currentTimeMillis()
                )
                deliverySettingsDoc.set(defaultSettings).await()
            }

            // 2. Initialize default Brands if empty
            val brandsColl = firestore.collection(FirestoreCollections.BRANDS)
            val brandsSnap = brandsColl.get().await()
            if (brandsSnap.isEmpty) {
                val brand = Brand(
                    brandId = "brand_1",
                    brandName = "Shubham Power",
                    countryOfOrigin = "Nepal",
                    isActive = true,
                    createdAt = System.currentTimeMillis()
                )
                brandsColl.document(brand.brandId).set(brand).await()
            }

            // 3. Initialize default Categories if empty
            val categoriesColl = firestore.collection(FirestoreCollections.CATEGORIES)
            val categoriesSnap = categoriesColl.get().await()
            if (categoriesSnap.isEmpty) {
                val category = Category(
                    categoryId = "cat_1",
                    categoryName = "Lubricants & Engine Oil",
                    isBrandExclusive = false,
                    isActive = true
                )
                categoriesColl.document(category.categoryId).set(category).await()
            }

            // 4. Initialize default Grades if empty
            val gradesColl = firestore.collection(FirestoreCollections.GRADES)
            val gradesSnap = gradesColl.get().await()
            if (gradesSnap.isEmpty) {
                val grade = Grade(
                    gradeId = "grade_1",
                    gradeName = "Grade A1",
                    isBrandExclusive = false,
                    isActive = true
                )
                gradesColl.document(grade.gradeId).set(grade).await()
            }

            true
        } catch (e: Exception) {
            false
        }
    }
}
