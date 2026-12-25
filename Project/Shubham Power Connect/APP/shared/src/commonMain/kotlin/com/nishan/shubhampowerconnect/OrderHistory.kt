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
import kotlinx.coroutines.delay

private val HistoryAccent = Color(0xFFD71935)
private val HistoryDark = Color(0xFF212121)
private val HistoryMuted = Color(0xFF6B7280)

/**
 * Order history. Customers see only their own orders; admins see every order
 * and can search by order number, summary, customer name or phone number.
 * Tapping an order opens its invoice and, when attached, its bilty.
 */
@Composable
fun OrderHistory(
    modifier: Modifier = Modifier,
    uid: String = "",
    isAdmin: Boolean = false,
    back: () -> Unit = {}
) {
    val viewModel: OrderHistoryViewModel =
        viewModel(key = "orderhistory-$uid-$isAdmin") { OrderHistoryViewModel(uid, isAdmin) }
    val state by viewModel.uiState.collectAsState()
    val orders = state.orders
    val isLoading = state.isLoading
    val errorMessage = state.errorMessage
    val search = state.search

    Column(
        modifier
            .padding(
                top = 24.dp,
                start = responsiveSidePadding(AppLayout.MaxListWidth, 12.dp),
                end = responsiveSidePadding(AppLayout.MaxListWidth, 12.dp),
            )
            .fillMaxSize()
    ) {
        Row() {
            Text(
                text = "Order History",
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
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = search,
                onValueChange = viewModel::onSearchChange,
                singleLine = true,
                placeholder = {
                    Text("Search order, customer or phone", fontSize = 14.sp, lineHeight = 21.sp, color = HistoryMuted)
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (search.isBlank()) {
                    "All orders · ${orders.size} loaded"
                } else {
                    "${orders.size} loaded result(s) for \"${search.trim()}\""
                },
                color = HistoryMuted,
                fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
            )
        }

        when {
            isLoading -> ListSkeleton(rows = 5)

            errorMessage != null -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = errorMessage.orEmpty(),
                    color = HistoryAccent,
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { viewModel.retry() },
                    colors = ButtonDefaults.buttonColors(containerColor = HistoryAccent)
                ) {
                    Text("Retry", color = Color.White)
                }
            }

            orders.isEmpty() -> Box(
                Modifier.padding(12.dp).fillMaxWidth()
            ) {
                Text(
                    when {
                        !isAdmin -> "No Orders Yet"
                        search.isNotBlank() -> "No orders match your search."
                        else -> "No customer orders yet."
                    },
                    color = HistoryMuted,
                    fontSize = 15.sp, lineHeight = 22.5.sp
                )
            }

            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 12.dp)
            ) {
                items(orders, key = { it.id }) { order ->
                    OrderHistoryRow(
                        order = order,
                        showCustomer = isAdmin,
                        onClick = { viewModel.selectOrder(order) }
                    )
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

    state.selectedOrder?.let { order ->
        OrderHistoryDialog(
            order = order,
            showCustomer = isAdmin,
            onDismiss = { viewModel.selectOrder(null) }
        )
    }
}

/** Footer button shared by paged lists: loads the next page or shows its error. */
@Composable
internal fun LoadMoreFooter(
    isLoading: Boolean,
    errorMessage: String?,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = HistoryAccent,
                fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        if (isLoading) {
            CircularProgressIndicator(
                color = HistoryAccent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp),
            )
        } else {
            OutlinedButton(onClick = onLoadMore) {
                Text("Load more", color = HistoryAccent)
            }
        }
    }
}

@Composable
private fun OrderHistoryRow(
    order: Order,
    showCustomer: Boolean,
    onClick: () -> Unit
) {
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
                color = HistoryDark
            )
            Text(
                text = orderStatusLabel(order.status),
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp, lineHeight = 19.5.sp,
                color = historyStatusColor(order.status)
            )
        }
        if (showCustomer) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = buildString {
                    append(
                        order.customerName.ifBlank {
                            order.customerPhone.ifBlank { "Customer" }
                        }
                    )
                    if (order.customerName.isNotBlank() && order.customerPhone.isNotBlank()) {
                        append("  •  ")
                        append(order.customerPhone)
                    }
                },
                fontSize = 14.sp, lineHeight = 21.sp,
                color = HistoryDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
                color = HistoryDark
            )
        }
    }
}

@Composable
private fun OrderHistoryDialog(order: Order, showCustomer: Boolean, onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val dialer = rememberPhoneDialer()
    val invoiceUrl = rememberSignedStorageUrl(order.invoiceUrl)
    val biltyUrl = rememberSignedStorageUrl(order.biltyUrl)
    var previewUrl by remember { mutableStateOf<String?>(null) }
    var previewLabel by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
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
                color = HistoryDark
            )
            if (showCustomer && order.customerName.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(order.customerName, fontSize = 14.sp, lineHeight = 21.sp, color = HistoryDark)
            }
            if (order.customerPhone.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = order.customerPhone,
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    color = HistoryAccent,
                    modifier = Modifier.clickable { dialer(order.customerPhone) },
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Status: ${orderStatusLabel(order.status)}",
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp, lineHeight = 22.5.sp,
                color = historyStatusColor(order.status)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${formatOrderDate(order.orderedAt)}  •  Rs ${formatPrice(order.total)}",
                fontSize = 13.sp, lineHeight = 19.5.sp,
                color = Color(0xFF6B7280)
            )
            if (order.summary.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(text = order.summary, fontSize = 14.sp, lineHeight = 21.sp, color = HistoryDark)
            }

            if (order.status == PAYMENT_PENDING_STATUS) {
                Spacer(Modifier.height(16.dp))
                PaymentQrSection()
            }

            Spacer(Modifier.height(16.dp))
            Text("Invoice", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.5.sp, color = HistoryDark)
            Spacer(Modifier.height(8.dp))

            if (order.invoiceUrl.isBlank()) {
                Text("The invoice has not been uploaded yet.", fontSize = 14.sp, lineHeight = 21.sp, color = HistoryMuted)
            } else {
                AsyncImage(
                    model = invoiceUrl,
                    contentDescription = "Invoice ${order.orderNumber}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .clickable {
                            previewUrl = invoiceUrl
                            previewLabel = "Invoice ${order.orderNumber}"
                        }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Tap the invoice to preview it.",
                    fontSize = 12.sp, lineHeight = 18.sp,
                    color = HistoryMuted,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { uriHandler.openUri(invoiceUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download Invoice", color = HistoryAccent)
                }
            }

            if (order.biltyUrl.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                Text("Bilty", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.5.sp, color = HistoryDark)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Transport company's bill for this delivery.",
                    fontSize = 12.sp, lineHeight = 18.sp,
                    color = HistoryMuted
                )
                Spacer(Modifier.height(8.dp))
                AsyncImage(
                    model = biltyUrl,
                    contentDescription = "Bilty ${order.orderNumber}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .clickable {
                            previewUrl = biltyUrl
                            previewLabel = "Bilty ${order.orderNumber}"
                        }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Tap the bilty to preview it.",
                    fontSize = 12.sp, lineHeight = 18.sp,
                    color = HistoryMuted,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { uriHandler.openUri(biltyUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download Bilty", color = HistoryAccent)
                }
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = HistoryAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Close", color = Color.White)
            }
        }
    }

    previewUrl?.let { url ->
        ImagePreviewDialog(
            imageUrl = url,
            contentDescription = previewLabel,
            onDismiss = { previewUrl = null },
        )
    }
}

private fun historyStatusColor(status: String): Color = when (status) {
    "COMPLETED" -> Color(0xFF2E7D32)
    "DELIVERED" -> Color(0xFFD71935)
    "ON_DELIVERY_ROUTE" -> Color(0xFFD71935)
    "PACKING" -> Color(0xFFB45309)
    "PAYMENT_PENDING" -> Color(0xFFB45309)
    "ORDER_RECEIVED" -> Color(0xFFD71935)
    "REFUNDED" -> Color(0xFFB91C1C)
    else -> Color(0xFF6B7280)
}

private val MONTHS = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

/** Formats epoch milliseconds as "dd MMM yyyy" without a date library. */
internal fun formatInvoiceDate(epochMillis: Long): String {
    if (epochMillis <= 0L) return "Date unavailable"
    val days = epochMillis / 86_400_000L
    var z = days + 719468
    val era = (if (z >= 0) z else z - 146096) / 146097
    val dayOfEra = z - era * 146097
    val yearOfEra = (dayOfEra - dayOfEra / 1460 + dayOfEra / 36524 - dayOfEra / 146096) / 365
    val year = yearOfEra + era * 400
    val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
    val monthPrime = (5 * dayOfYear + 2) / 153
    val day = dayOfYear - (153 * monthPrime + 2) / 5 + 1
    val month = if (monthPrime < 10) monthPrime + 3 else monthPrime - 9
    val calendarYear = if (month <= 2) year + 1 else year
    return "$day ${MONTHS[month.toInt() - 1]} $calendarYear"
}
