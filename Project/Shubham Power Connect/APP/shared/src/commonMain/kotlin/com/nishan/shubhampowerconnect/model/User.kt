package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
data class User(
    val uid: String = "",
    val representativeName: String = "",
    val companyName: String = "",
    val vatNumber: String = "",
    val phoneNumber: String = "",
    val locationLatitude: Double = 0.0,
    val locationLongitude: Double = 0.0,
    val locationAddress: String = "",
    val role: AppRole = AppRole.CUSTOMER,
    val accountStatus: String = "ACTIVE",
    val createdAt: Long = 0L
)
