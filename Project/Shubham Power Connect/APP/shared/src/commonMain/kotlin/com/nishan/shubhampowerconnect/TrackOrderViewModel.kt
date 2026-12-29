package com.nishan.shubhampowerconnect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Busy flags and error text of the action buttons inside an order dialog. */
data class OrderActionState(
    val completing: Boolean = false,
    val savingStatus: Boolean = false,
    val uploading: Boolean = false,
    val uploadingBilty: Boolean = false,
    val paying: Boolean = false,
    val updatingPayment: Boolean = false,
    val cancelling: Boolean = false,
    val savingQuotation: Boolean = false,
    val ordering: Boolean = false,
    val actionError: String? = null,
    val orderItems: List<OrderItem> = emptyList(),
    val payment: OrderPayment? = null,
) {
    val isBusy: Boolean
        get() = completing || savingStatus || uploading || uploadingBilty ||
            paying || updatingPayment || cancelling || savingQuotation || ordering
}

/** Track order / order management state, including the day filter. */
data class TrackOrderUiState(
    val orders: List<Order> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val loadMoreError: String? = null,
    val dayStart: Long = 0L,
    val selectedOrder: Order? = null,
    val action: OrderActionState = OrderActionState(),
)

/**
 * Loads orders for Track Order or admin Order Management and runs the order
 * actions: complete, advance status, and attach invoice/bilty pictures.
 */
class TrackOrderViewModel(
    private val uid: String,
    private val isAdmin: Boolean,
    private val initialOrderId: String,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        TrackOrderUiState(dayStart = orderDayStart(getCurrentTimeMillis()))
    )
    val uiState: StateFlow<TrackOrderUiState> = _uiState.asStateFlow()

    // One key per order while a payment attempt is open; retries reuse it.
    private val paymentKeys = mutableMapOf<String, String>()

    init {
        viewModelScope.launch {
            OrdersRepository.state.collect { state ->
                _uiState.update {
                    it.copy(
                        orders = state.orders,
                        isLoading = state.isLoading,
                        errorMessage = state.errorMessage,
                        isLoadingMore = state.isLoadingMore,
                        hasMore = state.hasMore,
                        loadMoreError = state.loadMoreError,
                    )
                }
                openRequestedOrder()
            }
        }
        reload()
    }

    fun retry() = reload()

    fun loadMore() {
        viewModelScope.launch { OrdersRepository.loadMore() }
    }

    fun previousDay() {
        _uiState.update { it.copy(dayStart = it.dayStart - DAY_MILLIS) }
        reload()
    }

    fun nextDay() {
        _uiState.update { it.copy(dayStart = it.dayStart + DAY_MILLIS) }
        reload()
    }

    fun today() {
        _uiState.update { it.copy(dayStart = orderDayStart(getCurrentTimeMillis())) }
        reload()
    }

    fun selectOrder(order: Order?) {
        _uiState.update {
            it.copy(
                selectedOrder = order,
                action = OrderActionState(),
            )
        }
        if (order != null) {
            loadPayment(order)
            // The admin edits the quotation from these lines, so both sides
            // need them.
            loadItems(order)
        }
    }

    /** Customer confirms they sent the bank transfer. Double taps reuse one key. */
    fun submitSelectedPayment(reference: String) {
        val order = _uiState.value.selectedOrder ?: return
        if (_uiState.value.action.isBusy) return
        val key = paymentKeys[order.id] ?: newPaymentKey().also { paymentKeys[order.id] = it }
        viewModelScope.launch {
            _uiState.update {
                it.copy(action = it.action.copy(paying = true, actionError = null))
            }
            when (val result = OrdersRepository.submitPayment(uid, order.id, key, reference.trim())) {
                is AppResult.Success -> {
                    val status = result.value.status
                    if (status == "FAILED" || status == "REFUNDED") paymentKeys.remove(order.id)
                    _uiState.update { state ->
                        if (state.selectedOrder?.id != order.id) state
                        else state.copy(
                            action = state.action.copy(paying = false, payment = result.value)
                        )
                    }
                }
                is AppResult.Failure -> failAction(result.error.message)
            }
        }
    }

    /** Admin confirms the payment arrived. */
    fun verifySelectedPayment() {
        val payment = _uiState.value.action.payment ?: return
        if (_uiState.value.action.isBusy) return
        paymentKeys.clear()
        viewModelScope.launch {
            _uiState.update {
                it.copy(action = it.action.copy(updatingPayment = true, actionError = null))
            }
            when (val result = OrdersRepository.verifyPayment(uid, payment.id)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(action = it.action.copy(updatingPayment = false, payment = result.value))
                }
                is AppResult.Failure -> failAction(result.error.message)
            }
        }
    }

    /** Admin marks a pending payment as not received. */
    fun failSelectedPayment() {
        val payment = _uiState.value.action.payment ?: return
        if (_uiState.value.action.isBusy) return
        paymentKeys.clear()
        viewModelScope.launch {
            _uiState.update {
                it.copy(action = it.action.copy(updatingPayment = true, actionError = null))
            }
            when (val result = OrdersRepository.failPayment(uid, payment.id, "Payment was not received.")) {
                is AppResult.Success -> _uiState.update {
                    it.copy(action = it.action.copy(updatingPayment = false, payment = result.value))
                }
                is AppResult.Failure -> failAction(result.error.message)
            }
        }
    }

    /** Admin refunds a paid payment. The order closes as REFUNDED. */
    fun refundSelectedPayment() {
        val payment = _uiState.value.action.payment ?: return
        if (_uiState.value.action.isBusy) return
        paymentKeys.clear()
        viewModelScope.launch {
            _uiState.update {
                it.copy(action = it.action.copy(updatingPayment = true, actionError = null))
            }
            when (val result = OrdersRepository.refundPayment(uid, payment.id)) {
                is AppResult.Success -> finishAction()
                is AppResult.Failure -> failAction(result.error.message)
            }
        }
    }

    private fun newPaymentKey(): String =
        "pay_${newOrderIdempotencyKey().removePrefix("ord_")}"

    fun completeSelected() {
        val order = _uiState.value.selectedOrder ?: return
        if (_uiState.value.action.isBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(action = it.action.copy(completing = true, actionError = null))
            }
            when (val result = OrdersRepository.complete(uid, order.id)) {
                is AppResult.Success -> finishAction()
                is AppResult.Failure -> failAction(result.error.message)
            }
        }
    }

    /** Customer cancels the order before dispatch and saves the reason. */
    fun cancelSelected(reason: String) {
        val order = _uiState.value.selectedOrder ?: return
        if (_uiState.value.action.isBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(action = it.action.copy(cancelling = true, actionError = null))
            }
            when (val result = OrdersRepository.cancel(uid, order.id, reason.trim())) {
                is AppResult.Success -> finishAction()
                is AppResult.Failure -> failAction(result.error.message)
            }
        }
    }

    /** Admin: answers an inquiry with a quotation. */
    fun sendQuotation(items: List<QuotationItem>) {
        val order = _uiState.value.selectedOrder ?: return
        if (_uiState.value.action.isBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(action = it.action.copy(savingQuotation = true, actionError = null))
            }
            when (val result = OrdersRepository.quote(uid, order.id, items)) {
                is AppResult.Success -> finishAction()
                is AppResult.Failure -> failAction(result.error.message)
            }
        }
    }

    /** Customer: accepts the quotation with the kept items and sends the order. */
    fun confirmQuotation(keepProductIds: List<String>) {
        val order = _uiState.value.selectedOrder ?: return
        if (_uiState.value.action.isBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(action = it.action.copy(ordering = true, actionError = null))
            }
            when (val result = OrdersRepository.confirmQuote(uid, order.id, keepProductIds)) {
                is AppResult.Success -> finishAction()
                is AppResult.Failure -> failAction(result.error.message)
            }
        }
    }

    fun advanceSelected(status: String) {
        val order = _uiState.value.selectedOrder ?: return
        if (_uiState.value.action.isBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(action = it.action.copy(savingStatus = true, actionError = null))
            }
            when (val result = OrdersRepository.advanceStatus(uid, order.id, status)) {
                is AppResult.Success -> finishAction()
                is AppResult.Failure -> failAction(result.error.message)
            }
        }
    }

    fun uploadInvoice(bytes: ByteArray) {
        val order = _uiState.value.selectedOrder ?: return
        if (_uiState.value.action.isBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(action = it.action.copy(uploading = true, actionError = null))
            }
            when (val result = OrdersRepository.uploadInvoice(uid, order.id, bytes)) {
                is AppResult.Success -> finishAction()
                is AppResult.Failure -> failAction(result.error.message)
            }
        }
    }

    fun uploadBilty(bytes: ByteArray) {
        val order = _uiState.value.selectedOrder ?: return
        if (_uiState.value.action.isBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(action = it.action.copy(uploadingBilty = true, actionError = null))
            }
            when (val result = OrdersRepository.uploadBilty(uid, order.id, bytes)) {
                is AppResult.Success -> finishAction()
                is AppResult.Failure -> failAction(result.error.message)
            }
        }
    }

    private fun reload() {
        if (uid.isBlank()) return
        val dayStart = _uiState.value.dayStart
        viewModelScope.launch {
            if (isAdmin) {
                OrdersRepository.refreshAdminOrdersForDay(uid, dayStart, dayStart + DAY_MILLIS)
            } else {
                OrdersRepository.refreshMyOrders(uid)
            }
        }
    }

    private fun loadPayment(order: Order) {
        viewModelScope.launch {
            when (val result = OrdersRepository.loadPayment(uid, order.id)) {
                is AppResult.Success -> _uiState.update { state ->
                    if (state.selectedOrder?.id != order.id) {
                        state
                    } else {
                        val payment = result.value
                        if (payment != null && (payment.status == "FAILED" || payment.status == "REFUNDED")) {
                            paymentKeys.remove(order.id)
                        }
                        state.copy(action = state.action.copy(payment = payment))
                    }
                }
                is AppResult.Failure -> _uiState.update { state ->
                    if (state.selectedOrder?.id != order.id) state
                    else state.copy(action = state.action.copy(actionError = result.error.message))
                }
            }
        }
    }

    private fun loadItems(order: Order) {
        viewModelScope.launch {
            val items = OrdersRepository.loadItems(uid, order.id).getOrDefault(emptyList())
            _uiState.update { state ->
                if (state.selectedOrder?.id != order.id) {
                    state
                } else {
                    state.copy(action = state.action.copy(orderItems = items))
                }
            }
        }
    }

    private fun finishAction() {
        _uiState.update {
            it.copy(selectedOrder = null, action = OrderActionState())
        }
        reload()
    }

    private fun failAction(message: String) {
        _uiState.update {
            it.copy(
                action = it.action.copy(
                    completing = false,
                    savingStatus = false,
                    uploading = false,
                    uploadingBilty = false,
                    paying = false,
                    updatingPayment = false,
                    cancelling = false,
                    savingQuotation = false,
                    ordering = false,
                    actionError = message,
                )
            )
        }
    }

    // A notification tap asks for one order: open its dialog once it is loaded.
    private fun openRequestedOrder() {
        if (initialOrderId.isBlank()) return
        val state = _uiState.value
        if (state.selectedOrder != null) return
        val found = state.orders.firstOrNull { it.id == initialOrderId } ?: return
        selectOrder(found)
    }
}
