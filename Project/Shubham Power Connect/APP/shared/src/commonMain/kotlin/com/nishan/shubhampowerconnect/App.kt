package com.nishan.shubhampowerconnect

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import com.nishan.shubhampowerconnect.model.AppRole
import com.nishan.shubhampowerconnect.ui.AdminDashboardScreen
import com.nishan.shubhampowerconnect.ui.AuthScreen
import com.nishan.shubhampowerconnect.ui.CartCheckoutScreen
import com.nishan.shubhampowerconnect.ui.CatalogScreen
import com.nishan.shubhampowerconnect.ui.OrderHistoryScreen
import com.nishan.shubhampowerconnect.viewmodel.AuthUiState
import com.nishan.shubhampowerconnect.viewmodel.AuthViewModel
import com.nishan.shubhampowerconnect.viewmodel.OrderViewModel
import com.nishan.shubhampowerconnect.viewmodel.ProductViewModel

enum class AppScreen {
    AUTH,
    CATALOG,
    CART,
    ORDERS,
    ADMIN
}

@Composable
fun App(
    authViewModel: AuthViewModel? = null,
    productViewModel: ProductViewModel? = null,
    orderViewModel: OrderViewModel? = null,
    onSendOtpRequested: ((String) -> Unit)? = null
) {
    MaterialTheme {
        var currentScreen by remember { mutableStateOf(AppScreen.AUTH) }
        val authState = authViewModel?.uiState?.collectAsState()?.value

        val currentUser = (authState as? AuthUiState.Authenticated)?.user

        LaunchedEffect(authState) {
            if (authState is AuthUiState.Authenticated) {
                currentScreen = if (authState.user.role == AppRole.ADMIN || authState.user.role == AppRole.SUPERADMIN) {
                    AppScreen.ADMIN
                } else {
                    AppScreen.CATALOG
                }
            } else if (authState is AuthUiState.Idle || authState is AuthUiState.Error) {
                currentScreen = AppScreen.AUTH
            }
        }

        when (currentScreen) {
            AppScreen.AUTH -> {
                if (authViewModel != null) {
                    AuthScreen(
                        authViewModel = authViewModel,
                        onSendOtpRequested = { phone -> onSendOtpRequested?.invoke(phone) },
                        onAuthSuccess = { currentScreen = AppScreen.CATALOG }
                    )
                }
            }
            AppScreen.CATALOG -> {
                if (productViewModel != null && orderViewModel != null) {
                    CatalogScreen(
                        productViewModel = productViewModel,
                        onAddToCart = { product, liters ->
                            orderViewModel.addToCart(product, liters)
                        },
                        onViewCartClicked = { currentScreen = AppScreen.CART }
                    )
                }
            }
            AppScreen.CART -> {
                if (orderViewModel != null && currentUser != null) {
                    CartCheckoutScreen(
                        orderViewModel = orderViewModel,
                        currentUser = currentUser,
                        onBackClicked = { currentScreen = AppScreen.CATALOG },
                        onOrderPlaced = { currentScreen = AppScreen.ORDERS }
                    )
                }
            }
            AppScreen.ORDERS -> {
                if (orderViewModel != null && currentUser != null) {
                    OrderHistoryScreen(
                        orderViewModel = orderViewModel,
                        currentUser = currentUser,
                        onBackClicked = { currentScreen = AppScreen.CATALOG }
                    )
                }
            }
            AppScreen.ADMIN -> {
                if (orderViewModel != null) {
                    AdminDashboardScreen(
                        orderViewModel = orderViewModel,
                        onBackClicked = { currentScreen = AppScreen.CATALOG }
                    )
                }
            }
        }
    }
}
