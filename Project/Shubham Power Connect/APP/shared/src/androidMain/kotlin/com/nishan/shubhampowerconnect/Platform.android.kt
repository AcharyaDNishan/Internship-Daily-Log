package com.nishan.shubhampowerconnect

import android.os.Build

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

actual fun isWebBuild(): Boolean = false

actual fun getCurrentTimeMillis(): Long = System.currentTimeMillis()

actual fun localTimezoneOffsetMs(epochMillis: Long): Long =
    java.util.TimeZone.getDefault().getOffset(epochMillis).toLong()