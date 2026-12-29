package com.nishan.shubhampowerconnect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.compose.runtime.snapshotFlow
import kotlin.math.roundToLong
import kotlin.random.Random

/** Cart page state, including the checkout dialog and its result. */
data class CartUiState(
    val items: List<CartItem> = emptyList(),
    val subtotal: Double = 0.0,
    val itemCount: Int = 0,
    val showCheckoutNotice: Boolean = false,
    val showLocationValidation: Boolean = false,
    val placingOrder: Boolean = false,
    val checkoutError: String? = null,
    val placedOrder: PlacedOrder? = null,
) {
    val total: Double get() = subtotal + CartRepository.delivery.deliveryFee
}

/**
 * Cart screen state holder. It follows [CartRepository], refreshes deal prices,
 * and places the order through [OrdersRepository].
 */
class CartViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(CartUiState())
    val uiState: StateFlow<CartUiState> = _uiState.asStateFlow()

    // Reused while a checkout attempt is retried, so a timeout or a double
    // submit returns the same order instead of creating a duplicate one.
    private var pendingIdempotencyKey: String? = null

    /** Delivery choice made at checkout; the card edits this state object. */
    val delivery: DeliveryLocationState get() = CartRepository.delivery

    init {
        viewModelScope.launch {
            CartRepository.state.collect { cart ->
                _uiState.update {
                    it.copy(
                        items = cart.items,
                        subtotal = cart.subtotal,
                        itemCount = cart.itemCount,
                    )
                }
            }
        }

        // Apply running deals to the shown line prices and totals.
        viewModelScope.launch {
            CartRepository.state
                .map { cart -> cart.items.map { it.productId } }
                .distinctUntilChanged()
                .collect { ids ->
                    if (ids.isNotEmpty()) CartRepository.refreshPrices()
                }
        }

        // Stop nagging once the customer has picked a usable location.
        viewModelScope.launch {
            snapshotFlow { CartRepository.delivery.isComplete }.collect { complete ->
                if (complete) _uiState.update { it.copy(showLocationValidation = false) }
            }
        }
    }

    fun refreshNotifications(uid: String) {
        viewModelScope.launch { NotificationStore.refresh(uid) }
    }

    fun changeQuantity(productId: String, delta: Int) =
        CartRepository.changeQuantity(productId, delta)

    fun remove(productId: String) = CartRepository.remove(productId)

    /**
     * Opens checkout when the cart and location are ready. Otherwise it shows
     * the location error so the screen can scroll to the location card.
     */
    fun onProceedCheckout(uid: String) {
        val state = _uiState.value
        if (delivery.isComplete && state.items.isNotEmpty() && uid.isNotBlank()) {
            _uiState.update { it.copy(checkoutError = null, showCheckoutNotice = true) }
        } else {
            _uiState.update { it.copy(showLocationValidation = true) }
        }
    }

    fun dismissCheckout() {
        if (_uiState.value.placingOrder) return
        _uiState.update { it.copy(showCheckoutNotice = false) }
    }

    fun dismissPlacedOrder() {
        _uiState.update { it.copy(placedOrder = null) }
    }

    fun placeOrder(uid: String) {
        val state = _uiState.value
        if (state.placingOrder || state.items.isEmpty()) return
        val idempotencyKey = pendingIdempotencyKey ?: newOrderIdempotencyKey().also {
            pendingIdempotencyKey = it
        }
        viewModelScope.launch {
            _uiState.update { it.copy(placingOrder = true, checkoutError = null) }
            // The cart sends an inquiry; the shop answers with a quotation and
            // the customer sends the real order from there.
            val result = OrdersRepository.inquire(
                userId = uid,
                items = state.items.map {
                    PlaceOrderItem(productId = it.productId, quantity = it.quantity)
                },
                deliveryZone = delivery.zone?.name.orEmpty(),
                deliveryAddress = deliveryAddress(),
                deliveryFee = delivery.deliveryFee,
                idempotencyKey = idempotencyKey,
            )
            when (result) {
                is AppResult.Success -> {
                    pendingIdempotencyKey = null
                    CartRepository.clear()
                    delivery.reset()
                    _uiState.update {
                        it.copy(
                            showCheckoutNotice = false,
                            placedOrder = result.value,
                            placingOrder = false,
                        )
                    }
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(placingOrder = false, checkoutError = result.error.message)
                }
            }
        }
    }

    private fun deliveryAddress(): String = when (val zone = delivery.zone) {
        DeliveryZone.InsideValley -> {
            val pin = delivery.pin
            if (pin == null) "" else {
                val lat = (pin.latitude * 100_000).roundToLong() / 100_000.0
                val lng = (pin.longitude * 100_000).roundToLong() / 100_000.0
                "Pin: $lat, $lng"
            }
        }

        DeliveryZone.OutsideValley -> delivery.address.trim()
        null -> ""
    }
}

/** Random key for one checkout attempt; the server rejects duplicates of it. */
internal fun newOrderIdempotencyKey(): String =
    "ord_${getCurrentTimeMillis().toString(36)}_${Random.nextLong().toULong().toString(36)}"
