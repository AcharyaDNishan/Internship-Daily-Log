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
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val loadMoreError: String? = null,
)

private sealed interface OrdersQuery {
    data class Mine(val uid: String) : OrdersQuery
    data class AdminSearch(val adminUid: String, val search: String) : OrdersQuery
    data class AdminDay(
        val adminUid: String,
        val fromMillis: Long,
        val toMillis: Long,
    ) : OrdersQuery
}

private fun OrdersQuery.pageSize(): Int = when (this) {
    is OrdersQuery.AdminDay -> 50
    is OrdersQuery.Mine, is OrdersQuery.AdminSearch -> ORDER_PAGE_SIZE
}

private fun OrdersQuery.fallback(): String = when (this) {
    is OrdersQuery.AdminSearch -> "Could not load the order history."
    is OrdersQuery.AdminDay, is OrdersQuery.Mine -> "Could not load orders."
}

private suspend fun OrdersQuery.fetch(offset: Int): List<Order> = when (this) {
    is OrdersQuery.Mine -> loadMyOrders(uid, pageSize(), offset)
    is OrdersQuery.AdminDay -> loadOrdersForDay(
        adminUid, fromMillis, toMillis, pageSize(), offset,
    )
    is OrdersQuery.AdminSearch -> loadAllOrdersForAdmin(
        adminUid, search, pageSize(), offset,
    )
}

/**
 * State holder for order lists and order actions. Server-side pricing and
 * status rules stay in [OrdersApi]; this repository keeps UI state and returns
 * an [AppResult] for every action. Lists load in pages and append with
 * [loadMore].
 */
object OrdersRepository {
    private val _state = MutableStateFlow(OrdersState())
    val state: StateFlow<OrdersState> = _state.asStateFlow()
    private var currentQuery: OrdersQuery? = null

    /** Loads the first page of the signed-in customer's own orders. */
    suspend fun refreshMyOrders(uid: String) = loadFirstPage(OrdersQuery.Mine(uid))

    /** Loads the first page of the unfinished orders of one local day for an admin. */
    suspend fun refreshAdminOrdersForDay(adminUid: String, fromMillis: Long, toMillis: Long) =
        loadFirstPage(OrdersQuery.AdminDay(adminUid, fromMillis, toMillis))

    /** Loads the first page of the admin history, filtered by [search]. */
    suspend fun refreshAllOrdersForAdmin(adminUid: String, search: String) =
        loadFirstPage(OrdersQuery.AdminSearch(adminUid, search))

    /** Fetches the next page of the current list and appends it. */
    suspend fun loadMore() {
        val query = currentQuery ?: return
        val state = _state.value
        if (state.isLoading || state.isLoadingMore || !state.hasMore) return
        _state.update { it.copy(isLoadingMore = true, loadMoreError = null) }
        val offset = state.orders.size
        val result = appResultOf(query.fallback()) { query.fetch(offset) }
        if (currentQuery != query) return
        when (result) {
            is AppResult.Success -> _state.update { current ->
                val known = current.orders.mapTo(mutableSetOf()) { it.id }
                val added = result.value.filter { known.add(it.id) }
                current.copy(
                    orders = current.orders + added,
                    isLoadingMore = false,
                    hasMore = result.value.size >= query.pageSize(),
                    loadMoreError = null,
                )
            }
            is AppResult.Failure -> _state.update {
                it.copy(isLoadingMore = false, loadMoreError = result.error.message)
            }
        }
    }

    /** Places the order on the server and returns the created order row. */
    suspend fun place(
        userId: String,
        items: List<PlaceOrderItem>,
        deliveryZone: String,
        deliveryAddress: String,
        deliveryFee: Double,
        idempotencyKey: String,
    ): AppResult<PlacedOrder> = appResultOf("Could not place the order.") {
        placeOrder(
            userId = userId,
            items = items,
            deliveryZone = deliveryZone,
            deliveryAddress = deliveryAddress,
            deliveryFee = deliveryFee,
            idempotencyKey = idempotencyKey,
        )
    }

    /** Sends the cart as an inquiry and returns the created row. */
    suspend fun inquire(
        userId: String,
        items: List<PlaceOrderItem>,
        deliveryZone: String,
        deliveryAddress: String,
        deliveryFee: Double,
        idempotencyKey: String,
    ): AppResult<PlacedOrder> = appResultOf("Could not send the inquiry.") {
        placeInquiry(
            userId = userId,
            items = items,
            deliveryZone = deliveryZone,
            deliveryAddress = deliveryAddress,
            deliveryFee = deliveryFee,
            idempotencyKey = idempotencyKey,
        )
    }

    /** Admin only: sends the quotation for an inquiry. */
    suspend fun quote(
        adminUid: String,
        orderId: String,
        items: List<QuotationItem>,
    ): AppResult<Unit> = appResultOf("Could not send the quotation.") {
        sendQuotation(adminUid, orderId, items)
    }

    /** Customer only: accepts the quotation and sends the order. */
    suspend fun confirmQuote(
        userId: String,
        orderId: String,
        keepProductIds: List<String>,
    ): AppResult<PlacedOrder> = appResultOf("Could not send the order.") {
        confirmQuotation(userId, orderId, keepProductIds)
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

    /** Customer-only: cancels an order before dispatch with a reason. */
    suspend fun cancel(userId: String, orderId: String, reason: String): AppResult<Unit> =
        appResultOf("Could not cancel the order.") {
            cancelOrder(userId, orderId, reason)
        }

    /** Latest payment details for an order, readable by its owner or an admin. */
    suspend fun loadPayment(actorUid: String, orderId: String): AppResult<OrderPayment?> =
        appResultOf("Could not load the payment details.") {
            loadOrderPayment(actorUid, orderId)
        }

    /** Customer submits a payment claim. Retry with the same key is safe. */
    suspend fun submitPayment(
        userId: String,
        orderId: String,
        idempotencyKey: String,
        reference: String,
    ): AppResult<OrderPayment> = appResultOf("Could not submit the payment.") {
        submitOrderPayment(userId, orderId, idempotencyKey, reference)
    }

    /** Admin confirms a payment arrived. */
    suspend fun verifyPayment(adminUid: String, paymentId: String): AppResult<OrderPayment> =
        appResultOf("Could not confirm the payment.") {
            verifyOrderPayment(adminUid, paymentId)
        }

    /** Admin marks a pending payment as failed. */
    suspend fun failPayment(
        adminUid: String,
        paymentId: String,
        reason: String,
    ): AppResult<OrderPayment> = appResultOf("Could not update the payment.") {
        failOrderPayment(adminUid, paymentId, reason)
    }

    /** Admin refunds a paid payment. */
    suspend fun refundPayment(adminUid: String, paymentId: String): AppResult<OrderPayment> =
        appResultOf("Could not refund the payment.") {
            refundOrderPayment(adminUid, paymentId)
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

    /** Admin only: attaches a transport company's bilty picture URL. */
    suspend fun attachBilty(
        adminUid: String,
        orderId: String,
        url: String,
    ): AppResult<Unit> = appResultOf("Could not attach the bilty.") {
        setOrderBilty(adminUid, orderId, url)
    }

    fun clear() {
        currentQuery = null
        _state.value = OrdersState()
    }

    private suspend fun loadFirstPage(query: OrdersQuery) {
        currentQuery = query
        _state.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
                isLoadingMore = false,
                hasMore = false,
                loadMoreError = null,
            )
        }
        when (val result = appResultOf(query.fallback()) { query.fetch(0) }) {
            is AppResult.Success -> {
                if (currentQuery != query) return
                _state.update {
                    it.copy(
                        orders = result.value,
                        isLoading = false,
                        errorMessage = null,
                        hasMore = result.value.size >= query.pageSize(),
                    )
                }
            }
            is AppResult.Failure -> {
                if (currentQuery != query) return
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = result.error.message,
                    )
                }
            }
        }
    }
}
