package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
data class Brand(
    val brandId: String = "",
    val brandName: String = "",
    val countryOfOrigin: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = 0L
)
