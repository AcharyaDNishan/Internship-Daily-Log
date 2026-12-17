package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

actual val spreadsheetFilesSupported: Boolean = true

@Composable
actual fun rememberSpreadsheetPicker(onPicked: (ByteArray?) -> Unit): SpreadsheetPickerLauncher {
    // The dialog object outlives recompositions, so always call the newest callback.
    val currentOnPicked = rememberUpdatedState(onPicked)
    return remember {
        object : SpreadsheetPickerLauncher {
            override fun launch() {
                val chooser = JFileChooser().apply {
                    fileFilter = FileNameExtensionFilter("Excel workbook (*.xlsx)", "xlsx")
                }
                val callback = currentOnPicked.value
                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                    callback(runCatching { chooser.selectedFile.readBytes() }.getOrNull())
                } else {
                    callback(null)
                }
            }
        }
    }
}

@Composable
actual fun rememberSpreadsheetSaver(): SpreadsheetSaver {
    return remember {
        object : SpreadsheetSaver {
            override fun save(bytes: ByteArray, fileName: String) {
                val chooser = JFileChooser().apply {
                    fileFilter = FileNameExtensionFilter("Excel workbook (*.xlsx)", "xlsx")
                    selectedFile = File(fileName)
                }
                if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
                    val target = chooser.selectedFile
                    val file = if (target.extension.equals("xlsx", ignoreCase = true)) {
                        target
                    } else {
                        File(target.parentFile, "${target.name}.xlsx")
                    }
                    runCatching { file.writeBytes(bytes) }
                }
            }
        }
    }
}
