package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable

/** Device coordinates saved alongside the user's profile. */
data class Coordinates(val latitude: Double, val longitude: Double) {
    /** 0/0 means "no location captured", matching the database default. */
    val isUsable: Boolean get() = latitude != 0.0 || longitude != 0.0
}

interface LocationFetcher {
    /**
     * Best-effort device location. Returns null when the platform has no location
     * support, the user denied the permission, or no fix could be obtained.
     */
    suspend fun currentLocation(): Coordinates?
}

@Composable
expect fun rememberLocationFetcher(): LocationFetcher
