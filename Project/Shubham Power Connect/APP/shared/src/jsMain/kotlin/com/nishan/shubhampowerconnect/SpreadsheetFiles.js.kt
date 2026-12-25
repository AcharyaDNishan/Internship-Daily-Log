package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import web.dom.document
import web.events.Event
import web.events.EventHandler
import web.events.ProgressEvent
import web.file.FileReader
import web.html.HTMLInputElement

actual fun productSheetCodec(): ProductSheetCodec? = PureProductSheetCodec()

actual fun catalogSheetCodec(): CatalogSheetCodec? = PureCatalogSheetCodec()

actual val spreadsheetFilesSupported: Boolean = true

@Composable
actual fun rememberSpreadsheetPicker(onPicked: (ByteArray?) -> Unit): SpreadsheetPickerLauncher {
    val currentOnPicked = rememberUpdatedState(onPicked)
    return remember {
        object : SpreadsheetPickerLauncher {
            override fun launch() {
                val input = document.createElement("input").unsafeCast<HTMLInputElement>()
                input.type = "file".unsafeCast<web.html.InputType>()
                input.accept = ".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                input.onchange = EventHandler { _: Event ->
                    val file = input.files?.item(0)
                    if (file == null) {
                        currentOnPicked.value(null)
                        return@EventHandler
                    }
                    val reader = FileReader()
                    reader.onload = EventHandler { _: ProgressEvent ->
                        val result = reader.result
                        if (result != null) {
                            val bytes = runCatching {
                                val array = js.typedarrays.Int8Array(result.unsafeCast<js.buffer.ArrayBuffer>())
                                ByteArray(array.length) { index -> array[index] }
                            }.getOrNull()
                            currentOnPicked.value(bytes)
                        } else {
                            currentOnPicked.value(null)
                        }
                    }
                    reader.onerror = EventHandler { _: Event -> currentOnPicked.value(null) }
                    reader.readAsArrayBuffer(file)
                }
                input.click()
            }
        }
    }
}

private fun triggerDownload(base64: String, fileName: String) {
    val run = js(
        """(function(data, name) {
            var binary = atob(data);
            var bytes = new Uint8Array(binary.length);
            for (var i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
            var blob = new Blob([bytes], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' });
            var url = URL.createObjectURL(blob);
            var link = document.createElement('a');
            link.href = url;
            link.download = name;
            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);
            setTimeout(function() { URL.revokeObjectURL(url); }, 1000);
        })"""
    )
    run(base64, fileName)
}

@Composable
actual fun rememberSpreadsheetSaver(): SpreadsheetSaver {
    return remember {
        object : SpreadsheetSaver {
            override fun save(bytes: ByteArray, fileName: String) {
                triggerDownload(bytes.encodeBase64(), fileName)
            }
        }
    }
}
