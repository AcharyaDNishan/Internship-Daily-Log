package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
data class Banner(
    val bannerId: String = "",
    val title: String = "",
    val imageUrl: String = "",
    val targetUrl: String? = null,
    val isActive: Boolean = true,
    val createdAt: Long = 0L
)
