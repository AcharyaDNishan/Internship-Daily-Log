package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** Kexcel publishes no Wasm artifact, so xlsx import/export is unavailable on the web app. */
actual fun productSheetCodec(): ProductSheetCodec? = null

actual fun catalogSheetCodec(): CatalogSheetCodec? = null

actual val spreadsheetFilesSupported: Boolean = false

@Composable
actual fun rememberSpreadsheetPicker(onPicked: (ByteArray?) -> Unit): SpreadsheetPickerLauncher {
    return remember {
        object : SpreadsheetPickerLauncher {
            override fun launch() = onPicked(null)
        }
    }
}

@Composable
actual fun rememberSpreadsheetSaver(): SpreadsheetSaver {
    return remember {
        object : SpreadsheetSaver {
            override fun save(bytes: ByteArray, fileName: String) = Unit
        }
    }
}
