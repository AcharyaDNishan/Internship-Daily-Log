package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import kotlinx.browser.window

@Composable
actual fun rememberPhoneDialer(): (String) -> Unit = { phone ->
    val cleaned = phone.filter { it.isDigit() || it == '+' }
    if (cleaned.isNotBlank()) {
        runCatching { window.location.href = "tel:$cleaned" }
    }
}
