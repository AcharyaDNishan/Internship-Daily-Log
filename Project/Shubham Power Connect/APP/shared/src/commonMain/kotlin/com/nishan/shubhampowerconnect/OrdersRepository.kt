package com.nishan.shubhampowerconnect

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Orders shown on the current screen, with the loading and error state. */
data class OrdersState(
    val orders: List<Order> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * State holder for order lists and order actions. Server-side pricing and
 * status rules stay in [OrdersApi]; this repository keeps UI state and returns
 * an [AppResult] for every action.
 */
object OrdersRepository {
    private val _state = MutableStateFlow(OrdersState())
    val state: StateFlow<OrdersState> = _state.asStateFlow()

    /** Loads the signed-in customer's own orders. */
    suspend fun refreshMyOrders(uid: String) {
        load("Could not load orders.") { loadMyOrders(uid) }
    }

    /** Loads the unfinished orders of one local day for an admin. */
    suspend fun refreshAdminOrdersForDay(adminUid: String, fromMillis: Long, toMillis: Long) {
        load("Could not load orders.") { loadOrdersForDay(adminUid, fromMillis, toMillis) }
    }

    /** Loads every order for the admin history, filtered by [search]. */
    suspend fun refreshAllOrdersForAdmin(adminUid: String, search: String) {
        load("Could not load the order history.") { loadAllOrdersForAdmin(adminUid, search) }
    }

    /** Places the order on the server and returns the created order row. */
    suspend fun place(
        userId: String,
        items: List<PlaceOrderItem>,
        deliveryZone: String,
        deliveryAddress: String,
        deliveryFee: Double,
    ): AppResult<PlacedOrder> = appResultOf("Could not place the order.") {
        placeOrder(
            userId = userId,
            items = items,
            deliveryZone = deliveryZone,
            deliveryAddress = deliveryAddress,
            deliveryFee = deliveryFee,
        )
    }

    /** Moves an order forward by one step. The screen reloads afterwards. */
    suspend fun advanceStatus(
        adminUid: String,
        orderId: String,
        status: String,
    ): AppResult<Unit> = appResultOf("Could not update the order status.") {
        advanceOrderStatus(adminUid, orderId, status)
    }

    /** Customer-only: confirms a delivered order. */
    suspend fun complete(userId: String, orderId: String): AppResult<Unit> =
        appResultOf("Could not complete the order.") {
            completeOrder(userId, orderId)
        }

    /** Product lines of one order, readable by its owner or an admin. */
    suspend fun loadItems(userId: String, orderId: String): AppResult<List<OrderItem>> =
        appResultOf("Could not load the order items.") {
            loadOrderItems(userId, orderId)
        }

    /** Admin only: uploads and attaches an invoice picture to the order. */
    suspend fun uploadInvoice(
        adminUid: String,
        orderId: String,
        bytes: ByteArray,
    ): AppResult<Unit> = appResultOf("Could not attach the invoice.") {
        val url = SupabaseOrderInvoiceUploader().uploadOrderInvoice(orderId, bytes)
        setOrderInvoice(adminUid, orderId, url)
    }

    /** Admin only: attaches an invoice picture URL to the order. */
    suspend fun attachInvoice(
        adminUid: String,
        orderId: String,
        url: String,
    ): AppResult<Unit> = appResultOf("Could not attach the invoice.") {
        setOrderInvoice(adminUid, orderId, url)
    }

    /** Admin only: uploads and attaches the transport company's bilty picture. */
    suspend fun uploadBilty(
        adminUid: String,
        orderId: String,
        bytes: ByteArray,
    ): AppResult<Unit> = appResultOf("Could not attach the bilty.") {
        val url = SupabaseOrderInvoiceUploader().uploadOrderBilty(orderId, bytes)
        setOrderBilty(adminUid, orderId, url)
    }

    /** Admin only: attaches the transport company's bilty picture URL. */
    suspend fun attachBilty(
        adminUid: String,
        orderId: String,
        url: String,
    ): AppResult<Unit> = appResultOf("Could not attach the bilty.") {
        setOrderBilty(adminUid, orderId, url)
    }

    fun clear() {
        _state.value = OrdersState()
    }

    private suspend fun load(fallback: String, block: suspend () -> List<Order>) {
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        when (val result = appResultOf(fallback, block)) {
            is AppResult.Success -> _state.update {
                it.copy(orders = result.value, isLoading = false, errorMessage = null)
            }
            is AppResult.Failure -> _state.update {
                it.copy(isLoading = false, errorMessage = result.error.message)
            }
        }
    }
}
