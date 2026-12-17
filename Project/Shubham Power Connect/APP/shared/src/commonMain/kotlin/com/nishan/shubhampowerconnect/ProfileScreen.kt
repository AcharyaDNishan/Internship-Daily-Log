package com.nishan.shubhampowerconnect

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nishan.shubhampowerconnect.ui.ProfilePageBG
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import com.nishan.shubhampowerconnect.ui.WaveBG
import org.jetbrains.compose.resources.painterResource
import shubhampowerconnect.shared.generated.resources.Res
import shubhampowerconnect.shared.generated.resources.admin
import shubhampowerconnect.shared.generated.resources.allDrawableResources
import shubhampowerconnect.shared.generated.resources.default_pp
import shubhampowerconnect.shared.generated.resources.edit
import shubhampowerconnect.shared.generated.resources.invoicelogo
import shubhampowerconnect.shared.generated.resources.message
import shubhampowerconnect.shared.generated.resources.terms
import shubhampowerconnect.shared.generated.resources.track

@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    uid: String = "",
    phoneNumber: String = "phonenumber",
    cartv: () -> Unit = {},
    homev: () -> Unit = {},
    logout: () -> Unit = {},
    proedit: () -> Unit = {},
    termsandcon: () -> Unit = {},
    orderhistory: () -> Unit = {},
    trackorder: () -> Unit = {},
    chat: () -> Unit = {},
    admin: ()->Unit={},
    isAdmin: Boolean = false,
    onOpenChat: (String) -> Unit = {},
    notifications: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var profile by remember(uid) { mutableStateOf<UserProfile?>(null) }
    var isLoading by remember(uid) { mutableStateOf(uid.isNotBlank()) }
    var errorMessage by remember(uid) { mutableStateOf<String?>(null) }
    var showCompanyMembers by remember(uid) { mutableStateOf(false) }
    val unreadNotifications = NotificationStore.unread

    LaunchedEffect(uid) {
        NotificationStore.refresh(uid)
    }

    LaunchedEffect(uid) {
        if (uid.isBlank()) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        errorMessage = null
        try {
            profile = loadProfile(uid)
        } catch (e: Exception) {
            errorMessage = e.message ?: "Could not load your profile."
        } finally {
            isLoading = false
        }
    }

    Scaffold(
        modifier = modifier,
        bottomBar = {
            AppBottomBar(
                selected = BottomTab.PROFILE,
                onHome = homev,
                onCart = cartv,
                onProfile = {},
            )
        }
    ) { innerpadding ->
        Box(Modifier.fillMaxSize()) {
        ProfilePageBG()
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerpadding)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.size(30.dp))
            Row() {
                Text(
                    text = "Profile",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 30.sp,
                    color=Color.White,
                    modifier = Modifier.padding(5.dp)
                )
                Box(
                    contentAlignment = Alignment.CenterEnd,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NotificationBell(
                            unread = unreadNotifications,
                            tint = Color.White,
                            onClick = notifications
                        )
                        Text(
                            text = "Logout",
                            fontSize = 15.sp,
                            color = Color.White,
                            modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                                .clickable(onClick = logout)
                        )
                    }
                }
            }
            Spacer(Modifier.size(20.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                val photoUrl = profile?.photoUrl.orEmpty()
                if (photoUrl.isNotBlank()) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = "Profile picture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(150.dp)
                            .clip(CircleShape)
                            .border(
                                width = 5.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFFC41036),
                                        Color(0xFFC62A4E)
                                    )
                                ),
                                shape = CircleShape
                            )
                    )
                } else {
                    Image(
                        painter = painterResource(Res.drawable.default_pp),
                        contentDescription = null,
                        modifier = Modifier.size(150.dp)
                            .clip(CircleShape)
                            .border(
                                width = 5.dp,
                                brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF93051B),
                                            Color(0xFFC41036),
                                            Color(0xFFC62A4E)
                                        )
                                    ),
                                shape = CircleShape
                            )
                    )
                }
            }
            Spacer(Modifier.size(20.dp))
            Text(
                text = profile?.representativeName?.takeIf { it.isNotBlank() } ?: "Name",
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                fontSize = 25.sp
            )
            Spacer(Modifier.size(5.dp))
            Text(
                text = profile?.phoneNumber?.takeIf { it.isNotBlank() } ?: phoneNumber,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                fontSize = 15.sp
            )
            Spacer(Modifier.size(5.dp))
            // Tapping the company name lists everyone registered under it.
            val companyName = profile?.companyName.orEmpty()
            Text(
                text = companyName.takeIf { it.isNotBlank() } ?: "Company Name",
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (companyName.isNotBlank()) {
                            Modifier.clickable { showCompanyMembers = true }
                        } else {
                            Modifier
                        }
                    ),
                fontSize = 15.sp,
                color = if (companyName.isNotBlank()) Color(0xFF93051B) else Color.Unspecified,
                textDecoration = if (companyName.isNotBlank()) TextDecoration.Underline else null,
            )
            Spacer(Modifier.size(5.dp))
            Text(
                text = profile?.vatNumber?.takeIf { it.isNotBlank() } ?: "VAT No.",
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                fontSize = 15.sp
            )
            if (isLoading) {
                Spacer(Modifier.size(8.dp))
                CircularProgressIndicator(
                    color = Color(0xFF93051B),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp)
                )
            }
            val error = errorMessage
            if (error != null) {
                Spacer(Modifier.size(8.dp))
                Text(
                    text = error,
                    color = Color.Red,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = "Settings",
                fontWeight = FontWeight.SemiBold,
                fontSize = 25.sp
            )
            Spacer(Modifier.size(10.dp))
            Column(
                Modifier
                    .background(
                        Color(0xFF000000)
                    )
                    .padding(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                run {
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick = proedit),
                        Alignment.Center
                    )
                    {
                        Row() {
                            Image(
                                painterResource(Res.drawable.edit),
                                null,
                                modifier = Modifier.size(25.dp)
                            )
                            Spacer(Modifier.size(20.dp))
                            Text("Edit Profile", fontSize = 20.sp)
                        }
                    }
                }
                run {
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick = orderhistory),
                        Alignment.Center
                    )
                    {
                        Row() {
                            Image(
                                painterResource(Res.drawable.invoicelogo),
                                null,
                                modifier = Modifier.size(25.dp)
                            )
                            Spacer(Modifier.size(20.dp))
                            Text("Order History", fontSize = 20.sp)
                        }
                    }
                }
                run {
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick=trackorder),
                        Alignment.Center
                    )
                    {
                        Row() {
                            Image(
                                painterResource(Res.drawable.track),
                                null,
                                modifier = Modifier.size(25.dp)
                            )
                            Spacer(Modifier.size(20.dp))
                            Text(
                                if (isAdmin) "Order Management" else "Track Your Order",
                                fontSize = 20.sp
                            )
                        }
                    }
                }
                if (isAdmin) {
                    run {
                        Box(
                            Modifier
                                .background(
                                    Color(0xFFFFFFFF)
                                )
                                .padding(10.dp)
                                .fillMaxWidth()
                                .height(50.dp)
                                .clickable(onClick = chat),
                            Alignment.Center
                        )
                        {
                            Row() {
                                Image(
                                    painterResource(Res.drawable.message),
                                    null,
                                    modifier = Modifier.size(25.dp)
                                )
                                Spacer(Modifier.size(20.dp))
                                Text("Message from Customer", fontSize = 20.sp)
                            }
                        }
                    }
                }else{
                    run {
                        Box(
                            Modifier
                                .background(
                                    Color(0xFFFFFFFF)
                                )
                                .padding(10.dp)
                                .fillMaxWidth()
                                .height(50.dp)
                                // Open the customer's own chat. With no chat yet,
                                // show the list of admins to pick from.
                                .clickable {
                                    scope.launch {
                                        val id = try {
                                            latestChatId(uid)
                                        } catch (e: Exception) {
                                            null
                                        }
                                        if (id != null) onOpenChat(id) else chat()
                                    }
                                },
                            Alignment.Center
                        )
                        {
                            Row() {
                                Image(
                                    painterResource(Res.drawable.message),
                                    null,
                                    modifier = Modifier.size(25.dp)
                                )
                                Spacer(Modifier.size(20.dp))
                                Text("Message Admin", fontSize = 20.sp)
                            }
                        }
                    }
                }
                run {
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick = termsandcon),
                        Alignment.Center
                    )
                    {
                        Row() {
                            Image(
                                painterResource(Res.drawable.terms),
                                null,
                                modifier = Modifier.size(25.dp)
                            )
                            Spacer(Modifier.size(20.dp))
                            Text("Terms and Condition", fontSize = 20.sp)
                        }
                    }
                }
                if (isAdmin) {
                    run {
                        Box(
                            Modifier
                                .background(
                                    Color(0xFFFFFFFF)
                                )
                                .padding(10.dp)
                                .fillMaxWidth()
                                .height(50.dp)
                                .clickable(onClick = admin),
                            Alignment.Center
                        )
                        {
                            Row() {
                                Image(
                                    painterResource(Res.drawable.admin),
                                    null,
                                    modifier = Modifier.size(25.dp)
                                )
                                Spacer(Modifier.size(20.dp))
                                Text("Admin Control", fontSize = 20.sp)
                            }
                        }

                    }
                }
            }
        }
        }
    }

    if (showCompanyMembers) {
        CompanyMembersDialog(
            companyName = profile?.companyName.orEmpty(),
            onDismiss = { showCompanyMembers = false },
        )
    }
}

@Preview(showBackground = true)
@Composable
fun ProfileScreenPreview(modifier: Modifier = Modifier) {
    ProfileScreen(modifier = modifier)
}
