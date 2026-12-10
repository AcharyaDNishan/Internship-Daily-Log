package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable

/**
 * One durable string slot for the cart snapshot. Each platform supplies its own
 * store (preferences, user defaults, local storage), so the cart engine stays
 * platform-agnostic and only deals with serialized state.
 */
interface CartStorage {
    fun read(): String?
    fun write(value: String)
}

@Composable
expect fun rememberCartStorage(): CartStorage
