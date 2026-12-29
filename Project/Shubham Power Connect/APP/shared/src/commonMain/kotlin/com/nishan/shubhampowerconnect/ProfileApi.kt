package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Row shown on the profile screen; read through the `get_profile` RPC. */
@Serializable
data class UserProfile(
    val id: String,
    @SerialName("phone_number") val phoneNumber: String = "",
    val role: String = Roles.CUSTOMER,
    @SerialName("representative_name") val representativeName: String = "",
    @SerialName("company_name") val companyName: String = "",
    @SerialName("vat_number") val vatNumber: String = "",
    @SerialName("location_address") val locationAddress: String = "",
    @SerialName("location_latitude") val locationLatitude: Double = 0.0,
    @SerialName("location_longitude") val locationLongitude: Double = 0.0,
    @SerialName("photo_url") val photoUrl: String = "",
    val email: String = "",
)

/** True when the account has no saved name yet, so Profile Set must run first. */
fun UserProfile?.needsProfileSetup(): Boolean =
    this == null || representativeName.isBlank()

@Serializable
private data class GetProfileParams(
    @SerialName("p_id") val id: String,
)

@Serializable
private data class DeleteAccountParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_password") val password: String,
)

@Serializable
private data class ContactEmailParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_email") val email: String,
)

/** Saves or clears the optional email used for order receipts and status mails. */
suspend fun saveContactEmail(uid: String, email: String) {
    try {
        supabase.postgrest.rpc("set_contact_email", ContactEmailParams(userId = uid, email = email))
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not save your email address."))
    }
}

/**
 * Closes the signed-in account after the password check. The server keeps the
 * orders, invoices, chats and payment records; only the access stops.
 */
suspend fun deleteAccount(uid: String, password: String) {
    try {
        supabase.postgrest.rpc(
            "delete_account",
            DeleteAccountParams(userId = uid, password = password)
        )
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not delete your account."))
    }
}

/** Returns the saved profile for [uid], or null when the account has no row yet. */
suspend fun loadProfile(uid: String): UserProfile? =
    try {
        supabase.postgrest
            .rpc("get_profile", GetProfileParams(id = uid))
            .decodeList<UserProfile>()
            .firstOrNull()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load your profile."))
    }
