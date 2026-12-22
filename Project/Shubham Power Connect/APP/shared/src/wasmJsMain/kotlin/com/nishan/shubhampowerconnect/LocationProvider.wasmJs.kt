package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import web.geolocation.getCurrentPosition
import web.navigator.navigator

/**
 * Uses the browser's geolocation API. The browser only reports a position after the
 * user grants permission; a denial resolves to null so profile saving still works.
 */
private class WasmLocationFetcher : LocationFetcher {

    override suspend fun currentLocation(): Coordinates? = try {
        val position = navigator.geolocation.getCurrentPosition()
        Coordinates(
            latitude = position.coords.latitude,
            longitude = position.coords.longitude,
        )
    } catch (_: Throwable) {
        null
    }
}

@Composable
actual fun rememberLocationFetcher(): LocationFetcher = remember { WasmLocationFetcher() }
