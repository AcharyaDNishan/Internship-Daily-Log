package com.nishan.shubhampowerconnect.data

import com.nishan.shubhampowerconnect.model.Order
import com.nishan.shubhampowerconnect.model.OrderStatus
import kotlinx.coroutines.flow.Flow

interface OrderRepository {
    suspend fun createOrder(order: Order): Boolean
    suspend fun getOrderById(orderId: String): Order?
    fun observeOrdersForCustomer(customerId: String): Flow<List<Order>>
    fun observeAllOrders(): Flow<List<Order>>
    suspend fun updateOrderStatus(orderId: String, status: OrderStatus): Boolean
    suspend fun confirmDelivery(orderId: String): Boolean
}
