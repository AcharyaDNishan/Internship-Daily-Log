@file:OptIn(ExperimentalWasmJsInterop::class)

package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import kotlin.JsFun
import kotlin.js.ExperimentalWasmJsInterop

@JsFun("(phone) => { window.location.href = 'tel:' + phone; }")
private external fun openTel(phone: String)

@Composable
actual fun rememberPhoneDialer(): (String) -> Unit = { phone ->
    val cleaned = phone.filter { it.isDigit() || it == '+' }
    if (cleaned.isNotBlank()) {
        runCatching { openTel(cleaned) }
    }
}
