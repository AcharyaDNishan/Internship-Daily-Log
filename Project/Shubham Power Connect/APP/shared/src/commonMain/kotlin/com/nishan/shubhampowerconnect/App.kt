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
    var userPhone by remember { mutableStateOf("") }
    var userUid by remember { mutableStateOf("") }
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
                        LoginScreen(
                            modifier = modifier,
                         { navController.navigate("signin") },
                                 { navController.navigate("home")},
                        )
                    }
                    composable("signin") {
                        SigninScr(
                            modifier = modifier,
                            onFirstButtonClick = { navController.navigate("login") },
                            otp = { phone ->
                                userPhone = phone
                                navController.navigate("otp")
                            },
                            termsandcon = {navController.navigate("terms")}
                        )
                    }
                    composable("otp") {
                        OTPCheck(
                            modifier = modifier,
                            phoneNumber = userPhone,
                            password = { uid, phone ->
                                if (uid.isNotBlank()) userUid = uid
                                if (phone.isNotBlank()) userPhone = phone
                                navController.navigate("passset")
                            }
                        )
                    }
                    composable("passset") {
                        PassSet(
                            modifier = modifier,
                            uid = userUid,
                            phoneNumber = userPhone,
                            profileset = { navController.navigate("profileset") }
                        )
                    }
                    composable("profileset") {
                        ProfileSet(
                            modifier = modifier,
                            uid = userUid,
                            phoneNumber = userPhone,
                            home = { navController.navigate("home")}
                        )
                    }
                    composable("home") {
                        HomeScreen(
                            modifier = modifier,
                            uid = userUid,
                            phoneNumber = userPhone,
                            cartv = { navController.navigate("cartview")},
                            profilev = { navController.navigate("profileview")},
                            {navController.navigate("productdet")}
                        )
                    }
                                    composable("cartview") {
                                        CartScreen(
                                            modifier = modifier,
                                            uid = userUid,
                                            phoneNumber = userPhone,
                                            homev = { navController.navigate("home")},
                                            profilev = { navController.navigate("profileview")}
                                        )
                                    }
                                    composable("profileview") {
                                        ProfileScreen(
                                            modifier = modifier,
                                            uid = userUid,
                                            phoneNumber = userPhone,
                                            cartv = { navController.navigate("cartview")},
                                            homev = { navController.navigate("home")},
                                            logout={ navController.navigate("start")},
                                            proedit = {navController.navigate("proedit")},
                                            termsandcon = {navController.navigate("terms")},
                                            invoicehis = {navController.navigate("invoicehis")},
                                            trackorder = {navController.navigate("trackorder")},
                                            {navController.navigate("chat")}
                                        )
                                    }
                                    composable("proedit") {
                                        ProfileEdit(
                                            modifier = modifier,
                                            uid = userUid,
                                            phoneNumber = userPhone,
                                            { navController.navigate("profileview")}
                                        )
                                    }
                                    composable("terms") {
                                        TermsandCondition(
                                            modifier = modifier,
                                            { navController.popBackStack()}
                                        )
                                    }
                                    composable("invoicehis") {
                                        InvoiceHis(
                                            modifier = modifier,
                                            { navController.popBackStack()}
                                        )
                                    }
                                    composable("trackorder") {
                                        TrackOrder(
                                            modifier = modifier,
                                            { navController.popBackStack()}
                                        )
                                    }
                                    composable("chat") {
                                        AdminListScreen(
                                            modifier = modifier,
                                            { navController.popBackStack()}
                                        )
                                    }
                                    composable("productdet") {
                                        ProductDetailScreen(
                                            modifier = modifier,
                                            { navController.popBackStack()}
                                        )
                                    }
                }
            }
        }
    }
}
