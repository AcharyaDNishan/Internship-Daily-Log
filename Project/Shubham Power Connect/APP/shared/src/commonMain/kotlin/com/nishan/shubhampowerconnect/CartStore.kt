package com.nishan.shubhampowerconnect

import androidx.compose.runtime.mutableStateListOf
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToLong

/**
 * Front-end cart state. It survives app restarts through a serialized snapshot
 * in [CartStorage]; placing orders (stock reservation, payment) is handled
 * separately on the server.
 */
@Serializable
data class CartItem(
    val productId: String,
    val name: String,
    val brandName: String = "",
    val imageUrl: String = "",
    val unitPrice: Double,
    val stockQuantity: Int,
    val quantity: Int = 1,
) {
    val lineTotal: Double get() = roundMoney(unitPrice * quantity)
    val maxQuantity: Int get() = if (stockQuantity > 0) stockQuantity else 99
}

/** Money is kept to two decimals so repeated sums do not drift. */
internal fun roundMoney(value: Double): Double =
    if (value.isFinite()) (value * 100.0).roundToLong() / 100.0 else 0.0

/** Serialized form of the cart, versioned so old payloads are ignored safely. */
@Serializable
private data class CartSnapshot(
    val version: Int = CartStore.SNAPSHOT_VERSION,
    val items: List<CartItem> = emptyList(),
)

object CartStore {
    const val SNAPSHOT_VERSION = 1

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val items = mutableStateListOf<CartItem>()

    /** Delivery choice made at checkout; kept while the customer browses. */
    val delivery = DeliveryLocationState()

    /** Total number of units in the cart, across all products. */
    val itemCount: Int get() = items.sumOf { it.quantity }

    /** Number of different products in the cart. */
    val distinctItemCount: Int get() = items.size

    /** Sum of every line, rounded once so the total matches the displayed lines. */
    val subtotal: Double get() = roundMoney(items.sumOf { it.lineTotal })

    /**
     * Puts [quantity] units of [product] in the cart. The amount is clamped to
     * the stock limit, so a bulk add can never exceed what is on hand.
     */
    fun add(product: Product, quantity: Int = 1) {
        val want = quantity.coerceAtLeast(1)
        val index = items.indexOfFirst { it.productId == product.id }
        if (index == -1) {
            val stock = product.stockQuantity.coerceAtLeast(0)
            val first = CartItem(
                productId = product.id,
                name = product.name,
                brandName = product.brandName,
                imageUrl = product.imageUrl,
                unitPrice = roundMoney(product.price),
                stockQuantity = stock,
            )
            items.add(first.copy(quantity = want.coerceIn(1, first.maxQuantity)))
        } else {
            val existing = items[index]
            items[index] = existing.copy(
                quantity = (existing.quantity + want).coerceAtMost(existing.maxQuantity),
            )
        }
    }

    /** Units of [productId] already in the cart, or 0 when it is not there. */
    fun quantityOf(productId: String): Int =
        items.firstOrNull { it.productId == productId }?.quantity ?: 0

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

    /** Sets the unit price of a cart line, for example after a deal refresh. */
    fun updateUnitPrice(productId: String, price: Double) {
        if (!price.isFinite() || price < 0) return
        val index = items.indexOfFirst { it.productId == productId }
        if (index == -1) return
        val item = items[index]
        val rounded = roundMoney(price)
        if (item.unitPrice != rounded) items[index] = item.copy(unitPrice = rounded)
    }

    /**
     * Reloads each line's unit price from the server so the cart matches the
     * best running deal. A failed lookup keeps the old price, and the server
     * still re-prices every line when the order is placed.
     */
    suspend fun refreshPrices() {
        for (item in items.toList()) {
            val price = runCatching { getProductPrice(item.productId) }.getOrNull() ?: continue
            updateUnitPrice(item.productId, price.finalPrice)
        }
    }

    fun clear() {
        items.clear()
    }

    /** Current cart as persisted text. Called whenever [items] changes. */
    fun snapshot(): String =
        json.encodeToString(CartSnapshot(version = SNAPSHOT_VERSION, items = items.toList()))

    /**
     * Loads a saved cart. A blank, malformed, foreign-version or already-filled
     * cart is left alone, so a broken snapshot can never block shopping.
     */
    fun restore(snapshot: String?) {
        if (snapshot.isNullOrBlank() || items.isNotEmpty()) return
        val saved = runCatching { json.decodeFromString<CartSnapshot>(snapshot) }.getOrNull() ?: return
        if (saved.version != SNAPSHOT_VERSION) return
        items.addAll(
            saved.items
                .mapNotNull { it.sanitized() }
                .distinctBy { it.productId }
        )
    }

    /** Drops rows that could not be sold and re-applies current stock limits. */
    private fun CartItem.sanitized(): CartItem? {
        if (productId.isBlank() || name.isBlank() || unitPrice < 0 || quantity <= 0) return null
        val stock = stockQuantity.coerceAtLeast(0)
        return copy(
            unitPrice = roundMoney(unitPrice),
            stockQuantity = stock,
            quantity = quantity.coerceIn(1, maxQuantity),
        )
    }
}
