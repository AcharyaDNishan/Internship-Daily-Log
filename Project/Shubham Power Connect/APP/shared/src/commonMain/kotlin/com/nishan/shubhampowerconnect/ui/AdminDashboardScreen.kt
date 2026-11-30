package com.nishan.shubhampowerconnect.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nishan.shubhampowerconnect.model.OrderStatus
import com.nishan.shubhampowerconnect.viewmodel.OrderViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    orderViewModel: OrderViewModel,
    onBackClicked: () -> Unit
) {
    val orders by orderViewModel.customerOrders.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Order & Inventory Management") },
                navigationIcon = {
                    TextButton(onClick = onBackClicked) {
                        Text("Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Recent Orders",
                style = MaterialTheme.typography.titleLarge
            )

            if (orders.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No orders to manage.")
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(orders) { order ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Order ID: ${order.orderId}", style = MaterialTheme.typography.titleMedium)
                                Text("Customer: ${order.customerName} (${order.customerPhone})")
                                Text("Address: ${order.deliveryLocationAddress}")
                                Text("Total: Rs. ${order.totalAmount}")
                                Text("Current Status: ${order.orderStatus.name}")

                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Update Status:", style = MaterialTheme.typography.labelLarge)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    OrderStatus.values().forEach { status ->
                                        if (status != order.orderStatus && status != OrderStatus.COMPLETED) {
                                            FilterChip(
                                                selected = false,
                                                onClick = {
                                                    orderViewModel.updateOrderStatus(order.orderId, status) {}
                                                },
                                                label = { Text(status.name.take(6), style = MaterialTheme.typography.bodySmall) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
