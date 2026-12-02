package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.storage.Data
import dev.gitlive.firebase.storage.storage
import dev.gitlive.firebase.storage.storageMetadata
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData

class IOSImagePickerLauncher(
    private val onImagePicked: (ByteArray?) -> Unit
) : ImagePickerLauncher {
    override fun launch() {
        onImagePicked(null)
    }
}

@Composable
actual fun rememberImagePickerLauncher(onImagePicked: (ByteArray?) -> Unit): ImagePickerLauncher {
    return remember { IOSImagePickerLauncher(onImagePicked) }
}

@OptIn(ExperimentalForeignApi::class)
class IOSProfileUploader : ProfileUploader {
    override suspend fun uploadProfilePhoto(uid: String, photoBytes: ByteArray): String {
        require(photoBytes.isNotEmpty()) { "Nothing to upload" }
        val nsData = photoBytes.usePinned { pinned ->
            NSData.create(bytes = pinned.addressOf(0), length = photoBytes.size.toULong())
        }
        val ref = Firebase.storage.reference
            .child("profile_pictures/${uid}_${getCurrentTimeMillis()}.jpg")
        ref.putData(Data(nsData), storageMetadata { contentType = "image/jpeg" })
        return ref.getDownloadUrl()
    }
}

@Composable
actual fun rememberProfileUploader(): ProfileUploader {
    return remember { IOSProfileUploader() }
}
