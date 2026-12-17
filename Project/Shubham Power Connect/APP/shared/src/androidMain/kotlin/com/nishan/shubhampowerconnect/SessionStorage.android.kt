package com.nishan.shubhampowerconnect

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.File

private const val SESSION_FILE = "session.json"

private class AndroidSessionStorage(private val file: File) : SessionStorage {
    override fun read(): String? = runCatching {
        if (file.exists()) file.readText() else null
    }.getOrNull()

    override fun write(value: String) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(value)
        }
    }

    override fun clear() {
        runCatching { if (file.exists()) file.delete() }
    }
}

@Composable
actual fun rememberSessionStorage(): SessionStorage {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        AndroidSessionStorage(File(context.filesDir, SESSION_FILE))
    }
}

/** Saved user id for background code such as the push service. Null when signed out. */
internal fun savedSessionUid(context: Context): String? = runCatching {
    SessionStore.load(AndroidSessionStorage(File(context.filesDir, SESSION_FILE)))?.uid
}.getOrNull()
