package com.nishan.shubhampowerconnect.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path

private val DeepMaroon = Color(0xFF24030A)
private val MaroonGlow = Color(0xFF480814)
private val MaroonAccent = Color(0xFFC62A4E)

/**
 * Dark maroon wave background used by the start / splash page.
 */
@Composable
fun StartPageBG(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    0f to DeepMaroon,
                    0.35f to Color(0xFF33040E),
                    0.62f to MaroonGlow,
                    1f to Color(0xFF2A0209)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft red glow in the lower middle / right of the screen.
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(MaroonAccent.copy(alpha = 0.20f), Color.Transparent),
                    center = Offset(w * 0.70f, h * 0.64f),
                    radius = w * 1.10f
                )
            )

            // Faint sweeping band across the upper middle.
            val upperBand = Path().apply {
                moveTo(0f, h * 0.40f)
                cubicTo(w * 0.32f, h * 0.26f, w * 0.66f, h * 0.36f, w, h * 0.46f)
                lineTo(w, h * 0.56f)
                cubicTo(w * 0.66f, h * 0.46f, w * 0.32f, h * 0.38f, 0f, h * 0.50f)
                close()
            }
            drawPath(path = upperBand, color = MaroonAccent.copy(alpha = 0.08f))

            // Main wave line crossing the middle of the screen.
            val middleWaves = Path().apply {
                moveTo(0f, h * 0.57f)
                cubicTo(w * 0.28f, h * 0.49f, w * 0.58f, h * 0.53f, w, h * 0.66f)
                lineTo(w, h * 0.79f)
                cubicTo(w * 0.58f, h * 0.66f, w * 0.28f, h * 0.60f, 0f, h * 0.70f)
                close()
            }
            drawPath(path = middleWaves, color = MaroonAccent.copy(alpha = 0.10f))

            // Brighter crest just below it.
            val lowerCrest = Path().apply {
                moveTo(0f, h * 0.70f)
                cubicTo(w * 0.30f, h * 0.62f, w * 0.60f, h * 0.68f, w, h * 0.78f)
                lineTo(w, h * 0.86f)
                cubicTo(w * 0.60f, h * 0.76f, w * 0.30f, h * 0.71f, 0f, h * 0.79f)
                close()
            }
            drawPath(path = lowerCrest, color = MaroonAccent.copy(alpha = 0.12f))

            // Darkening waves towards the bottom edge.
            val bottomShade = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * 0.88f)
                cubicTo(w * 0.35f, h * 0.84f, w * 0.62f, h * 0.92f, w, h * 0.90f)
                lineTo(w, h)
                close()
            }
            drawPath(path = bottomShade, color = DeepMaroon.copy(alpha = 0.55f))
        }
    }
}
