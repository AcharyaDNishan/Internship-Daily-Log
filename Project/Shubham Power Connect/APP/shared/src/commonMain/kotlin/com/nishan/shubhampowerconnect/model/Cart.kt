package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
data class CartItem(
    val productId: String = "",
    val productName: String = "",
    val brandName: String = "",
    val selectedVariantLiters: Int = 1,
    val unitPrice: Double = 0.0,
    val quantity: Int = 1
)

@Serializable
data class Cart(
    val cartId: String = "",
    val customerId: String = "",
    val items: List<CartItem> = emptyList(),
    val updatedAt: Long = 0L
)
