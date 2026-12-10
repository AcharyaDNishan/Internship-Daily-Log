package com.nishan.shubhampowerconnect

import androidx.compose.runtime.mutableStateListOf

/**
 * Front-end cart state. It lives in memory for the running app; placing orders
 * (pricing, stock reservation, payment) is handled separately.
 */
data class CartItem(
    val productId: String,
    val name: String,
    val brandName: String,
    val imageUrl: String,
    val unitPrice: Double,
    val stockQuantity: Int,
    val quantity: Int = 1,
) {
    val lineTotal: Double get() = unitPrice * quantity
    val maxQuantity: Int get() = if (stockQuantity > 0) stockQuantity else 99
}

object CartStore {
    val items = mutableStateListOf<CartItem>()

    /** Delivery choice made at checkout; kept while the customer browses. */
    val delivery = DeliveryLocationState()

    val itemCount: Int get() = items.sumOf { it.quantity }

    val subtotal: Double get() = items.sumOf { it.lineTotal }

    fun add(product: Product) {
        val index = items.indexOfFirst { it.productId == product.id }
        if (index == -1) {
            items.add(
                CartItem(
                    productId = product.id,
                    name = product.name,
                    brandName = product.brandName,
                    imageUrl = product.imageUrl,
                    unitPrice = product.price,
                    stockQuantity = product.stockQuantity,
                )
            )
        } else {
            val existing = items[index]
            if (existing.quantity < existing.maxQuantity) {
                items[index] = existing.copy(quantity = existing.quantity + 1)
            }
        }
    }

    fun changeQuantity(productId: String, delta: Int) {
        val index = items.indexOfFirst { it.productId == productId }
        if (index == -1) return
        val item = items[index]
        val next = (item.quantity + delta).coerceIn(0, item.maxQuantity)
        if (next == 0) {
            items.removeAt(index)
        } else {
            items[index] = item.copy(quantity = next)
        }
    }

    fun remove(productId: String) {
        items.removeAll { it.productId == productId }
    }

    fun clear() {
        items.clear()
    }
}
