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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

private val Accent = Color(0xFFD71935)
private val ActionAccent = Color(0xFFD71935)
private val DarkText = Color(0xFF212121)
private val MutedText = Color(0xFF6B7280)

@Composable
fun CartScreen(
    modifier: Modifier = Modifier,
    uid: String = "",
    phoneNumber: String = "",
    homev: () -> Unit = {},
    profilev: () -> Unit = {},
    notifications: () -> Unit = {},
    trackorderv: () -> Unit = {}
) {
    val viewModel: CartViewModel = viewModel { CartViewModel() }
    val state by viewModel.uiState.collectAsState()
    val items = state.items
    val delivery = viewModel.delivery
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val unreadNotifications = NotificationStore.unread

    LaunchedEffect(uid) {
        viewModel.refreshNotifications(uid)
    }

    // Bring the location card (last list item) into view when checkout asks for it.
    LaunchedEffect(state.showLocationValidation) {
        if (state.showLocationValidation) {
            scope.launch { listState.animateScrollToItem(state.items.size) }
        }
    }

    val total = state.total

    Scaffold(
        modifier = modifier,
        bottomBar = {
            AppBottomBar(
                selected = BottomTab.CART,
                onHome = homev,
                onCart = {},
                onProfile = profilev,
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.White)
                .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth, 16.dp))
        ) {
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "My Cart",
                        color = DarkText,
                        fontSize = 26.sp, lineHeight = 39.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (items.isEmpty()) "No items yet"
                        else "${state.itemCount} item(s) · Rs ${formatPrice(state.subtotal)}",
                        color = MutedText,
                        fontSize = 14.sp, lineHeight = 21.sp
                    )
                }
                NotificationBell(
                    unread = unreadNotifications,
                    onClick = notifications
                )
            }
            Spacer(Modifier.height(12.dp))

            if (items.isEmpty()) {
                EmptyCart(onBrowse = homev, modifier = Modifier.weight(1f))
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items, key = { it.productId }) { item ->
                        CartRow(
                            item = item,
                            onDecrease = { viewModel.changeQuantity(item.productId, -1) },
                            onIncrease = { viewModel.changeQuantity(item.productId, 1) },
                            onRemove = { viewModel.remove(item.productId) }
                        )
                    }
                    item {
                        Spacer(Modifier.height(4.dp))
                        DeliveryLocationCard(
                            state = delivery,
                            showValidation = state.showLocationValidation
                        )
                        Spacer(Modifier.height(12.dp))
                        OrderSummary(
                            subtotal = state.subtotal,
                            itemCount = state.itemCount,
                            delivery = delivery
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }

                Button(
                    onClick = { viewModel.onProceedCheckout(uid) },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ActionAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        "Proceed to Checkout · Rs ${formatPrice(total)}",
                        color = Color.White,
                        fontSize = 16.sp, lineHeight = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (state.showCheckoutNotice) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissCheckout() },
            title = { Text("Checkout", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        if (delivery.zone == DeliveryZone.InsideValley) "Deliver inside the valley"
                        else "Deliver outside the valley",
                        color = DarkText,
                        fontSize = 13.sp, lineHeight = 19.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(delivery.summary, color = MutedText, fontSize = 13.sp, lineHeight = 19.5.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (delivery.zone == DeliveryZone.InsideValley)
                            "Delivery fee: Rs ${formatPrice(delivery.deliveryFee)}"
                        else
                            "Transportation fee: paid to the transport company",
                        color = DarkText,
                        fontSize = 13.sp, lineHeight = 19.5.sp
                    )
                    Text("Total: Rs ${formatPrice(total)}", color = DarkText, fontSize = 13.sp, lineHeight = 19.5.sp, fontWeight = FontWeight.Bold)
                    state.checkoutError?.let { error ->
                        Spacer(Modifier.height(8.dp))
                        Text(error, color = Color(0xFFB91C1C), fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissCheckout() },
                    enabled = !state.placingOrder
                ) {
                    Text("Cancel", color = MutedText)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !state.placingOrder,
                    onClick = { viewModel.placeOrder(uid) }
                ) {
                    Text(
                        if (state.placingOrder) "Sending…" else "Send Inquiry",
                        color = Accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }

    state.placedOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissPlacedOrder() },
            title = { Text("Inquiry Sent", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "Your inquiry ${order.orderNumber} was sent.",
                        color = DarkText,
                        fontSize = 14.sp, lineHeight = 21.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Estimated total: Rs ${formatPrice(order.total)}",
                        color = DarkText,
                        fontSize = 14.sp, lineHeight = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "The shop will send you a quotation. Open Track Order in your profile to see it.",
                        color = MutedText,
                        fontSize = 12.sp, lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissPlacedOrder()
                        trackorderv()
                    }
                ) {
                    Text("Track Order", color = Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPlacedOrder() }) {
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
            .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(10.dp))
            .padding(12.dp),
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
                fontSize = 15.sp, lineHeight = 22.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.brandName.isNotBlank()) {
                Text(item.brandName, color = MutedText, fontSize = 12.sp, lineHeight = 18.sp)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Rs ${formatPrice(item.unitPrice)} each",
                color = DarkText,
                fontSize = 13.sp, lineHeight = 19.5.sp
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(
            "Remove",
            color = Accent,
            fontSize = 12.sp, lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clickable(onClick = onRemove)
                .padding(start = 8.dp)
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
            .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(20.dp))
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        StepperButton("−", enabled = canDecrease, onClick = onDecrease)
        Text(
            quantity.toString(),
            color = DarkText,
            fontSize = 14.sp, lineHeight = 21.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp)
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
            .background(if (enabled) Color(0xFFF5F5F5) else Color(0xFFF5F5F5))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (enabled) DarkText else Color(0xFFE0E0E0),
            fontSize = 16.sp, lineHeight = 24.sp,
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
            .background(Color(0xFFF5F5F5), RoundedCornerShape(10.dp))
            .padding(16.dp)
    ) {
        Text("Order Summary", color = DarkText, fontSize = 15.sp, lineHeight = 22.5.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        SummaryLine("Items ($itemCount)", "Rs ${formatPrice(subtotal)}")
        Spacer(Modifier.height(8.dp))
        SummaryLine("Delivery", deliveryLabel)
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = Color(0xFFE0E0E0))
        Spacer(Modifier.height(12.dp))
        SummaryLine("Total", "Rs ${formatPrice(subtotal + delivery.deliveryFee)}", emphasised = true)
        Spacer(Modifier.height(4.dp))
        Text(
            "All prices include VAT.",
            color = MutedText,
            fontSize = 11.sp, lineHeight = 16.5.sp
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
            lineHeight = if (emphasised) 24.sp else 21.sp,
            fontWeight = if (emphasised) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            value,
            color = DarkText,
            fontSize = if (emphasised) 16.sp else 14.sp,
            lineHeight = if (emphasised) 24.sp else 21.sp,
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
            fontSize = 18.sp, lineHeight = 27.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Browse products and add what you need.",
            color = MutedText,
            fontSize = 14.sp, lineHeight = 21.sp
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onBrowse,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ActionAccent),
            modifier = Modifier.height(44.dp)
        ) {
            Text("Browse products", color = Color.White, fontSize = 15.sp, lineHeight = 22.5.sp)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun CartScreenPreview(modifier: Modifier = Modifier) {
    CartScreen(modifier = modifier)
}
