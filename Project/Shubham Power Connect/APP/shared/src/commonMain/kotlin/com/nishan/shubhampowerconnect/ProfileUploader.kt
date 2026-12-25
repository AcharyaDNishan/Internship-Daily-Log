package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import io.github.jan.supabase.storage.storage

/** Uploads the profile picture chosen by the user and returns its stable object URL. */
interface ProfileUploader {
    /**
     * Uploads [photoBytes] to Supabase Storage under the given [uid]
     * and returns the stable object URL stored in the profile.
     *
     * Throws if the upload fails.
     */
    suspend fun uploadProfilePhoto(uid: String, photoBytes: ByteArray): String
}

/** Shared uploader; every platform can use it because the Supabase client is multiplatform. */
class SupabaseProfileUploader : ProfileUploader {
    override suspend fun uploadProfilePhoto(uid: String, photoBytes: ByteArray): String {
        val type = validateImageUpload(photoBytes)
        // One folder per user; the storage policy only lets that user write here.
        val path = "$uid/${getCurrentTimeMillis()}.${type.extension}"
        val bucket = supabase.storage.from(PROFILE_PICTURE_BUCKET)
        bucket.upload(path, photoBytes) {
            upsert = true
            contentType = type.contentType
        }
        return bucket.publicUrl(path)
    }
}

@Composable
expect fun rememberProfileUploader(): ProfileUploader
