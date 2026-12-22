package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import web.storage.localStorage

private const val KEY_SNAPSHOT = "shubham_power_connect_cart"

private object WasmCartStorage : CartStorage {
    override fun read(): String? = runCatching { localStorage.getItem(KEY_SNAPSHOT) }.getOrNull()

    override fun write(value: String) {
        // Browsers can reject writes in private mode or when storage is full.
        runCatching { localStorage.setItem(KEY_SNAPSHOT, value) }
    }
}

@Composable
actual fun rememberCartStorage(): CartStorage = remember { WasmCartStorage }
