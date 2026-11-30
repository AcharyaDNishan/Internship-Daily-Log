package com.nishan.shubhampowerconnect.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nishan.shubhampowerconnect.data.ProductRepository
import com.nishan.shubhampowerconnect.model.Brand
import com.nishan.shubhampowerconnect.model.Category
import com.nishan.shubhampowerconnect.model.Grade
import com.nishan.shubhampowerconnect.model.Product
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class ProductCatalogState(
    val products: List<Product> = emptyList(),
    val brands: List<Brand> = emptyList(),
    val categories: List<Category> = emptyList(),
    val grades: List<Grade> = emptyList(),
    val selectedBrandId: String? = null,
    val selectedCategoryId: String? = null,
    val selectedGradeId: String? = null,
    val searchQuery: String = "",
    val isLoading: Boolean = true
)

class ProductViewModel(
    private val productRepository: ProductRepository
) : ViewModel() {

    private val _selectedBrandId = MutableStateFlow<String?>(null)
    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    private val _selectedGradeId = MutableStateFlow<String?>(null)
    private val _searchQuery = MutableStateFlow("")

    private val _uiState = MutableStateFlow(ProductCatalogState())
    val uiState: StateFlow<ProductCatalogState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val flowsCombined = combine(
                productRepository.observeProducts(),
                productRepository.observeBrands(),
                productRepository.observeCategories(),
                productRepository.observeGrades()
            ) { products, brands, categories, grades ->
                Tuple4(products, brands, categories, grades)
            }

            val filterStateCombined = combine(
                _selectedBrandId,
                _selectedCategoryId,
                _selectedGradeId,
                _searchQuery
            ) { brandId, categoryId, gradeId, query ->
                Tuple4(brandId, categoryId, gradeId, query)
            }

            combine(flowsCombined, filterStateCombined) { data, filters ->
                val (products, brands, categories, grades) = data
                val (brandId, categoryId, gradeId, query) = filters

                val filtered = products.filter { product ->
                    val matchesBrand = brandId == null || product.brandId == brandId
                    val matchesCategory = categoryId == null || product.categoryId == categoryId
                    val matchesGrade = gradeId == null || product.gradeId == gradeId
                    val matchesQuery = query.isEmpty() || product.productName.contains(query, ignoreCase = true)
                    matchesBrand && matchesCategory && matchesGrade && matchesQuery
                }

                ProductCatalogState(
                    products = filtered,
                    brands = brands,
                    categories = categories,
                    grades = grades,
                    selectedBrandId = brandId,
                    selectedCategoryId = categoryId,
                    selectedGradeId = gradeId,
                    searchQuery = query,
                    isLoading = false
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun selectBrand(brandId: String?) {
        _selectedBrandId.value = brandId
    }

    fun selectCategory(categoryId: String?) {
        _selectedCategoryId.value = categoryId
    }

    fun selectGrade(gradeId: String?) {
        _selectedGradeId.value = gradeId
    }

    fun searchProducts(query: String) {
        _searchQuery.value = query
    }

    fun saveProduct(product: Product, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = productRepository.saveProduct(product)
            onResult(result)
        }
    }
}

private data class Tuple4<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
