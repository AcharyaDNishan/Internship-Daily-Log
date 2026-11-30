package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
data class Inventory(
    val inventoryId: String = "",
    val productId: String = "",
    val variantLiters: Int = 1,
    val stockQuantity: Int = 0,
    val updatedAt: Long = 0L
)
