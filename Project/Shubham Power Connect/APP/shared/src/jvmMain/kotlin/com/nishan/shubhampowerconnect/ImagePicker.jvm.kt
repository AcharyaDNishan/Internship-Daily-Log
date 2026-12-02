package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

class JvmImagePickerLauncher(
    private val onImagePicked: (ByteArray?) -> Unit
) : ImagePickerLauncher {
    override fun launch() {
        val chooser = JFileChooser()
        chooser.fileFilter = FileNameExtensionFilter("Images", "jpg", "jpeg", "png", "webp", "gif")
        val result = chooser.showOpenDialog(null)
        if (result == JFileChooser.APPROVE_OPTION) {
            val file = chooser.selectedFile
            onImagePicked(file.readBytes())
        } else {
            onImagePicked(null)
        }
    }
}

@Composable
actual fun rememberImagePickerLauncher(onImagePicked: (ByteArray?) -> Unit): ImagePickerLauncher {
    return remember { JvmImagePickerLauncher(onImagePicked) }
}

class JvmProfileUploader : ProfileUploader {
    override suspend fun uploadProfilePhoto(uid: String, photoBytes: ByteArray): String {
        throw UnsupportedOperationException("Profile picture upload is not supported on desktop")
    }
}

@Composable
actual fun rememberProfileUploader(): ProfileUploader {
    return remember { JvmProfileUploader() }
}
