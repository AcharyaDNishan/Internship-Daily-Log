package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Sign-in details kept on the device so a returning user can skip login.
 *
 * [accessToken] is short lived and [refreshToken] is the long-lived secret that
 * buys a new access token. Both are opaque strings issued by `issue_session`;
 * an older install may still have neither, which is why they default to blank.
 */
@Serializable
data class SavedSession(
    val uid: String,
    val phoneNumber: String,
    val role: String = Roles.CUSTOMER,
    val savedAtMillis: Long,
    val accessToken: String = "",
    val refreshToken: String = "",
    val accessExpiresAtMillis: Long = 0L,
    val refreshExpiresAtMillis: Long = 0L,
)

/**
 * Durable slot for the session file. Each platform uses its store: Android
 * Keystore encryption, an iOS protected file excluded from backup, a user-only
 * desktop file, or browser localStorage, so a new browser tab keeps the login.
 * On the web the saved tokens are readable by page scripts, so keep the site
 * free of third-party scripts.
 */
interface SessionStorage {
    fun read(): String?
    fun write(value: String)
    fun clear()
}

@Composable
expect fun rememberSessionStorage(): SessionStorage

/**
 * Reads and writes the session snapshot. A token session lasts as long as its
 * refresh token; a tokenless one (signup on an older build) keeps the previous
 * 30-day sliding window.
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
        session: SavedSession,
        nowMillis: Long = getCurrentTimeMillis(),
    ) {
        if (session.uid.isBlank()) return
        runCatching { storage.write(json.encodeToString(session.copy(savedAtMillis = nowMillis))) }
    }

    /**
     * Returns the saved session while its refresh window is open. Missing,
     * corrupt, expired or clock-rolled-back sessions are deleted and reported as
     * `null`. Tokenless sessions renew their window on every launch.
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
        if (saved.refreshToken.isNotBlank()) return saved

        val renewed = saved.copy(savedAtMillis = nowMillis)
        runCatching { storage.write(json.encodeToString(renewed)) }
        return renewed
    }

    fun clear(storage: SessionStorage) {
        runCatching { storage.clear() }
    }

    fun isFresh(session: SavedSession, nowMillis: Long): Boolean {
        if (session.refreshToken.isNotBlank() && session.refreshExpiresAtMillis > 0L) {
            return nowMillis >= session.savedAtMillis && nowMillis < session.refreshExpiresAtMillis
        }
        return nowMillis - session.savedAtMillis in 0 until LIFETIME_MILLIS
    }

    /**
     * True when the saved session must call `resume_session` before use.
     *
     * Session cache rules:
     * - A live access token skips the server call.
     * - An expired access token is renewed with the refresh token.
     * - Tokenless sessions (older installs) never call the server.
     * - Expired, corrupt or clock-rolled-back sessions are deleted by [load].
     */
    fun needsServerRefresh(session: SavedSession, nowMillis: Long): Boolean {
        if (session.refreshToken.isBlank()) return false
        return session.accessToken.isBlank() || nowMillis >= session.accessExpiresAtMillis
    }
}
