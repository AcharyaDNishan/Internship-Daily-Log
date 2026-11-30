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
import com.nishan.shubhampowerconnect.model.User
import com.nishan.shubhampowerconnect.viewmodel.OrderViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderHistoryScreen(
    orderViewModel: OrderViewModel,
    currentUser: User,
    onBackClicked: () -> Unit
) {
    val orders by orderViewModel.customerOrders.collectAsState()

    LaunchedEffect(currentUser.uid) {
        orderViewModel.loadCustomerOrders(currentUser.uid)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Orders & Delivery Tracking") },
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
                .padding(16.dp)
        ) {
            if (orders.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No past orders found.")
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
                                Text("Order #${order.orderId}", style = MaterialTheme.typography.titleMedium)
                                Text("Status: ${order.orderStatus.name}", color = MaterialTheme.colorScheme.primary)
                                Text("Total Amount: Rs. ${order.totalAmount}")
                                Text("Delivery Address: ${order.deliveryLocationAddress}")

                                if (order.orderStatus == OrderStatus.DELIVERED || order.orderStatus == OrderStatus.ON_DELIVERY_ROUTE) {
                                    Button(
                                        onClick = {
                                            orderViewModel.confirmDelivery(order.orderId) {}
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Confirm Delivery")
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
