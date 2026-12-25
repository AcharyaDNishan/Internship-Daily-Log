package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Small local slot for half-filled forms. Each platform stores the text in its
 * normal app storage, separate from the session and catalog slots.
 */
interface DraftStorage {
    fun read(key: String): String?
    fun write(key: String, value: String)
    fun remove(key: String)
}

@Composable
expect fun rememberDraftStorage(): DraftStorage

/** JSON helpers for form drafts. Bad or old draft data is ignored safely. */
object DraftStore {
    @PublishedApi
    internal val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    inline fun <reified T> load(storage: DraftStorage, key: String): T? {
        val raw = runCatching { storage.read(key) }.getOrNull() ?: return null
        return runCatching { json.decodeFromString<T>(raw) }.getOrNull()
    }

    inline fun <reified T> save(storage: DraftStorage, key: String, value: T) {
        val raw = runCatching { json.encodeToString(value) }.getOrNull() ?: return
        runCatching { storage.write(key, raw) }
    }

    /** Reads a plain text draft, such as a single form field. */
    fun loadText(storage: DraftStorage, key: String): String? =
        runCatching { storage.read(key) }.getOrNull()

    /** Saves a plain text draft. A blank value removes the draft. */
    fun saveText(storage: DraftStorage, key: String, value: String) {
        if (value.isBlank()) {
            clear(storage, key)
        } else {
            runCatching { storage.write(key, value) }
        }
    }

    fun clear(storage: DraftStorage, key: String) {
        runCatching { storage.remove(key) }
    }
}
