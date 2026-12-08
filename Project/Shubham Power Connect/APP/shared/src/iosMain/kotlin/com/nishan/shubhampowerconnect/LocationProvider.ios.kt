@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.useContents
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLLocationAccuracyHundredMeters
import platform.Foundation.NSError
import platform.darwin.NSObject
import kotlin.coroutines.resume

// CLLocationManager keeps only a weak reference to its delegate, so hold it here
// until the single location request finishes.
private val activeLocationDelegates = mutableListOf<Any>()

private class IosLocationFetcher : LocationFetcher {

    override suspend fun currentLocation(): Coordinates? = suspendCancellableCoroutine { continuation ->
        val manager = CLLocationManager()
        val delegate = object : NSObject(), CLLocationManagerDelegateProtocol {
            override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
                manager.delegate = null
                activeLocationDelegates.remove(this)
                val location = didUpdateLocations.lastOrNull() as? CLLocation
                val coordinates = location?.coordinate?.useContents { Coordinates(latitude, longitude) }
                if (continuation.isActive) continuation.resume(coordinates)
            }

            override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
                manager.delegate = null
                activeLocationDelegates.remove(this)
                if (continuation.isActive) continuation.resume(null)
            }
        }

        manager.delegate = delegate
        manager.desiredAccuracy = kCLLocationAccuracyHundredMeters
        activeLocationDelegates.add(delegate)
        manager.requestWhenInUseAuthorization()
        manager.requestLocation()

        continuation.invokeOnCancellation {
            manager.delegate = null
            activeLocationDelegates.remove(delegate)
        }
    }
}

@Composable
actual fun rememberLocationFetcher(): LocationFetcher = remember { IosLocationFetcher() }
