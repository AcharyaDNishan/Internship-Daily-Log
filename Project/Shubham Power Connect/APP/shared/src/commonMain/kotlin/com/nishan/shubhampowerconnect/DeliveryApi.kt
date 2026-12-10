package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A delivery fee quote from the Haversine engine in `supabase/schema.sql`.
 *
 * [insideValley] tells which zone was used; [payToTransportCompany] is true
 * outside Kathmandu Valley, where the fee is settled with the transport
 * company instead of being charged by the shop ([deliveryFee] is then 0).
 */
@Serializable
data class DeliveryQuote(
    @SerialName("inside_valley") val insideValley: Boolean = false,
    @SerialName("distance_km") val distanceKm: Double = 0.0,
    @SerialName("delivery_rate_per_km") val ratePerKm: Double = 0.0,
    @SerialName("delivery_fee") val deliveryFee: Double = 0.0,
    @SerialName("pay_to_transport_company") val payToTransportCompany: Boolean = false,
    val message: String = "",
)

@Serializable
private data class QuoteDeliveryParams(
    @SerialName("p_latitude") val latitude: Double,
    @SerialName("p_longitude") val longitude: Double,
    @SerialName("p_outside_valley") val outsideValley: Boolean? = null,
)

@Serializable
private data class QuoteDeliveryForUserParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_outside_valley") val outsideValley: Boolean? = null,
)

/**
 * Quotes delivery for [latitude]/[longitude].
 *
 * Pass `outsideValley = null` to let the backend detect the valley from the
 * coordinates, `true` when the customer has chosen out-of-valley delivery, or
 * `false` to force the inside-valley distance calculation.
 */
suspend fun quoteDelivery(
    latitude: Double,
    longitude: Double,
    outsideValley: Boolean? = null,
): DeliveryQuote =
    try {
        supabase.postgrest
            .rpc("quote_delivery", QuoteDeliveryParams(latitude, longitude, outsideValley))
            .decodeList<DeliveryQuote>()
            .first()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not calculate the delivery fee."))
    }

/** Quotes delivery to the address saved on [uid]'s profile. */
suspend fun quoteDeliveryForUser(
    uid: String,
    outsideValley: Boolean? = null,
): DeliveryQuote =
    try {
        supabase.postgrest
            .rpc("quote_delivery_for_user", QuoteDeliveryForUserParams(uid, outsideValley))
            .decodeList<DeliveryQuote>()
            .first()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not calculate the delivery fee."))
    }
