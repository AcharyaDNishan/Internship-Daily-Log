package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.roundToLong

/**
 * A discount that covers a set of products (scope "PRODUCT") or every product
 * in a set of categories (scope "CATEGORY"). The discount is a percent (0-100)
 * or a flat rupee amount. It runs between startsAt and endsAt in epoch ms.
 */
@Serializable
data class Deal(
    val id: String,
    val title: String = "",
    val scope: String = "PRODUCT",
    @SerialName("discount_type") val discountType: String = "PERCENT",
    @SerialName("discount_value") val discountValue: Double = 0.0,
    @SerialName("starts_at") val startsAt: Long = 0L,
    @SerialName("ends_at") val endsAt: Long = 0L,
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("created_at") val createdAt: Long = 0L,
) {
    /** True when the deal is switched on and today is inside its date range. */
    val isRunning: Boolean
        get() = isActive && startsAt <= getCurrentTimeMillis() && endsAt >= getCurrentTimeMillis()

    /** Short text such as "20% off" or "Rs 500 off". */
    val discountLabel: String
        get() = if (discountType == "PERCENT") {
            "${trimNumber(discountValue)}% off"
        } else {
            "Rs ${formatPrice(discountValue)} off"
        }

    /** Price after this deal is applied, never below zero. */
    fun priceFor(price: Double): Double =
        if (discountType == "PERCENT") {
            (price * (1.0 - discountValue / 100.0)).coerceAtLeast(0.0)
        } else {
            (price - discountValue).coerceAtLeast(0.0)
        }
}

@Serializable
data class ProductPrice(
    @SerialName("product_id") val productId: String = "",
    @SerialName("base_price") val basePrice: Double = 0.0,
    @SerialName("final_price") val finalPrice: Double = 0.0,
    @SerialName("deal_id") val dealId: String = "",
    @SerialName("deal_title") val dealTitle: String = "",
    @SerialName("discount_type") val discountType: String = "",
    @SerialName("discount_value") val discountValue: Double = 0.0,
)

private fun trimNumber(value: Double): String {
    val rounded = value.roundToLong()
    return if (value == rounded.toDouble()) rounded.toString() else value.toString()
}

@Serializable
private data class DealIdParams(@SerialName("p_deal_id") val dealId: String)

@Serializable
private data class ProductIdParams(@SerialName("p_product_id") val productId: String)

@Serializable
private data class AllDealsParams(@SerialName("p_admin_id") val adminId: String)

@Serializable
private data class SetDealActiveParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_id") val id: String,
    @SerialName("p_is_active") val isActive: Boolean,
)

@Serializable
private data class DeleteDealParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_id") val id: String,
)

@Serializable
private data class CreateDealParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_title") val title: String,
    @SerialName("p_scope") val scope: String,
    @SerialName("p_discount_type") val discountType: String,
    @SerialName("p_discount_value") val discountValue: Double,
    @SerialName("p_starts_at") val startsAt: Long,
    @SerialName("p_ends_at") val endsAt: Long,
    @SerialName("p_product_ids") val productIds: List<String>,
    @SerialName("p_category_ids") val categoryIds: List<String>,
)

/** Running deals for customers. */
suspend fun listActiveDeals(): List<Deal> =
    try {
        supabase.postgrest.rpc("list_active_deals").decodeList<Deal>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load the deals."))
    }

/** Price of one product after the best running deal, or null when the product is missing. */
suspend fun getProductPrice(productId: String): ProductPrice? =
    try {
        supabase.postgrest.rpc("get_product_price", ProductIdParams(productId))
            .decodeList<ProductPrice>()
            .firstOrNull()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load the price."))
    }

/** One deal by id, or null when it no longer exists. */
suspend fun getDeal(dealId: String): Deal? =
    try {
        supabase.postgrest.rpc("get_deal", DealIdParams(dealId)).decodeList<Deal>().firstOrNull()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load the deal."))
    }

/** Every deal, active or hidden, for the admin screen. */
suspend fun listAllDeals(adminUid: String): List<Deal> =
    try {
        supabase.postgrest.rpc("list_all_deals", AllDealsParams(adminUid)).decodeList<Deal>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load the deals."))
    }

/** Active products that this deal covers. */
suspend fun listDealProducts(dealId: String): List<Product> =
    try {
        supabase.postgrest.rpc("list_deal_products", DealIdParams(dealId)).decodeList<Product>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load the deal items."))
    }

suspend fun createDeal(
    adminUid: String,
    title: String,
    scope: String,
    discountType: String,
    discountValue: Double,
    startsAt: Long,
    endsAt: Long,
    productIds: List<String> = emptyList(),
    categoryIds: List<String> = emptyList(),
) {
    try {
        supabase.postgrest.rpc(
            "create_deal",
            CreateDealParams(
                adminId = adminUid,
                title = title,
                scope = scope,
                discountType = discountType,
                discountValue = discountValue,
                startsAt = startsAt,
                endsAt = endsAt,
                productIds = if (scope == "PRODUCT") productIds else emptyList(),
                categoryIds = if (scope == "CATEGORY") categoryIds else emptyList(),
            ),
        )
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not save the deal."))
    }
}

suspend fun setDealActive(adminUid: String, id: String, isActive: Boolean) {
    try {
        supabase.postgrest.rpc(
            "set_deal_active",
            SetDealActiveParams(adminId = adminUid, id = id, isActive = isActive),
        )
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not change the deal status."))
    }
}

suspend fun deleteDeal(adminUid: String, id: String) {
    try {
        supabase.postgrest.rpc("delete_deal", DeleteDealParams(adminId = adminUid, id = id))
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not delete the deal."))
    }
}
