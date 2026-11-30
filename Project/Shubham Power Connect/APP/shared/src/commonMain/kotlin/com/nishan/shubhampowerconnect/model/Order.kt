package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
data class OrderItem(
    val productId: String = "",
    val productName: String = "",
    val brandName: String = "",
    val variantLiters: Int = 1,
    val unitPrice: Double = 0.0,
    val quantity: Int = 1,
    val subtotal: Double = 0.0
)

@Serializable
data class Order(
    val orderId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val items: List<OrderItem> = emptyList(),
    val deliveryLocationAddress: String = "",
    val deliveryLatitude: Double = 0.0,
    val deliveryLongitude: Double = 0.0,
    val deliveryDistanceKm: Double = 0.0,
    val deliveryRatePerKm: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val subtotal: Double = 0.0,
    val vatIncluded: Double = 0.0,
    val totalAmount: Double = 0.0,
    val orderStatus: OrderStatus = OrderStatus.ORDER_RECEIVED,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deliveredAt: Long? = null,
    val customerConfirmedAt: Long? = null
)
