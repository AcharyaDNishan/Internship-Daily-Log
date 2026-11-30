package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
data class Notification(
    val notificationId: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "ORDER_UPDATE",
    val isRead: Boolean = false,
    val createdAt: Long = 0L
)
