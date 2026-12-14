package com.nishan.shubhampowerconnect.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path

/**
 * Background for the profile page: a deep red curved header on a white page.
 */
@Composable
fun ProfilePageBG(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(color = Color.White)

        val headerHeight = h * 0.30f

        val header = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, headerHeight - h * 0.02f)
            cubicTo(
                x1 = w * 0.72f, y1 = headerHeight + h * 0.035f,
                x2 = w * 0.30f, y2 = headerHeight + h * 0.02f,
                x3 = 0f, y3 = headerHeight - h * 0.01f
            )
            close()
        }
        drawPath(
            path = header,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF93051B), Color(0xFF6A0513)),
                start = Offset(0f, 0f),
                end = Offset(w, headerHeight)
            )
        )

        // Slightly brighter glow in the upper right, like the reference.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFC62A4E).copy(alpha = 0.35f), Color.Transparent),
                center = Offset(w * 0.85f, h * 0.02f),
                radius = w * 0.75f
            ),
            size = Size(w, headerHeight)
        )
    }
}
