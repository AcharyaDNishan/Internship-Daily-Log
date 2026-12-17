package com.nishan.shubhampowerconnect

import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType

/** Uploads a product image chosen in the admin form and returns its public URL. */
interface ProductImageUploader {
    suspend fun uploadProductImage(productName: String, imageBytes: ByteArray): String
}

class SupabaseProductImageUploader : ProductImageUploader {
    override suspend fun uploadProductImage(productName: String, imageBytes: ByteArray): String {
        val slug = productName
            .lowercase()
            .map { if (it.isLetterOrDigit()) it else '_' }
            .joinToString("")
            .trim('_')
            .ifBlank { "product" }
            .take(40)
        val path = "${slug}_${getCurrentTimeMillis()}.jpg"
        val bucket = supabase.storage.from(PRODUCT_IMAGE_BUCKET)
        bucket.upload(path, imageBytes) {
            upsert = true
            contentType = ContentType.Image.JPEG
        }
        return bucket.publicUrl(path)
    }
}
