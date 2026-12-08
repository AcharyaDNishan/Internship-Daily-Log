package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** Desktop JVMs have no standard geolocation API, so no coordinates are captured. */
private object JvmLocationFetcher : LocationFetcher {
    override suspend fun currentLocation(): Coordinates? = null
}

@Composable
actual fun rememberLocationFetcher(): LocationFetcher = remember { JvmLocationFetcher }
