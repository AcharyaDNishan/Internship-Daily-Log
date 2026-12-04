package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable

/** Uploads the profile picture chosen by the user and returns its download URL. */
interface ProfileUploader {
    /**
     * Uploads [photoBytes] to Firebase Storage under the given [uid]
     * and returns the public download URL.
     *
     * Throws if the upload fails.
     */
    suspend fun uploadProfilePhoto(uid: String, photoBytes: ByteArray): String
}

@Composable
expect fun rememberProfileUploader(): ProfileUploader
