package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable

@Composable
actual fun rememberPhoneDialer(): (String) -> Unit = { phone ->
    val cleaned = phone.filter { it.isDigit() || it == '+' }
    if (cleaned.isNotBlank()) {
        runCatching {
            java.awt.Desktop.getDesktop().browse(java.net.URI("tel:$cleaned"))
        }
    }
}
