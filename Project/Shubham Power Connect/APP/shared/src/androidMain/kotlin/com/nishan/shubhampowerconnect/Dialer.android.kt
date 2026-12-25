package com.nishan.shubhampowerconnect

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun rememberPhoneDialer(): (String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { phone ->
            val cleaned = phone.filter { it.isDigit() || it == '+' }
            if (cleaned.isNotBlank()) {
                runCatching {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }
            }
        }
    }
}
