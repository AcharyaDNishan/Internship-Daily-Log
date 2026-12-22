package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.browser.sessionStorage

private const val SESSION_KEY = "shubham_power_connect_session"

/**
 * Browsers cannot write files. The session lives in sessionStorage, which is
 * cleared when the tab closes and is not shared with other tabs or origins.
 */
private object JsSessionStorage : SessionStorage {
    override fun read(): String? = runCatching { sessionStorage.getItem(SESSION_KEY) }.getOrNull()

    override fun write(value: String) {
        runCatching { sessionStorage.setItem(SESSION_KEY, value) }
    }

    override fun clear() {
        runCatching { sessionStorage.removeItem(SESSION_KEY) }
    }
}

@Composable
actual fun rememberSessionStorage(): SessionStorage = remember { JsSessionStorage }
