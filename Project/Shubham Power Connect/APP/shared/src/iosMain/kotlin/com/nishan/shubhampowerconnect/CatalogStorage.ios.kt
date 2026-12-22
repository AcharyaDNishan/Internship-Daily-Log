package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.writeToFile

private const val CATALOG_FILE = "catalog.json"

private class IosCatalogStorage : CatalogStorage {
    private val path: String
        get() {
            val directory = NSSearchPathForDirectoriesInDomains(
                NSApplicationSupportDirectory,
                NSUserDomainMask,
                true,
            ).first() as String
            runCatching {
                NSFileManager.defaultManager.createDirectoryAtPath(
                    directory,
                    withIntermediateDirectories = true,
                    attributes = null,
                    error = null,
                )
            }
            return "$directory/$CATALOG_FILE"
        }

    override fun read(): String? = runCatching {
        if (!NSFileManager.defaultManager.fileExistsAtPath(path)) return null
        NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null)
    }.getOrNull()

    override fun write(value: String) {
        runCatching {
            (value as NSString).writeToFile(
                path,
                atomically = true,
                encoding = NSUTF8StringEncoding,
                error = null,
            )
        }
    }

    override fun clear() {
        runCatching { NSFileManager.defaultManager.removeItemAtPath(path, error = null) }
    }
}

@Composable
actual fun rememberCatalogStorage(): CatalogStorage = remember { IosCatalogStorage() }
