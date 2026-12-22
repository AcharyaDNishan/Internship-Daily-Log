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

/** The single delivery configuration row, read by the admin settings screen. */
@Serializable
data class DeliverySettings(
    @SerialName("delivery_rate_per_km") val ratePerKm: Double = 50.0,
    @SerialName("minimum_delivery_fee") val minimumFee: Double = 0.0,
    @SerialName("business_latitude") val businessLatitude: Double = 0.0,
    @SerialName("business_longitude") val businessLongitude: Double = 0.0,
    @SerialName("valley_boundary") val valleyBoundary: List<List<Double>> = emptyList(),
    val version: Int = 1,
)

@Serializable
private data class GetDeliverySettingsParams(
    @SerialName("p_admin_id") val adminId: String,
)

@Serializable
private data class UpdateDeliverySettingsParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_delivery_rate_per_km") val ratePerKm: Double,
    @SerialName("p_minimum_delivery_fee") val minimumFee: Double,
    @SerialName("p_business_latitude") val businessLatitude: Double,
    @SerialName("p_business_longitude") val businessLongitude: Double,
    @SerialName("p_valley_boundary") val valleyBoundary: List<List<Double>>,
    @SerialName("p_expected_version") val expectedVersion: Int,
)

/** Admin only: loads the delivery rate, minimum fee, headquarters and valley boundary. */
suspend fun loadDeliverySettings(adminUid: String): DeliverySettings =
    try {
        supabase.postgrest
            .rpc("get_delivery_settings", GetDeliverySettingsParams(adminUid))
            .decodeList<DeliverySettings>()
            .firstOrNull()
            ?: DeliverySettings()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load the delivery settings."))
    }

/** Admin only: saves the delivery settings checked by `update_delivery_settings`. */
suspend fun updateDeliverySettings(
    adminUid: String,
    ratePerKm: Double,
    minimumFee: Double,
    businessLatitude: Double,
    businessLongitude: Double,
    valleyBoundary: List<List<Double>>,
    expectedVersion: Int,
) {
    try {
        supabase.postgrest.rpc(
            "update_delivery_settings",
            UpdateDeliverySettingsParams(
                adminId = adminUid,
                ratePerKm = ratePerKm,
                minimumFee = minimumFee,
                businessLatitude = businessLatitude,
                businessLongitude = businessLongitude,
                valleyBoundary = valleyBoundary,
                expectedVersion = expectedVersion,
            )
        )
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not save the delivery settings."))
    }
}
