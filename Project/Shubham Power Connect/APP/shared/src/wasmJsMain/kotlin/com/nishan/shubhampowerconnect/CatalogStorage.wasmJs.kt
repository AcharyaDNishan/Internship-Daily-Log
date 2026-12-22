package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import web.storage.localStorage

private const val CATALOG_KEY = "shubham_power_connect_catalog"

private object WasmCatalogStorage : CatalogStorage {
    override fun read(): String? = runCatching { localStorage.getItem(CATALOG_KEY) }.getOrNull()

    override fun write(value: String) {
        runCatching { localStorage.setItem(CATALOG_KEY, value) }
    }

    override fun clear() {
        runCatching { localStorage.removeItem(CATALOG_KEY) }
    }
}

@Composable
actual fun rememberCatalogStorage(): CatalogStorage = remember { WasmCatalogStorage }
