package com.nishan.shubhampowerconnect

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

@Composable
fun App(modifier: Modifier = Modifier) {
    // Compose Multiplatform cannot rely on the platform service loader for network
    // images, so register Coil's Ktor fetcher once at the app root.
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .components { add(KtorNetworkFetcherFactory()) }
            .crossfade(true)
            .build()
    }
    // Restore the saved cart once, then keep the stored snapshot in sync with it.
    val cartStorage = rememberCartStorage()
    LaunchedEffect(cartStorage) {
        CartStore.restore(cartStorage.read())
        snapshotFlow { CartStore.snapshot() }.collect { cartStorage.write(it) }
    }

    // Keep screen content clear of the status bar, cutout and gesture bar.
    val screenModifier = modifier.safeDrawingPadding()
    val navController = rememberNavController()
    val sessionStorage = rememberSessionStorage()
    val appScope = rememberCoroutineScope()
    var showSplash by remember { mutableStateOf(true) }
    // Session lives in memory for the running app; signing in sets these values.
    var userPhone by remember { mutableStateOf("") }
    var userUid by remember { mutableStateOf("") }
    var userRole by remember { mutableStateOf(Roles.CUSTOMER) }
    var isNewAccount by remember { mutableStateOf(false) }
    val isAdmin = userRole == Roles.ADMIN
    // Used by the profile screen and by the blacklist notice shown instead of home.
    val signOut: () -> Unit = {
        // Deleting the file is enough for this device; the
        // launch also revokes the tokens server-side.
        appScope.launch { revokeSession(sessionStorage) }
        userUid = ""
        userPhone = ""
        userRole = Roles.CUSTOMER
        navController.navigate("start") {
            popUpTo("start") { inclusive = true }
            launchSingleTop = true
        }
    }
    // Re-evaluated when the splash ends: a saved session sends the user straight
    // to home. It then stays fixed so later changes cannot reset the back stack.
    val startDestination = remember(showSplash) {
        if (userUid.isNotBlank()) "home" else "start"
    }

    // Keep the unread badge in step: read it on sign-in and again each time
    // the database pushes a new notification for this user.
    LaunchedEffect(userUid) {
        if (userUid.isBlank()) {
            NotificationStore.clear()
            return@LaunchedEffect
        }
        NotificationStore.refresh(userUid)
        syncPushToken(userUid)
        try {
            notificationFlow(userUid).collect {
                NotificationStore.refresh(userUid)
            }
        } catch (_: Exception) {
            // The badge keeps the last count; screens refresh it on open.
        }
    }

    MaterialTheme {
        Crossfade(
            targetState = showSplash,
            animationSpec = tween(durationMillis = 700),
            label = "SplashToSignIn"
        ) { isSplash ->
            if (isSplash) {
                SplashSc(
                    onTimeout = { saved ->
                        if (saved != null) {
                            userUid = saved.uid
                            userPhone = saved.phoneNumber
                            userRole = saved.role
                        }
                        showSplash = false
                    }
                )
            } else {
                // Open the order or chat asked for by a notification tap once
                // the user is signed in and the navigation graph is ready.
                LaunchedEffect(NotificationNavigation.pending, userUid) {
                    if (userUid.isBlank()) return@LaunchedEffect
                    val target = NotificationNavigation.pending ?: return@LaunchedEffect
                    when (target.kind) {
                        "ORDER" -> {
                            NotificationNavigation.consume()
                            navController.navigate("trackorder?orderId=${target.orderId}") {
                                launchSingleTop = true
                            }
                        }
                        "CHAT" -> {
                            NotificationNavigation.consume()
                            navController.navigate("chatroom/${target.conversationId}") {
                                launchSingleTop = true
                            }
                        }
                    }
                }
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
                            onForgotPassword = { navController.navigate("forgotpassword") },
                            onLoggedIn = { session ->
                                isNewAccount = false
                                userUid = session.uid
                                userPhone = session.phoneNumber
                                userRole = session.role
                                SessionStore.save(sessionStorage, session)
                                syncPushToken(session.uid)
                                navController.navigate("home") {
                                    popUpTo("start") { inclusive = true }
                                }
                            },
                        )
                    }
                    composable("forgotpassword") {
                        ForgetPasswordScreen(
                            modifier = modifier,
                            onBackToLogin = { navController.popBackStack() }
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
                            profileset = { session ->
                                // Credentials are stored in the database at this point.
                                userUid = session.uid
                                userPhone = session.phoneNumber
                                userRole = session.role
                                SessionStore.save(sessionStorage, session)
                                syncPushToken(session.uid)
                                if (isNewAccount) {
                                    navController.navigate("profileset")
                                } else {
                                    navController.navigate("home") {
                                        popUpTo("start") { inclusive = true }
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
                                    popUpTo("start") { inclusive = true }
                                }
                            }
                        )
                    }
                    composable("home") {
                        // A blacklisted company sees the reason instead of the shop.
                        CompanyBlacklistGate(
                            uid = userUid,
                            modifier = modifier,
                            onLogout = signOut,
                        ) {
                            HomeScreen(
                                modifier = modifier,
                                uid = userUid,
                                phoneNumber = userPhone,
                                cartv = { navController.navigate("cartview") },
                                profilev = { navController.navigate("profileview") },
                                notifications = { navController.navigate("notifications") { launchSingleTop = true } },
                                productdt = { productId ->
                                    navController.navigate("productdet/$productId") {
                                        launchSingleTop = true
                                    }
                                },
                                dealv = { dealId ->
                                    navController.navigate("deal/$dealId") {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                    }
                    composable("cartview") {
                        CartScreen(
                            modifier = modifier,
                            uid = userUid,
                            phoneNumber = userPhone,
                            homev = { navController.navigate("home") },
                            profilev = { navController.navigate("profileview") },
                            notifications = { navController.navigate("notifications") { launchSingleTop = true } },
                            trackorderv = { navController.navigate("trackorder?orderId=") }
                        )
                    }
                    composable("profileview") {
                        ProfileScreen(
                            modifier = modifier,
                            uid = userUid,
                            phoneNumber = userPhone,
                            cartv = { navController.navigate("cartview") },
                            homev = { navController.navigate("home") },
                            logout = signOut,
                            proedit = { navController.navigate("proedit") },
                            termsandcon = { navController.navigate("terms") },
                            orderhistory = { navController.navigate("orderhistory") },
                            trackorder = { navController.navigate("trackorder?orderId=") },
                            { navController.navigate("chat") },
                            { navController.navigate("admin") },
                            isAdmin = isAdmin,
                            onOpenChat = { conversationId ->
                                navController.navigate("chatroom/$conversationId") {
                                    launchSingleTop = true
                                }
                            },
                            notifications = { navController.navigate("notifications") { launchSingleTop = true } }
                        )
                    }
                    composable("notifications") {
                        NotificationsScreen(
                            modifier = screenModifier,
                            uid = userUid,
                            back = { navController.popBackStack() },
                            onOpen = { item ->
                                NotificationNavigation.onTap(
                                    kind = item.kind,
                                    orderId = item.orderId,
                                    conversationId = item.conversationId,
                                )
                            }
                        )
                    }
                    composable("proedit") {
                        ProfileEdit(
                            modifier = modifier,
                            uid = userUid,
                            phoneNumber = userPhone,
                            backtoprofile = {
                                // Replace the profile screen so it reloads the saved values
                                // without stacking a new entry on every edit.
                                navController.navigate("profileview") {
                                    popUpTo("profileview") { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                    composable("terms") {
                        TermsandCondition(
                            modifier = screenModifier,
                            { navController.popBackStack() }
                        )
                    }
                    composable("orderhistory") {
                        OrderHistory(
                            modifier = screenModifier,
                            uid = userUid,
                            isAdmin = isAdmin,
                            back = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = "trackorder?orderId={orderId}",
                        arguments = listOf(navArgument("orderId") {
                            type = NavType.StringType
                            defaultValue = ""
                        })
                    ) { backStackEntry ->
                        TrackOrder(
                            modifier = screenModifier,
                            uid = userUid,
                            isAdmin = isAdmin,
                            initialOrderId = backStackEntry.arguments?.getString("orderId").orEmpty(),
                            back = { navController.popBackStack() }
                        )
                    }
                    composable("chat") {
                        ChatHomeScreen(
                            modifier = screenModifier,
                            uid = userUid,
                            isAdmin = isAdmin,
                            back = { navController.popBackStack() },
                            onOpenChat = { conversationId ->
                                navController.navigate("chatroom/$conversationId") {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                    composable(
                        route = "chatroom/{conversationId}",
                        arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        ChatScreen(
                            modifier = screenModifier,
                            uid = userUid,
                            conversationId = backStackEntry.arguments
                                ?.getString("conversationId").orEmpty(),
                            back = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = "deal/{dealId}",
                        arguments = listOf(navArgument("dealId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val dealId = backStackEntry.arguments?.getString("dealId").orEmpty()
                        DealScreen(
                            dealId = dealId,
                            modifier = screenModifier,
                            onBack = { navController.popBackStack() },
                            productdt = { productId ->
                                navController.navigate("productdet/$productId") {
                                    launchSingleTop = true
                                }
                            },
                        )
                    }
                    composable(
                        route = "productdet/{productId}",
                        arguments = listOf(navArgument("productId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val productId = backStackEntry.arguments?.getString("productId").orEmpty()
                        ProductDetailScreen(
                            modifier = screenModifier,
                            productId = productId,
                            onBackClick = { navController.popBackStack() },
                            onProductClick = { id ->
                                if (id != productId) {
                                    navController.navigate("productdet/$id") { launchSingleTop = true }
                                }
                            },
                        )
                    }
                    composable("admin") {
                        if (isAdmin) {
                            AdminPannel(
                                modifier = modifier,
                                addcategory = { navController.navigate("addcategory") },
                                addproduct = { navController.navigate("addproduct") },
                                addgrade = { navController.navigate("addgrade") },
                                addbrand = { navController.navigate("addbrand") },
                                viewall = { navController.navigate("viewall") },
                                addbanners = { navController.navigate("addbanners") },
                                managedeals = { navController.navigate("managedeals") },
                                createadmin = { navController.navigate("createadmin") },
                                forgetpassword = { navController.navigate("forgetpasswordprocess") },
                                viewcompany = { navController.navigate("viewcompany") },
                                messages = { navController.navigate("chat") },
                                paymentqr = { navController.navigate("paymentqr") },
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
                    composable("forgetpasswordprocess") {
                        if (isAdmin) {
                            ForgetPasswordProcess(
                                modifier = modifier,
                                adminUid = userUid,
                                back = { navController.popBackStack() }
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("viewcompany") {
                        if (isAdmin) {
                            ViewCompanies(
                                modifier = screenModifier,
                                adminUid = userUid,
                                back = { navController.popBackStack() }
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("paymentqr") {
                        if (isAdmin) {
                            ManagePaymentQr(
                                modifier = screenModifier,
                                adminUid = userUid,
                                back = { navController.popBackStack() }
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("addbanners") {
                        if (isAdmin) {
                            ManageBanners(
                                modifier = screenModifier,
                                adminUid = userUid,
                                back = { navController.popBackStack() }
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("managedeals") {
                        if (isAdmin) {
                            ManageDeals(
                                modifier = screenModifier,
                                adminUid = userUid,
                                back = { navController.popBackStack() }
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("addcategory") {
                        AddCategory(
                            modifier = modifier,
                            adminUid = userUid,
                            view = { navController.navigate("viewallcat") },
                            back = { navController.popBackStack() },
                        )
                    }
                    composable("addproduct") {
                        AddProduct(
                            modifier = modifier,
                            adminUid = userUid,
                            view = { navController.navigate("viewallpro") },
                            back = { navController.popBackStack() },
                        )
                    }
                    composable("addgrade") {
                        AddGrade(
                            modifier = modifier,
                            adminUid = userUid,
                            view = { navController.navigate("viewallgrade") },
                            back = { navController.popBackStack() },
                        )
                    }
                    composable("addbrand") {
                        AddBrand(
                            modifier = modifier,
                            adminUid = userUid,
                            view = { navController.navigate("viewallbra") },
                            back = { navController.popBackStack() },
                        )
                    }
                    composable("viewallcat") {
                        ViewAllCategory(
                            modifier = screenModifier,
                            adminUid = userUid,
                            backed = { navController.popBackStack() },
                        )
                    }
                    composable("viewallpro") {
                        ViewAllProducts(
                            modifier = screenModifier,
                            adminUid = userUid,
                            backed = { navController.popBackStack() },
                        )
                    }
                    composable("viewallgrade") {
                        ViewAllGrade(
                            modifier = screenModifier,
                            adminUid = userUid,
                            backed = { navController.popBackStack() },
                        )
                    }
                    composable("viewallbra") {
                        ViewAllBrands(
                            modifier = screenModifier,
                            adminUid = userUid,
                            backed = { navController.popBackStack() },
                        )
                    }
                }
            }

        }
    }
}