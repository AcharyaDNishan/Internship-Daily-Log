package com.nishan.shubhampowerconnect

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

@Composable
fun App(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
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
                NavHost(
                    navController = navController,
                    startDestination = "start"
                ) {
                    composable("start") {
                        StartPage(
                            modifier = modifier,
                            onFirstButtonClick = { navController.navigate("login") },
                            onSecondButtonClick = { navController.navigate("signin") }
                        )
                    }
                    composable("login") {
                        LoginScreen(modifier = modifier,
                        onSecondButtonClick = { navController.navigate("signin") })
                    }
                    composable("signin") {
                        SigninScr(modifier = modifier,
                        onFirstButtonClick = { navController.navigate("login") })
                    }
                }
            }
        }
    }
}
