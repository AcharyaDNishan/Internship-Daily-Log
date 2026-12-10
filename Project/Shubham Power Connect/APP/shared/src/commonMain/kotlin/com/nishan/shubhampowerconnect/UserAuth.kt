package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Deterministic row id for a phone number. Signup and login must agree on this id,
 * so keep both flows on this function.
 */
fun userIdForPhone(phoneNumber: String): String =
    "user_" + phoneNumber.filter(Char::isDigit).takeLast(10)

/** Account roles stored in `users.role`. New signups are always CUSTOMER. */
object Roles {
    const val CUSTOMER = "CUSTOMER"
    const val ADMIN = "ADMIN"
}

sealed interface LoginResult {
    data class Success(
        val uid: String,
        val phoneNumber: String,
        val role: String,
    ) : LoginResult

    data class Failure(val message: String) : LoginResult
}

@Serializable
private data class UserRow(
    val id: String,
    @SerialName("phone_number") val phoneNumber: String,
    val role: String = Roles.CUSTOMER,
)

@Serializable
private data class RegisterParams(
    @SerialName("p_id") val id: String,
    @SerialName("p_phone") val phone: String,
    @SerialName("p_password") val password: String,
)

@Serializable
private data class LoginParams(
    @SerialName("p_phone") val phone: String,
    @SerialName("p_password") val password: String,
)

@Serializable
private data class ProfileParams(
    @SerialName("p_id") val id: String,
    @SerialName("p_name") val name: String,
    @SerialName("p_company") val company: String,
    @SerialName("p_vat") val vat: String,
    @SerialName("p_location") val location: String,
    @SerialName("p_photo_url") val photoUrl: String,
    @SerialName("p_latitude") val latitude: Double = 0.0,
    @SerialName("p_longitude") val longitude: Double = 0.0,
)

@Serializable
private data class CreateAdminParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_phone") val phone: String,
    @SerialName("p_password") val password: String,
)

/**
 * Inserts the account into the Supabase `users` table. The password is hashed with
 * bcrypt inside the database (`register_user`), so the plaintext is never stored.
 * Throws with a readable message if the phone number is already registered.
 */
suspend fun savePasswordCredentials(
    uid: String,
    phoneNumber: String,
    password: String,
) {
    val normalizedPhone = normalizePhoneNumber(phoneNumber)
        ?: throw IllegalArgumentException("Enter a valid phone number, e.g. 98XXXXXXXX")
    supabase.postgrest.rpc(
        function = "register_user",
        parameters = RegisterParams(
            id = uid.ifBlank { userIdForPhone(normalizedPhone) },
            phone = normalizedPhone,
            password = password,
        ),
    )
}

/**
 * Calls `verify_login`, which compares the supplied password against the stored
 * bcrypt hash in the `users` table.
 */
suspend fun loginWithPassword(phoneNumber: String, password: String): LoginResult {
    if (password.isEmpty()) {
        return LoginResult.Failure("Please enter your password")
    }
    val normalized = normalizePhoneNumber(phoneNumber)
        ?: return LoginResult.Failure("Enter a valid phone number, e.g. 98XXXXXXXX")

    return try {
        val rows = supabase.postgrest.rpc(
            function = "verify_login",
            parameters = LoginParams(phone = normalized, password = password),
        ).decodeList<UserRow>()

        val user = rows.firstOrNull()
        if (user == null) {
            LoginResult.Failure("Incorrect phone number or password.")
        } else {
            LoginResult.Success(user.id, user.phoneNumber, user.role)
        }
    } catch (e: Exception) {
        LoginResult.Failure(readableError(e))
    }
}

/** Saves the company/contact profile fields for [uid] in the `users` table. */
suspend fun saveProfile(
    uid: String,
    name: String,
    companyName: String,
    vatNumber: String,
    location: String,
    photoUrl: String,
    latitude: Double = 0.0,
    longitude: Double = 0.0,
) {
    val vat = vatNumber.trim()
    if (vat.isNotEmpty() && !isValidVatNumber(vat)) {
        throw IllegalArgumentException("VAT number must be exactly 9 digits.")
    }
    supabase.postgrest.rpc(
        function = "save_profile",
        parameters = ProfileParams(
            id = uid,
            name = name,
            company = companyName,
            vat = vat,
            location = location,
            photoUrl = photoUrl,
            latitude = latitude,
            longitude = longitude,
        ),
    )
}

/** A VAT number is valid when it is exactly 9 digits. */
fun isValidVatNumber(value: String): Boolean = value.length == 9 && value.all(Char::isDigit)

/**
 * Creates an ADMIN account. The `create_admin` function rejects the call unless
 * [adminUid] belongs to an existing admin, so customers cannot call it.
 */
suspend fun createAdminAccount(
    adminUid: String,
    phoneNumber: String,
    password: String,
) {
    val normalizedPhone = normalizePhoneNumber(phoneNumber)
        ?: throw IllegalArgumentException("Enter a valid phone number, e.g. 98XXXXXXXX")
    if (password.isBlank()) {
        throw IllegalArgumentException("Please set a password")
    }
    try {
        supabase.postgrest.rpc(
            function = "create_admin",
            parameters = CreateAdminParams(
                adminId = adminUid,
                phone = normalizedPhone,
                password = password,
            ),
        )
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e))
    }
}

/** PostgREST returns database errors as JSON; surface the readable `message` field. */
internal fun readableError(
    error: Throwable,
    fallback: String = "Could not reach the account database. Please try again.",
): String {
    val raw = error.message ?: return fallback
    val dbMessage = Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(raw)?.groupValues?.get(1)
    return dbMessage?.replace("\\\"", "\"") ?: raw
}
