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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nishan.shubhampowerconnect.ui.HomeScreenBG

/** Formats a deal timestamp as a Nepal calendar day ("dd MMM yyyy"). */
private fun formatDealDate(epochMillis: Long): String =
    formatInvoiceDate(epochMillis + ORDER_TIMEZONE_OFFSET_MS)

/**
 * Lists the products that belong to the deal linked from a banner. Tapping a
 * product opens its details page, just like the home grid.
 */
@Composable
fun DealScreen(
    dealId: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    productdt: (String) -> Unit = {},
) {
    var deal by remember { mutableStateOf<Deal?>(null) }
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(dealId) {
        isLoading = true
        errorMessage = null
        try {
            deal = getDeal(dealId)
            products = listDealProducts(dealId)
        } catch (e: Exception) {
            errorMessage = e.message ?: "Could not load the deal."
        } finally {
            isLoading = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        HomeScreenBG()
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(top = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Back",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFC41036),
                            modifier = Modifier
                                .clickable(onClick = onBack)
                                .padding(vertical = 6.dp, horizontal = 4.dp)
                        )
                        Spacer(Modifier.weight(1f))
                    }
                    Text(
                        text = deal?.title?.ifBlank { "Deal" } ?: "Deal",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF111827),
                    )
                    deal?.let { current ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = current.discountLabel,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC41036),
                        )
                        Text(
                            text = "${formatDealDate(current.startsAt)} to ${formatDealDate(current.endsAt)}",
                            fontSize = 12.sp,
                            color = Color(0xFF6B7280),
                        )
                        if (!current.isRunning) {
                            Text(
                                text = if (current.isActive) {
                                    "This deal is not running today."
                                } else {
                                    "This deal is switched off."
                                },
                                fontSize = 12.sp,
                                color = Color(0xFFB91C1C),
                            )
                        }
                    }
                }
            }

            if (isLoading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center,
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
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            }

            if (!isLoading && error == null) {
                if (deal == null) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "This deal no longer exists.",
                            color = Color.Gray,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                } else if (products.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "No items are in this deal right now.",
                            color = Color.Gray,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                } else {
                    items(products, key = { it.id }) { product ->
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

/** Small label used in the admin list and on the banner editor. */
fun dealScopeLabel(scope: String): String =
    if (scope == "CATEGORY") "Category" else "Product"
