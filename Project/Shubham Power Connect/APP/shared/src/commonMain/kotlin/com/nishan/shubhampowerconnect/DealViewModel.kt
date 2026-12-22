package com.nishan.shubhampowerconnect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Deal page state: the deal header and its products. */
data class DealUiState(
    val deal: Deal? = null,
    val products: List<Product> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

/** Loads one deal and the products linked to it. */
class DealViewModel(private val dealId: String) : ViewModel() {
    private val _uiState = MutableStateFlow(DealUiState())
    val uiState: StateFlow<DealUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    private fun load() {
        _uiState.value = DealUiState(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            when (val dealResult = DealsRepository.getDeal(dealId)) {
                is AppResult.Failure -> _uiState.value = DealUiState(
                    isLoading = false,
                    errorMessage = dealResult.error.message,
                )
                is AppResult.Success -> when (val productsResult = DealsRepository.listDealProducts(dealId)) {
                    is AppResult.Success -> _uiState.value = DealUiState(
                        deal = dealResult.value,
                        products = productsResult.value,
                        isLoading = false,
                    )
                    is AppResult.Failure -> _uiState.value = DealUiState(
                        isLoading = false,
                        errorMessage = productsResult.error.message,
                    )
                }
            }
        }
    }
}
