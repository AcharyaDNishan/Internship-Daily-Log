package com.nishan.shubhampowerconnect

import platform.UIKit.UIDevice

class IOSPlatform: Platform {
    override val name: String = UIDevice.currentDevice.systemName() + " " + UIDevice.currentDevice.systemVersion
}

actual fun getPlatform(): Platform = IOSPlatform()

@Suppress("DEPRECATION", "DEPRECATION_ERROR")
actual fun getCurrentTimeMillis(): Long = kotlin.system.getTimeMillis()