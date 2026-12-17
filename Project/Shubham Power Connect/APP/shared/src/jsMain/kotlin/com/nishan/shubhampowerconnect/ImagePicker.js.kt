package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import web.dom.document
import web.events.Event
import web.events.EventHandler
import web.file.FileReader
import web.html.HTMLInputElement

class JsImagePickerLauncher(
    private val onImagePicked: (ByteArray?) -> Unit
) : ImagePickerLauncher {
    override fun launch() {
        val input = document.createElement("input").unsafeCast<HTMLInputElement>()
        input.type = "file".unsafeCast<web.html.InputType>()
        input.accept = "image/*"
        input.onchange = EventHandler { e: Event ->
            val file = input.files?.item(0)
            if (file != null) {
                val reader = FileReader()
                reader.onload = EventHandler { ev: web.events.ProgressEvent ->
                    val result = reader.result
                    if (result != null) {
                        try {
                            val int8Array = js.typedarrays.Int8Array(result.unsafeCast<js.buffer.ArrayBuffer>())
                            val bytes = ByteArray(int8Array.length) { i -> int8Array[i] }
                            onImagePicked(bytes)
                        } catch (_: Exception) {
                            onImagePicked(null)
                        }
                    } else {
                        onImagePicked(null)
                    }
                }
                reader.readAsArrayBuffer(file)
            }
        }
        input.click()
    }
}

@Composable
actual fun rememberImagePickerLauncher(onImagePicked: (ByteArray?) -> Unit): ImagePickerLauncher {
    return remember { JsImagePickerLauncher(onImagePicked) }
}

@Composable
actual fun rememberProfileUploader(): ProfileUploader {
    return remember { SupabaseProfileUploader() }
}
