package com.nishan.shubhampowerconnect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One product page: the product, its recommendations and the picked quantity. */
data class ProductDetailUiState(
    val product: Product? = null,
    val allProducts: List<Product> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val addedToCart: Boolean = false,
    val quantity: Int = 1,
    val cartItemCount: Int = 0,
) {
    val sameBrand: List<Product>
        get() = product?.let { p ->
            allProducts.filter { it.brandId == p.brandId && it.id != p.id }.take(10)
        }.orEmpty()

    val sameGrade: List<Product>
        get() = product?.let { p ->
            allProducts.filter { it.gradeId == p.gradeId && it.id != p.id }.take(10)
        }.orEmpty()

    val sameCategory: List<Product>
        get() = product?.let { p ->
            allProducts.filter { it.categoryId == p.categoryId && it.id != p.id }.take(10)
        }.orEmpty()
}

/**
 * Loads the selected product and follows its stock in Realtime. The quantity
 * stepper is clamped so the picked units stay sellable.
 */
class ProductDetailViewModel(private val productId: String) : ViewModel() {
    private val _uiState = MutableStateFlow(ProductDetailUiState())
    val uiState: StateFlow<ProductDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            CartRepository.state.collect { cart ->
                _uiState.update { it.copy(cartItemCount = cart.itemCount) }
            }
        }
        load()
        watchInventory()
    }

    private fun load() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                CatalogRepository.refresh()
                val all = CatalogRepository.state.value.products
                val found = all.firstOrNull { it.id == productId }
                _uiState.update { state ->
                    state.copy(
                        allProducts = all,
                        product = found,
                        quantity = clampQuantity(state.quantity, found),
                        isLoading = false,
                    )
                }
            } catch (e: Exception) {
                val error = AppError.from(e, "Could not load this product.")
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = error.message)
                }
            }
        }
    }

    private fun watchInventory() {
        viewModelScope.launch {
            try {
                CatalogRepository.inventoryChanges().collect { change ->
                    if (change.productId != productId) return@collect
                    _uiState.update { state ->
                        val product = state.product?.copy(stockQuantity = change.quantity)
                        val all = state.allProducts.map { item ->
                            if (item.id == change.productId) item.copy(stockQuantity = change.quantity) else item
                        }
                        state.copy(
                            product = product,
                            allProducts = all,
                            quantity = clampQuantity(state.quantity, product),
                        )
                    }
                }
            } catch (_: Exception) {
                // Keep the last loaded stock; a later visit will refresh it.
            }
        }
    }

    fun onQuantityChange(value: Int) {
        _uiState.update { state ->
            state.copy(quantity = clampQuantity(value, state.product))
        }
    }

    fun addToCart() {
        val current = _uiState.value.product ?: return
        if (current.stockQuantity <= 0) return
        CartRepository.add(current, _uiState.value.quantity)
        _uiState.update { it.copy(addedToCart = true) }
    }

    private fun clampQuantity(value: Int, product: Product?): Int {
        val limit = (product?.stockQuantity ?: 1).coerceAtLeast(1)
        return value.coerceIn(1, limit)
    }
}
