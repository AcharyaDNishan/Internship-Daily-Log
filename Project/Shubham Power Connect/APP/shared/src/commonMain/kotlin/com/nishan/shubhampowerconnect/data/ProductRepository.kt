package com.nishan.shubhampowerconnect.data

import com.nishan.shubhampowerconnect.model.Brand
import com.nishan.shubhampowerconnect.model.Category
import com.nishan.shubhampowerconnect.model.Grade
import com.nishan.shubhampowerconnect.model.Product
import kotlinx.coroutines.flow.Flow

interface ProductRepository {
    fun observeProducts(): Flow<List<Product>>
    fun observeBrands(): Flow<List<Brand>>
    fun observeCategories(): Flow<List<Category>>
    fun observeGrades(): Flow<List<Grade>>

    suspend fun getProductById(productId: String): Product?
    suspend fun saveProduct(product: Product): Boolean
    suspend fun saveBrand(brand: Brand): Boolean
    suspend fun saveCategory(category: Category): Boolean
    suspend fun saveGrade(grade: Grade): Boolean
}
