package com.nishan.shubhampowerconnect.data

import com.google.firebase.firestore.FirebaseFirestore
import com.nishan.shubhampowerconnect.model.Brand
import com.nishan.shubhampowerconnect.model.Category
import com.nishan.shubhampowerconnect.model.Grade
import com.nishan.shubhampowerconnect.model.Product
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreProductRepositoryImpl(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ProductRepository {

    override fun observeProducts(): Flow<List<Product>> = callbackFlow {
        val listener = firestore.collection(FirestoreCollections.PRODUCTS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val products = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Product::class.java)
                } ?: emptyList()
                trySend(products)
            }
        awaitClose { listener.remove() }
    }

    override fun observeBrands(): Flow<List<Brand>> = callbackFlow {
        val listener = firestore.collection(FirestoreCollections.BRANDS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val brands = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Brand::class.java)
                } ?: emptyList()
                trySend(brands)
            }
        awaitClose { listener.remove() }
    }

    override fun observeCategories(): Flow<List<Category>> = callbackFlow {
        val listener = firestore.collection(FirestoreCollections.CATEGORIES)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val categories = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Category::class.java)
                } ?: emptyList()
                trySend(categories)
            }
        awaitClose { listener.remove() }
    }

    override fun observeGrades(): Flow<List<Grade>> = callbackFlow {
        val listener = firestore.collection(FirestoreCollections.GRADES)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val grades = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Grade::class.java)
                } ?: emptyList()
                trySend(grades)
            }
        awaitClose { listener.remove() }
    }

    override suspend fun getProductById(productId: String): Product? {
        return try {
            val doc = firestore.collection(FirestoreCollections.PRODUCTS)
                .document(productId)
                .get()
                .await()
            doc.toObject(Product::class.java)
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun saveProduct(product: Product): Boolean {
        return try {
            val docRef = if (product.productId.isEmpty()) {
                firestore.collection(FirestoreCollections.PRODUCTS).document()
            } else {
                firestore.collection(FirestoreCollections.PRODUCTS).document(product.productId)
            }
            val toSave = product.copy(productId = docRef.id)
            docRef.set(toSave).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun saveBrand(brand: Brand): Boolean {
        return try {
            val docRef = if (brand.brandId.isEmpty()) {
                firestore.collection(FirestoreCollections.BRANDS).document()
            } else {
                firestore.collection(FirestoreCollections.BRANDS).document(brand.brandId)
            }
            val toSave = brand.copy(brandId = docRef.id)
            docRef.set(toSave).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun saveCategory(category: Category): Boolean {
        return try {
            val docRef = if (category.categoryId.isEmpty()) {
                firestore.collection(FirestoreCollections.CATEGORIES).document()
            } else {
                firestore.collection(FirestoreCollections.CATEGORIES).document(category.categoryId)
            }
            val toSave = category.copy(categoryId = docRef.id)
            docRef.set(toSave).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun saveGrade(grade: Grade): Boolean {
        return try {
            val docRef = if (grade.gradeId.isEmpty()) {
                firestore.collection(FirestoreCollections.GRADES).document()
            } else {
                firestore.collection(FirestoreCollections.GRADES).document(grade.gradeId)
            }
            val toSave = grade.copy(gradeId = docRef.id)
            docRef.set(toSave).await()
            true
        } catch (e: Exception) {
            false
        }
    }
}
