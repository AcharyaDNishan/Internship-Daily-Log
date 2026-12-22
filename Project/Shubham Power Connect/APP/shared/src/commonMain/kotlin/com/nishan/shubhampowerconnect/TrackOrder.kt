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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage

private val OrderAccent = Color(0xFF93051B)
private val OrderDark = Color(0xFF111827)
private val OrderMuted = Color(0xFF6B7280)

@Composable
fun TrackOrder(
    modifier: Modifier = Modifier,
    uid: String = "",
    isAdmin: Boolean = false,
    initialOrderId: String = "",
    back: () -> Unit = {}
) {
    val viewModel: TrackOrderViewModel = viewModel(
        key = "trackorder-$uid-$isAdmin-$initialOrderId"
    ) { TrackOrderViewModel(uid, isAdmin, initialOrderId) }
    val state by viewModel.uiState.collectAsState()
    val orders = state.orders
    val isLoading = state.isLoading
    val errorMessage = state.errorMessage
    val dayStart = state.dayStart

    Column(
        Modifier
            .padding(top = 20.dp, start = 10.dp, end = 10.dp)
            .fillMaxSize()
    ) {
        Row() {
            Text(
                text = if (isAdmin) "Order Management" else "Track Order",
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                modifier = Modifier.padding(5.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Back",
                    fontSize = 15.sp,
                    color = Color.Red,
                    modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                        .clickable(onClick = back)
                )
            }
        }

        if (isAdmin) {
            DayFilter(
                dayStart = dayStart,
                onPreviousDay = { viewModel.previousDay() },
                onNextDay = { viewModel.nextDay() },
                onToday = { viewModel.today() }
            )
        }

        when {
            isLoading -> Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                CircularProgressIndicator(color = OrderAccent)
            }

            errorMessage != null -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = errorMessage.orEmpty(),
                    color = OrderAccent,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { viewModel.retry() },
                    colors = ButtonDefaults.buttonColors(containerColor = OrderAccent)
                ) {
                    Text("Retry", color = Color.White)
                }
            }

            orders.isEmpty() -> Box(
                Modifier
                    .padding(10.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    if (isAdmin) "No unfinished orders for this day." else "No Orders Yet",
                    color = OrderMuted,
                    fontSize = 15.sp
                )
            }

            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 10.dp)
            ) {
                if (!isAdmin) {
                    item {
                        Text(
                            "Your orders",
                            color = OrderDark,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                        )
                    }
                }
                items(orders, key = { it.id }) { order ->
                    OrderRow(order = order, onClick = { viewModel.selectOrder(order) })
                }
                if (state.hasMore || state.isLoadingMore || state.loadMoreError != null) {
                    item(key = "load-more") {
                        LoadMoreFooter(
                            isLoading = state.isLoadingMore,
                            errorMessage = state.loadMoreError,
                            onLoadMore = { viewModel.loadMore() },
                        )
                    }
                }
            }
        }
    }

    val selected = state.selectedOrder
    if (selected != null) {
        if (isAdmin) {
            AdminOrderDialog(
                order = selected,
                action = state.action,
                onClose = { viewModel.selectOrder(null) },
                onAdvance = { status -> viewModel.advanceSelected(status) },
                onUploadInvoice = { bytes -> viewModel.uploadInvoice(bytes) },
                onUploadBilty = { bytes -> viewModel.uploadBilty(bytes) },
            )
        } else {
            CustomerOrderDialog(
                order = selected,
                action = state.action,
                onClose = { viewModel.selectOrder(null) },
                onComplete = { viewModel.completeSelected() },
            )
        }
    }
}

/**
 * Five-step progress trail. Steps up to the current one are filled; later ones
 * stay muted, so the customer and the admin read the same picture.
 */
@Composable
private fun OrderProgress(status: String) {
    val currentIndex = ORDER_STATUSES.indexOf(status)
    Column {
        ORDER_STATUSES.forEachIndexed { index, step ->
            val reached = currentIndex >= 0 && index <= currentIndex
            val isCurrent = index == currentIndex
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(18.dp)
                        .background(
                            if (reached) OrderAccent else Color(0xFFE5E7EB),
                            RoundedCornerShape(50)
                        )
                ) {
                    if (reached) {
                        Text("✓", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    orderStatusLabel(step),
                    color = when {
                        isCurrent -> OrderAccent
                        reached -> OrderDark
                        else -> OrderMuted
                    },
                    fontSize = 13.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                )
            }
            if (index != ORDER_STATUSES.lastIndex) {
                Box(
                    Modifier
                        .padding(start = 8.dp)
                        .width(2.dp)
                        .height(14.dp)
                        .background(
                            if (currentIndex > index) OrderAccent else Color(0xFFE5E7EB)
                        )
                )
            }
        }
    }
}

@Composable
private fun DayFilter(
    dayStart: Long,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onToday: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onPreviousDay) {
            Text("‹ Prev", color = OrderAccent, fontSize = 14.sp)
        }
        Text(
            text = formatOrderDate(dayStart),
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            color = OrderDark
        )
        TextButton(onClick = onNextDay) {
            Text("Next ›", color = OrderAccent, fontSize = 14.sp)
        }
        TextButton(onClick = onToday) {
            Text("Today", color = OrderAccent, fontSize = 13.sp)
        }
    }
    Spacer(Modifier.height(6.dp))
    Text(
        "Unfinished orders · ${formatOrderDate(dayStart)}",
        color = OrderMuted,
        fontSize = 12.sp,
        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun OrderRow(order: Order, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = order.orderNumber.ifBlank { "Order" },
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                color = OrderDark
            )
            Text(
                text = orderStatusLabel(order.status),
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = statusColor(order.status)
            )
        }
        if (order.summary.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = order.summary,
                fontSize = 14.sp,
                color = Color.DarkGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatOrderDate(order.orderedAt),
                fontSize = 13.sp,
                color = Color.Gray
            )
            Text(
                text = "Rs ${formatPrice(order.total)}",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = OrderDark
            )
        }
    }
}

@Composable
private fun CustomerOrderDialog(
    order: Order,
    action: OrderActionState,
    onClose: () -> Unit,
    onComplete: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val completing = action.completing
    val actionError = action.actionError
    val orderItems = action.orderItems

    Dialog(onDismissRequest = { if (!completing) onClose() }) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .background(Color.White, RoundedCornerShape(10.dp))
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                text = order.orderNumber.ifBlank { "Order" },
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                color = OrderDark
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${formatOrderDate(order.orderedAt)}  •  Rs ${formatPrice(order.total)}",
                fontSize = 13.sp,
                color = Color.Gray
            )

            Spacer(Modifier.height(14.dp))
            Text("Progress", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OrderDark)
            Spacer(Modifier.height(8.dp))
            OrderProgress(order.status)

            if (order.status == PAYMENT_PENDING_STATUS) {
                Spacer(Modifier.height(14.dp))
                PaymentQrSection()
            }

            if (orderItems.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("Items", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OrderDark)
                Spacer(Modifier.height(6.dp))
                orderItems.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${item.quantity} × ${item.productName}",
                            fontSize = 13.sp,
                            color = OrderDark,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "Rs ${formatPrice(item.lineTotal)}",
                            fontSize = 13.sp,
                            color = OrderMuted
                        )
                    }
                }
            }

            if (order.deliveryAddress.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text("Delivery", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OrderDark)
                Spacer(Modifier.height(4.dp))
                Text(order.deliveryAddress, fontSize = 13.sp, color = OrderDark)
            }

            Spacer(Modifier.height(14.dp))
            Text("Invoice", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OrderDark)
            Spacer(Modifier.height(8.dp))

            if (order.invoiceUrl.isBlank()) {
                Text("The invoice has not been uploaded yet.", fontSize = 14.sp, color = OrderMuted)
            } else {
                AsyncImage(
                    model = order.invoiceUrl,
                    contentDescription = "Invoice ${order.orderNumber}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { uriHandler.openUri(order.invoiceUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download Invoice", color = OrderAccent)
                }
            }

            if (order.biltyUrl.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text("Bilty", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OrderDark)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Transport company's bill for this delivery.",
                    fontSize = 12.sp,
                    color = OrderMuted
                )
                Spacer(Modifier.height(8.dp))
                AsyncImage(
                    model = order.biltyUrl,
                    contentDescription = "Bilty ${order.orderNumber}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { uriHandler.openUri(order.biltyUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download Bilty", color = OrderAccent)
                }
            }

            actionError?.let { error ->
                Spacer(Modifier.height(8.dp))
                Text(error, color = Color.Red, fontSize = 13.sp)
            }

            if (order.status == "DELIVERED") {
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onComplete,
                    enabled = !completing,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (completing) "Completing…" else "Confirm Delivery",
                        color = Color.White
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onClose,
                enabled = !completing,
                colors = ButtonDefaults.buttonColors(containerColor = OrderAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Close", color = Color.White)
            }
        }
    }
}

@Composable
private fun AdminOrderDialog(
    order: Order,
    action: OrderActionState,
    onClose: () -> Unit,
    onAdvance: (String) -> Unit,
    onUploadInvoice: (ByteArray) -> Unit,
    onUploadBilty: (ByteArray) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val savingStatus = action.savingStatus
    val uploading = action.uploading
    val uploadingBilty = action.uploadingBilty
    val actionError = action.actionError

    val picker = rememberImagePickerLauncher { bytes ->
        if (bytes == null) return@rememberImagePickerLauncher
        onUploadInvoice(bytes)
    }

    val biltyPicker = rememberImagePickerLauncher { bytes ->
        if (bytes == null) return@rememberImagePickerLauncher
        onUploadBilty(bytes)
    }

    val isBusy = action.isBusy

    Dialog(onDismissRequest = { if (!isBusy) onClose() }) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .background(Color.White, RoundedCornerShape(10.dp))
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                text = order.orderNumber.ifBlank { "Order" },
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                color = OrderDark
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${formatOrderDate(order.orderedAt)}  •  Rs ${formatPrice(order.total)}",
                fontSize = 13.sp,
                color = Color.Gray
            )
            if (order.summary.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(text = order.summary, fontSize = 14.sp, color = OrderDark)
            }
            if (order.deliveryAddress.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text("Delivery: ${order.deliveryAddress}", fontSize = 13.sp, color = OrderMuted)
            }

            Spacer(Modifier.height(14.dp))
            Text("Status", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OrderDark)
            Spacer(Modifier.height(8.dp))
            OrderProgress(order.status)
            Spacer(Modifier.height(10.dp))

            if (order.status == PAYMENT_PENDING_STATUS) {
                PaymentQrSection()
                Spacer(Modifier.height(10.dp))
            }

            when {
                order.status == "COMPLETED" -> Text(
                    "This order is completed.",
                    color = Color(0xFF2E7D32),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )

                order.status == "DELIVERED" -> Text(
                    "Delivered. Waiting for the customer to confirm.",
                    color = Color(0xFF1565C0),
                    fontSize = 13.sp
                )

                else -> {
                    val next = nextAdminOrderStatus(order.status)
                    if (next != null) {
                        Button(
                            onClick = { onAdvance(next) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = OrderAccent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (savingStatus) "Saving…" else "Mark as ${orderStatusLabel(next)}",
                                color = Color.White
                            )
                        }
                    }

                    // Asking for payment parks the order and shows the bank QR
                    // to the customer. It can be undone by moving on to Packing.
                    if (canRequestPayment(order.status)) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onAdvance(PAYMENT_PENDING_STATUS) },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Ask for Payment (Show QR)", color = OrderAccent)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("Invoice", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OrderDark)
            Spacer(Modifier.height(8.dp))

            if (order.invoiceUrl.isBlank()) {
                Text("No invoice attached.", fontSize = 14.sp, color = OrderMuted)
            } else {
                AsyncImage(
                    model = order.invoiceUrl,
                    contentDescription = "Invoice ${order.orderNumber}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { uriHandler.openUri(order.invoiceUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download Invoice", color = OrderAccent)
                }
                Spacer(Modifier.height(6.dp))
            }

            Button(
                onClick = { picker.launch() },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = OrderAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    when {
                        uploading -> "Uploading…"
                        order.invoiceUrl.isBlank() -> "Upload Invoice"
                        else -> "Replace Invoice"
                    },
                    color = Color.White
                )
            }

            Spacer(Modifier.height(16.dp))
            Text("Bilty", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OrderDark)
            Spacer(Modifier.height(2.dp))
            Text(
                "Transport company's bill, kept for deliveries outside the valley.",
                fontSize = 12.sp,
                color = OrderMuted
            )
            Spacer(Modifier.height(8.dp))

            if (order.biltyUrl.isBlank()) {
                Text("No bilty attached.", fontSize = 14.sp, color = OrderMuted)
            } else {
                AsyncImage(
                    model = order.biltyUrl,
                    contentDescription = "Bilty ${order.orderNumber}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { uriHandler.openUri(order.biltyUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download Bilty", color = OrderAccent)
                }
                Spacer(Modifier.height(6.dp))
            }

            Button(
                onClick = { biltyPicker.launch() },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = OrderAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    when {
                        uploadingBilty -> "Uploading…"
                        order.biltyUrl.isBlank() -> "Upload Bilty"
                        else -> "Replace Bilty"
                    },
                    color = Color.White
                )
            }

            actionError?.let { error ->
                Spacer(Modifier.height(8.dp))
                Text(error, color = Color.Red, fontSize = 13.sp)
            }

            if (isBusy) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = OrderAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onClose,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = OrderAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Close", color = Color.White)
            }
        }
    }
}

private fun statusColor(status: String): Color = when (status) {
    "COMPLETED" -> Color(0xFF2E7D32)
    "DELIVERED" -> Color(0xFF1565C0)
    "ON_DELIVERY_ROUTE" -> Color(0xFF0D47A1)
    "PACKING" -> Color(0xFFE65100)
    "PAYMENT_PENDING" -> Color(0xFFB45309)
    "ORDER_RECEIVED" -> Color(0xFF6A1B9A)
    else -> Color(0xFF374151)
}
