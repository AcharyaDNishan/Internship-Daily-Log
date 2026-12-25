package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Admin dashboard with live counts for users, orders, payments and stock. */
@Composable
fun AdminAnalyticsScreen(
    modifier: Modifier = Modifier,
    adminUid: String = "",
    back: () -> Unit = {}
) {
    var analytics by remember { mutableStateOf<AdminAnalytics?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(reloadKey, adminUid) {
        isLoading = true
        errorMessage = null
        when (val result = AnalyticsRepository.load(adminUid)) {
            is AppResult.Success -> analytics = result.value
            is AppResult.Failure -> errorMessage = result.error.message
        }
        isLoading = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF93051B),
                        Color(0xFFC41036),
                        Color(0xFFC62A4E)
                    )
                )
            )
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxProfileWidth, 20.dp), vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Analytics",
            fontSize = 32.sp, lineHeight = 48.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Live shop numbers",
                fontSize = 14.sp, lineHeight = 21.sp,
                color = Color.White
            )
            Spacer(Modifier.width(8.dp))
            InfoTooltip("Numbers are read from the live database. Tap Refresh to update.")
        }
        Spacer(Modifier.height(20.dp))

        when {
            isLoading -> {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.height(40.dp),
                    strokeWidth = 3.dp
                )
            }
            errorMessage != null -> {
                Text(
                    text = errorMessage.orEmpty(),
                    fontSize = 14.sp, lineHeight = 21.sp,
                    color = Color(0xFFFFD4D4),
                    textAlign = TextAlign.Center
                )
            }
            analytics != null -> {
                val stats = analytics!!
                AnalyticsSection(
                    title = "Users",
                    rows = listOf(
                        "Total users" to stats.totalUsers.toString(),
                        "Customers" to stats.totalCustomers.toString(),
                        "Admins" to stats.totalAdmins.toString(),
                        "New in last 30 days" to stats.newUsers30d.toString(),
                    )
                )
                Spacer(Modifier.height(16.dp))
                AnalyticsSection(
                    title = "Orders",
                    rows = listOf(
                        "Total orders" to stats.totalOrders.toString(),
                        "Open orders" to stats.openOrders.toString(),
                        "Completed orders" to stats.completedOrders.toString(),
                        "Refunded orders" to stats.refundedOrders.toString(),
                        "Orders in last 30 days" to stats.orders30d.toString(),
                        "Order value (NPR)" to formatPrice(stats.orderValueTotal),
                    )
                )
                Spacer(Modifier.height(16.dp))
                AnalyticsSection(
                    title = "Payments",
                    rows = listOf(
                        "Paid revenue (NPR)" to formatPrice(stats.paidRevenue),
                        "Refunded amount (NPR)" to formatPrice(stats.refundedAmount),
                        "Pending payments" to stats.pendingPayments.toString(),
                        "Failed payments" to stats.failedPayments.toString(),
                    )
                )
                Spacer(Modifier.height(16.dp))
                AnalyticsSection(
                    title = "Stock",
                    rows = listOf(
                        "Low stock products (1 to 5 left)" to stats.lowStockProducts.toString(),
                        "Out of stock products" to stats.outOfStockProducts.toString(),
                    )
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(
                onClick = { reloadKey++ },
                enabled = !isLoading,
                shape = RoundedCornerShape(0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC41036)),
                modifier = Modifier
                    .width(150.dp)
                    .height(50.dp)
                    .border(2.dp, Color.White, RoundedCornerShape(0.dp))
            ) {
                Text(
                    text = "Refresh",
                    fontSize = 16.sp, lineHeight = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
            Button(
                onClick = back,
                shape = RoundedCornerShape(0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC41036)),
                modifier = Modifier
                    .width(150.dp)
                    .height(50.dp)
                    .border(2.dp, Color.White, RoundedCornerShape(0.dp))
            ) {
                Text(
                    text = "Back",
                    fontSize = 16.sp, lineHeight = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun AnalyticsSection(title: String, rows: List<Pair<String, String>>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White, RoundedCornerShape(0.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = title,
            fontSize = 18.sp, lineHeight = 27.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        rows.forEach { (label, value) ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = label,
                    fontSize = 14.sp, lineHeight = 21.sp,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.CenterStart).padding(end = 84.dp)
                )
                Text(
                    text = value,
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    textAlign = TextAlign.End,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}
