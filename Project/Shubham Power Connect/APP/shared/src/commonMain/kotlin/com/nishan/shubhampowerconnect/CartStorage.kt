package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable

interface CartStorage {
    fun read(): String?
    fun write(value: String)
}

@Composable
expect fun rememberCartStorage(): CartStorage
