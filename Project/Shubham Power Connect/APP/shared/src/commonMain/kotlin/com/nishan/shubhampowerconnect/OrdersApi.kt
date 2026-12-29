package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The only path an order takes. Admins move it up to DELIVERED; only the
 * customer can apply COMPLETED, through [completeOrder].
 */
val ORDER_STATUSES = listOf(
    "INQUIRY",
    "QUOTED",
    "ORDER_RECEIVED",
    "PAYMENT_PENDING",
    "PACKING",
    "ON_DELIVERY_ROUTE",
    "DELIVERED",
    "COMPLETED",
)

const val COMPLETED_ORDER_STATUS = "COMPLETED"
const val PAYMENT_PENDING_STATUS = "PAYMENT_PENDING"
const val CANCELLED_ORDER_STATUS = "CANCELLED"
const val INQUIRY_ORDER_STATUS = "INQUIRY"
const val QUOTED_ORDER_STATUS = "QUOTED"

/**
 * True while a customer may still cancel the order: before dispatch. A paid
 * order must be refunded by the shop instead.
 */
fun canCancelOrder(status: String): Boolean = status in setOf(
    INQUIRY_ORDER_STATUS,
    QUOTED_ORDER_STATUS,
    "ORDER_RECEIVED",
    "PAYMENT_PENDING",
    "PACKING",
)

/** The single forward step an admin may apply, or null when only the customer can act. */
fun nextAdminOrderStatus(status: String): String? = when (status) {
    "ORDER_RECEIVED" -> "PACKING"
    "PAYMENT_PENDING" -> "PACKING"
    "PACKING" -> "ON_DELIVERY_ROUTE"
    "ON_DELIVERY_ROUTE" -> "DELIVERED"
    else -> null
}

/**
 * True while an admin may still ask for payment. The database rejects the
 * request once the order is delivered or completed.
 */
fun canRequestPayment(status: String): Boolean = status in setOf(
    "ORDER_RECEIVED",
    "PACKING",
    "ON_DELIVERY_ROUTE",
)

/** Human-readable label for a status code. */
fun orderStatusLabel(status: String): String = when (status) {
    INQUIRY_ORDER_STATUS -> "Inquiry"
    QUOTED_ORDER_STATUS -> "Quotation"
    "ORDER_RECEIVED" -> "Order Received"
    "PAYMENT_PENDING" -> "Payment Pending"
    "PACKING" -> "Packing"
    "ON_DELIVERY_ROUTE" -> "On Delivery Route"
    "DELIVERED" -> "Delivered"
    "COMPLETED" -> "Completed"
    "REFUNDED" -> "Refunded"
    "CANCELLED" -> "Cancelled"
    else -> status
}

/** Human-readable label for a payment status code. */
fun paymentStatusLabel(status: String): String = when (status) {
    "PENDING" -> "Pending"
    "PAID" -> "Received"
    "FAILED" -> "Failed"
    "REFUND_PENDING" -> "Refund in progress"
    "REFUNDED" -> "Refunded"
    else -> "Not started"
}

/**
 * Stored timestamps are UTC epoch milliseconds. Display and day filtering
 * convert them with localTimezoneOffsetMs(epochMillis) for the device's time zone.
 */
const val DAY_MILLIS = 86_400_000L

/** Orders fetched per page; the server also caps each call at 100. */
const val ORDER_PAGE_SIZE = 20

/** One customer order, read through `list_my_orders` or `list_orders_for_admin`. */
@Serializable
data class Order(
    val id: String,
    @SerialName("order_number") val orderNumber: String = "",
    val status: String = "ORDER_RECEIVED",
    val total: Double = 0.0,
    val summary: String = "",
    @SerialName("delivery_zone") val deliveryZone: String = "",
    @SerialName("delivery_address") val deliveryAddress: String = "",
    @SerialName("delivery_fee") val deliveryFee: Double = 0.0,
    @SerialName("invoice_url") val invoiceUrl: String = "",
    @SerialName("bilty_url") val biltyUrl: String = "",
    @SerialName("ordered_at") val orderedAt: Long = 0L,
    @SerialName("completed_at") val completedAt: Long? = null,
    /** The reason the customer wrote when cancelling; empty otherwise. */
    @SerialName("cancel_reason") val cancelReason: String = "",
    /** Only filled in by the admin list; blank for a customer's own orders. */
    @SerialName("customer_name") val customerName: String = "",
    @SerialName("customer_phone") val customerPhone: String = "",
)

/** One product line of an order, read through `list_order_items`. */
@Serializable
data class OrderItem(
    @SerialName("product_id") val productId: String = "",
    @SerialName("product_name") val productName: String = "",
    @SerialName("unit_price") val unitPrice: Double = 0.0,
    val quantity: Int = 0,
    @SerialName("line_total") val lineTotal: Double = 0.0,
)

/** The order row returned by `place_order` once its transaction commits. */
@Serializable
data class PlacedOrder(
    val id: String,
    @SerialName("order_number") val orderNumber: String = "",
    val status: String = "ORDER_RECEIVED",
    val total: Double = 0.0,
)

/** A product and quantity sent to `place_order`. */
@Serializable
data class PlaceOrderItem(
    @SerialName("product_id") val productId: String,
    val quantity: Int,
)

@Serializable
private data class PlaceOrderParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_items") val items: List<PlaceOrderItem>,
    @SerialName("p_delivery_zone") val deliveryZone: String,
    @SerialName("p_delivery_address") val deliveryAddress: String,
    @SerialName("p_delivery_fee") val deliveryFee: Double,
    @SerialName("p_idempotency_key") val idempotencyKey: String,
)

@Serializable
private data class OrderItemsParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_order_id") val orderId: String,
)

@Serializable
private data class CompleteOrderParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_order_id") val orderId: String,
)

@Serializable
private data class CancelOrderParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_order_id") val orderId: String,
    @SerialName("p_reason") val reason: String,
)

@Serializable
private data class MyOrdersParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_limit") val limit: Int = ORDER_PAGE_SIZE,
    @SerialName("p_offset") val offset: Int = 0,
)

@Serializable
private data class OrdersForDayParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_from") val from: Long,
    @SerialName("p_to") val to: Long,
    @SerialName("p_limit") val limit: Int = 50,
    @SerialName("p_offset") val offset: Int = 0,
)

@Serializable
private data class AllOrdersParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_search") val search: String = "",
    @SerialName("p_limit") val limit: Int = ORDER_PAGE_SIZE,
    @SerialName("p_offset") val offset: Int = 0,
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
private data class SetPaymentQrParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_qr_url") val qrUrl: String,
)

/** The shop's bank QR picture, read through `get_payment_qr`. */
@Serializable
data class PaymentQr(@SerialName("qr_url") val qrUrl: String = "")

@Serializable
private data class SetBiltyParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_order_id") val orderId: String,
    @SerialName("p_bilty_url") val biltyUrl: String,
)

/**
 * Places an order atomically on the server: stock is reserved, order lines and
 * the order header are written, and the total is priced server-side. Throws
 * with the server's message when a product ran out, so the cart can be fixed.
 * [idempotencyKey] makes a retry return the order the first call created.
 */
suspend fun placeOrder(
    userId: String,
    items: List<PlaceOrderItem>,
    deliveryZone: String,
    deliveryAddress: String,
    deliveryFee: Double,
    idempotencyKey: String,
): PlacedOrder {
    val placed = try {
        supabase.postgrest
            .rpc(
                "place_order",
                PlaceOrderParams(
                    userId = userId,
                    items = items,
                    deliveryZone = deliveryZone,
                    deliveryAddress = deliveryAddress,
                    deliveryFee = deliveryFee,
                    idempotencyKey = idempotencyKey,
                )
            )
            .decodeList<PlacedOrder>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not place the order."))
    }
    return placed.firstOrNull()
        ?: throw IllegalStateException("The order could not be created.")
}

/**
 * Sends the cart as an inquiry. It is like [placeOrder] but reserves no stock;
 * the shop answers with a quotation and the customer sends the order later.
 */
suspend fun placeInquiry(
    userId: String,
    items: List<PlaceOrderItem>,
    deliveryZone: String,
    deliveryAddress: String,
    deliveryFee: Double,
    idempotencyKey: String,
): PlacedOrder {
    val placed = try {
        supabase.postgrest
            .rpc(
                "place_inquiry",
                PlaceOrderParams(
                    userId = userId,
                    items = items,
                    deliveryZone = deliveryZone,
                    deliveryAddress = deliveryAddress,
                    deliveryFee = deliveryFee,
                    idempotencyKey = idempotencyKey,
                )
            )
            .decodeList<PlacedOrder>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not send the inquiry."))
    }
    return placed.firstOrNull()
        ?: throw IllegalStateException("The inquiry could not be created.")
}

/** One line of a quotation. The server rejects a higher quantity or price. */
@Serializable
data class QuotationItem(
    @SerialName("product_id") val productId: String,
    val quantity: Int,
    @SerialName("unit_price") val unitPrice: Double,
)

@Serializable
private data class SendQuotationParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_order_id") val orderId: String,
    @SerialName("p_items") val items: List<QuotationItem>,
)

@Serializable
private data class ConfirmQuotationParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_order_id") val orderId: String,
    @SerialName("p_keep_product_ids") val keepProductIds: List<String>,
)

/** Admin only: answers an inquiry with a quotation and notifies the customer. */
suspend fun sendQuotation(adminUid: String, orderId: String, items: List<QuotationItem>) {
    try {
        supabase.postgrest
            .rpc("send_quotation", SendQuotationParams(adminUid, orderId, items))
    } catch (e: Exception) {
        throw IllegalStateException(
            readableError(e, "Could not send the quotation. Quantity and price may only go down.")
        )
    }
}

/** Customer only: accepts the quotation with the items they keep and orders. */
suspend fun confirmQuotation(
    userId: String,
    orderId: String,
    keepProductIds: List<String>,
): PlacedOrder {
    val placed = try {
        supabase.postgrest
            .rpc(
                "confirm_quotation",
                ConfirmQuotationParams(userId, orderId, keepProductIds)
            )
            .decodeList<PlacedOrder>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not send the order."))
    }
    return placed.firstOrNull()
        ?: throw IllegalStateException("The order could not be created.")
}

/** Product lines of [orderId], readable by its owner or an admin. */
suspend fun loadOrderItems(userId: String, orderId: String): List<OrderItem> =
    try {
        supabase.postgrest
            .rpc("list_order_items", OrderItemsParams(userId, orderId))
            .decodeList<OrderItem>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load the order items."))
    }

/** Returns one page of [uid]'s own orders, newest first. */
suspend fun loadMyOrders(
    uid: String,
    limit: Int = ORDER_PAGE_SIZE,
    offset: Int = 0,
): List<Order> =
    try {
        supabase.postgrest
            .rpc("list_my_orders", MyOrdersParams(userId = uid, limit = limit, offset = offset))
            .decodeList<Order>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load your orders."))
    }

/** Returns one page of the unfinished orders placed between [fromMillis] and [toMillis]. */
suspend fun loadOrdersForDay(
    adminUid: String,
    fromMillis: Long,
    toMillis: Long,
    limit: Int = 50,
    offset: Int = 0,
): List<Order> =
    try {
        supabase.postgrest
            .rpc(
                "list_orders_for_admin",
                OrdersForDayParams(adminUid, fromMillis, toMillis, limit, offset),
            )
            .decodeList<Order>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load orders for this day."))
    }

/** Returns one page of the admin order history, filtered by [search] when it is not blank. */
suspend fun loadAllOrdersForAdmin(
    adminUid: String,
    search: String = "",
    limit: Int = ORDER_PAGE_SIZE,
    offset: Int = 0,
): List<Order> =
    try {
        supabase.postgrest
            .rpc("list_all_orders_for_admin", AllOrdersParams(adminUid, search, limit, offset))
            .decodeList<Order>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load the order history."))
    }

/**
 * Advances an order by exactly one step. The database rejects skips, backward
 * moves, and COMPLETED, so the UI cannot grant an admin that power.
 */
suspend fun advanceOrderStatus(adminUid: String, orderId: String, status: String) {
    try {
        supabase.postgrest.rpc("advance_order_status", UpdateStatusParams(adminUid, orderId, status))
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not update the order status."))
    }
}

/** Customer-only: confirms receipt of a DELIVERED order and completes it. */
suspend fun completeOrder(userId: String, orderId: String) {
    try {
        supabase.postgrest.rpc("complete_order", CompleteOrderParams(userId, orderId))
    } catch (e: Exception) {
        throw IllegalStateException(
            readableError(e, "Could not complete the order. It must be delivered first.")
        )
    }
}

/** Customer-only: cancels an order before dispatch and saves the reason. */
suspend fun cancelOrder(userId: String, orderId: String, reason: String) {
    try {
        supabase.postgrest.rpc("cancel_order", CancelOrderParams(userId, orderId, reason))
    } catch (e: Exception) {
        throw IllegalStateException(
            readableError(e, "Could not cancel the order. It may have been dispatched already.")
        )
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

/**
 * The shop's payment QR picture. An empty string means the admin has not
 * uploaded one yet, which the screens show as a short note.
 */
suspend fun loadPaymentQr(): String =
    try {
        supabase.postgrest
            .rpc("get_payment_qr")
            .decodeList<PaymentQr>()
            .firstOrNull()
            ?.qrUrl
            .orEmpty()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load the payment QR code."))
    }

/** Admin only: stores the bank QR picture shown to customers who must pay. */
suspend fun setPaymentQr(adminUid: String, qrUrl: String) {
    try {
        supabase.postgrest.rpc("set_payment_qr", SetPaymentQrParams(adminUid, qrUrl))
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not save the payment QR code."))
    }
}

@Serializable
private data class SubmitPaymentParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_order_id") val orderId: String,
    @SerialName("p_idempotency_key") val idempotencyKey: String,
    @SerialName("p_reference") val reference: String,
    @SerialName("p_method") val method: String = "BANK_QR",
)

@Serializable
private data class PaymentActorParams(
    @SerialName("p_actor_id") val actorId: String,
    @SerialName("p_order_id") val orderId: String,
)

@Serializable
private data class VerifyPaymentParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_payment_id") val paymentId: String,
    @SerialName("p_provider_payment_id") val providerPaymentId: String = "",
)

@Serializable
private data class FailPaymentParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_payment_id") val paymentId: String,
    @SerialName("p_reason") val reason: String = "",
)

@Serializable
private data class RefundPaymentParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_payment_id") val paymentId: String,
    @SerialName("p_refund_id") val refundId: String = "",
)

/** Latest payment row for an order. Amounts and status come from the server. */
@Serializable
data class OrderPayment(
    @SerialName("payment_id") val id: String = "",
    val status: String = "",
    val amount: Double = 0.0,
    val method: String = "",
    val reference: String = "",
    @SerialName("failure_reason") val failureReason: String = "",
)

/** Latest payment for [orderId], readable by its owner or an active admin. */
suspend fun loadOrderPayment(actorUid: String, orderId: String): OrderPayment? =
    try {
        supabase.postgrest
            .rpc("get_order_payment", PaymentActorParams(actorUid, orderId))
            .decodeList<OrderPayment>()
            .firstOrNull()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load the payment details."))
    }

/** Customer submits a payment claim; the server sets the amount from the order. */
suspend fun submitOrderPayment(
    userId: String,
    orderId: String,
    idempotencyKey: String,
    reference: String,
): OrderPayment =
    try {
        supabase.postgrest
            .rpc("submit_payment", SubmitPaymentParams(userId, orderId, idempotencyKey, reference))
            .decodeList<OrderPayment>()
            .first()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not submit the payment."))
    }

/** Admin confirms the payment arrived. */
suspend fun verifyOrderPayment(adminUid: String, paymentId: String): OrderPayment =
    try {
        supabase.postgrest
            .rpc("verify_payment", VerifyPaymentParams(adminUid, paymentId))
            .decodeList<OrderPayment>()
            .first()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not confirm the payment."))
    }

/** Admin marks a pending payment as not received. */
suspend fun failOrderPayment(adminUid: String, paymentId: String, reason: String): OrderPayment =
    try {
        supabase.postgrest
            .rpc("fail_payment", FailPaymentParams(adminUid, paymentId, reason))
            .decodeList<OrderPayment>()
            .first()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not update the payment."))
    }

/** Admin refunds a paid payment and closes the order. */
suspend fun refundOrderPayment(adminUid: String, paymentId: String, refundId: String = ""): OrderPayment =
    try {
        supabase.postgrest
            .rpc("refund_payment", RefundPaymentParams(adminUid, paymentId, refundId))
            .decodeList<OrderPayment>()
            .first()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not refund the payment."))
    }

/** Uploads the shop's payment QR picture into the private `invoices` bucket. */
class SupabasePaymentQrUploader {
    suspend fun uploadPaymentQr(imageBytes: ByteArray): String {
        val type = validateImageUpload(imageBytes)
        val path = "shop/payment_qr_${getCurrentTimeMillis()}.${type.extension}"
        val bucket = supabase.storage.from(INVOICE_IMAGE_BUCKET)
        bucket.upload(path, imageBytes) {
            upsert = true
            contentType = type.contentType
        }
        return bucket.publicUrl(path)
    }
}

/** Uploads invoice and bilty images for [orderId] into the private `invoices` bucket. */
class SupabaseOrderInvoiceUploader {
    suspend fun uploadOrderInvoice(orderId: String, imageBytes: ByteArray): String =
        upload(orderId, "invoice", imageBytes)

    suspend fun uploadOrderBilty(orderId: String, imageBytes: ByteArray): String =
        upload(orderId, "bilty", imageBytes)

    private suspend fun upload(orderId: String, kind: String, imageBytes: ByteArray): String {
        val type = validateImageUpload(imageBytes)
        val path = "orders/${orderId}_${kind}_${getCurrentTimeMillis()}.${type.extension}"
        val bucket = supabase.storage.from(INVOICE_IMAGE_BUCKET)
        bucket.upload(path, imageBytes) {
            upsert = true
            contentType = type.contentType
        }
        return bucket.publicUrl(path)
    }
}

/** Start of the device-local day that contains [millis]. */
fun orderDayStart(millis: Long): Long {
    val offset = localTimezoneOffsetMs(millis)
    return (millis + offset).floorDiv(DAY_MILLIS) * DAY_MILLIS - offset
}

/** Formats an epoch-millisecond order timestamp as a local "dd MMM yyyy" date. */
fun formatOrderDate(epochMillis: Long): String {
    if (epochMillis <= 0L) return "Date unavailable"
    return formatInvoiceDate(epochMillis + localTimezoneOffsetMs(epochMillis))
}
