package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.util.prefs.Preferences

private const val KEY_SNAPSHOT = "cart_snapshot"

private class JvmCartStorage(private val prefs: Preferences) : CartStorage {
    override fun read(userId: String): String? =
        runCatching { prefs.get(cartStorageKey(KEY_SNAPSHOT, userId), null) }.getOrNull()

    override fun write(userId: String, value: String) {
        runCatching {
            prefs.put(cartStorageKey(KEY_SNAPSHOT, userId), value)
            prefs.flush()
        }
    }
}

@Composable
actual fun rememberCartStorage(): CartStorage = remember {
    JvmCartStorage(Preferences.userRoot().node("com/nishan/shubhampowerconnect/cart"))
}
