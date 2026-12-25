package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSUserDefaults

private const val DRAFT_KEY_PREFIX = "shubham_draft_"

private class IosDraftStorage(private val defaults: NSUserDefaults) : DraftStorage {
    override fun read(key: String): String? = defaults.stringForKey(DRAFT_KEY_PREFIX + key)

    override fun write(key: String, value: String) {
        defaults.setObject(value, forKey = DRAFT_KEY_PREFIX + key)
    }

    override fun remove(key: String) {
        defaults.removeObjectForKey(DRAFT_KEY_PREFIX + key)
    }
}

@Composable
actual fun rememberDraftStorage(): DraftStorage =
    remember { IosDraftStorage(NSUserDefaults.standardUserDefaults) }
