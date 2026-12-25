package com.nishan.shubhampowerconnect

import io.ktor.http.ContentType

/** Largest picture accepted for any image upload, in bytes. */
const val MAX_IMAGE_UPLOAD_BYTES: Int = 5 * 1024 * 1024

/** Largest spreadsheet accepted for catalog import, in bytes. */
const val MAX_SPREADSHEET_UPLOAD_BYTES: Int = 5 * 1024 * 1024

/** Image formats the app accepts for uploads. */
enum class UploadImageType(
    val extension: String,
    val contentType: ContentType,
) {
    JPEG("jpg", ContentType.Image.JPEG),
    PNG("png", ContentType.Image.PNG),
    GIF("gif", ContentType.Image.GIF),
    WEBP("webp", ContentType.parse("image/webp")),
}

/** Checks the size and magic bytes of an image before any upload starts. */
fun validateImageUpload(
    bytes: ByteArray,
    maxBytes: Int = MAX_IMAGE_UPLOAD_BYTES,
): UploadImageType {
    if (bytes.isEmpty()) {
        throw IllegalArgumentException("Choose a picture first.")
    }
    if (bytes.size > maxBytes) {
        throw IllegalArgumentException(
            "That picture is too large. Choose a file under ${maxBytes / (1024 * 1024)} MB."
        )
    }
    return detectImageType(bytes)
        ?: throw IllegalArgumentException("Choose a JPG, PNG, WebP or GIF picture.")
}

/** True when the bytes start with a known image signature. */
fun detectImageType(bytes: ByteArray): UploadImageType? {
    if (bytes.size >= 3 &&
        bytes[0] == 0xFF.toByte() &&
        bytes[1] == 0xD8.toByte() &&
        bytes[2] == 0xFF.toByte()
    ) return UploadImageType.JPEG

    if (bytes.size >= 8 &&
        bytes[0] == 0x89.toByte() &&
        bytes[1] == 0x50.toByte() &&
        bytes[2] == 0x4E.toByte() &&
        bytes[3] == 0x47.toByte() &&
        bytes[4] == 0x0D.toByte() &&
        bytes[5] == 0x0A.toByte() &&
        bytes[6] == 0x1A.toByte() &&
        bytes[7] == 0x0A.toByte()
    ) return UploadImageType.PNG

    if (bytes.size >= 6 &&
        bytes[0] == 'G'.code.toByte() &&
        bytes[1] == 'I'.code.toByte() &&
        bytes[2] == 'F'.code.toByte() &&
        bytes[3] == '8'.code.toByte() &&
        (bytes[4] == '7'.code.toByte() || bytes[4] == '9'.code.toByte()) &&
        bytes[5] == 'a'.code.toByte()
    ) return UploadImageType.GIF

    if (bytes.size >= 12 &&
        bytes[0] == 'R'.code.toByte() &&
        bytes[1] == 'I'.code.toByte() &&
        bytes[2] == 'F'.code.toByte() &&
        bytes[3] == 'F'.code.toByte() &&
        bytes[8] == 'W'.code.toByte() &&
        bytes[9] == 'E'.code.toByte() &&
        bytes[10] == 'B'.code.toByte() &&
        bytes[11] == 'P'.code.toByte()
    ) return UploadImageType.WEBP

    return null
}

/** Checks the size and zip signature of an Excel .xlsx sheet before reading it. */
fun validateSpreadsheetUpload(
    bytes: ByteArray,
    maxBytes: Int = MAX_SPREADSHEET_UPLOAD_BYTES,
) {
    if (bytes.isEmpty()) {
        throw IllegalArgumentException("Choose a spreadsheet file first.")
    }
    if (bytes.size > maxBytes) {
        throw IllegalArgumentException(
            "That spreadsheet is too large. Choose a file under ${maxBytes / (1024 * 1024)} MB."
        )
    }
    if (bytes.size < 4 ||
        bytes[0] != 'P'.code.toByte() ||
        bytes[1] != 'K'.code.toByte()
    ) {
        throw IllegalArgumentException("Choose an Excel .xlsx file.")
    }
}
