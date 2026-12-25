@file:OptIn(ExperimentalWasmJsInterop::class)

package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlin.JsFun
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.JsArray
import kotlin.js.JsNumber
import kotlin.js.get
import kotlin.js.length
import kotlin.js.toInt
import web.dom.document
import web.events.Event
import web.events.EventHandler
import web.events.ProgressEvent
import web.file.FileReader
import web.html.HTMLInputElement
import web.html.InputType
import web.html.file

@JsFun("(buffer) => Array.from(new Uint8Array(buffer))")
private external fun jsByteArray(buffer: JsAny): JsArray<JsNumber>

private fun JsAny.toBytes(): ByteArray? = runCatching {
    val array = jsByteArray(this)
    ByteArray(array.length) { index -> array[index]!!.toInt().toByte() }
}.getOrNull()

@JsFun(
    """(data, name) => {
        const binary = atob(data);
        const bytes = new Uint8Array(binary.length);
        for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
        const blob = new Blob([bytes], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' });
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = name;
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        setTimeout(() => URL.revokeObjectURL(url), 1000);
    }"""
)
private external fun triggerDownload(data: String, name: String)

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
                input.type = InputType.file
                input.accept = ".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                input.onchange = EventHandler { _: Event ->
                    val file = input.files?.item(0)
                    if (file == null) {
                        currentOnPicked.value(null)
                        return@EventHandler
                    }
                    val reader = FileReader()
                    reader.onload = EventHandler { _: ProgressEvent ->
                        currentOnPicked.value(reader.result?.toBytes())
                    }
                    reader.onerror = EventHandler { _: Event -> currentOnPicked.value(null) }
                    reader.readAsArrayBuffer(file)
                }
                input.click()
            }
        }
    }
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
