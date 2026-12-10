package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The order statuses understood by the `orders` table. */
val ORDER_STATUSES = listOf(
    "Processing Payment",
    "Received",
    "Item Not in Stock",
    "Packing",
    "Ready for Delivery",
    "On Route",
    "Complete",
)

const val COMPLETE_ORDER_STATUS = "Complete"

/** Nepal is UTC+5:45; order days are filtered in local time. */
const val ORDER_TIMEZONE_OFFSET_MS = 20_700_000L
const val DAY_MILLIS = 86_400_000L

/** One customer order, read through `list_my_orders` or `list_orders_for_admin`. */
@Serializable
data class Order(
    val id: String,
    @SerialName("order_number") val orderNumber: String = "",
    val status: String = ORDER_STATUSES.first(),
    val total: Double = 0.0,
    val summary: String = "",
    @SerialName("invoice_url") val invoiceUrl: String = "",
    @SerialName("bilty_url") val biltyUrl: String = "",
    @SerialName("ordered_at") val orderedAt: Long = 0L,
    @SerialName("completed_at") val completedAt: Long? = null,
    /** Only filled in by the admin list; blank for a customer's own orders. */
    @SerialName("customer_name") val customerName: String = "",
    @SerialName("customer_phone") val customerPhone: String = "",
)

@Serializable
private data class MyOrdersParams(
    @SerialName("p_user_id") val userId: String,
)

@Serializable
private data class OrdersForDayParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_from") val from: Long,
    @SerialName("p_to") val to: Long,
)

@Serializable
private data class AllOrdersParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_search") val search: String = "",
)

@Serializable
private data class UpdateStatusParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_order_id") val orderId: String,
    @SerialName("p_status") val status: String,
)

@Serializable
private data class SetInvoiceParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_order_id") val orderId: String,
    @SerialName("p_invoice_url") val invoiceUrl: String,
)

@Serializable
private data class SetBiltyParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_order_id") val orderId: String,
    @SerialName("p_bilty_url") val biltyUrl: String,
)

/** Returns [uid]'s own orders, newest first. */
suspend fun loadMyOrders(uid: String): List<Order> =
    try {
        supabase.postgrest
            .rpc("list_my_orders", MyOrdersParams(userId = uid))
            .decodeList<Order>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load your orders."))
    }

/** Returns the unfinished orders placed between [fromMillis] and [toMillis]. */
suspend fun loadOrdersForDay(adminUid: String, fromMillis: Long, toMillis: Long): List<Order> =
    try {
        supabase.postgrest
            .rpc("list_orders_for_admin", OrdersForDayParams(adminUid, fromMillis, toMillis))
            .decodeList<Order>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load orders for this day."))
    }

/** Returns every order for the admin order history, filtered by [search] when it is not blank. */
suspend fun loadAllOrdersForAdmin(adminUid: String, search: String = ""): List<Order> =
    try {
        supabase.postgrest
            .rpc("list_all_orders_for_admin", AllOrdersParams(adminUid, search))
            .decodeList<Order>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load the order history."))
    }

suspend fun updateOrderStatus(adminUid: String, orderId: String, status: String) {
    try {
        supabase.postgrest.rpc("update_order_status", UpdateStatusParams(adminUid, orderId, status))
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not update the order status."))
    }
}

suspend fun setOrderInvoice(adminUid: String, orderId: String, invoiceUrl: String) {
    try {
        supabase.postgrest.rpc("set_order_invoice", SetInvoiceParams(adminUid, orderId, invoiceUrl))
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not attach the invoice."))
    }
}

/** Attaches the transport company's bill (bilty) to an out-of-valley order. */
suspend fun setOrderBilty(adminUid: String, orderId: String, biltyUrl: String) {
    try {
        supabase.postgrest.rpc("set_order_bilty", SetBiltyParams(adminUid, orderId, biltyUrl))
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not attach the bilty."))
    }
}

/** Uploads invoice and bilty images for [orderId] into the public `invoices` bucket. */
class SupabaseOrderInvoiceUploader {
    suspend fun uploadOrderInvoice(orderId: String, imageBytes: ByteArray): String =
        upload(orderId, "invoice", imageBytes)

    suspend fun uploadOrderBilty(orderId: String, imageBytes: ByteArray): String =
        upload(orderId, "bilty", imageBytes)

    private suspend fun upload(orderId: String, kind: String, imageBytes: ByteArray): String {
        val path = "orders/${orderId}_${kind}_${getCurrentTimeMillis()}.jpg"
        val bucket = supabase.storage.from(INVOICE_IMAGE_BUCKET)
        bucket.upload(path, imageBytes) {
            upsert = true
            contentType = ContentType.Image.JPEG
        }
        return bucket.publicUrl(path)
    }
}

/** Start of the local (Nepal) day that contains [millis]. */
fun orderDayStart(millis: Long): Long =
    (millis + ORDER_TIMEZONE_OFFSET_MS).floorDiv(DAY_MILLIS) * DAY_MILLIS - ORDER_TIMEZONE_OFFSET_MS

/** Formats an epoch-millisecond order timestamp as a local "dd MMM yyyy" date. */
fun formatOrderDate(epochMillis: Long): String {
    if (epochMillis <= 0L) return "Date unavailable"
    return formatInvoiceDate(epochMillis + ORDER_TIMEZONE_OFFSET_MS)
}
