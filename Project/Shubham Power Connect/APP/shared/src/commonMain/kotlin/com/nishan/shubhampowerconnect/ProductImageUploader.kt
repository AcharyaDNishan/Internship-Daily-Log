package com.nishan.shubhampowerconnect

import io.github.jan.supabase.storage.storage

/** Uploads a product image chosen in the admin form and returns its stable object URL. */
interface ProductImageUploader {
    suspend fun uploadProductImage(productName: String, imageBytes: ByteArray): String
}

class SupabaseProductImageUploader : ProductImageUploader {
    override suspend fun uploadProductImage(productName: String, imageBytes: ByteArray): String {
        val type = validateImageUpload(imageBytes)
        // Keep the object name ASCII so accented names and emoji still upload
        // cleanly; the product keeps its full Unicode name in the database.
        val slug = productName
            .lowercase()
            .map { if (it in 'a'..'z' || it in '0'..'9') it else '_' }
            .joinToString("")
            .trim('_')
            .ifBlank { "product" }
            .take(40)
        val path = "${slug}_${getCurrentTimeMillis()}.${type.extension}"
        val bucket = supabase.storage.from(PRODUCT_IMAGE_BUCKET)
        bucket.upload(path, imageBytes) {
            upsert = true
            contentType = type.contentType
        }
        // The bucket is private; screens swap this stored object URL for a
        // short-lived signed URL before showing the picture.
        return bucket.publicUrl(path)
    }
}
