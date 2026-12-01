package com.nishan.shubhampowerconnect.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path

@Composable
fun WaveBG(){

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        val topLightWave = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.48f)
            cubicTo(
                x1 = w * 0.88f, y1 = h * 0.44f,
                x2 = w * 0.56f, y2 = h * 0.32f,
                x3 = 0f, y3 = h * 0.38f
            )
            close()
        }
        drawPath(path = topLightWave, color = Color(0xFFC62A4E))

        val topPrimaryWave = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.25f)
            cubicTo(
                x1 = w * 0.65f, y1 = h * 0.08f,
                x2 = w * 0.40f, y2 = h * 0.31f,
                x3 = 0f, y3 = h * 0.33f
            )
            close()
        }
        drawPath(path = topPrimaryWave, color = Color(0xFF93051B))

        val bottomWave = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.90f)
            cubicTo(
                x1 = w * 0.35f, y1 = h * 0.90f,
                x2 = w * 0.58f, y2 = h * 0.79f,
                x3 = w, y3 = h * 0.85f
            )
            lineTo(w, h)
            close()
        }
        drawPath(path = bottomWave, color = Color(0xFF93051B))
    }
}