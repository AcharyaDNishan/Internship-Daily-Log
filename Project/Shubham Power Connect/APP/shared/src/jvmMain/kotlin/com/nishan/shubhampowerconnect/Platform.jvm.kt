package com.nishan.shubhampowerconnect

class JVMPlatform: Platform {
    override val name: String = "Java ${System.getProperty("java.version")}"
}

actual fun getPlatform(): Platform = JVMPlatform()

actual fun isWebBuild(): Boolean = false

actual fun getCurrentTimeMillis(): Long = System.currentTimeMillis()

actual fun localTimezoneOffsetMs(epochMillis: Long): Long =
    java.util.TimeZone.getDefault().getOffset(epochMillis).toLong()