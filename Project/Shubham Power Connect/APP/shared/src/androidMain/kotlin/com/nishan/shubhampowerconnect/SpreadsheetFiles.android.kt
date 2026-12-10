package com.nishan.shubhampowerconnect

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

private const val XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

actual val spreadsheetFilesSupported: Boolean = true

@Composable
actual fun rememberSpreadsheetPicker(onPicked: (ByteArray?) -> Unit): SpreadsheetPickerLauncher {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        val bytes = uri?.let { picked ->
            runCatching {
                context.contentResolver.openInputStream(picked)?.use { it.readBytes() }
            }.getOrNull()
        }
        onPicked(bytes)
    }
    return remember(launcher) {
        object : SpreadsheetPickerLauncher {
            override fun launch() {
                launcher.launch(arrayOf(XLSX_MIME, "application/vnd.ms-excel", "text/csv"))
            }
        }
    }
}

@Composable
actual fun rememberSpreadsheetSaver(): SpreadsheetSaver {
    val context = LocalContext.current
    var pendingBytes by remember { mutableStateOf<ByteArray?>(null) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(XLSX_MIME),
    ) { uri: Uri? ->
        val bytes = pendingBytes
        pendingBytes = null
        if (uri != null && bytes != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            }
        }
    }
    return remember(launcher) {
        object : SpreadsheetSaver {
            override fun save(bytes: ByteArray, fileName: String) {
                pendingBytes = bytes
                launcher.launch(fileName)
            }
        }
    }
}
