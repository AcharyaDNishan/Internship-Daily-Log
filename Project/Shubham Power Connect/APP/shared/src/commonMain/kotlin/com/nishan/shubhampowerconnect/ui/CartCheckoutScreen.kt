package com.nishan.shubhampowerconnect.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nishan.shubhampowerconnect.model.User
import com.nishan.shubhampowerconnect.viewmodel.OrderViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartCheckoutScreen(
    orderViewModel: OrderViewModel,
    currentUser: User,
    onBackClicked: () -> Unit,
    onOrderPlaced: () -> Unit
) {
    val checkoutState by orderViewModel.checkoutState.collectAsState()

    LaunchedEffect(Unit) {
        orderViewModel.calculateDelivery(5.0)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shopping Cart & Checkout") },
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
            if (checkoutState.cartItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Your cart is empty.")
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(checkoutState.cartItems) { item ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(item.productName, style = MaterialTheme.typography.titleMedium)
                                    Text("${item.selectedVariantLiters} Ltr x ${item.quantity}")
                                    Text("Rs. ${item.unitPrice * item.quantity} (VAT Incl.)")
                                }
                                TextButton(onClick = {
                                    orderViewModel.removeFromCart(item.productId, item.selectedVariantLiters)
                                }) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Subtotal (VAT Inclusive): Rs. ${checkoutState.subtotal}")
                        Text("Delivery Charge (${checkoutState.deliveryDistanceKm} km @ Rs. ${checkoutState.deliveryRatePerKm}/km): Rs. ${checkoutState.deliveryFee}")
                        HorizontalDivider()
                        Text(
                            text = "Total Payable: Rs. ${checkoutState.totalAmount}",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                }

                Button(
                    onClick = {
                        orderViewModel.placeOrder(currentUser) { success ->
                            if (success) onOrderPlaced()
                        }
                    },
                    enabled = !checkoutState.isSubmitting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (checkoutState.isSubmitting) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    } else {
                        Text("Confirm & Submit Order")
                    }
                }
            }
        }
    }
}
