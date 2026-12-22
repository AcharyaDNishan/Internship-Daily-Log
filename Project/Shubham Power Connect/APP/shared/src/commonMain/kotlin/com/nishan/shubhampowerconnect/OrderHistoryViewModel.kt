package com.nishan.shubhampowerconnect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Order history list state, search text and the open invoice dialog. */
data class OrderHistoryUiState(
    val orders: List<Order> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val loadMoreError: String? = null,
    val search: String = "",
    val selectedOrder: Order? = null,
)

/**
 * Loads the customer's own orders or the admin order history. Admin searches
 * are delayed briefly so typing does not fire a request per key.
 */
class OrderHistoryViewModel(
    private val uid: String,
    private val isAdmin: Boolean,
) : ViewModel() {
    private val _uiState = MutableStateFlow(OrderHistoryUiState())
    val uiState: StateFlow<OrderHistoryUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null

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
            }
        }
        reload()
    }

    fun onSearchChange(value: String) {
        _uiState.update { it.copy(search = value) }
        if (isAdmin) reload()
    }

    fun retry() = reload()

    fun loadMore() {
        loadJob = viewModelScope.launch { OrdersRepository.loadMore() }
    }

    fun selectOrder(order: Order?) {
        _uiState.update { it.copy(selectedOrder = order) }
    }

    private fun reload() {
        if (uid.isBlank()) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (isAdmin) delay(300) // let the admin finish typing before searching
            if (isAdmin) {
                OrdersRepository.refreshAllOrdersForAdmin(uid, _uiState.value.search.trim())
            } else {
                OrdersRepository.refreshMyOrders(uid)
            }
        }
    }
}
