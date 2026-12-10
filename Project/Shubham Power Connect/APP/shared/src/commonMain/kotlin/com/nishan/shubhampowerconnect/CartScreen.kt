package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlin.math.roundToLong
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val Accent = Color(0xFFC62A4E)
private val ActionPurple = Color(0xFFC62A4E)
private val DarkText = Color(0xFF111827)
private val MutedText = Color(0xFF6B7280)

@Composable
fun CartScreen(
    modifier: Modifier = Modifier,
    uid: String = "",
    phoneNumber: String = "",
    homev: () -> Unit = {},
    profilev: () -> Unit = {},
    trackorderv: () -> Unit = {}
) {
    val items = CartStore.items
    val delivery = CartStore.delivery
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showCheckoutNotice by remember { mutableStateOf(false) }
    var showLocationValidation by remember { mutableStateOf(false) }
    var placingOrder by remember { mutableStateOf(false) }
    var checkoutError by remember { mutableStateOf<String?>(null) }
    var placedOrder by remember { mutableStateOf<PlacedOrder?>(null) }

    // Stop nagging once the customer has picked a usable location.
    LaunchedEffect(delivery.isComplete) {
        if (delivery.isComplete) showLocationValidation = false
    }

    val total = CartStore.subtotal + delivery.deliveryFee

    Scaffold(
        modifier = modifier,
        bottomBar = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Color.White),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Box(Modifier.clickable(onClick = homev)) {
                    Text(
                        "Home",
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 10.dp)
                    )
                }
                Box(
                    Modifier.background(Accent, RoundedCornerShape(35.dp))
                ) {
                    Text(
                        "Cart",
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 10.dp)
                    )
                }
                Box(Modifier.clickable(onClick = profilev)) {
                    Text(
                        "Profile",
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 10.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.White)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            Text(
                "My Cart",
                color = DarkText,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (items.isEmpty()) "No items yet"
                else "${CartStore.itemCount} item(s) · Rs ${formatPrice(CartStore.subtotal)}",
                color = MutedText,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(12.dp))

            if (items.isEmpty()) {
                EmptyCart(onBrowse = homev, modifier = Modifier.weight(1f))
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items, key = { it.productId }) { item ->
                        CartRow(
                            item = item,
                            onDecrease = { CartStore.changeQuantity(item.productId, -1) },
                            onIncrease = { CartStore.changeQuantity(item.productId, 1) },
                            onRemove = { CartStore.remove(item.productId) }
                        )
                    }
                    item {
                        Spacer(Modifier.height(4.dp))
                        DeliveryLocationCard(
                            state = delivery,
                            showValidation = showLocationValidation
                        )
                        Spacer(Modifier.height(10.dp))
                        OrderSummary(
                            subtotal = CartStore.subtotal,
                            itemCount = CartStore.itemCount,
                            delivery = delivery
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }

                Button(
                    onClick = {
                        if (delivery.isComplete && items.isNotEmpty() && uid.isNotBlank()) {
                            checkoutError = null
                            showCheckoutNotice = true
                        } else {
                            showLocationValidation = true
                            // Bring the location card (last list item) into view.
                            scope.launch { listState.animateScrollToItem(CartStore.items.size) }
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ActionPurple),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        "Proceed to Checkout · Rs ${formatPrice(total)}",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showCheckoutNotice) {
        AlertDialog(
            onDismissRequest = { showCheckoutNotice = false },
            title = { Text("Checkout", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        if (delivery.zone == DeliveryZone.InsideValley) "Deliver inside the valley"
                        else "Deliver outside the valley",
                        color = DarkText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(delivery.summary, color = MutedText, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (delivery.zone == DeliveryZone.InsideValley)
                            "Delivery fee: Rs ${formatPrice(delivery.deliveryFee)}"
                        else
                            "Transportation fee: paid to the transport company",
                        color = DarkText,
                        fontSize = 13.sp
                    )
                    Text("Total: Rs ${formatPrice(total)}", color = DarkText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    checkoutError?.let { error ->
                        Spacer(Modifier.height(8.dp))
                        Text(error, color = Color.Red, fontSize = 12.sp)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCheckoutNotice = false },
                    enabled = !placingOrder
                ) {
                    Text("Cancel", color = MutedText)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !placingOrder,
                    onClick = {
                        scope.launch {
                            placingOrder = true
                            checkoutError = null
                            try {
                                val order = placeOrder(
                                    userId = uid,
                                    items = items.map {
                                        PlaceOrderItem(productId = it.productId, quantity = it.quantity)
                                    },
                                    deliveryZone = delivery.zone?.name.orEmpty(),
                                    deliveryAddress = when (val zone = delivery.zone) {
                                        DeliveryZone.InsideValley -> {
                                            val pin = delivery.pin
                                            if (pin == null) "" else {
                                                val lat = (pin.latitude * 100_000).roundToLong() / 100_000.0
                                                val lng = (pin.longitude * 100_000).roundToLong() / 100_000.0
                                                "Pin: $lat, $lng"
                                            }
                                        }
                                        DeliveryZone.OutsideValley -> delivery.address.trim()
                                        null -> ""
                                    },
                                    deliveryFee = delivery.deliveryFee
                                )
                                showCheckoutNotice = false
                                placedOrder = order
                                CartStore.clear()
                                delivery.reset()
                            } catch (e: Exception) {
                                checkoutError = e.message ?: "Could not place the order."
                            } finally {
                                placingOrder = false
                            }
                        }
                    }
                ) {
                    Text(
                        if (placingOrder) "Placing…" else "Place Order",
                        color = Accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }

    placedOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { placedOrder = null },
            title = { Text("Order Placed", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "Your order ${order.orderNumber} was received.",
                        color = DarkText,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Total: Rs ${formatPrice(order.total)}",
                        color = DarkText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "You can follow its progress from Track Order in your profile.",
                        color = MutedText,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        placedOrder = null
                        trackorderv()
                    }
                ) {
                    Text("Track Order", color = Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { placedOrder = null }) {
                    Text("Keep Shopping", color = MutedText)
                }
            }
        )
    }
}

@Composable
private fun CartRow(
    item: CartItem,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        RemoteImage(
            url = item.imageUrl,
            contentDescription = item.name,
            modifier = Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(8.dp))
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.name,
                color = DarkText,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.brandName.isNotBlank()) {
                Text(item.brandName, color = MutedText, fontSize = 12.sp)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Rs ${formatPrice(item.unitPrice)} each",
                color = DarkText,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuantityStepper(
                    quantity = item.quantity,
                    canDecrease = true,
                    canIncrease = item.quantity < item.maxQuantity,
                    onDecrease = onDecrease,
                    onIncrease = onIncrease
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    "Rs ${formatPrice(item.lineTotal)}",
                    color = DarkText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(
            "Remove",
            color = Accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clickable(onClick = onRemove)
                .padding(start = 6.dp)
        )
    }
}

@Composable
private fun QuantityStepper(
    quantity: Int,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .border(1.dp, Color(0xFFD1D5DB), RoundedCornerShape(20.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        StepperButton("−", enabled = canDecrease, onClick = onDecrease)
        Text(
            quantity.toString(),
            color = DarkText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
        StepperButton("+", enabled = canIncrease, onClick = onIncrease)
    }
}

@Composable
private fun StepperButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (enabled) Color(0xFFF3F4F6) else Color(0xFFFAFAFA))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (enabled) DarkText else Color(0xFFC4C4C4),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun OrderSummary(subtotal: Double, itemCount: Int, delivery: DeliveryLocationState) {
    val deliveryLabel = when {
        delivery.zone == DeliveryZone.InsideValley && delivery.quoting -> "Calculating…"
        delivery.zone == DeliveryZone.InsideValley && delivery.quote != null ->
            "Rs ${formatPrice(delivery.deliveryFee)}"
        delivery.zone == DeliveryZone.OutsideValley -> "Paid to transport company"
        else -> "Choose location"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFF9FAFB), RoundedCornerShape(10.dp))
            .padding(14.dp)
    ) {
        Text("Order Summary", color = DarkText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        SummaryLine("Items ($itemCount)", "Rs ${formatPrice(subtotal)}")
        Spacer(Modifier.height(6.dp))
        SummaryLine("Delivery", deliveryLabel)
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = Color(0xFFE5E7EB))
        Spacer(Modifier.height(10.dp))
        SummaryLine("Total", "Rs ${formatPrice(subtotal + delivery.deliveryFee)}", emphasised = true)
        Spacer(Modifier.height(4.dp))
        Text(
            "All prices include VAT.",
            color = MutedText,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun SummaryLine(label: String, value: String, emphasised: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            color = if (emphasised) DarkText else MutedText,
            fontSize = if (emphasised) 16.sp else 14.sp,
            fontWeight = if (emphasised) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            value,
            color = DarkText,
            fontSize = if (emphasised) 16.sp else 14.sp,
            fontWeight = if (emphasised) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun EmptyCart(onBrowse: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "Your cart is empty",
            color = DarkText,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Browse products and add what you need.",
            color = MutedText,
            fontSize = 14.sp
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onBrowse,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor =ActionPurple ),
            modifier = Modifier.height(44.dp)
        ) {
            Text("Browse products", color = Color.White, fontSize = 15.sp)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun CartScreenPreview(modifier: Modifier = Modifier) {
    CartScreen(modifier = modifier)
}
