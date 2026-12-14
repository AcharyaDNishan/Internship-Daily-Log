package com.nishan.shubhampowerconnect.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Home page background: white paper with a soft red glow in the lower right
 * and faint curved light streaks across it.
 */
@Composable
fun HomeScreenBG(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(color = Color.White)

        // Broad pink haze spreading from the middle right.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFC62A4E).copy(alpha = 0.30f),
                    Color(0xFFC62A4E).copy(alpha = 0.10f),
                    Color.Transparent
                ),
                center = Offset(w * 0.98f, h * 0.58f),
                radius = w * 1.20f
            )
        )

        // Brighter red pooling in the bottom right corner.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFD0122B).copy(alpha = 0.65f),
                    Color(0xFFD0122B).copy(alpha = 0.20f),
                    Color.Transparent
                ),
                center = Offset(w * 1.02f, h * 1.04f),
                radius = w * 0.95f
            )
        )

        // Pale curved streak sweeping across the middle of the page.
        val streak = Path().apply {
            moveTo(-w * 0.15f, h * 0.60f)
            cubicTo(
                x1 = w * 0.20f, y1 = h * 0.38f,
                x2 = w * 0.62f, y2 = h * 0.44f,
                x3 = w * 1.10f, y3 = h * 0.20f
            )
        }
        drawPath(
            path = streak,
            color = Color.White.copy(alpha = 0.45f),
            style = Stroke(width = w * 0.10f)
        )

        val lowerStreak = Path().apply {
            moveTo(-w * 0.15f, h * 0.86f)
            cubicTo(
                x1 = w * 0.25f, y1 = h * 0.62f,
                x2 = w * 0.70f, y2 = h * 0.66f,
                x3 = w * 1.10f, y3 = h * 0.44f
            )
        }
        drawPath(
            path = lowerStreak,
            color = Color.White.copy(alpha = 0.30f),
            style = Stroke(width = w * 0.14f)
        )
    }
}
