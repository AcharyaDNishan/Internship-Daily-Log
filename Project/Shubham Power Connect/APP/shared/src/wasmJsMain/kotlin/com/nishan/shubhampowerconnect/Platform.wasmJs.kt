@file:OptIn(ExperimentalWasmJsInterop::class)

package com.nishan.shubhampowerconnect

import kotlin.JsFun
import kotlin.js.ExperimentalWasmJsInterop

class WasmJsPlatform : Platform {
    override val name: String = "WebAssembly"
}

actual fun getPlatform(): Platform = WasmJsPlatform()

actual fun isWebBuild(): Boolean = true

@JsFun("() => Date.now()")
private external fun jsNow(): Double

@JsFun("(ms) => new Date(ms).getTimezoneOffset()")
private external fun jsTimezoneOffsetMinutes(ms: Double): Double

actual fun getCurrentTimeMillis(): Long = jsNow().toLong()

actual fun localTimezoneOffsetMs(epochMillis: Long): Long =
    (-jsTimezoneOffsetMinutes(epochMillis.toDouble()) * 60_000.0).toLong()
