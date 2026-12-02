package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable

interface ImagePickerLauncher {
    fun launch()
}


@Composable
expect fun rememberImagePickerLauncher(onImagePicked: (ByteArray?) -> Unit): ImagePickerLauncher
