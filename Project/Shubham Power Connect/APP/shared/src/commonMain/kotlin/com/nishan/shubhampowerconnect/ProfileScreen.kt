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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nishan.shubhampowerconnect.ui.ProfilePageBG
import coil3.compose.AsyncImage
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
    onProfileNeedsSetup: () -> Unit = {},
    termsandcon: () -> Unit = {},
    orderhistory: () -> Unit = {},
    trackorder: () -> Unit = {},
    chat: () -> Unit = {},
    admin: ()->Unit={},
    isAdmin: Boolean = false,
    onOpenChat: (String) -> Unit = {},
    notifications: () -> Unit = {}
) {
    val viewModel: ProfileViewModel =
        viewModel(key = "profile-$uid") { ProfileViewModel(uid) }
    val state by viewModel.uiState.collectAsState()
    val profile = state.profile
    val isLoading = state.isLoading
    val errorMessage = state.errorMessage
    var showCompanyMembers by remember(uid) { mutableStateOf(false) }
    var showDeleteDialog by remember(uid) { mutableStateOf(false) }
    var deletePassword by remember(uid) { mutableStateOf("") }
    val unreadNotifications = NotificationStore.unread
    val phoneToShow = profile?.phoneNumber?.takeIf { it.isNotBlank() } ?: phoneNumber

    // A saved account without a name must complete Profile Set first. Skip this
    // after a logout: the profile is empty then, and the app goes to the start
    // screen instead of the setup screen.
    LaunchedEffect(state.profile, state.isLoading, state.errorMessage, uid) {
        if (uid.isNotBlank() &&
            !state.isLoading && state.errorMessage == null && state.profile.needsProfileSetup()
        ) {
            onProfileNeedsSetup()
        }
    }

    LaunchedEffect(state.accountDeleted) {
        if (state.accountDeleted) {
            showDeleteDialog = false
            logout()
        }
    }

    LaunchedEffect(state.openChatId, state.openChatList) {
        when {
            state.openChatId != null -> {
                val id = state.openChatId ?: return@LaunchedEffect
                viewModel.consumeChatTarget()
                onOpenChat(id)
            }
            state.openChatList -> {
                viewModel.consumeChatTarget()
                chat()
            }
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
                .padding(horizontal = responsiveSidePadding(AppLayout.MaxProfileWidth))
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.size(30.dp))
            Row() {
                Text(
                    text = "Profile",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 30.sp, lineHeight = 45.sp,
                    color=Color.White,
                    modifier = Modifier.padding(8.dp)
                )
                Box(
                    contentAlignment = Alignment.CenterEnd,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Logout",
                            fontSize = 15.sp, lineHeight = 22.5.sp,
                            color = Color.White,
                            modifier = Modifier.padding(top = 12.dp, end = 8.dp)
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
                val defaultPhoto = painterResource(Res.drawable.default_pp)
                val avatarModifier = Modifier.size(150.dp)
                    .clip(CircleShape)
                    .border(width = 5.dp, color = AppColors.OnAccent, shape = CircleShape)
                // On web the picture bytes come through the app client, because a
                // browser image request to the private bucket can fail.
                val photoBytes = rememberStorageImageBytesOnWeb(photoUrl)
                when {
                    photoBytes != null -> AsyncImage(
                        model = photoBytes,
                        contentDescription = "Profile picture",
                        contentScale = ContentScale.Crop,
                        error = defaultPhoto,
                        modifier = avatarModifier
                    )
                    photoUrl.isNotBlank() && !isWebBuild() -> AsyncImage(
                        model = rememberSignedStorageUrl(photoUrl),
                        contentDescription = "Profile picture",
                        contentScale = ContentScale.Crop,
                        error = defaultPhoto,
                        modifier = avatarModifier
                    )
                    else -> Image(
                        painter = defaultPhoto,
                        contentDescription = "Profile picture",
                        modifier = avatarModifier
                    )
                }
            }
            Spacer(Modifier.size(20.dp))
            Text(
                text = profile?.representativeName?.takeIf { it.isNotBlank() } ?: "Name",
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                fontSize = 25.sp, lineHeight = 37.5.sp
            )
            Spacer(Modifier.size(8.dp))
            Text(
                text = phoneToShow,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                fontSize = 15.sp, lineHeight = 22.5.sp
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
                fontSize = 15.sp, lineHeight = 22.5.sp,
                color = if (companyName.isNotBlank()) Color(0xFFD71935) else Color.Unspecified,
                textDecoration = if (companyName.isNotBlank()) TextDecoration.Underline else null,
            )
            Spacer(Modifier.size(5.dp))
            Text(
                text = profile?.vatNumber?.takeIf { it.isNotBlank() } ?: "VAT No.",
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                fontSize = 15.sp, lineHeight = 22.5.sp
            )
            if (isLoading) {
                Spacer(Modifier.size(8.dp))
                CircularProgressIndicator(
                    color = Color(0xFFD71935),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp)
                )
            }
            val error = errorMessage
            if (error != null) {
                Spacer(Modifier.size(8.dp))
                Text(
                    text = error,
                    color = Color(0xFFB91C1C),
                    fontSize = 12.sp, lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = "Settings",
                fontWeight = FontWeight.SemiBold,
                fontSize = 25.sp, lineHeight = 37.5.sp
            )
            Spacer(Modifier.size(10.dp))
            Column(
                Modifier
                    .background(
                        Color(0xFFF5F5F5)
                    )
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                run {
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(12.dp)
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
                            Text("Edit Profile", fontSize = 20.sp, lineHeight = 30.sp)
                        }
                    }
                }
                run {
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(12.dp)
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
                            Text("Order History", fontSize = 20.sp, lineHeight = 30.sp)
                        }
                    }
                }
                run {
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(12.dp)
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
                                fontSize = 20.sp, lineHeight = 30.sp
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
                                .padding(12.dp)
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
                                Text("Message from Customer", fontSize = 20.sp, lineHeight = 30.sp)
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
                                .padding(12.dp)
                                .fillMaxWidth()
                                .height(50.dp)
                                // Open the customer's own chat. With no chat yet,
                                // show the list of admins to pick from.
                                .clickable { viewModel.onMessageClick() },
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
                                Text("Message Admin", fontSize = 20.sp, lineHeight = 30.sp)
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
                            .padding(12.dp)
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
                            Text("Terms and Condition", fontSize = 20.sp, lineHeight = 30.sp)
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
                                .padding(12.dp)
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
                                Text("Admin Control", fontSize = 20.sp, lineHeight = 30.sp)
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
                            .padding(12.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(enabled = !state.isDeleting) {
                                deletePassword = ""
                                showDeleteDialog = true
                            },
                        Alignment.Center
                    )
                    {
                        Text(
                            if (state.isDeleting) "Deleting account…" else "Delete Account",
                            fontSize = 20.sp, lineHeight = 30.sp,
                            color = Color(0xFFD71935)
                        )
                    }
                }
            }
        }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!state.isDeleting) showDeleteDialog = false },
            title = { Text("Delete account?") },
            text = {
                Column {
                    Text(
                        state.deleteError
                            ?: "This closes your account. Your orders, invoices and payment records stay with Shubham Power. Contact Shubham Power to open it again."
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = deletePassword,
                        onValueChange = { deletePassword = it },
                        singleLine = true,
                        enabled = !state.isDeleting,
                        label = { Text("Password") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !state.isDeleting,
                    onClick = { viewModel.deleteAccount(deletePassword) }
                ) {
                    Text("Delete", color = Color(0xFFD71935))
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !state.isDeleting,
                    onClick = { showDeleteDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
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
