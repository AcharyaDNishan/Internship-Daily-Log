package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
data class Grade(
    val gradeId: String = "",
    val gradeName: String = "",
    val isBrandExclusive: Boolean = false,
    val associatedBrandId: String? = null,
    val isActive: Boolean = true
)
