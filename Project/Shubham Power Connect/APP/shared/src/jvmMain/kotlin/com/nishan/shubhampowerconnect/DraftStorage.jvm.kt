package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.util.prefs.Preferences

private class JvmDraftStorage(private val prefs: Preferences) : DraftStorage {
    override fun read(key: String): String? = runCatching { prefs.get(key, null) }.getOrNull()

    override fun write(key: String, value: String) {
        runCatching {
            prefs.put(key, value)
            prefs.flush()
        }
    }

    override fun remove(key: String) {
        runCatching {
            prefs.remove(key)
            prefs.flush()
        }
    }
}

@Composable
actual fun rememberDraftStorage(): DraftStorage = remember {
    JvmDraftStorage(Preferences.userRoot().node("com/nishan/shubhampowerconnect/drafts"))
}
