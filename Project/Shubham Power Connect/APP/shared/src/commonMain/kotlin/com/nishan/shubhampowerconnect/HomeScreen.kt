package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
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
    cartv: () -> Unit = {},
    profilev: () -> Unit = {},
    notifications: () -> Unit = {},
    productdt: (String) -> Unit = {},
    dealv: (String) -> Unit = {}
) {
    val viewModel: HomeViewModel = viewModel { HomeViewModel() }
    val state by viewModel.uiState.collectAsState()
    val products = state.products
    val banners = state.banners
    val deals = state.deals
    val isLoading = state.isLoading
    val errorMessage = state.errorMessage
    val searching = state.searching
    val dealsOnly = state.dealsOnly
    val brandOptions = state.brandOptions
    val categoryOptions = state.categoryOptions
    val gradeOptions = state.gradeOptions
    val visibleProducts = state.pagedProducts
    val allVisibleProducts = state.visibleProducts

    val unreadNotifications = NotificationStore.unread
    LaunchedEffect(uid) {
        viewModel.refreshNotifications(uid)
    }
    // Runs again when the screen returns to view: uses the cache while fresh,
    // and reloads when an admin edit marked it stale.
    LaunchedEffect(Unit) {
        viewModel.refreshCatalog()
    }

    Scaffold(
        modifier = modifier,
        bottomBar = {
            AppBottomBar(
                selected = BottomTab.HOME,
                onHome = {},
                onCart = cartv,
                onProfile = profilev,
            )
        }
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
        HomeScreenBG()
        LazyVerticalGrid(
            columns = GridCells.Fixed(responsiveGridColumns()),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = responsiveSidePadding(AppLayout.MaxContentWidth, 12.dp)),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searching,
                        onValueChange = viewModel::onSearchChange,
                        placeholder = { Text("Search products...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    NotificationBell(
                        unread = unreadNotifications,
                        onClick = notifications
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchableDropdown(
                        label = "Brand",
                        options = brandOptions,
                        selectedId = state.selectedBrandId ?: "",
                        modifier = Modifier.weight(1f),
                        onSelect = viewModel::onBrandSelect,
                    )
                    SearchableDropdown(
                        label = "Category",
                        options = categoryOptions,
                        selectedId = state.selectedCategoryId ?: "",
                        modifier = Modifier.weight(1f),
                        onSelect = viewModel::onCategorySelect,
                    )
                    SearchableDropdown(
                        label = "Grade",
                        options = gradeOptions,
                        selectedId = state.selectedGradeId ?: "",
                        modifier = Modifier.weight(1f),
                        onSelect = viewModel::onGradeSelect,
                    )
                }
            }

            if (deals.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    color = if (dealsOnly) Color(0xFFD71935) else Color(0xFFF5F5F5),
                                    shape = RoundedCornerShape(20.dp),
                                )
                                .clickable { viewModel.toggleDealsOnly() }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "Deals",
                                fontSize = 13.sp, lineHeight = 19.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (dealsOnly) Color.White else Color(0xFF6B7280),
                            )
                        }
                        if (dealsOnly) {
                            Text(
                                text = "${deals.size} running",
                                fontSize = 12.sp, lineHeight = 18.sp,
                                color = Color(0xFF6B7280),
                            )
                        }
                    }
                }
            }

            // Banners sit under the search/filter row and step out of the way while
            // a search or filter is active so results start right below the controls.
            val isFiltering = state.isFiltering
            if (banners.isNotEmpty() && !isFiltering) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    PromotionalBannerSlider(
                        banners = banners,
                        onBannerClick = { banner ->
                            if (banner.dealId.isNotBlank()) dealv(banner.dealId)
                        },
                    )
                }
            }

            if (isLoading) {
                items(6) {
                    ProductCardSkeleton(Modifier.fillMaxWidth())
                }
            }

            val error = errorMessage
            if (!isLoading && error != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = error,
                        color = Color(0xFFD71935),
                        fontSize = 14.sp, lineHeight = 21.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            }

            if (!isLoading && error == null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (dealsOnly) "Deals" else "Products",
                            fontSize = 20.sp, lineHeight = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF212121),
                            modifier = Modifier.weight(1f)
                        )
                        ProductSortMenu(
                            selected = state.sort,
                            onSelect = viewModel::onSortSelect,
                        )
                    }
                }

                if (allVisibleProducts.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = when {
                                products.isEmpty() -> "No products have been added yet."
                                dealsOnly -> "No products are on deal right now."
                                else -> "No products match these filters."
                            },
                            color = Color(0xFF6B7280),
                            fontSize = 14.sp, lineHeight = 21.sp,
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
                    if (state.hasMore) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            LoadMoreFooter(
                                isLoading = false,
                                errorMessage = null,
                                onLoadMore = { viewModel.loadMore() },
                            )
                        }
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

/** Small sort control that sits beside the Products title. */
@Composable
private fun ProductSortMenu(
    selected: ProductSort,
    onSelect: (ProductSort) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Text(
            text = selected.label,
            fontSize = 13.sp, lineHeight = 19.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFD71935),
            modifier = Modifier
                .clickable { expanded = true }
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            ProductSort.entries.filter { it != ProductSort.NONE }.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.label,
                            fontSize = 14.sp, lineHeight = 21.sp,
                            fontWeight = if (option == selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    HomeScreen()
}
