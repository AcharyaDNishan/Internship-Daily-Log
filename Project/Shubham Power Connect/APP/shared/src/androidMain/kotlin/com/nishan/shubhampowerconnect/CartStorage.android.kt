package com.nishan.shubhampowerconnect

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

private const val PREFS_NAME = "shubham_power_connect_cart"
private const val KEY_SNAPSHOT = "cart_snapshot"

private class AndroidCartStorage(private val prefs: SharedPreferences) : CartStorage {
    override fun read(userId: String): String? =
        prefs.getString(cartStorageKey(KEY_SNAPSHOT, userId), null)

    override fun write(userId: String, value: String) {
        prefs.edit().putString(cartStorageKey(KEY_SNAPSHOT, userId), value).apply()
    }
}

@Composable
actual fun rememberCartStorage(): CartStorage {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        AndroidCartStorage(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }
}
