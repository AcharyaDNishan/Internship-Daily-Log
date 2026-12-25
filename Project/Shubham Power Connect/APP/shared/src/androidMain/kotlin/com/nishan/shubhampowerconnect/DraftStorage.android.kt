package com.nishan.shubhampowerconnect

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

private const val DRAFT_PREFS_NAME = "shubham_power_connect_drafts"

private class AndroidDraftStorage(private val prefs: SharedPreferences) : DraftStorage {
    override fun read(key: String): String? = prefs.getString(key, null)

    override fun write(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }
}

@Composable
actual fun rememberDraftStorage(): DraftStorage {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        AndroidDraftStorage(context.getSharedPreferences(DRAFT_PREFS_NAME, Context.MODE_PRIVATE))
    }
}
