package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Live business numbers shown on the admin dashboard. */
@Serializable
data class AdminAnalytics(
    @SerialName("total_users") val totalUsers: Long = 0,
    @SerialName("total_customers") val totalCustomers: Long = 0,
    @SerialName("total_admins") val totalAdmins: Long = 0,
    @SerialName("new_users_30d") val newUsers30d: Long = 0,
    @SerialName("total_orders") val totalOrders: Long = 0,
    @SerialName("open_orders") val openOrders: Long = 0,
    @SerialName("completed_orders") val completedOrders: Long = 0,
    @SerialName("refunded_orders") val refundedOrders: Long = 0,
    @SerialName("orders_30d") val orders30d: Long = 0,
    @SerialName("order_value_total") val orderValueTotal: Double = 0.0,
    @SerialName("paid_revenue") val paidRevenue: Double = 0.0,
    @SerialName("refunded_amount") val refundedAmount: Double = 0.0,
    @SerialName("pending_payments") val pendingPayments: Long = 0,
    @SerialName("failed_payments") val failedPayments: Long = 0,
    @SerialName("low_stock_products") val lowStockProducts: Long = 0,
    @SerialName("out_of_stock_products") val outOfStockProducts: Long = 0,
    @SerialName("generated_at") val generatedAt: Long = 0,
)

@Serializable
private data class AdminAnalyticsParams(
    @SerialName("p_admin_id") val adminId: String,
)

/** Reads the admin dashboard numbers. Admin accounts only. */
suspend fun loadAdminAnalytics(adminUid: String): AdminAnalytics? =
    try {
        supabase.postgrest
            .rpc("admin_analytics", AdminAnalyticsParams(adminUid))
            .decodeList<AdminAnalytics>()
            .firstOrNull()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load analytics."))
    }

/** Repository for the admin dashboard numbers. */
object AnalyticsRepository {
    suspend fun load(adminUid: String): AppResult<AdminAnalytics> =
        appResultOf("Could not load analytics.") {
            loadAdminAnalytics(adminUid)
                ?: throw IllegalStateException("No analytics returned.")
        }
}
