package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.seconds

/**
 * Storage buckets are private. The database keeps the stable object URL that
 * [io.github.jan.supabase.storage.BucketApi.publicUrl] builds, and the UI turns
 * it into a short-lived signed URL right before showing the picture.
 */

private const val STORAGE_PUBLIC_MARKER = "/storage/v1/object/public/"
private const val SIGNED_URL_TTL_SECONDS = 3600L
private const val SIGNED_URL_CACHE_MILLIS = 55 * 60 * 1000L

/** The bucket and object path inside a stored Supabase object URL. */
data class StorageObjectRef(val bucket: String, val path: String)

private val signedUrlCache = mutableMapOf<String, Pair<String, Long>>()
private val signedUrlMutex = Mutex()

/** Splits a stored public-style object URL into its bucket and path. */
fun parseStorageObjectUrl(storedUrl: String): StorageObjectRef? {
    val index = storedUrl.indexOf(STORAGE_PUBLIC_MARKER)
    if (index < 0) return null
    val rest = storedUrl.substring(index + STORAGE_PUBLIC_MARKER.length)
        .substringBefore('?')
        .substringBefore('#')
    val slash = rest.indexOf('/')
    if (slash <= 0 || slash >= rest.lastIndex) return null
    val bucket = rest.substring(0, slash)
    val path = percentDecode(rest.substring(slash + 1))
    if (bucket.isBlank() || path.isBlank() || path.contains("..")) return null
    return StorageObjectRef(bucket, path)
}

/**
 * Returns a signed URL for a stored object URL, or the input unchanged when it
 * is not a Supabase Storage object URL. Successful results are cached for a
 * short time so lists of pictures do not sign every item on every redraw.
 */
suspend fun signedStorageUrl(storedUrl: String): String {
    if (storedUrl.isBlank()) return ""
    val ref = parseStorageObjectUrl(storedUrl) ?: return storedUrl
    val now = getCurrentTimeMillis()
    signedUrlMutex.withLock {
        val cached = signedUrlCache[storedUrl]
        if (cached != null && cached.second > now) return cached.first
    }
    return try {
        val signed = supabase.storage.from(ref.bucket)
            .createSignedUrl(ref.path, SIGNED_URL_TTL_SECONDS.seconds)
        signedUrlMutex.withLock {
            signedUrlCache[storedUrl] = signed to (now + SIGNED_URL_CACHE_MILLIS)
        }
        signed
    } catch (_: Exception) {
        storedUrl
    }
}

/** Compose helper: resolves [storedUrl] to a signed URL and recomputes when it changes. */
@Composable
fun rememberSignedStorageUrl(storedUrl: String): String {
    val needsSigning = remember(storedUrl) { parseStorageObjectUrl(storedUrl) != null }
    var resolved by remember(storedUrl) { mutableStateOf(if (needsSigning) "" else storedUrl) }
    LaunchedEffect(storedUrl) {
        resolved = signedStorageUrl(storedUrl)
    }
    return resolved
}

/** Downloads a stored object with the signed-in app client. */
suspend fun storageObjectBytes(storedUrl: String): ByteArray? {
    val ref = parseStorageObjectUrl(storedUrl) ?: return null
    return try {
        supabase.storage.from(ref.bucket).downloadAuthenticated(ref.path)
    } catch (_: Exception) {
        null
    }
}

/**
 * Compose helper for web: loads the picture bytes through the app client.
 * Browser image requests to a private storage bucket can fail, so the web
 * build downloads the file the same way it downloads other app data.
 * Returns null on other platforms.
 */
@Composable
fun rememberStorageImageBytesOnWeb(storedUrl: String): ByteArray? {
    var bytes by remember(storedUrl) { mutableStateOf<ByteArray?>(null) }
    LaunchedEffect(storedUrl) {
        bytes = if (storedUrl.isNotBlank() && isWebBuild()) storageObjectBytes(storedUrl) else null
    }
    return bytes
}

private fun percentDecode(value: String): String {
    if ('%' !in value) return value
    val out = StringBuilder()
    val bytes = ArrayList<Byte>()
    fun flush() {
        if (bytes.isNotEmpty()) {
            out.append(bytes.toByteArray().decodeToString())
            bytes.clear()
        }
    }
    var index = 0
    while (index < value.length) {
        val char = value[index]
        if (char == '%' && index + 2 < value.length) {
            val high = value[index + 1].digitToIntOrNull(16)
            val low = value[index + 2].digitToIntOrNull(16)
            if (high != null && low != null) {
                bytes.add(((high shl 4) or low).toByte())
                index += 3
                continue
            }
        }
        flush()
        out.append(char)
        index += 1
    }
    flush()
    return out.toString()
}
