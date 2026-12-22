package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Storefront catalog snapshot written to the device so the shop opens with the
 * last known products before the network answers.
 */
@Serializable
data class CatalogSnapshot(
    val savedAtMillis: Long,
    val products: List<Product> = emptyList(),
    val brands: List<Brand> = emptyList(),
    val categories: List<Category> = emptyList(),
    val grades: List<Grade> = emptyList(),
    val banners: List<Banner> = emptyList(),
    val deals: List<Deal> = emptyList(),
    val dealProductIds: Set<String> = emptySet(),
)

/** Durable slot for the catalog snapshot, mirroring [SessionStorage]. */
interface CatalogStorage {
    fun read(): String?
    fun write(value: String)
    fun clear()
}

@Composable
expect fun rememberCatalogStorage(): CatalogStorage

/**
 * Encoding and age rules for the catalog cache.
 *
 * Invalidation rules:
 * - A snapshot is fresh for 5 minutes. While fresh, [CatalogRepository.refresh]
 *   returns the cached data without a network call.
 * - After 5 minutes the snapshot is stale. The next refresh fetches from the
 *   server, and on failure the stale data stays on screen.
 * - A saved snapshot is usable for at most 24 hours after it was saved. Older,
 *   corrupt or clock-rolled-back snapshots are deleted on load.
 * - Admin catalog, deal, banner and stock edits mark the cache stale at once.
 * - Sign-out clears the in-memory state and the saved snapshot.
 */
object CatalogCache {
    const val FRESH_MILLIS: Long = 5L * 60L * 1000L
    const val MAX_AGE_MILLIS: Long = 24L * 60L * 60L * 1000L

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(snapshot: CatalogSnapshot): String? =
        runCatching { json.encodeToString(snapshot) }.getOrNull()

    /** Decodes a saved snapshot, or returns null when it is corrupt or too old. */
    fun decode(raw: String?, nowMillis: Long): CatalogSnapshot? {
        if (raw.isNullOrBlank()) return null
        val snapshot = runCatching { json.decodeFromString<CatalogSnapshot>(raw) }.getOrNull()
            ?: return null
        return if (isUsable(snapshot.savedAtMillis, nowMillis)) snapshot else null
    }

    fun isFresh(savedAtMillis: Long, nowMillis: Long): Boolean =
        nowMillis >= savedAtMillis && nowMillis - savedAtMillis < FRESH_MILLIS

    fun isUsable(savedAtMillis: Long, nowMillis: Long): Boolean =
        nowMillis >= savedAtMillis && nowMillis - savedAtMillis < MAX_AGE_MILLIS
}
