package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.io.File

private const val CATALOG_FILE = "catalog.json"

private class JvmCatalogStorage(private val file: File) : CatalogStorage {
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
actual fun rememberCatalogStorage(): CatalogStorage = remember {
    JvmCatalogStorage(
        File(System.getProperty("user.home"), ".shubham-power-connect/$CATALOG_FILE")
    )
}
