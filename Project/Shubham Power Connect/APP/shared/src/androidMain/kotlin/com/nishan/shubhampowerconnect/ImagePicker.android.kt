package com.nishan.shubhampowerconnect

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.storage.Data
import dev.gitlive.firebase.storage.storage
import dev.gitlive.firebase.storage.storageMetadata

@Composable
actual fun rememberImagePickerLauncher(onImagePicked: (ByteArray?) -> Unit): ImagePickerLauncher {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        val bytes = uri?.let { picked ->
            context.contentResolver.openInputStream(picked)?.use { it.readBytes() }
        }
        onImagePicked(bytes)
    }
    return remember(launcher) {
        object : ImagePickerLauncher {
            override fun launch() {
                launcher.launch("image/*")
            }
        }
    }
}

class AndroidProfileUploader : ProfileUploader {
    override suspend fun uploadProfilePhoto(uid: String, photoBytes: ByteArray): String {
        val ref = Firebase.storage.reference
            .child("profile_pictures/${uid}_${getCurrentTimeMillis()}.jpg")
        ref.putData(Data(photoBytes), storageMetadata { contentType = "image/jpeg" })
        return ref.getDownloadUrl()
    }
}

@Composable
actual fun rememberProfileUploader(): ProfileUploader {
    return remember { AndroidProfileUploader() }
}
