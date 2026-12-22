@file:OptIn(ExperimentalWasmJsInterop::class)

package com.nishan.shubhampowerconnect

import kotlin.JsFun
import kotlin.js.ExperimentalWasmJsInterop

class WasmJsPlatform : Platform {
    override val name: String = "WebAssembly"
}

actual fun getPlatform(): Platform = WasmJsPlatform()

@JsFun("() => Date.now()")
private external fun jsNow(): Double

actual fun getCurrentTimeMillis(): Long = jsNow().toLong()
