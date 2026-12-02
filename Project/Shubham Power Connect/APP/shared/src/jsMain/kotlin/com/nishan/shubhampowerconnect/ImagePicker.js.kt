package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.storage.Data
import dev.gitlive.firebase.storage.storage
import dev.gitlive.firebase.storage.storageMetadata
import org.khronos.webgl.Uint8Array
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

class JsProfileUploader : ProfileUploader {
    override suspend fun uploadProfilePhoto(uid: String, photoBytes: ByteArray): String {
        val ref = Firebase.storage.reference
            .child("profile_pictures/${uid}_${getCurrentTimeMillis()}.jpg")
        val data = Uint8Array(photoBytes.size)
        data.set(photoBytes.toTypedArray())
        ref.putData(Data(data), storageMetadata { contentType = "image/jpeg" })
        return ref.getDownloadUrl()
    }
}

@Composable
actual fun rememberProfileUploader(): ProfileUploader {
    return remember { JsProfileUploader() }
}
