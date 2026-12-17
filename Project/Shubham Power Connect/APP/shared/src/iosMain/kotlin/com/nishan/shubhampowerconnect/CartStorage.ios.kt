package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSUserDefaults

private const val KEY_SNAPSHOT = "cart_snapshot"

private class IosCartStorage(private val defaults: NSUserDefaults) : CartStorage {
    override fun read(): String? = defaults.stringForKey(KEY_SNAPSHOT)

    override fun write(value: String) {
        defaults.setObject(value, forKey = KEY_SNAPSHOT)
    }
}

@Composable
actual fun rememberCartStorage(): CartStorage =
    remember { IosCartStorage(NSUserDefaults.standardUserDefaults) }
