package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.io.File

private const val SESSION_FILE = "session.json"

private class JvmSessionStorage(private val file: File) : SessionStorage {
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
actual fun rememberSessionStorage(): SessionStorage = remember {
    JvmSessionStorage(
        File(System.getProperty("user.home"), ".shubham-power-connect/$SESSION_FILE")
    )
}
