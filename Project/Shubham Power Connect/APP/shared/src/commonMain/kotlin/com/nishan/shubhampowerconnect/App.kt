package com.nishan.shubhampowerconnect

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nishan.shubhampowerconnect.ui.AuthScreen
import com.nishan.shubhampowerconnect.viewmodel.AuthViewModel
import com.nishan.shubhampowerconnect.viewmodel.OrderViewModel
import com.nishan.shubhampowerconnect.viewmodel.ProductViewModel
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import shubhampowerconnect.composeapp.generated.resources.Res
import shubhampowerconnect.composeapp.generated.resources.app_logo

@Composable
fun App(
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel? = null,
    productViewModel: ProductViewModel? = null,
    orderViewModel: OrderViewModel? = null,
    onSendOtpRequested: ((String) -> Unit)? = null
) {
    var showSplash by remember { mutableStateOf(true) }
    MaterialTheme {
        if (showSplash) {
            SplashScreen(
                modifier = modifier,
                onTimeout = { showSplash = false }
            )
        } else {
            AuthScreen()
        }
    }
}

@Composable
fun SplashScreen(
    modifier: Modifier = Modifier,
    onTimeout: () -> Unit = {}
) {
    LaunchedEffect(Unit) {
        delay(5000L)
        onTimeout()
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
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(Res.drawable.app_logo),
            contentDescription = "App Logo",
            modifier = Modifier.size(120.dp),
            contentScale = ContentScale.Fit
        )
        Spacer(modifier = Modifier.height(24.dp))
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
                        color = Color(0xFFE70729).copy(alpha = alpha),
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
    SplashScreen()
}
