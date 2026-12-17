package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType

/** Uploads the profile picture chosen by the user and returns its public URL. */
interface ProfileUploader {
    /**
     * Uploads [photoBytes] to Supabase Storage under the given [uid]
     * and returns the public download URL.
     *
     * Throws if the upload fails.
     */
    suspend fun uploadProfilePhoto(uid: String, photoBytes: ByteArray): String
}

/** Shared uploader; every platform can use it because the Supabase client is multiplatform. */
class SupabaseProfileUploader : ProfileUploader {
    override suspend fun uploadProfilePhoto(uid: String, photoBytes: ByteArray): String {
        val path = "profile_pictures/${uid}_${getCurrentTimeMillis()}.jpg"
        val bucket = supabase.storage.from(PROFILE_PICTURE_BUCKET)
        bucket.upload(path, photoBytes) {
            upsert = true
            contentType = ContentType.Image.JPEG
        }
        return bucket.publicUrl(path)
    }
}

@Composable
expect fun rememberProfileUploader(): ProfileUploader
