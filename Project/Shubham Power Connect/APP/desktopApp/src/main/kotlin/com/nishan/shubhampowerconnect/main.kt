package com.nishan.shubhampowerconnect

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Shubham Power Connect",
    ) {
        App()
    }
}