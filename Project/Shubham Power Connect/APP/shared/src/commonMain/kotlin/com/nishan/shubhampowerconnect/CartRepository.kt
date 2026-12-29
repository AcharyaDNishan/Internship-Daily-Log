package com.nishan.shubhampowerconnect

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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

/** Everything a screen needs to draw the cart, exposed as one flow value. */
data class CartState(
    val items: List<CartItem> = emptyList(),
) {
    /** Total number of units in the cart, across all products. */
    val itemCount: Int get() = items.sumOf { it.quantity }

    /** Number of different products in the cart. */
    val distinctItemCount: Int get() = items.size

    /** Sum of every line, rounded once so the total matches the displayed lines. */
    val subtotal: Double get() = roundMoney(items.sumOf { it.lineTotal })
}

/** Serialized form of the cart, versioned so old payloads are ignored safely. */
@Serializable
private data class CartSnapshot(
    val version: Int = CartRepository.SNAPSHOT_VERSION,
    val items: List<CartItem> = emptyList(),
)

/**
 * Single source of truth for the cart. Screens read [state] and call the
 * methods below; every change emits a new immutable [CartState].
 */
object CartRepository {
    const val SNAPSHOT_VERSION = 1

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _state = MutableStateFlow(CartState())
    val state: StateFlow<CartState> = _state.asStateFlow()

    /** Delivery choice made at checkout; kept while the customer browses. */
    val delivery = DeliveryLocationState()

    /** Account that owns the cart in memory. Blank means nobody is signed in. */
    var owner: String = ""
        private set

    private var hydrated = false

    /**
     * Points the cart at [userId] and loads that account's saved cart. A switch
     * to another account always starts empty, so one person can never see or
     * change another person's cart.
     */
    fun switchOwner(userId: String, storage: CartStorage) {
        val next = userId.trim()
        if (hydrated && next == owner) return
        owner = next
        _state.value = CartState()
        delivery.reset()
        val saved = runCatching { storage.read(next) }.getOrNull()
        restore(saved)
        hydrated = true
    }

    /**
     * Puts [quantity] units of [product] in the cart. The amount is clamped to
     * the stock limit, so a bulk add can never exceed what is on hand.
     */
    fun add(product: Product, quantity: Int = 1) {
        val want = quantity.coerceAtLeast(1)
        _state.update { current ->
            val index = current.items.indexOfFirst { it.productId == product.id }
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
                current.copy(
                    items = current.items + first.copy(quantity = want.coerceIn(1, first.maxQuantity)),
                )
            } else {
                val next = current.items.toMutableList()
                val existing = next[index]
                next[index] = existing.copy(
                    quantity = (existing.quantity + want).coerceAtMost(existing.maxQuantity),
                )
                current.copy(items = next)
            }
        }
    }

    /** Units of [productId] already in the cart, or 0 when it is not there. */
    fun quantityOf(productId: String): Int =
        _state.value.items.firstOrNull { it.productId == productId }?.quantity ?: 0

    fun changeQuantity(productId: String, delta: Int) {
        _state.update { current ->
            val index = current.items.indexOfFirst { it.productId == productId }
            if (index == -1) return@update current
            val next = current.items.toMutableList()
            val item = next[index]
            val wanted = (item.quantity + delta).coerceIn(0, item.maxQuantity)
            if (wanted == 0) {
                next.removeAt(index)
            } else {
                next[index] = item.copy(quantity = wanted)
            }
            current.copy(items = next)
        }
    }

    fun remove(productId: String) {
        _state.update { current ->
            current.copy(items = current.items.filterNot { it.productId == productId })
        }
    }

    /** Sets the unit price of a cart line, for example after a deal refresh. */
    fun updateUnitPrice(productId: String, price: Double) {
        if (!price.isFinite() || price < 0) return
        val rounded = roundMoney(price)
        _state.update { current ->
            val index = current.items.indexOfFirst { it.productId == productId }
            if (index == -1) return@update current
            val item = current.items[index]
            if (item.unitPrice == rounded) return@update current
            val next = current.items.toMutableList()
            next[index] = item.copy(unitPrice = rounded)
            current.copy(items = next)
        }
    }

    /**
     * Reloads each line's unit price from the server so the cart matches the
     * best running deal. A failed lookup keeps the old price, and the server
     * still re-prices every line when the order is placed.
     */
    suspend fun refreshPrices() {
        for (item in _state.value.items) {
            val price = DealsRepository.getProductPrice(item.productId).getOrNull() ?: continue
            updateUnitPrice(item.productId, price.finalPrice)
        }
    }

    fun clear() {
        _state.value = CartState()
    }

    /** Current cart as persisted text. Called whenever [state] changes. */
    fun snapshot(): String =
        json.encodeToString(CartSnapshot(version = SNAPSHOT_VERSION, items = _state.value.items))

    /**
     * Loads a saved cart. A blank, malformed, foreign-version or already-filled
     * cart is left alone, so a broken snapshot can never block shopping.
     */
    fun restore(snapshot: String?) {
        if (snapshot.isNullOrBlank() || _state.value.items.isNotEmpty()) return
        val saved = runCatching { json.decodeFromString<CartSnapshot>(snapshot) }.getOrNull() ?: return
        if (saved.version != SNAPSHOT_VERSION) return
        val restored = saved.items
            .mapNotNull { it.sanitized() }
            .distinctBy { it.productId }
        _state.value = CartState(items = restored)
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
