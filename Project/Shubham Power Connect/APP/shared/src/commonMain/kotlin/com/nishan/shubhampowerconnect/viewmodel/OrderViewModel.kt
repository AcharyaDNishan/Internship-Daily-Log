package com.nishan.shubhampowerconnect.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nishan.shubhampowerconnect.data.DeliveryRepository
import com.nishan.shubhampowerconnect.data.OrderRepository
import com.nishan.shubhampowerconnect.model.CartItem
import com.nishan.shubhampowerconnect.model.Order
import com.nishan.shubhampowerconnect.model.OrderItem
import com.nishan.shubhampowerconnect.model.OrderStatus
import com.nishan.shubhampowerconnect.model.Product
import com.nishan.shubhampowerconnect.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CheckoutUiState(
    val cartItems: List<CartItem> = emptyList(),
    val subtotal: Double = 0.0,
    val deliveryDistanceKm: Double = 0.0,
    val deliveryRatePerKm: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val totalAmount: Double = 0.0,
    val isSubmitting: Boolean = false,
    val orderSubmitted: Boolean = false,
    val errorMessage: String? = null
)

class OrderViewModel(
    private val orderRepository: OrderRepository,
    private val deliveryRepository: DeliveryRepository
) : ViewModel() {

    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    private val _checkoutState = MutableStateFlow(CheckoutUiState())
    val checkoutState: StateFlow<CheckoutUiState> = _checkoutState.asStateFlow()

    private val _customerOrders = MutableStateFlow<List<Order>>(emptyList())
    val customerOrders: StateFlow<List<Order>> = _customerOrders.asStateFlow()

    fun addToCart(product: Product, variantLiters: Int, quantity: Int = 1) {
        val variant = product.variants.find { it.liters == variantLiters } ?: return
        val currentList = _cartItems.value.toMutableList()
        val existingIndex = currentList.indexOfFirst {
            it.productId == product.productId && it.selectedVariantLiters == variantLiters
        }

        if (existingIndex >= 0) {
            val existing = currentList[existingIndex]
            currentList[existingIndex] = existing.copy(quantity = existing.quantity + quantity)
        } else {
            currentList.add(
                CartItem(
                    productId = product.productId,
                    productName = product.productName,
                    brandName = "",
                    selectedVariantLiters = variantLiters,
                    unitPrice = variant.price,
                    quantity = quantity
                )
            )
        }
        _cartItems.value = currentList
        recalculateCheckout()
    }

    fun removeFromCart(productId: String, variantLiters: Int) {
        _cartItems.value = _cartItems.value.filterNot {
            it.productId == productId && it.selectedVariantLiters == variantLiters
        }
        recalculateCheckout()
    }

    fun calculateDelivery(distanceKm: Double) {
        viewModelScope.launch {
            val settings = deliveryRepository.getDeliverySettings()
            val rate = settings?.deliveryRatePerKm ?: 0.0
            val fee = deliveryRepository.calculateDeliveryCharge(distanceKm, rate)
            _checkoutState.value = _checkoutState.value.copy(
                deliveryDistanceKm = distanceKm,
                deliveryRatePerKm = rate,
                deliveryFee = fee,
                totalAmount = _checkoutState.value.subtotal + fee
            )
        }
    }

    private fun recalculateCheckout() {
        val subtotal = _cartItems.value.sumOf { it.unitPrice * it.quantity }
        val fee = _checkoutState.value.deliveryFee
        _checkoutState.value = _checkoutState.value.copy(
            cartItems = _cartItems.value,
            subtotal = subtotal,
            totalAmount = subtotal + fee
        )
    }

    fun placeOrder(currentUser: User, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _checkoutState.value = _checkoutState.value.copy(isSubmitting = true)
            val items = _cartItems.value.map {
                OrderItem(
                    productId = it.productId,
                    productName = it.productName,
                    brandName = it.brandName,
                    variantLiters = it.selectedVariantLiters,
                    unitPrice = it.unitPrice,
                    quantity = it.quantity,
                    subtotal = it.unitPrice * it.quantity
                )
            }

            val order = Order(
                customerId = currentUser.uid,
                customerName = currentUser.representativeName,
                customerPhone = currentUser.phoneNumber,
                items = items,
                deliveryLocationAddress = currentUser.locationAddress,
                deliveryLatitude = currentUser.locationLatitude,
                deliveryLongitude = currentUser.locationLongitude,
                deliveryDistanceKm = _checkoutState.value.deliveryDistanceKm,
                deliveryRatePerKm = _checkoutState.value.deliveryRatePerKm,
                deliveryFee = _checkoutState.value.deliveryFee,
                subtotal = _checkoutState.value.subtotal,
                vatIncluded = _checkoutState.value.subtotal,
                totalAmount = _checkoutState.value.totalAmount,
                orderStatus = OrderStatus.ORDER_RECEIVED
            )

            val success = orderRepository.createOrder(order)
            if (success) {
                _cartItems.value = emptyList()
                _checkoutState.value = CheckoutUiState(orderSubmitted = true)
            } else {
                _checkoutState.value = _checkoutState.value.copy(
                    isSubmitting = false,
                    errorMessage = "Failed to place order."
                )
            }
            onResult(success)
        }
    }

    fun loadCustomerOrders(customerId: String) {
        viewModelScope.launch {
            orderRepository.observeOrdersForCustomer(customerId).collect { orders ->
                _customerOrders.value = orders
            }
        }
    }

    fun updateOrderStatus(orderId: String, status: OrderStatus, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = orderRepository.updateOrderStatus(orderId, status)
            onResult(result)
        }
    }

    fun confirmDelivery(orderId: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = orderRepository.confirmDelivery(orderId)
            onResult(result)
        }
    }
}
