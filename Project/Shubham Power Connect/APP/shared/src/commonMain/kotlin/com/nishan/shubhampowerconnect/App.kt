package com.nishan.shubhampowerconnect

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.savedstate.read
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import kotlinx.coroutines.delay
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
    // Each account keeps its own cart, and the stored snapshot follows it.
    val cartStorage = rememberCartStorage()
    LaunchedEffect(cartStorage) {
        CartRepository.state.collect {
            cartStorage.write(CartRepository.owner, CartRepository.snapshot())
        }
    }
    // Load the last catalog snapshot from the device before the first refresh.
    val catalogStorage = rememberCatalogStorage()
    CatalogRepository.attach(catalogStorage)
    LaunchedEffect(catalogStorage) {
        CatalogRepository.restore()
    }

    // Keep screen content clear of the status bar, cutout and gesture bar.
    val screenModifier = modifier.safeDrawingPadding()
    val navController = rememberNavController()
    val sessionStorage = rememberSessionStorage()
    val appScope = rememberCoroutineScope()
    var showSplash by remember { mutableStateOf(true) }
    var needsProfileSetup by remember { mutableStateOf(false) }
    // Session lives in AuthRepository; screens follow its StateFlow.
    val auth by AuthRepository.state.collectAsState()
    val userUid = auth.uid
    // Load the cart that belongs to this account. A sign-out or a different
    // account clears the old cart before anything is shown.
    LaunchedEffect(userUid, cartStorage) {
        CartRepository.switchOwner(userUid, cartStorage)
    }
    val userPhone = auth.phoneNumber
    val isAdmin = auth.isAdmin
    var isNewAccount by remember { mutableStateOf(false) }
    // Sign-up keeps the phone and uid before a session exists yet.
    var pendingUid by remember { mutableStateOf("") }
    var pendingPhone by remember { mutableStateOf("") }
    // Used by the profile screen and by the blacklist notice shown instead of home.
    val signOut: () -> Unit = {
        appScope.launch {
            AuthRepository.signOut(sessionStorage)
        }
    }
    // When a session is revoked or expires, AuthRepository clears it. Leave
    // protected screens and go to the start screen instead of showing stale
    // data with no live session.
    var wasSignedIn by remember { mutableStateOf(false) }
    LaunchedEffect(auth.isSignedIn, showSplash) {
        if (showSplash) return@LaunchedEffect
        if (auth.isSignedIn) {
            wasSignedIn = true
            return@LaunchedEffect
        }
        if (!wasSignedIn) return@LaunchedEffect
        wasSignedIn = false
        NotificationStore.clear()
        CatalogRepository.clear()
        OrdersRepository.clear()
        ChatRepository.clear()
        navController.navigate("start") {
            popUpTo("start") { inclusive = true }
            launchSingleTop = true
        }
    }
    // Re-evaluated when the splash ends: a saved session sends the user straight
    // to home. It then stays fixed so later changes cannot reset the back stack.
    val startDestination = remember(showSplash) {
        when {
            userUid.isBlank() -> "start"
            needsProfileSetup -> "profileset"
            else -> "home"
        }
    }

    // Refresh the short-lived access token while the app stays open, so API
    // requests keep a live session header instead of failing after an hour.
    LaunchedEffect(auth.session?.uid, auth.session?.accessExpiresAtMillis) {
        val session = auth.session ?: return@LaunchedEffect
        if (session.accessExpiresAtMillis <= 0L || session.refreshToken.isBlank()) {
            return@LaunchedEffect
        }
        val waitMillis = session.accessExpiresAtMillis - getCurrentTimeMillis() + 1000L
        delay(waitMillis.coerceAtLeast(1000L))
        AuthRepository.restore(sessionStorage)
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
            NotificationsRepository.notificationsFlow(userUid).collect {
                NotificationStore.refresh(userUid)
            }
        } catch (_: Exception) {
            // The badge keeps the last count; screens refresh it on open.
        }
    }

    ShubhamPowerConnectTheme {
        Crossfade(
            targetState = showSplash,
            animationSpec = tween(durationMillis = 700),
            label = "SplashToSignIn"
        ) { isSplash ->
            if (isSplash) {
                SplashSc(onTimeout = { _, setup ->
                    needsProfileSetup = setup
                    showSplash = false
                })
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
                                AuthRepository.onSignedIn(session, sessionStorage)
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
                                pendingPhone = phone
                                pendingUid = userIdForPhone(phone)
                                navController.navigate("passset")
                            },
                            termsandcon = { navController.navigate("terms") }
                        )
                    }
                    composable("passset") {
                        PassSet(
                            modifier = modifier,
                            uid = pendingUid,
                            phoneNumber = pendingPhone,
                            profileset = { session ->
                                // Credentials are stored in the database at this point.
                                AuthRepository.onSignedIn(session, sessionStorage)
                                pendingUid = session.uid
                                pendingPhone = session.phoneNumber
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
                            uid = userUid.ifBlank { pendingUid },
                            phoneNumber = userPhone.ifBlank { pendingPhone },
                            home = {
                                navController.navigate("home") {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        inclusive = true
                                    }
                                    launchSingleTop = true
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
                            onProfileNeedsSetup = {
                                navController.navigate("profileset") {
                                    popUpTo("profileview") { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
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
                            initialOrderId = backStackEntry.arguments?.read { getStringOrNull("orderId") }.orEmpty(),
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
                                ?.read { getStringOrNull("conversationId") }.orEmpty(),
                            back = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = "deal/{dealId}",
                        arguments = listOf(navArgument("dealId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val dealId = backStackEntry.arguments?.read { getStringOrNull("dealId") }.orEmpty()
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
                        val productId = backStackEntry.arguments?.read { getStringOrNull("productId") }.orEmpty()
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
                                deliverysettings = { navController.navigate("deliverysettings") },
                                analytics = { navController.navigate("analytics") },
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("analytics") {
                        if (isAdmin) {
                            AdminAnalyticsScreen(
                                modifier = screenModifier,
                                adminUid = userUid,
                                back = { navController.popBackStack() },
                                openProducts = { navController.navigate("viewallpro") },
                                openBrands = { navController.navigate("viewallbra") },
                                openCategories = { navController.navigate("viewallcat") },
                                openGrades = { navController.navigate("viewallgrade") },
                                openDeals = { navController.navigate("managedeals") },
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
                    composable("deliverysettings") {
                        if (isAdmin) {
                            ManageDeliverySettings(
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
                        if (isAdmin) {
                            AddCategory(
                                modifier = modifier,
                                adminUid = userUid,
                                view = { navController.navigate("viewallcat") },
                                back = { navController.popBackStack() },
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("addproduct") {
                        if (isAdmin) {
                            AddProduct(
                                modifier = modifier,
                                adminUid = userUid,
                                view = { navController.navigate("viewallpro") },
                                back = { navController.popBackStack() },
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("addgrade") {
                        if (isAdmin) {
                            AddGrade(
                                modifier = modifier,
                                adminUid = userUid,
                                view = { navController.navigate("viewallgrade") },
                                back = { navController.popBackStack() },
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("addbrand") {
                        if (isAdmin) {
                            AddBrand(
                                modifier = modifier,
                                adminUid = userUid,
                                view = { navController.navigate("viewallbra") },
                                back = { navController.popBackStack() },
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("viewall") {
                        if (isAdmin) {
                            ViewAllUsers(
                                modifier = screenModifier,
                                adminUid = userUid,
                                backed = { navController.popBackStack() },
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("viewallcat") {
                        if (isAdmin) {
                            ViewAllCategory(
                                modifier = screenModifier,
                                adminUid = userUid,
                                backed = { navController.popBackStack() },
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("viewallpro") {
                        if (isAdmin) {
                            ViewAllProducts(
                                modifier = screenModifier,
                                adminUid = userUid,
                                backed = { navController.popBackStack() },
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("viewallgrade") {
                        if (isAdmin) {
                            ViewAllGrade(
                                modifier = screenModifier,
                                adminUid = userUid,
                                backed = { navController.popBackStack() },
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("viewallbra") {
                        if (isAdmin) {
                            ViewAllBrands(
                                modifier = screenModifier,
                                adminUid = userUid,
                                backed = { navController.popBackStack() },
                            )
                        } else {
                            AdminAccessDenied(onBack = { navController.popBackStack() })
                        }
                    }
                }
            }

        }
    }
}