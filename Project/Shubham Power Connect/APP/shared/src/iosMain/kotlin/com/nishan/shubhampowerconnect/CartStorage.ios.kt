package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSUserDefaults

private const val KEY_SNAPSHOT = "cart_snapshot"

private class IosCartStorage(private val defaults: NSUserDefaults) : CartStorage {
    override fun read(userId: String): String? =
        defaults.stringForKey(cartStorageKey(KEY_SNAPSHOT, userId))

    override fun write(userId: String, value: String) {
        defaults.setObject(value, forKey = cartStorageKey(KEY_SNAPSHOT, userId))
    }
}

@Composable
actual fun rememberCartStorage(): CartStorage =
    remember { IosCartStorage(NSUserDefaults.standardUserDefaults) }
