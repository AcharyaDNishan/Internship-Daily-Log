package com.nishan.shubhampowerconnect

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

/** True on browser builds (JavaScript and WebAssembly). */
expect fun isWebBuild(): Boolean

expect fun getCurrentTimeMillis(): Long

/**
 * Offset of this device's local time zone from UTC at [epochMillis], in
 * milliseconds. Positive east of UTC (Nepal is +20,700,000). Use it only to
 * format a stored UTC timestamp for display; stored values stay unchanged.
 */
expect fun localTimezoneOffsetMs(epochMillis: Long): Long
