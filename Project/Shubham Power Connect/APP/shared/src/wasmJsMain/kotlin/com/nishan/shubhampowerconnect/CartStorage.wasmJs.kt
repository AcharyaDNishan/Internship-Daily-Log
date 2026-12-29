package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import web.storage.localStorage

private const val KEY_SNAPSHOT = "shubham_power_connect_cart"

private object WasmCartStorage : CartStorage {
    override fun read(userId: String): String? =
        runCatching { localStorage.getItem(cartStorageKey(KEY_SNAPSHOT, userId)) }.getOrNull()

    override fun write(userId: String, value: String) {
        // Browsers can reject writes in private mode or when storage is full.
        runCatching { localStorage.setItem(cartStorageKey(KEY_SNAPSHOT, userId), value) }
    }
}

@Composable
actual fun rememberCartStorage(): CartStorage = remember { WasmCartStorage }
