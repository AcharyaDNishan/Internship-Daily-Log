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
    // Session lives in memory for the running app; signing in sets these values.
    var userPhone by remember { mutableStateOf("") }
    var userUid by remember { mutableStateOf("") }
    var userRole by remember { mutableStateOf(Roles.CUSTOMER) }
    var isNewAccount by remember { mutableStateOf(false) }
    val isAdmin = userRole == Roles.ADMIN
    // Captured once: changing this later would rebuild the nav graph and reset the
    // back stack, which used to throw freshly signed-up users straight to home.
    val startDestination = remember { if (userUid.isNotBlank()) "home" else "start" }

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
                    startDestination = startDestination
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
                            onSecondButtonClick = { navController.navigate("signin") },
                            onLoggedIn = { uid, phone, role ->
                                isNewAccount = false
                                userUid = uid
                                userPhone = phone
                                userRole = role
                                navController.navigate("home") {
                                    popUpTo(navController.graph.startDestinationId) { inclusive = true }
                                }
                            },
                        )
                    }
                    composable("signin") {
                        SigninScr(
                            modifier = modifier,
                            onFirstButtonClick = { navController.navigate("login") },
                            onPhoneSubmit = { phone ->
                                isNewAccount = true
                                userPhone = phone
                                userUid = userIdForPhone(phone)
                                userRole = Roles.CUSTOMER
                                navController.navigate("passset")
                            },
                            termsandcon = { navController.navigate("terms") }
                        )
                    }
                    composable("passset") {
                        PassSet(
                            modifier = modifier,
                            uid = userUid,
                            phoneNumber = userPhone,
                            profileset = {
                                if (isNewAccount) {
                                    navController.navigate("profileset")
                                } else {
                                    navController.navigate("home") {
                                        popUpTo(navController.graph.startDestinationId) { inclusive = true }
                                    }
                                }
                            }
                        )
                    }
                    composable("profileset") {
                        ProfileSet(
                            modifier = modifier,
                            uid = userUid,
                            phoneNumber = userPhone,
                            home = {
                                navController.navigate("home") {
                                    popUpTo(navController.graph.startDestinationId) { inclusive = true }
                                }
                            }
                        )
                    }
                    composable("home") {
                        HomeScreen(
                            modifier = modifier,
                            uid = userUid,
                            phoneNumber = userPhone,
                            cartv = { navController.navigate("cartview") },
                            profilev = { navController.navigate("profileview") },
                            { navController.navigate("productdet") }
                        )
                    }
                    composable("cartview") {
                        CartScreen(
                            modifier = modifier,
                            uid = userUid,
                            phoneNumber = userPhone,
                            homev = { navController.navigate("home") },
                            profilev = { navController.navigate("profileview") }
                        )
                    }
                    composable("profileview") {
                        ProfileScreen(
                            modifier = modifier,
                            uid = userUid,
                            phoneNumber = userPhone,
                            cartv = { navController.navigate("cartview") },
                            homev = { navController.navigate("home") },
                            logout = {
                                userUid = ""
                                userPhone = ""
                                userRole = Roles.CUSTOMER
                                navController.navigate("start") {
                                    popUpTo(navController.graph.startDestinationId) { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                            proedit = { navController.navigate("proedit") },
                            termsandcon = { navController.navigate("terms") },
                            invoicehis = { navController.navigate("invoicehis") },
                            trackorder = { navController.navigate("trackorder") },
                            { navController.navigate("chat") },
                            { navController.navigate("admin") },
                            isAdmin = isAdmin
                        )
                    }
                    composable("proedit") {
                        ProfileEdit(
                            modifier = modifier,
                            uid = userUid,
                            phoneNumber = userPhone,
                            { navController.navigate("profileview") }
                        )
                    }
                    composable("terms") {
                        TermsandCondition(
                            modifier = modifier,
                            { navController.popBackStack() }
                        )
                    }
                    composable("invoicehis") {
                        InvoiceHis(
                            modifier = modifier,
                            { navController.popBackStack() }
                        )
                    }
                    composable("trackorder") {
                        TrackOrder(
                            modifier = modifier,
                            { navController.popBackStack() }
                        )
                    }
                    composable("chat") {
                        AdminListScreen(
                            modifier = modifier,
                            { navController.popBackStack() }
                        )
                    }
                    composable("productdet") {
                        ProductDetailScreen(
                            modifier = modifier,
                            { navController.popBackStack() }
                        )
                    }
                    composable("admin") {
                        if (isAdmin) {
                            AdminPannel(
                                modifier = modifier,
                                { navController.navigate("addcategory") },
                                { navController.navigate("addproduct") },
                                { navController.navigate("addgrade") },
                                { navController.navigate("addbrand") },
                                { navController.navigate("viewall") },
                                { navController.navigate("addbanners") },
                                { navController.navigate("createadmin") }
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("createadmin") {
                        if (isAdmin) {
                            AddAdmin(
                                modifier = modifier,
                                adminUid = userUid,
                                back = { navController.popBackStack() }
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("addcategory") {
                        AddCategory(
                            modifier,
                            { navController.navigate("veiwallcat") },
                            { navController.popBackStack() },
                        )
                    }
                    composable("addproduct") {
                        AddProduct(
                            modifier,
                            { navController.navigate("veiwallpro") },
                            { navController.popBackStack() },
                        )
                    }
                    composable("addgrade") {
                        AddGrade(
                            modifier,
                            { navController.navigate("veiwallgrade") },
                            { navController.popBackStack() },
                        )
                    }
                    composable("addbrand") {
                        AddBrand(
                            modifier,
                            { navController.navigate("veiwallbra") },
                            { navController.popBackStack() },
                        )
                    }
                    composable("viewallcat") {
                        ViewAllCategory(
                            modifier,
                            { navController.popBackStack() },
                        )
                    }
                    composable("viewallpro") {
                        ViewAllProducts(
                            modifier,
                            { navController.popBackStack() },
                        )
                    }
                    composable("viewallgrade") {
                        ViewAllGrade(
                            modifier,
                            { navController.popBackStack() },
                        )
                    }
                    composable("viewallbra") {
                        ViewAllBrands(
                            modifier,
                            { navController.popBackStack() },
                        )
                    }
                }
            }

        }
    }
}