package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.util.prefs.Preferences

private const val KEY_SNAPSHOT = "cart_snapshot"

private class JvmCartStorage(private val prefs: Preferences) : CartStorage {
    override fun read(): String? = runCatching { prefs.get(KEY_SNAPSHOT, null) }.getOrNull()

    override fun write(value: String) {
        runCatching {
            prefs.put(KEY_SNAPSHOT, value)
            prefs.flush()
        }
    }
}

@Composable
actual fun rememberCartStorage(): CartStorage = remember {
    JvmCartStorage(Preferences.userRoot().node("com/nishan/shubhampowerconnect/cart"))
}
