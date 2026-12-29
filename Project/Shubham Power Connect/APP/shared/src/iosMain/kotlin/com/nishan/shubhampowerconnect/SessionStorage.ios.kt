package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionComplete
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.writeToFile

private const val SESSION_FILE = "session.json"

/**
 * iOS session file. It lives in Application Support, is excluded from backups
 * and asks iOS to encrypt it at rest with the device passcode.
 */
private class IosSessionStorage : SessionStorage {
    private val directory: String
        get() = NSSearchPathForDirectoriesInDomains(
            NSApplicationSupportDirectory,
            NSUserDomainMask,
            true,
        ).first() as String

    private val path: String
        get() = "$directory/$SESSION_FILE"

    private fun ensureDirectory(): Boolean {
        val manager = NSFileManager.defaultManager
        if (manager.fileExistsAtPath(directory)) return true
        // New files inside the folder inherit this protection, so the session
        // file is never written unprotected.
        return manager.createDirectoryAtPath(
            directory,
            withIntermediateDirectories = true,
            attributes = mapOf(NSFileProtectionKey to NSFileProtectionComplete),
            error = null,
        )
    }

    override fun read(): String? = runCatching {
        if (!NSFileManager.defaultManager.fileExistsAtPath(path)) return@runCatching null
        NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null)
    }.getOrNull()

    override fun write(value: String) {
        runCatching {
            if (!ensureDirectory()) return
            (value as NSString).writeToFile(
                path,
                atomically = true,
                encoding = NSUTF8StringEncoding,
                error = null,
            )
            NSFileManager.defaultManager.setAttributes(
                mapOf(NSFileProtectionKey to NSFileProtectionComplete),
                ofItemAtPath = path,
                error = null,
            )
            NSURL.fileURLWithPath(path).setResourceValue(
                true,
                forKey = NSURLIsExcludedFromBackupKey,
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
internal fun savedIosSessionUid(): String? {
    val session = runCatching { SessionStore.load(IosSessionStorage()) }.getOrNull() ?: return null
    AppSession.setToken(session.accessToken)
    return session.uid
}
