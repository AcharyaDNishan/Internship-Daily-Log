package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Sign-in details kept on the device so a returning user can skip login. */
@Serializable
data class SavedSession(
    val uid: String,
    val phoneNumber: String,
    val role: String = Roles.CUSTOMER,
    val savedAtMillis: Long,
)

/**
 * Durable slot for the session file. Each platform maps this to a real file
 * (app files directory, home directory, iOS documents); browsers fall back to
 * local storage because they have no filesystem.
 */
interface SessionStorage {
    fun read(): String?
    fun write(value: String)
    fun clear()
}

@Composable
expect fun rememberSessionStorage(): SessionStorage

/**
 * Reads and writes the session snapshot. A session stays usable for
 * [LIFETIME_MILLIS] since it was last saved or restored, so an active user is
 * never asked to log in again while they keep using the app.
 */
object SessionStore {
    const val LIFETIME_DAYS: Int = 30
    const val LIFETIME_MILLIS: Long = LIFETIME_DAYS * 24L * 60L * 60L * 1000L

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Saves a successful login/signup. Blank ids are ignored. */
    fun save(
        storage: SessionStorage,
        uid: String,
        phoneNumber: String,
        role: String,
        nowMillis: Long = getCurrentTimeMillis(),
    ) {
        if (uid.isBlank()) return
        val session = SavedSession(
            uid = uid,
            phoneNumber = phoneNumber,
            role = role,
            savedAtMillis = nowMillis,
        )
        runCatching { storage.write(json.encodeToString(session)) }
    }

    /**
     * Returns the saved session when it is still within its 30-day window and
     * renews the window, so every launch extends the sign-in. Missing, corrupt
     * or expired sessions are deleted and reported as `null`.
     */
    fun load(
        storage: SessionStorage,
        nowMillis: Long = getCurrentTimeMillis(),
    ): SavedSession? {
        val raw = runCatching { storage.read() }.getOrNull() ?: return null
        val saved = runCatching { json.decodeFromString<SavedSession>(raw) }.getOrNull()
        if (saved == null || saved.uid.isBlank() || !isFresh(saved, nowMillis)) {
            clear(storage)
            return null
        }
        val renewed = saved.copy(savedAtMillis = nowMillis)
        runCatching { storage.write(json.encodeToString(renewed)) }
        return renewed
    }

    fun clear(storage: SessionStorage) {
        runCatching { storage.clear() }
    }

    fun isFresh(session: SavedSession, nowMillis: Long): Boolean =
        nowMillis - session.savedAtMillis in 0 until LIFETIME_MILLIS
}
