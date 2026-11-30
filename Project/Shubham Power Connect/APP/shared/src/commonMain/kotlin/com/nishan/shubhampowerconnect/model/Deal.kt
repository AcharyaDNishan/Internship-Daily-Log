package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
data class Deal(
    val dealId: String = "",
    val title: String = "",
    val description: String = "",
    val discountPercentage: Double = 0.0,
    val productId: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = 0L
)
