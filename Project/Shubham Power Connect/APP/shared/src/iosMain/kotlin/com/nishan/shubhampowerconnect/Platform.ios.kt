package com.nishan.shubhampowerconnect

import platform.Foundation.NSDate
import platform.Foundation.NSTimeZone
import platform.UIKit.UIDevice

class IOSPlatform: Platform {
    override val name: String = UIDevice.currentDevice.systemName() + " " + UIDevice.currentDevice.systemVersion
}

actual fun getPlatform(): Platform = IOSPlatform()

actual fun isWebBuild(): Boolean = false

@Suppress("DEPRECATION", "DEPRECATION_ERROR")
actual fun getCurrentTimeMillis(): Long = kotlin.system.getTimeMillis()

actual fun localTimezoneOffsetMs(epochMillis: Long): Long {
    val date = NSDate(timeIntervalSince1970 = epochMillis / 1000.0)
    return NSTimeZone.localTimeZone.secondsFromGMTForDate(date).toLong() * 1000L
}
