package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

@Suppress("DEPRECATION")
@Composable
actual fun rememberPhoneDialer(): (String) -> Unit = { phone ->
    val cleaned = phone.filter { it.isDigit() || it == '+' }
    if (cleaned.isNotBlank()) {
        runCatching {
            UIApplication.sharedApplication.openURL(NSURL(string = "tel:$cleaned"))
        }
    }
}
