package com.nishan.shubhampowerconnect

import web.navigator.navigator

class JsPlatform: Platform {
    private val userAgent = navigator.userAgent
    private val browserList = listOf("Chrome", "Firefox", "Safari", "Edge")

    override val name: String = userAgent.findAnyOf(browserList, ignoreCase = true)
            ?.let { (startIndex) -> userAgent.substring(startIndex).substringBefore(" ") }
            ?: "Unknown"
}

actual fun getPlatform(): Platform = JsPlatform()

actual fun isWebBuild(): Boolean = true

actual fun getCurrentTimeMillis(): Long = kotlin.js.Date.now().toLong()

actual fun localTimezoneOffsetMs(epochMillis: Long): Long =
    -kotlin.js.Date(epochMillis.toDouble()).getTimezoneOffset().toLong() * 60_000L