package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.writeToFile

private const val SESSION_FILE = "session.json"

private class IosSessionStorage : SessionStorage {
    private val path: String
        get() {
            val documents = NSSearchPathForDirectoriesInDomains(
                NSDocumentDirectory,
                NSUserDomainMask,
                true,
            ).first() as String
            return "$documents/$SESSION_FILE"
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
actual fun rememberSessionStorage(): SessionStorage = remember { IosSessionStorage() }

/** Saved user id for the APNs delegate. Null when signed out. */
internal fun savedIosSessionUid(): String? = runCatching {
    SessionStore.load(IosSessionStorage())?.uid
}.getOrNull()
