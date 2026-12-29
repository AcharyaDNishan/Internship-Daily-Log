package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable

/**
 * One row of the spreadsheet exchanged between the admin table and Excel.
 * Import matches a row by id and then by name, and applies every column. A
 * row with no match becomes a new product. A blank [brand], [category] or
 * [grade] is saved as null.
 */
data class ProductSheetRow(
    val id: String,
    val name: String,
    val brand: String,
    val category: String,
    val grade: String,
    val price: Double,
    val stock: Int,
    val active: Boolean,
)

interface ProductSheetCodec {
    fun encode(rows: List<ProductSheetRow>): ByteArray
    fun decode(bytes: ByteArray): List<ProductSheetRow>
}

/**
 * One row of the spreadsheet exchanged for the brand/category/grade tables.
 * [country] is used by brands; [exclusive] and [brand] by categories and grades.
 */
data class CatalogSheetRow(
    val id: String,
    val name: String,
    val country: String = "",
    val exclusive: Boolean = false,
    val brand: String = "",
    val active: Boolean = true,
)

interface CatalogSheetCodec {
    fun encode(kind: CatalogKind, rows: List<CatalogSheetRow>): ByteArray
    fun decode(kind: CatalogKind, bytes: ByteArray): List<CatalogSheetRow>
}

/** Codec for .xlsx files; null on platforms without a spreadsheet engine. */
expect fun productSheetCodec(): ProductSheetCodec?

expect fun catalogSheetCodec(): CatalogSheetCodec?

/** False where the platform cannot open/save .xlsx files, so the buttons are hidden. */
expect val spreadsheetFilesSupported: Boolean

private const val BASE64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

/** Base64 text used to move exported bytes into a browser download. */
internal fun ByteArray.encodeBase64(): String {
    if (isEmpty()) return ""
    val out = StringBuilder((size + 2) / 3 * 4)
    var index = 0
    while (index < size) {
        val first = this[index++].toInt() and 0xFF
        val hasSecond = index < size
        val second = if (hasSecond) this[index++].toInt() and 0xFF else 0
        val hasThird = index < size
        val third = if (hasThird) this[index++].toInt() and 0xFF else 0
        val triple = (first shl 16) or (second shl 8) or third
        out.append(BASE64_ALPHABET[(triple shr 18) and 63])
        out.append(BASE64_ALPHABET[(triple shr 12) and 63])
        out.append(if (hasSecond) BASE64_ALPHABET[(triple shr 6) and 63] else '=')
        out.append(if (hasThird) BASE64_ALPHABET[triple and 63] else '=')
    }
    return out.toString()
}

interface SpreadsheetPickerLauncher {
    fun launch()
}

interface SpreadsheetSaver {
    fun save(bytes: ByteArray, fileName: String)
}

@Composable
expect fun rememberSpreadsheetPicker(onPicked: (ByteArray?) -> Unit): SpreadsheetPickerLauncher

@Composable
expect fun rememberSpreadsheetSaver(): SpreadsheetSaver
