package com.nishan.shubhampowerconnect

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.File

private const val CATALOG_FILE = "catalog.json"

private class AndroidCatalogStorage(private val file: File) : CatalogStorage {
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
actual fun rememberCatalogStorage(): CatalogStorage {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        AndroidCatalogStorage(File(context.filesDir, CATALOG_FILE))
    }
}
