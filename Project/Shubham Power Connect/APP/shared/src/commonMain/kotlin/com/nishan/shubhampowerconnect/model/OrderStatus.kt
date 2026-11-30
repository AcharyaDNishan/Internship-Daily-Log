package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
enum class OrderStatus {
    ORDER_RECEIVED,
    ITEM_NOT_IN_STOCK,
    PACKING,
    ON_DELIVERY_ROUTE,
    DELIVERED,
    CANCELLED,
    COMPLETED
}
