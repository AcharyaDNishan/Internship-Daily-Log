package com.nishan.shubhampowerconnect

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

class AndroidImagePickerLauncher(
    private val onLaunch: () -> Unit
) : ImagePickerLauncher {
    override fun launch() {
        onLaunch()
    }
}

@Composable
actual fun rememberImagePickerLauncher(onImagePicked: (ByteArray?) -> Unit): ImagePickerLauncher {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val bytes = inputStream?.readBytes()
                inputStream?.close()
                onImagePicked(bytes)
            } catch (e: Exception) {
                onImagePicked(null)
            }
        } else {
            onImagePicked(null)
        }
    }
    return remember(launcher) {
        AndroidImagePickerLauncher {
            launcher.launch("image/*")
        }
    }
}
