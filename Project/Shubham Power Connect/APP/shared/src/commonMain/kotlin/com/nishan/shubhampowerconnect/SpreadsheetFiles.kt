package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable

/**
 * One row of the spreadsheet exchanged between the admin table and Excel.
 * Import only applies [price] and [stock]; the other columns are context.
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

/** Codec for .xlsx files; null on platforms without a spreadsheet engine (web). */
expect fun productSheetCodec(): ProductSheetCodec?

/** False where the platform cannot open/save .xlsx files, so the buttons are hidden. */
expect val spreadsheetFilesSupported: Boolean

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
