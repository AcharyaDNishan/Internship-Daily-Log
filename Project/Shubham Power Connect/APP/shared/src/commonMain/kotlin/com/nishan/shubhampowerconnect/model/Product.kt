package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
data class ProductVariant(
    val liters: Int = 1,
    val price: Double = 0.0,
    val stockQuantity: Int = 0
)

@Serializable
data class Product(
    val productId: String = "",
    val brandId: String = "",
    val productName: String = "",
    val categoryId: String = "",
    val gradeId: String = "",
    val description: String = "",
    val imageUrls: List<String> = emptyList(),
    val variants: List<ProductVariant> = emptyList(),
    val stockQuantity: Int = 0,
    val isAvailable: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)
