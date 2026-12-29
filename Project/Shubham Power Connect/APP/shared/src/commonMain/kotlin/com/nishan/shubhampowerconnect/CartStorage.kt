package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable

/**
 * Stores one cart snapshot per account. The key includes the account id, so a
 * second person who signs in on the same device never sees or edits the first
 * person's cart. A signed-out device uses a "guest" key.
 */
interface CartStorage {
    fun read(userId: String): String?
    fun write(userId: String, value: String)
}

/** Storage key for one account. Blank id means the guest cart. */
internal fun cartStorageKey(base: String, userId: String): String {
    val id = userId.trim()
    return if (id.isBlank()) "${base}_guest" else "${base}_$id"
}

@Composable
expect fun rememberCartStorage(): CartStorage
