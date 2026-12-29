package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import web.storage.localStorage

private const val SESSION_KEY = "shubham_power_connect_session"

/**
 * Browsers cannot write files. The session lives in localStorage, which survives
 * a page reload, a new tab and a browser restart in the same origin.
 */
private object WasmSessionStorage : SessionStorage {
    override fun read(): String? = runCatching { localStorage.getItem(SESSION_KEY) }.getOrNull()

    override fun write(value: String) {
        runCatching { localStorage.setItem(SESSION_KEY, value) }
    }

    override fun clear() {
        runCatching { localStorage.removeItem(SESSION_KEY) }
    }
}

@Composable
actual fun rememberSessionStorage(): SessionStorage = remember { WasmSessionStorage }
