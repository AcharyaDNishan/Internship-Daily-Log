package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.browser.window
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Uses the browser's geolocation API. The browser only reports a position after the
 * user grants permission; a denial resolves to null so profile saving still works.
 */
private class JsLocationFetcher : LocationFetcher {

    override suspend fun currentLocation(): Coordinates? = suspendCancellableCoroutine { continuation ->
        val geolocation = window.asDynamic().navigator.geolocation
        if (geolocation == null) {
            continuation.resume(null)
            return@suspendCancellableCoroutine
        }
        try {
            geolocation.getCurrentPosition(
                { position: dynamic ->
                    val coords = position.coords
                    if (continuation.isActive) {
                        continuation.resume(
                            Coordinates(
                                latitude = (coords.latitude as Number).toDouble(),
                                longitude = (coords.longitude as Number).toDouble(),
                            )
                        )
                    }
                },
                { _: dynamic ->
                    if (continuation.isActive) continuation.resume(null)
                },
            )
        } catch (_: Throwable) {
            if (continuation.isActive) continuation.resume(null)
        }
    }
}

@Composable
actual fun rememberLocationFetcher(): LocationFetcher = remember { JsLocationFetcher() }
