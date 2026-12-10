package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * The xlsx codec works on iOS, but the document picker is not wired yet
 * (same state as the iOS image picker in this app), so the buttons stay hidden.
 */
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
