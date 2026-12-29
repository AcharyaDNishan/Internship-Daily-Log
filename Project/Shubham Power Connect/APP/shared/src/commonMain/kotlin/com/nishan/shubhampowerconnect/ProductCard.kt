package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

/** Network image with a neutral placeholder when the product has no image yet. */
@Composable
fun RemoteImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    if (url.isBlank()) {
        Box(
            modifier = modifier.background(Color(0xFFE0E0E0)),
            contentAlignment = Alignment.Center,
        ) {
            Text("🖼️", fontSize = 28.sp, lineHeight = 42.sp)
        }
    } else {
        val signedUrl = rememberSignedStorageUrl(url)
        AsyncImage(
            model = signedUrl,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier.background(Color(0xFFE0E0E0)),
        )
    }
}

/**
 * Small minus / count / plus control. The caller owns the value and the limit,
 * so it works with a single product tile or a details page.
 */
@Composable
fun QuantityStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    max: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val limit = max.coerceAtLeast(1)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        StepperButton(
            label = "−",
            enabled = enabled && value > 1,
            onClick = { onValueChange((value - 1).coerceAtLeast(1)) },
        )
        Text(
            text = "$value",
            fontSize = 13.sp, lineHeight = 19.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) Color(0xFF212121) else Color(0xFF6B7280),
            textAlign = TextAlign.Center,
            modifier = Modifier.defaultMinSize(minWidth = 22.dp),
        )
        StepperButton(
            label = "+",
            enabled = enabled && value < limit,
            onClick = { onValueChange((value + 1).coerceAtMost(limit)) },
        )
    }
}

@Composable
private fun StepperButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (enabled) Color(0xFFF5F5F5) else Color(0xFFF5F5F5))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 14.sp, lineHeight = 21.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) Color(0xFFD71935) else Color(0xFFE0E0E0),
        )
    }
}

/** White glow behind the caption text so it stays readable over dark pictures. */
private val captionGlow = TextStyle(
    shadow = Shadow(color = Color.White, offset = Offset(0f, 0f), blurRadius = 6f)
)

/** Product tile used on the home grid and in the recommendation rows. */
@Composable
fun ProductCard(
    product: Product,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onAddToCart: (Product, Int) -> Unit = { item, quantity -> CartStore.add(item, quantity) },
) {
    val inStock = product.stockQuantity > 0
    var quantity by remember(product.id) { mutableStateOf(1) }
    val cart by CartRepository.state.collectAsState()
    val inCart = cart.items.firstOrNull { it.productId == product.id }?.quantity ?: 0
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier.border(2.dp, Color.White, RoundedCornerShape(12.dp)),
    ) {
        Column {
            // Image with a flat caption panel at the bottom.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
            ) {
                RemoteImage(
                    url = product.imageUrl,
                    contentDescription = product.name,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(8.dp),
                ) {
                    Text(
                        text = product.name,
                        fontSize = 13.sp, lineHeight = 19.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF212121),
                        style = captionGlow,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (product.brandName.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = product.brandName,
                            fontSize = 10.sp, lineHeight = 15.sp,
                            color = Color(0xFF6B7280),
                            style = captionGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Rs ${formatPrice(product.price)}",
                            fontSize = 14.sp, lineHeight = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD71935),
                            style = captionGlow,
                        )
                        Text(
                            text = if (inStock) {
                                "In stock: ${product.stockQuantity}"
                            } else {
                                "Out of stock"
                            },
                            fontSize = 10.sp, lineHeight = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (inStock) Color(0xFF2E7D32) else Color(0xFFD71935),
                            style = captionGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Column(Modifier.padding(8.dp)) {
                // Qty and Add sit below the image.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    QuantityStepper(
                        value = quantity,
                        onValueChange = { quantity = it },
                        max = product.stockQuantity,
                        enabled = inStock,
                    )
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { onAddToCart(product, quantity) },
                        enabled = inStock,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFD71935),
                            disabledContainerColor = Color(0xFFE0E0E0),
                            disabledContentColor = Color(0xFF6B7280),
                        ),
                        modifier = Modifier
                            .height(30.dp)
                            .defaultMinSize(minWidth = 1.dp),
                    ) {
                        Text(
                            text = if (inStock) "Add" else "—",
                            fontSize = 12.sp, lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (inCart > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "In cart: $inCart",
                        fontSize = 10.sp, lineHeight = 15.sp,
                        color = Color(0xFF2E7D32),
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}
