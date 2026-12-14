package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nishan.shubhampowerconnect.ui.HomeScreenBG

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    uid: String = "",
    phoneNumber: String = "",
    cartv: () -> Unit = {},
    profilev: () -> Unit = {},
    productdt: (String) -> Unit = {}
) {
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var brands by remember { mutableStateOf<List<Brand>>(emptyList()) }
    var categories by remember { mutableStateOf<List<Category>>(emptyList()) }
    var grades by remember { mutableStateOf<List<Grade>>(emptyList()) }
    var banners by remember { mutableStateOf<List<Banner>>(emptyList()) }

    var selectedBrandId by remember { mutableStateOf<String?>(null) }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var selectedGradeId by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            products = listProducts().filter { it.isActive }
            brands = listBrands().filter { it.isActive }
            categories = listCategories().filter { it.isActive }
            grades = listGrades().filter { it.isActive }
        } catch (e: Exception) {
            errorMessage = e.message ?: "Could not load products."
        } finally {
            isLoading = false
        }
    }

    // A banner failure must not hide the catalogue, so it loads on its own.
    LaunchedEffect(Unit) {
        banners = try {
            listActiveBanners()
        } catch (e: Exception) {
            emptyList()
        }
    }

    // Stock is kept in a separate table, so follow its Realtime changes and patch
    // the loaded products instead of reloading the whole catalogue.
    LaunchedEffect(Unit) {
        inventoryChanges().collect { change ->
            products = products.map { product ->
                if (product.id == change.productId) product.copy(stockQuantity = change.quantity) else product
            }
        }
    }

    val brandOptions = listOf(DropdownOption("", "All brands")) +
        brands.map { DropdownOption(it.id, it.name) }
    val categoryOptions = listOf(DropdownOption("", "All categories")) +
        categoriesForBrand(categories, selectedBrandId).map { DropdownOption(it.id, it.name) }
    val gradeOptions = listOf(DropdownOption("", "All grades")) +
        gradesForBrand(grades, selectedBrandId).map { DropdownOption(it.id, it.name) }

    val visibleProducts = products.filter { product ->
        val matchesBrand = selectedBrandId == null || product.brandId == selectedBrandId
        val matchesCategory = selectedCategoryId == null || product.categoryId == selectedCategoryId
        val matchesGrade = selectedGradeId == null || product.gradeId == selectedGradeId
        val query = searching.trim()
        val matchesSearch = query.isEmpty() ||
            product.name.contains(query, ignoreCase = true) ||
            product.brandName.contains(query, ignoreCase = true)
        matchesBrand && matchesCategory && matchesGrade && matchesSearch
    }

    Scaffold(
        modifier = modifier,
        bottomBar = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Color.White),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Box(
                    Modifier.background(Color(0xFFC62A4E), RoundedCornerShape(35.dp))
                ) {
                    Text(
                        "Home",
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 10.dp)
                    )
                }
                Box(
                    Modifier.clickable(onClick = cartv)
                ) {
                    Text(
                        "Cart",
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 10.dp)
                    )
                }
                Box(
                    Modifier.clickable(onClick = profilev)
                ) {
                    Text(
                        "Profile",
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 10.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
        HomeScreenBG()
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = searching,
                    onValueChange = { searching = it },
                    placeholder = { Text("Search products...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SearchableDropdown(
                        label = "Brand",
                        options = brandOptions,
                        selectedId = selectedBrandId ?: "",
                        modifier = Modifier.weight(1f),
                        onSelect = { option ->
                            selectedBrandId = option.id.ifBlank { null }
                            val category = categories.firstOrNull { it.id == selectedCategoryId }
                            if (category != null && category.isBrandExclusive && category.associatedBrandId != selectedBrandId) {
                                selectedCategoryId = null
                            }
                            val grade = grades.firstOrNull { it.id == selectedGradeId }
                            if (grade != null && grade.isBrandExclusive && grade.associatedBrandId != selectedBrandId) {
                                selectedGradeId = null
                            }
                        },
                    )
                    SearchableDropdown(
                        label = "Category",
                        options = categoryOptions,
                        selectedId = selectedCategoryId ?: "",
                        modifier = Modifier.weight(1f),
                        onSelect = { selectedCategoryId = it.id.ifBlank { null } },
                    )
                    SearchableDropdown(
                        label = "Grade",
                        options = gradeOptions,
                        selectedId = selectedGradeId ?: "",
                        modifier = Modifier.weight(1f),
                        onSelect = { selectedGradeId = it.id.ifBlank { null } },
                    )
                }
            }

            // Banners sit under the search/filter row and step out of the way while
            // a search or filter is active so results start right below the controls.
            val isFiltering = searching.isNotBlank() ||
                selectedBrandId != null ||
                selectedCategoryId != null ||
                selectedGradeId != null
            if (banners.isNotEmpty() && !isFiltering) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    PromotionalBannerSlider(banners)
                }
            }

            if (isLoading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color(0xFF93051B))
                    }
                }
            }

            val error = errorMessage
            if (!isLoading && error != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = error,
                        color = Color(0xFF93051B),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            }

            if (!isLoading && error == null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = "Products",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF111827),
                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                    )
                }

                if (visibleProducts.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = if (products.isEmpty()) {
                                "No products have been added yet."
                            } else {
                                "No products match these filters."
                            },
                            color = Color.Gray,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                } else {
                    items(visibleProducts, key = { it.id }) { product ->
                        ProductCard(
                            product = product,
                            onClick = { productdt(product.id) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(Modifier.height(12.dp))
            }
        }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    HomeScreen()
}
