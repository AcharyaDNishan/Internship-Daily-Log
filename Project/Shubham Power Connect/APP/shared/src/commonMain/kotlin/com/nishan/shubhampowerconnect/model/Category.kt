package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
data class Category(
    val categoryId: String = "",
    val categoryName: String = "",
    val isBrandExclusive: Boolean = false,
    val associatedBrandId: String? = null,
    val isActive: Boolean = true
)
