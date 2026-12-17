package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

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

@Composable
actual fun rememberProfileUploader(): ProfileUploader {
    return remember { SupabaseProfileUploader() }
}
