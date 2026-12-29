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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

private val OrderAccent = Color(0xFFD71935)
private val OrderDark = Color(0xFF212121)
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
            .padding(
                top = 24.dp,
                start = responsiveSidePadding(AppLayout.MaxListWidth, 12.dp),
                end = responsiveSidePadding(AppLayout.MaxListWidth, 12.dp),
            )
            .fillMaxSize()
    ) {
        Row() {
            Text(
                text = if (isAdmin) "Order Management" else "Track Order",
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp, lineHeight = 45.sp,
                modifier = Modifier.padding(8.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Back",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    color = Color(0xFFB91C1C),
                    modifier = Modifier.padding(top = 12.dp, end = 8.dp)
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    modifier = Modifier.padding(horizontal = 24.dp)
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
                    .padding(12.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    if (isAdmin) "No unfinished orders for this day." else "No Orders Yet",
                    color = OrderMuted,
                    fontSize = 15.sp, lineHeight = 22.5.sp
                )
            }

            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 12.dp)
            ) {
                if (!isAdmin) {
                    item {
                        Text(
                            "Your orders",
                            color = OrderDark,
                            fontSize = 14.sp, lineHeight = 21.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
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
                onVerifyPayment = { viewModel.verifySelectedPayment() },
                onFailPayment = { viewModel.failSelectedPayment() },
                onRefundPayment = { viewModel.refundSelectedPayment() },
            )
        } else {
            CustomerOrderDialog(
                order = selected,
                action = state.action,
                onClose = { viewModel.selectOrder(null) },
                onComplete = { viewModel.completeSelected() },
                onCancel = { reason -> viewModel.cancelSelected(reason) },
                onSubmitPayment = { reference -> viewModel.submitSelectedPayment(reference) },
            )
        }
    }
}

/**
 * Five-step progress trail. Steps up to the current one are filled; later ones
 * stay muted, so the customer and the admin read the same picture.
 */
@Composable
private fun OrderProgress(status: String, cancelReason: String = "") {
    if (status == "REFUNDED") {
        Text(
            "This order was refunded.",
            color = Color(0xFFB91C1C),
            fontSize = 14.sp, lineHeight = 21.sp,
            fontWeight = FontWeight.SemiBold
        )
        return
    }
    if (status == CANCELLED_ORDER_STATUS) {
        Text(
            "This order was cancelled.",
            color = Color(0xFFB91C1C),
            fontSize = 14.sp, lineHeight = 21.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (cancelReason.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Reason: $cancelReason",
                color = OrderMuted,
                fontSize = 13.sp, lineHeight = 19.5.sp
            )
        }
        return
    }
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
                            if (reached) OrderAccent else Color(0xFFE0E0E0),
                            RoundedCornerShape(50)
                        )
                ) {
                    if (reached) {
                        Text("✓", color = Color.White, fontSize = 10.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold)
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
                    fontSize = 13.sp, lineHeight = 19.5.sp,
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
                            if (currentIndex > index) OrderAccent else Color(0xFFE0E0E0)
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
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onPreviousDay) {
            Text("‹ Prev", color = OrderAccent, fontSize = 14.sp, lineHeight = 21.sp)
        }
        Text(
            text = formatOrderDate(dayStart),
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp, lineHeight = 22.5.sp,
            color = OrderDark
        )
        TextButton(onClick = onNextDay) {
            Text("Next ›", color = OrderAccent, fontSize = 14.sp, lineHeight = 21.sp)
        }
        TextButton(onClick = onToday) {
            Text("Today", color = OrderAccent, fontSize = 13.sp, lineHeight = 19.5.sp)
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(
        "Unfinished orders · ${formatOrderDate(dayStart)}",
        color = OrderMuted,
        fontSize = 12.sp, lineHeight = 18.sp,
        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
    )
}

@Composable
private fun OrderRow(order: Order, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = order.orderNumber.ifBlank { "Order" },
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp, lineHeight = 25.5.sp,
                color = OrderDark
            )
            Text(
                text = orderStatusLabel(order.status),
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp, lineHeight = 19.5.sp,
                color = statusColor(order.status)
            )
        }
        if (order.summary.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = order.summary,
                fontSize = 14.sp, lineHeight = 21.sp,
                color = Color(0xFF212121),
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
                fontSize = 13.sp, lineHeight = 19.5.sp,
                color = Color(0xFF6B7280)
            )
            Text(
                text = "Rs ${formatPrice(order.total)}",
                fontSize = 14.sp, lineHeight = 21.sp,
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
    onCancel: (String) -> Unit,
    onSubmitPayment: (String) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val invoiceUrl = rememberSignedStorageUrl(order.invoiceUrl)
    val biltyUrl = rememberSignedStorageUrl(order.biltyUrl)
    val completing = action.completing
    val actionError = action.actionError
    val orderItems = action.orderItems
    val payment = action.payment
    val paying = action.paying
    val cancelling = action.cancelling
    var paymentReference by remember(order.id) { mutableStateOf("") }
    var showCancelDialog by remember(order.id) { mutableStateOf(false) }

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
                fontSize = 20.sp, lineHeight = 30.sp,
                color = OrderDark
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${formatOrderDate(order.orderedAt)}  •  Rs ${formatPrice(order.total)}",
                fontSize = 13.sp, lineHeight = 19.5.sp,
                color = Color(0xFF6B7280)
            )

            Spacer(Modifier.height(16.dp))
            Text("Progress", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.5.sp, color = OrderDark)
            Spacer(Modifier.height(8.dp))
            OrderProgress(order.status, order.cancelReason)

            if (order.status == PAYMENT_PENDING_STATUS && payment?.status != "PAID" && payment?.status != "REFUNDED") {
                Spacer(Modifier.height(16.dp))
                PaymentQrSection()
            }

            if (order.status == PAYMENT_PENDING_STATUS || payment != null) {
                Spacer(Modifier.height(16.dp))
                Text("Payment", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.5.sp, color = OrderDark)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Payment: ${paymentStatusLabel(payment?.status.orEmpty())}" +
                        if (payment != null && payment.amount > 0) " · Rs ${formatPrice(payment.amount)}" else "",
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = paymentStatusColor(payment?.status.orEmpty())
                )
                if (payment?.status == "FAILED") {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "The shop could not confirm this payment. Check the details and try again.",
                        fontSize = 12.sp, lineHeight = 18.sp,
                        color = Color(0xFFB91C1C)
                    )
                }
                when (payment?.status) {
                    null, "FAILED" -> if (order.status == PAYMENT_PENDING_STATUS) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = paymentReference,
                            onValueChange = { if (it.length <= 100) paymentReference = it },
                            label = { Text("Bank transaction code (optional)") },
                            singleLine = true,
                            enabled = !action.isBusy,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { onSubmitPayment(paymentReference) },
                            enabled = !action.isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = OrderAccent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (paying) "Submitting…" else "I Have Paid", color = Color.White)
                        }
                    }
                    "PENDING" -> Text(
                        "Your payment is being checked by the shop.",
                        fontSize = 13.sp, lineHeight = 19.5.sp,
                        color = OrderMuted
                    )
                    "PAID" -> Text(
                        "Payment received. Thank you.",
                        fontSize = 13.sp, lineHeight = 19.5.sp,
                        color = Color(0xFF2E7D32)
                    )
                    "REFUND_PENDING" -> Text(
                        "A refund is in progress.",
                        fontSize = 13.sp, lineHeight = 19.5.sp,
                        color = OrderMuted
                    )
                    "REFUNDED" -> Text(
                        "Your payment was refunded.",
                        fontSize = 13.sp, lineHeight = 19.5.sp,
                        color = Color(0xFF2E7D32)
                    )
                }
            }

            if (orderItems.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("Items", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.5.sp, color = OrderDark)
                Spacer(Modifier.height(8.dp))
                orderItems.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${item.quantity} × ${item.productName}",
                            fontSize = 13.sp, lineHeight = 19.5.sp,
                            color = OrderDark,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "Rs ${formatPrice(item.lineTotal)}",
                            fontSize = 13.sp, lineHeight = 19.5.sp,
                            color = OrderMuted
                        )
                    }
                }
            }

            if (order.deliveryAddress.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                Text("Delivery", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.5.sp, color = OrderDark)
                Spacer(Modifier.height(4.dp))
                Text(order.deliveryAddress, fontSize = 13.sp, lineHeight = 19.5.sp, color = OrderDark)
            }

            Spacer(Modifier.height(16.dp))
            Text("Invoice", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.5.sp, color = OrderDark)
            Spacer(Modifier.height(8.dp))

            if (order.invoiceUrl.isBlank()) {
                Text("The invoice has not been uploaded yet.", fontSize = 14.sp, lineHeight = 21.sp, color = OrderMuted)
            } else {
                AsyncImage(
                    model = invoiceUrl,
                    contentDescription = "Invoice ${order.orderNumber}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { uriHandler.openUri(invoiceUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download Invoice", color = OrderAccent)
                }
            }

            if (order.biltyUrl.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                Text("Bilty", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.5.sp, color = OrderDark)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Transport company's bill for this delivery.",
                    fontSize = 12.sp, lineHeight = 18.sp,
                    color = OrderMuted
                )
                Spacer(Modifier.height(8.dp))
                AsyncImage(
                    model = biltyUrl,
                    contentDescription = "Bilty ${order.orderNumber}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { uriHandler.openUri(biltyUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download Bilty", color = OrderAccent)
                }
            }

            actionError?.let { error ->
                Spacer(Modifier.height(8.dp))
                Text(error, color = Color(0xFFB91C1C), fontSize = 13.sp, lineHeight = 19.5.sp)
            }

            if (order.status == "DELIVERED") {
                Spacer(Modifier.height(16.dp))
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

            // Cancelling is allowed only before the order leaves the shop.
            if (canCancelOrder(order.status)) {
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = { showCancelDialog = true },
                    enabled = !action.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (cancelling) "Cancelling…" else "Cancel Order",
                        color = Color(0xFFB91C1C)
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

    if (showCancelDialog) {
        CancelOrderDialog(
            isLoading = cancelling,
            onDismiss = { if (!cancelling) showCancelDialog = false },
            onConfirm = { reason ->
                showCancelDialog = false
                onCancel(reason)
            },
        )
    }
}

/** Asks the customer why the order is cancelled before it is sent. */
@Composable
private fun CancelOrderDialog(
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    val canSend = reason.trim().length >= 3

    Dialog(onDismissRequest = { if (!isLoading) onDismiss() }) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Color.White, RoundedCornerShape(10.dp))
                .padding(16.dp)
        ) {
            Text(
                "Cancel this order?",
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp, lineHeight = 27.sp,
                color = OrderDark
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Tell the shop why you want to cancel. Reserving this order is undone and the stock goes back.",
                fontSize = 13.sp, lineHeight = 19.5.sp,
                color = OrderMuted
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = reason,
                onValueChange = { if (it.length <= 200) reason = it },
                label = { Text("Reason") },
                placeholder = { Text("For example: I ordered the wrong product.") },
                minLines = 3,
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "At least 3 characters.",
                fontSize = 12.sp, lineHeight = 18.sp,
                color = OrderMuted
            )
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Keep Order", color = OrderAccent)
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { onConfirm(reason) },
                enabled = canSend && !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isLoading) "Cancelling…" else "Cancel Order", color = Color.White)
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
    onVerifyPayment: () -> Unit,
    onFailPayment: () -> Unit,
    onRefundPayment: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val invoiceUrl = rememberSignedStorageUrl(order.invoiceUrl)
    val biltyUrl = rememberSignedStorageUrl(order.biltyUrl)
    val savingStatus = action.savingStatus
    val uploading = action.uploading
    val uploadingBilty = action.uploadingBilty
    val actionError = action.actionError
    val payment = action.payment
    val updatingPayment = action.updatingPayment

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
                fontSize = 20.sp, lineHeight = 30.sp,
                color = OrderDark
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${formatOrderDate(order.orderedAt)}  •  Rs ${formatPrice(order.total)}",
                fontSize = 13.sp, lineHeight = 19.5.sp,
                color = Color(0xFF6B7280)
            )
            if (order.summary.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(text = order.summary, fontSize = 14.sp, lineHeight = 21.sp, color = OrderDark)
            }
            if (order.deliveryAddress.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text("Delivery: ${order.deliveryAddress}", fontSize = 13.sp, lineHeight = 19.5.sp, color = OrderMuted)
            }

            Spacer(Modifier.height(16.dp))
            Text("Status", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.5.sp, color = OrderDark)
            Spacer(Modifier.height(8.dp))
            OrderProgress(order.status, order.cancelReason)
            Spacer(Modifier.height(12.dp))

            if (order.status == PAYMENT_PENDING_STATUS) {
                PaymentQrSection()
                Spacer(Modifier.height(12.dp))
            }

            if (payment != null) {
                Text("Payment", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.5.sp, color = OrderDark)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Payment: ${paymentStatusLabel(payment.status)}" +
                        if (payment.amount > 0) " · Rs ${formatPrice(payment.amount)}" else "",
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = paymentStatusColor(payment.status)
                )
                if (payment.reference.isNotBlank()) {
                    Text("Reference: ${payment.reference}", fontSize = 12.sp, lineHeight = 18.sp, color = OrderMuted)
                }
                if (payment.status == "FAILED" && payment.failureReason.isNotBlank()) {
                    Text(payment.failureReason, fontSize = 12.sp, lineHeight = 18.sp, color = Color(0xFFB91C1C))
                }
                Spacer(Modifier.height(8.dp))
                when (payment.status) {
                    "PENDING", "FAILED" -> {
                        Button(
                            onClick = onVerifyPayment,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = OrderAccent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (updatingPayment) "Saving…" else "Confirm Payment Received",
                                color = Color.White
                            )
                        }
                        if (payment.status == "PENDING") {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onFailPayment,
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Payment Not Received", color = OrderAccent)
                            }
                        }
                    }
                    "PAID" -> OutlinedButton(
                        onClick = onRefundPayment,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (updatingPayment) "Saving…" else "Refund Payment",
                            color = OrderAccent
                        )
                    }
                    "REFUND_PENDING" -> OutlinedButton(
                        onClick = onRefundPayment,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Complete Refund", color = OrderAccent)
                    }
                    else -> Text("Payment refunded.", fontSize = 13.sp, lineHeight = 19.5.sp, color = Color(0xFF2E7D32))
                }
                Spacer(Modifier.height(12.dp))
            } else if (order.status == PAYMENT_PENDING_STATUS) {
                Text(
                    "Waiting for the customer to submit payment.",
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    color = OrderMuted
                )
                Spacer(Modifier.height(12.dp))
            }

            when {
                order.status == CANCELLED_ORDER_STATUS -> Text(
                    "Cancelled by the customer." +
                        if (order.cancelReason.isNotBlank()) " Reason: ${order.cancelReason}" else "",
                    color = Color(0xFFB91C1C),
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    fontWeight = FontWeight.SemiBold
                )

                order.status == "REFUNDED" -> Text(
                    "This order was refunded. Payment and stock are closed.",
                    color = Color(0xFFB91C1C),
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    fontWeight = FontWeight.SemiBold
                )

                order.status == "COMPLETED" -> Text(
                    "This order is completed.",
                    color = Color(0xFF2E7D32),
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    fontWeight = FontWeight.SemiBold
                )

                order.status == "DELIVERED" -> Text(
                    "Delivered. Waiting for the customer to confirm.",
                    color = Color(0xFFD71935),
                    fontSize = 13.sp, lineHeight = 19.5.sp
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
            Text("Invoice", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.5.sp, color = OrderDark)
            Spacer(Modifier.height(8.dp))

            if (order.invoiceUrl.isBlank()) {
                Text("No invoice attached.", fontSize = 14.sp, lineHeight = 21.sp, color = OrderMuted)
            } else {
                AsyncImage(
                    model = invoiceUrl,
                    contentDescription = "Invoice ${order.orderNumber}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { uriHandler.openUri(invoiceUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download Invoice", color = OrderAccent)
                }
                Spacer(Modifier.height(8.dp))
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
            Text("Bilty", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.5.sp, color = OrderDark)
            Spacer(Modifier.height(4.dp))
            Text(
                "Transport company's bill, kept for deliveries outside the valley.",
                fontSize = 12.sp, lineHeight = 18.sp,
                color = OrderMuted
            )
            Spacer(Modifier.height(8.dp))

            if (order.biltyUrl.isBlank()) {
                Text("No bilty attached.", fontSize = 14.sp, lineHeight = 21.sp, color = OrderMuted)
            } else {
                AsyncImage(
                    model = biltyUrl,
                    contentDescription = "Bilty ${order.orderNumber}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { uriHandler.openUri(biltyUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download Bilty", color = OrderAccent)
                }
                Spacer(Modifier.height(8.dp))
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
                Text(error, color = Color(0xFFB91C1C), fontSize = 13.sp, lineHeight = 19.5.sp)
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
    "CANCELLED" -> Color(0xFFB91C1C)
    "COMPLETED" -> Color(0xFF2E7D32)
    "DELIVERED" -> Color(0xFFD71935)
    "ON_DELIVERY_ROUTE" -> Color(0xFFD71935)
    "PACKING" -> Color(0xFFB45309)
    "PAYMENT_PENDING" -> Color(0xFFB45309)
    "ORDER_RECEIVED" -> Color(0xFFD71935)
    "REFUNDED" -> Color(0xFFB91C1C)
    else -> Color(0xFF6B7280)
}

private fun paymentStatusColor(status: String): Color = when (status) {
    "PAID" -> Color(0xFF2E7D32)
    "PENDING" -> Color(0xFFB45309)
    "FAILED", "REFUNDED" -> Color(0xFFB91C1C)
    "REFUND_PENDING" -> Color(0xFFD71935)
    else -> OrderMuted
}
