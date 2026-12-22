@file:OptIn(ExperimentalWasmJsInterop::class)

package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.JsFun
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.JsArray
import kotlin.js.JsNumber
import kotlin.js.get
import kotlin.js.length
import kotlin.js.toInt
import web.dom.document
import web.events.Event
import web.events.EventHandler
import web.events.ProgressEvent
import web.file.FileReader
import web.html.HTMLInputElement
import web.html.InputType
import web.html.file

@JsFun("(buffer) => Array.from(new Uint8Array(buffer))")
private external fun jsByteArray(buffer: JsAny): JsArray<JsNumber>

private fun JsAny.toBytes(): ByteArray? = runCatching {
    val array = jsByteArray(this)
    ByteArray(array.length) { index -> array[index]!!.toInt().toByte() }
}.getOrNull()

class WasmImagePickerLauncher(
    private val onImagePicked: (ByteArray?) -> Unit,
) : ImagePickerLauncher {
    override fun launch() {
        val input = document.createElement("input").unsafeCast<HTMLInputElement>()
        input.type = InputType.file
        input.accept = "image/*"
        input.onchange = EventHandler { _: Event ->
            val file = input.files?.item(0)
            if (file != null) {
                val reader = FileReader()
                reader.onload = EventHandler { _: ProgressEvent ->
                    val result = reader.result
                    onImagePicked(result?.toBytes())
                }
                reader.readAsArrayBuffer(file)
            }
        }
        input.click()
    }
}

@Composable
actual fun rememberImagePickerLauncher(onImagePicked: (ByteArray?) -> Unit): ImagePickerLauncher {
    return remember { WasmImagePickerLauncher(onImagePicked) }
}

@Composable
actual fun rememberProfileUploader(): ProfileUploader {
    return remember { SupabaseProfileUploader() }
}
