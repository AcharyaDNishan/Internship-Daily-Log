package com.nishan.shubhampowerconnect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the home screen shows, after applying the active filters. */
data class HomeUiState(
    val products: List<Product> = emptyList(),
    val brands: List<Brand> = emptyList(),
    val categories: List<Category> = emptyList(),
    val grades: List<Grade> = emptyList(),
    val banners: List<Banner> = emptyList(),
    val deals: List<Deal> = emptyList(),
    val dealProductIds: Set<String> = emptySet(),
    val selectedBrandId: String? = null,
    val selectedCategoryId: String? = null,
    val selectedGradeId: String? = null,
    val searching: String = "",
    val dealsOnly: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
) {
    val brandOptions: List<DropdownOption>
        get() = listOf(DropdownOption("", "Brands")) + brands.map { DropdownOption(it.id, it.name) }

    val categoryOptions: List<DropdownOption>
        get() = listOf(DropdownOption("", "Categories")) +
            categoriesForBrand(categories, selectedBrandId).map { DropdownOption(it.id, it.name) }

    val gradeOptions: List<DropdownOption>
        get() = listOf(DropdownOption("", "Grades")) +
            gradesForBrand(grades, selectedBrandId).map { DropdownOption(it.id, it.name) }

    val isFiltering: Boolean
        get() = searching.isNotBlank() || selectedBrandId != null ||
            selectedCategoryId != null || selectedGradeId != null || dealsOnly

    val visibleProducts: List<Product>
        get() {
            val query = searching.trim()
            return products.filter { product ->
                val matchesBrand = selectedBrandId == null || product.brandId == selectedBrandId
                val matchesCategory = selectedCategoryId == null || product.categoryId == selectedCategoryId
                val matchesGrade = selectedGradeId == null || product.gradeId == selectedGradeId
                val matchesDeal = !dealsOnly || product.id in dealProductIds
                val matchesSearch = query.isEmpty() ||
                    product.name.contains(query, ignoreCase = true) ||
                    product.brandName.contains(query, ignoreCase = true)
                matchesBrand && matchesCategory && matchesGrade && matchesDeal && matchesSearch
            }
        }
}

/**
 * Screen state for the shop home. It follows [CatalogRepository], applies the
 * search and filter choices, and patches stock from Realtime updates.
 */
class HomeViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            CatalogRepository.state.collect { catalog ->
                _uiState.update {
                    it.copy(
                        products = catalog.products,
                        brands = catalog.brands,
                        categories = catalog.categories,
                        grades = catalog.grades,
                        banners = catalog.banners,
                        deals = catalog.deals,
                        dealProductIds = catalog.dealProductIds,
                        isLoading = catalog.isLoading,
                        errorMessage = catalog.errorMessage,
                    )
                }
            }
        }
        refreshCatalog()
        watchInventory()
    }

    /** Reloads products, filters, banners and deals. */
    fun refreshCatalog() {
        viewModelScope.launch { CatalogRepository.refresh() }
    }

    /** Refreshes the unread notification count for [uid]. */
    fun refreshNotifications(uid: String) {
        viewModelScope.launch { NotificationStore.refresh(uid) }
    }

    fun onSearchChange(value: String) {
        _uiState.update { it.copy(searching = value) }
    }

    fun onBrandSelect(option: DropdownOption) {
        _uiState.update { state ->
            val brandId = option.id.ifBlank { null }
            val category = state.categories.firstOrNull { it.id == state.selectedCategoryId }
            val keepCategory = category == null ||
                !category.isBrandExclusive || category.associatedBrandId == brandId
            val grade = state.grades.firstOrNull { it.id == state.selectedGradeId }
            val keepGrade = grade == null ||
                !grade.isBrandExclusive || grade.associatedBrandId == brandId
            state.copy(
                selectedBrandId = brandId,
                selectedCategoryId = if (keepCategory) state.selectedCategoryId else null,
                selectedGradeId = if (keepGrade) state.selectedGradeId else null,
            )
        }
    }

    fun onCategorySelect(option: DropdownOption) {
        _uiState.update { it.copy(selectedCategoryId = option.id.ifBlank { null }) }
    }

    fun onGradeSelect(option: DropdownOption) {
        _uiState.update { it.copy(selectedGradeId = option.id.ifBlank { null }) }
    }

    fun toggleDealsOnly() {
        _uiState.update { it.copy(dealsOnly = !it.dealsOnly) }
    }

    // Stock lives in its own table; patch the loaded products on each change.
    private fun watchInventory() {
        viewModelScope.launch {
            try {
                CatalogRepository.inventoryChanges().collect { change ->
                    CatalogRepository.applyStockChange(change)
                }
            } catch (_: Exception) {
                // Keep the last loaded stock; a later refresh will correct it.
            }
        }
    }
}
