package com.nishan.shubhampowerconnect

/**
 * Compatibility facade over [CartRepository] for callers that do not collect
 * the cart flow (for example unit tests). New UI code should read
 * [CartRepository.state] so it updates when the cart changes.
 */
object CartStore {
    const val SNAPSHOT_VERSION = CartRepository.SNAPSHOT_VERSION

    val items: List<CartItem> get() = CartRepository.state.value.items

    /** Delivery choice made at checkout; kept while the customer browses. */
    val delivery: DeliveryLocationState get() = CartRepository.delivery

    /** Total number of units in the cart, across all products. */
    val itemCount: Int get() = CartRepository.state.value.itemCount

    /** Number of different products in the cart. */
    val distinctItemCount: Int get() = CartRepository.state.value.distinctItemCount

    /** Sum of every line, rounded once so the total matches the displayed lines. */
    val subtotal: Double get() = CartRepository.state.value.subtotal

    fun add(product: Product, quantity: Int = 1) = CartRepository.add(product, quantity)

    fun quantityOf(productId: String): Int = CartRepository.quantityOf(productId)

    fun changeQuantity(productId: String, delta: Int) =
        CartRepository.changeQuantity(productId, delta)

    fun remove(productId: String) = CartRepository.remove(productId)

    fun updateUnitPrice(productId: String, price: Double) =
        CartRepository.updateUnitPrice(productId, price)

    suspend fun refreshPrices() = CartRepository.refreshPrices()

    fun clear() = CartRepository.clear()

    fun snapshot(): String = CartRepository.snapshot()

    fun restore(snapshot: String?) = CartRepository.restore(snapshot)
}
