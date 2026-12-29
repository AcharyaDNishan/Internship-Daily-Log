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
    "user_" + phoneNumber.filter { it in '0'..'9' }.takeLast(10)

/** Account roles stored in `users.role`. New signups are always CUSTOMER. */
object Roles {
    const val CUSTOMER = "CUSTOMER"
    const val ADMIN = "ADMIN"
}

/** Row returned by `issue_session` and `resume_session`. */
@Serializable
private data class SessionRow(
    @SerialName("user_id") val uid: String,
    @SerialName("phone_number") val phoneNumber: String,
    val role: String = Roles.CUSTOMER,
    @SerialName("access_token") val accessToken: String = "",
    @SerialName("refresh_token") val refreshToken: String = "",
    @SerialName("access_expires_at") val accessExpiresAt: Long = 0L,
    @SerialName("refresh_expires_at") val refreshExpiresAt: Long = 0L,
    @SerialName("error_message") val errorMessage: String = "",
) {
    fun toSavedSession(nowMillis: Long = getCurrentTimeMillis()): SavedSession = SavedSession(
        uid = uid,
        phoneNumber = phoneNumber,
        role = role,
        savedAtMillis = nowMillis,
        accessToken = accessToken,
        refreshToken = refreshToken,
        accessExpiresAtMillis = accessExpiresAt,
        refreshExpiresAtMillis = refreshExpiresAt,
    )
}

@Serializable
private data class ResumeParams(
    @SerialName("p_access_token") val accessToken: String,
    @SerialName("p_refresh_token") val refreshToken: String,
)

@Serializable
private data class RevokeParams(
    @SerialName("p_refresh_token") val refreshToken: String,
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

@Serializable
private data class PasswordResetParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_phone") val phone: String,
    @SerialName("p_code") val code: String,
)

@Serializable
private data class ResetPasswordParams(
    @SerialName("p_phone") val phone: String,
    @SerialName("p_code") val code: String,
    @SerialName("p_new_password") val newPassword: String,
)

@Serializable
private data class ResetResultRow(
    @SerialName("error_message") val errorMessage: String = "",
)

/**
 * Inserts the account into the Supabase `users` table. The password is hashed with
 * bcrypt inside the database (`register_user`), so the plaintext is never stored.
 * Throws a generic message if the account cannot be created, so the reply does
 * not reveal whether a phone number is already registered.
 */
suspend fun savePasswordCredentials(
    uid: String,
    phoneNumber: String,
    password: String,
) {
    val normalizedPhone = normalizePhoneNumber(phoneNumber)
        ?: throw IllegalArgumentException("Enter a valid phone number, e.g. 98XXXXXXXX")
    if (!isValidPassword(password)) {
        throw IllegalArgumentException(PASSWORD_RULE_MESSAGE)
    }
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
 * Calls `issue_session`, which checks the password against the stored bcrypt
 * hash and returns a fresh access/refresh token pair for the new session.
 */
suspend fun loginWithPassword(phoneNumber: String, password: String): AppResult<SavedSession> {
    if (password.isEmpty()) {
        return AppResult.Failure(AppError.validation("Please enter your password"))
    }
    val normalized = normalizePhoneNumber(phoneNumber)
        ?: return AppResult.Failure(
            AppError.validation("Enter a valid phone number, e.g. 98XXXXXXXX")
        )

    return appResultOf("Could not reach the account database. Please try again.") {
        issueSession(normalized, password)
    }
}

/**
 * Starts a session after the credentials are known to be good. Used by login and
 * by signup (which has just written the password and must not ask for it again).
 */
suspend fun issueSession(phoneNumber: String, password: String): SavedSession {
    val normalized = normalizePhoneNumber(phoneNumber)
        ?: throw IllegalArgumentException("Enter a valid phone number, e.g. 98XXXXXXXX")
    val rows = supabase.postgrest.rpc(
        function = "issue_session",
        parameters = LoginParams(phone = normalized, password = password),
    ).decodeList<SessionRow>()
    val row = rows.firstOrNull()
        ?: throw IllegalStateException("Could not start a session. Please try again.")
    if (row.accessToken.isBlank()) {
        throw IllegalStateException(
            row.errorMessage.ifBlank { "Incorrect phone number or password." }
        )
    }
    val now = getCurrentTimeMillis()
    val session = row.toSavedSession(now)
    AppSession.setToken(session.accessToken)
    return session
}

/**
 * Restores the saved sign-in at launch. `resume_session` accepts the stored
 * access token while it is live and mints a new one from the refresh token once
 * it has expired, so the tokens stay in step with [SessionStore]. A session the
 * server rejects is deleted, which sends the user back to the login screen.
 */
suspend fun resumeSession(
    storage: SessionStorage,
    nowMillis: Long = getCurrentTimeMillis(),
): SavedSession? {
    val saved = SessionStore.load(storage, nowMillis) ?: return null
    // A session without tokens cannot authenticate an API request.
    if (saved.accessToken.isBlank() || saved.refreshToken.isBlank()) {
        SessionStore.clear(storage)
        AppSession.clear()
        return null
    }
    // Cached session: reuse it while the access token is still valid.
    if (!SessionStore.needsServerRefresh(saved, nowMillis)) {
        AppSession.setToken(saved.accessToken)
        return saved
    }

    return try {
        val rows = supabase.postgrest.rpc(
            function = "resume_session",
            parameters = ResumeParams(
                accessToken = saved.accessToken,
                refreshToken = saved.refreshToken,
            ),
        ).decodeList<SessionRow>()
        val row = rows.firstOrNull()
        if (row == null) {
            SessionStore.clear(storage)
            null
        } else {
            val resumed = saved.copy(
                uid = row.uid,
                phoneNumber = row.phoneNumber,
                role = row.role,
                accessToken = row.accessToken,
                refreshToken = saved.refreshToken,
                accessExpiresAtMillis = row.accessExpiresAt,
                refreshExpiresAtMillis = if (row.refreshExpiresAt > 0L) {
                    row.refreshExpiresAt
                } else {
                    saved.refreshExpiresAtMillis
                },
            )
            if (resumed.accessToken.isBlank()) {
                SessionStore.clear(storage)
                AppSession.clear()
                return null
            }
            AppSession.setToken(resumed.accessToken)
            SessionStore.save(storage, resumed, nowMillis)
            resumed
        }
    } catch (e: Exception) {
        AppSession.clear()
        SessionStore.clear(storage)
        null
    }
}

/** Logs the device out: the stored session is deleted and revoked server-side. */
suspend fun revokeSession(storage: SessionStorage) {
    val refreshToken = SessionStore.load(storage)?.refreshToken
    SessionStore.clear(storage)
    if (refreshToken.isNullOrBlank()) return
    runCatching {
        supabase.postgrest.rpc(
            function = "revoke_session",
            parameters = RevokeParams(refreshToken = refreshToken),
        )
    }
    AppSession.clear()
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
fun isValidVatNumber(value: String): Boolean = value.length == 9 && value.all { it in '0'..'9' }

/**
 * The reason a VAT number is rejected, or null when it is fine.
 *
 * The field is optional, so a blank value is allowed and keeps the saved one.
 */
fun vatNumberError(value: String): String? {
    val text = value.trim()
    if (text.isEmpty() || isValidVatNumber(text)) return null
    return "VAT number must be exactly 9 digits."
}

/**
 * The reason a person name is rejected, or null when it is fine.
 *
 * A name holds letters only: no digits and no other symbols instead of
 * letters. A blank name is still allowed, because the save keeps the old name.
 */
fun profileNameError(value: String): String? {
    val text = value.trim()
    if (text.isEmpty()) return null
    if (text.any { it.isDigit() }) return "Name must not contain numbers."
    return null
}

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
    if (!isValidPassword(password)) {
        throw IllegalArgumentException(PASSWORD_RULE_MESSAGE)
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

/**
 * Stores the 6-digit code an admin generated in the admin panel. There is no SMS
 * provider, so the admin reads the code to the customer over the phone. The code
 * expires after 15 minutes and replaces any earlier unused code.
 */
suspend fun createPasswordReset(
    adminUid: String,
    phoneNumber: String,
    code: String,
) {
    val normalizedPhone = normalizePhoneNumber(phoneNumber)
        ?: throw IllegalArgumentException("Enter a valid phone number, e.g. 98XXXXXXXX")
    if (code.length != 6 || !code.all { it in '0'..'9' }) {
        throw IllegalArgumentException("Reset code must be exactly 6 digits.")
    }
    try {
        supabase.postgrest.rpc(
            function = "create_password_reset",
            parameters = PasswordResetParams(
                adminId = adminUid,
                phone = normalizedPhone,
                code = code,
            ),
        )
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e))
    }
}

/**
 * Sets a new password when [code] matches the code the admin generated for
 * [phoneNumber]. The database rejects expired or already-used codes.
 */
suspend fun resetPasswordWithCode(
    phoneNumber: String,
    code: String,
    newPassword: String,
) {
    val normalizedPhone = normalizePhoneNumber(phoneNumber)
        ?: throw IllegalArgumentException("Enter a valid phone number, e.g. 98XXXXXXXX")
    if (code.length != 6 || !code.all { it in '0'..'9' }) {
        throw IllegalArgumentException("Enter the 6-digit code from Shubham Power.")
    }
    if (newPassword.isBlank()) {
        throw IllegalArgumentException("Please set a new password")
    }
    if (!isValidPassword(newPassword)) {
        throw IllegalArgumentException(PASSWORD_RULE_MESSAGE)
    }
    try {
        val rows = supabase.postgrest.rpc(
            function = "reset_password_with_code",
            parameters = ResetPasswordParams(
                phone = normalizedPhone,
                code = code,
                newPassword = newPassword,
            ),
        ).decodeList<ResetResultRow>()
        val message = rows.firstOrNull()?.errorMessage.orEmpty()
        if (message.isNotBlank()) {
            throw IllegalStateException(message)
        }
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e))
    }
}

/**
 * Returns a message that is safe to show on a screen. PostgREST errors carry a
 * JSON `message` field; raw driver text, connection strings, SQL errors and
 * HTML error pages are replaced with [fallback], so a database password or
 * internal host never reaches the user.
 */
internal fun readableError(
    error: Throwable,
    fallback: String = "Something went wrong. Please try again.",
): String {
    val raw = error.message?.trim().orEmpty()
    if (raw.isEmpty()) return fallback

    val jsonMessage = Regex("\"message\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
        .find(raw)
        ?.groupValues
        ?.get(1)
        ?.replace("\\\"", "\"")
        ?.replace("\\\\", "\\")

    if (jsonMessage == null) {
        // Never show raw JSON envelopes or response bodies.
        if (raw.startsWith("{") || raw.startsWith("[") ||
            raw.contains("\"details\"") || raw.contains("\"hint\"") ||
            raw.contains("\"code\"")
        ) {
            return fallback
        }
        return safeErrorMessage(raw, fallback)
    }

    return safeErrorMessage(jsonMessage, fallback)
}

/** Rejects messages that look like database internals, credentials or HTML. */
internal fun safeErrorMessage(message: String, fallback: String): String {
    val text = message.trim()
    if (text.isEmpty() || text.length > 300) return fallback
    if (text.any { it.code < 32 || it.code == 127 }) return fallback
    if (unsafeErrorPattern.containsMatchIn(text)) return fallback
    return text
}

private val unsafeErrorPattern = Regex(
    listOf(
        "password\\s*[=:]",
        "passwd|pwd\\s*[=:]",
        "postgres(?:ql)?://|jdbc:|://",
        "password authentication failed|authentication failed",
        "connection (?:string|to server|refused)|could not connect|no connection to the server",
        "duplicate key value|violates .*constraint",
        "permission denied for|relation \".*\" does not exist|column \".*\" does not exist",
        "syntax error at or near|current transaction is aborted|sqlstate|pg_",
        "stack trace|exception|postgrest",
        "api[_-]?key|secret|service_role|sb_secret_|bearer\\s+",
        "role\\s+\"|database .* (?:does not exist|password|connection|starting)",
        "\\b(?:fatal|error):|<html|<!doctype",
        "failed to connect|unknownhost|timed? ?out|timeout expired|invalid response status",
    ).joinToString("|", prefix = "(", postfix = ")"),
    RegexOption.IGNORE_CASE,
)
