package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
data class DeliverySettings(
    val settingId: String = "default",
    val deliveryRatePerKm: Double = 0.0,
    val businessLatitude: Double = 0.0,
    val businessLongitude: Double = 0.0,
    val updatedBy: String = "",
    val updatedAt: Long = 0L
)
