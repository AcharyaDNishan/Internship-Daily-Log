package com.nishan.shubhampowerconnect

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

@Composable
fun App(modifier: Modifier = Modifier) {
    var showSplash by remember { mutableStateOf(true) }
    MaterialTheme {
        Crossfade(
            targetState = showSplash,
            animationSpec = tween(durationMillis = 700),
            label = "SplashToSignIn"
        ) { isSplash ->
            if (isSplash) {
                SplashSc(onTimeout = { showSplash = false })
            } else {
                StartPage(
                    onFirstButtonClick = LoginScreen(modifier=modifier),
                    onSecondButtonClick = SigninScr(modifier=modifier)
                )
                )
            }
        }
    }
}
