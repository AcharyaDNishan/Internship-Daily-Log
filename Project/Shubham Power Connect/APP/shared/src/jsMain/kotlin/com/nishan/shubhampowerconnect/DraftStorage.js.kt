package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.browser.localStorage

private const val DRAFT_KEY_PREFIX = "shubham_power_connect_draft_"

private object JsDraftStorage : DraftStorage {
    override fun read(key: String): String? =
        runCatching { localStorage.getItem(DRAFT_KEY_PREFIX + key) }.getOrNull()

    override fun write(key: String, value: String) {
        // Browsers can reject writes in private mode or when storage is full.
        runCatching { localStorage.setItem(DRAFT_KEY_PREFIX + key, value) }
    }

    override fun remove(key: String) {
        runCatching { localStorage.removeItem(DRAFT_KEY_PREFIX + key) }
    }
}

@Composable
actual fun rememberDraftStorage(): DraftStorage = remember { JsDraftStorage }
