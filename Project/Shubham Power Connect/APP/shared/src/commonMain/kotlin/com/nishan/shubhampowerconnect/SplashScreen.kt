package com.nishan.shubhampowerconnect

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.jetbrains.compose.resources.painterResource
import shubhampowerconnect.shared.generated.resources.Res
import shubhampowerconnect.shared.generated.resources.app_logo

@Composable
fun SplashSc(
    modifier: Modifier = Modifier,
    onTimeout: (SavedSession?) -> Unit = {}
) {
    val sessionStorage = rememberSessionStorage()
    val viewModel: SplashViewModel = viewModel { SplashViewModel(sessionStorage) }
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(state.ready) {
        if (state.ready) onTimeout(state.session)
    }
    val spokeCount = 12
    val transition = rememberInfiniteTransition(label = "spinner")
    val activeIndex by transition.animateFloat(
        initialValue = 0f,
        targetValue = spokeCount.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spokeIndex"
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF93051B),
                        Color(0xFFC41036),
                        Color(0xFFC62A4E)
                    )
                )
            )
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.size(100.dp)) {
            val strokeWidth = 8.dp.toPx()
            val innerRadius = 22.dp.toPx()
            val outerRadius = 42.dp.toPx()
            for (i in 0 until spokeCount) {
                val angle = i * (360f / spokeCount)
                val distanceFromHead = (activeIndex.toInt() - i + spokeCount) % spokeCount
                val alpha = (1f - (distanceFromHead.toFloat() / spokeCount)).coerceIn(0.08f, 1f)

                rotate(degrees = angle) {
                    drawLine(
                        color = Color(0xFFEAEAEA).copy(alpha = alpha),
                        start = Offset(x = center.x, y = center.y + innerRadius),
                        end = Offset(x = center.x, y = center.y + outerRadius),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Preview(showSystemUi = true)
@Composable
fun SplashPreview() {
    SplashSc()
}
