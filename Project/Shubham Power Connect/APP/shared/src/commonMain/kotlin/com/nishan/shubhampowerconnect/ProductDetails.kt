package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun ProductDetailScreen(
    modifier: Modifier = Modifier,
    productId: String = "",
    onBackClick: () -> Unit = {},
    onAddToCartClick: () -> Unit = {},
    onReviewsClick: () -> Unit = {},
    onProductClick: (String) -> Unit = {}
) {
    val viewModel: ProductDetailViewModel =
        viewModel(key = "product-$productId") { ProductDetailViewModel(productId) }
    val state by viewModel.uiState.collectAsState()
    val current = state.product
    val isLoading = state.isLoading
    val errorMessage = state.errorMessage
    val quantity = state.quantity
    val sameBrand = state.sameBrand
    val sameGrade = state.sameGrade
    val sameCategory = state.sameCategory
    var showImagePreview by remember(current?.id) { mutableStateOf(false) }
    val previewUrl = rememberSignedStorageUrl(current?.imageUrl.orEmpty())

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFFFFFFF))
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth, 16.dp), vertical = 12.dp)
    ) {
        Spacer(Modifier.size(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Back",
                color = Color(0xFFD71935),
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clickable { onBackClick() }
                    .padding(4.dp)
            )
        }

        if (isLoading) {
            ProductDetailSkeleton(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        } else if (errorMessage != null || current == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = errorMessage ?: "This product is no longer available.",
                    color = Color(0xFFD71935),
                    fontSize = 15.sp, lineHeight = 22.5.sp
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .clickable(enabled = current.imageUrl.isNotBlank()) {
                            showImagePreview = true
                        },
                ) {
                    RemoteImage(
                        url = current.imageUrl,
                        contentDescription = current.name,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    if (current.imageUrl.isNotBlank()) {
                        Text(
                            text = "Tap image to preview",
                            color = Color.White,
                            fontSize = 11.sp, lineHeight = 16.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(AppSpacing.S)
                                .background(AppColors.Accent, RoundedCornerShape(4.dp))
                                .padding(horizontal = AppSpacing.S, vertical = AppSpacing.XS),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = current.name,
                    color = Color(0xFF212121),
                    fontSize = 28.sp, lineHeight = 42.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Brand: ${current.brandName.ifBlank { "—" }}",
                        color = Color(0xFF212121),
                        fontSize = 16.sp, lineHeight = 24.sp
                    )
                    Text(
                        text = "Category: ${current.categoryName.ifBlank { "—" }}",
                        color = Color(0xFF212121),
                        fontSize = 16.sp, lineHeight = 24.sp
                    )
                    Text(
                        text = "Grade: ${current.gradeName.ifBlank { "—" }}",
                        color = Color(0xFF212121),
                        fontSize = 16.sp, lineHeight = 24.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (current.stockQuantity > 0) {
                                "In stock: ${current.stockQuantity}"
                            } else {
                                "Out of stock"
                            },
                            color = if (current.stockQuantity > 0) Color(0xFF2E7D32) else Color(0xFFB91C1C),
                            fontSize = 16.sp, lineHeight = 24.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.width(AppSpacing.S))
                        InfoTooltip("Stock shows how many units are available to order right now.")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Rs ${formatPrice(current.price)}",
                    color = Color(0xFF212121),
                    fontSize = 28.sp, lineHeight = 42.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = current.description.ifBlank { "No description available." },
                    color = Color(0xFF212121),
                    fontSize = 16.sp, lineHeight = 24.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                )
                Spacer(modifier = Modifier.height(5.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onReviewsClick() }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Reviews",
                        color = Color(0xFF212121),
                        fontSize = 16.sp, lineHeight = 24.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (sameBrand.isNotEmpty()) {
                    RecommendationRow(
                        title = "Same Brand Products:",
                        products = sameBrand,
                        onProductClick = onProductClick
                    )
                }
                if (sameGrade.isNotEmpty()) {
                    RecommendationRow(
                        title = "Same Grade Products:",
                        products = sameGrade,
                        onProductClick = onProductClick
                    )
                }
                if (sameCategory.isNotEmpty()) {
                    RecommendationRow(
                        title = "Same Category Products:",
                        products = sameCategory,
                        onProductClick = onProductClick
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (current.stockQuantity > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Qty",
                            color = Color(0xFF212121),
                            fontSize = 15.sp, lineHeight = 22.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.size(10.dp))
                        QuantityStepper(
                            value = quantity,
                            onValueChange = viewModel::onQuantityChange,
                            max = current.stockQuantity
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Button(
                    onClick = {
                        viewModel.addToCart()
                        onAddToCartClick()
                    },
                    enabled = current.stockQuantity > 0,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD71935),
                        disabledContainerColor = Color(0xFFE0E0E0),
                        disabledContentColor = Color(0xFF6B7280)
                    ),
                    modifier = Modifier
                        .width(200.dp)
                        .height(48.dp)
                ) {
                    Text(
                        text = if (current.stockQuantity > 0) {
                            "Add $quantity to Cart"
                        } else {
                            "Out of stock"
                        },
                        color = if (current.stockQuantity > 0) Color(0xFFFFFFFF) else Color(0xFF6B7280),
                        fontSize = 16.sp, lineHeight = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (state.addedToCart) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Added to cart · ${state.cartItemCount} item(s)",
                        color = Color(0xFF2E7D32),
                        fontSize = 13.sp, lineHeight = 19.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }

    if (showImagePreview && previewUrl.isNotBlank()) {
        ImagePreviewDialog(
            imageUrl = previewUrl,
            contentDescription = current?.name,
            onDismiss = { showImagePreview = false },
        )
    }
}

@Composable
private fun RecommendationRow(
    title: String,
    products: List<Product>,
    onProductClick: (String) -> Unit,
) {
    Spacer(Modifier.size(10.dp))
    Text(title, fontWeight = FontWeight.Bold)
    Spacer(Modifier.size(6.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(products, key = { it.id }) { item ->
            ProductCard(
                product = item,
                onClick = { onProductClick(item.id) },
                modifier = Modifier.width(150.dp),
            )
        }
    }
}
