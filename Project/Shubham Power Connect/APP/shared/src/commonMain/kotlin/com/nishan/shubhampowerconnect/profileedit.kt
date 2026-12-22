package com.nishan.shubhampowerconnect

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nishan.shubhampowerconnect.rememberLocationFetcher
import com.nishan.shubhampowerconnect.rememberProfileUploader
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun ProfileEdit(
    modifier: Modifier = Modifier,
    uid: String = "",
    phoneNumber: String = "",
    backtoprofile: () -> Unit = {}
) {
    var cname by remember { mutableStateOf("") }
    var vatno by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var photoUrl by remember { mutableStateOf("") }
    var latitude by remember { mutableStateOf(0.0) }
    var longitude by remember { mutableStateOf(0.0) }
    var isLoading by remember { mutableStateOf(false) }
    var isLoadingProfile by remember(uid) { mutableStateOf(uid.isNotBlank()) }
    var errorMessage by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val locationFetcher = rememberLocationFetcher()
    val imagePickerLauncher = rememberImagePickerLauncher { bytes ->
        photoBytes = bytes
    }

    // Fill the form with what is already stored, so saving an untouched field keeps
    // its value instead of clearing it.
    LaunchedEffect(uid) {
        if (uid.isBlank()) {
            isLoadingProfile = false
            return@LaunchedEffect
        }
        when (val result = ProfileRepository.loadProfile(uid)) {
            is AppResult.Success -> {
                val profile = result.value
                if (profile != null) {
                    name = profile.representativeName
                    cname = profile.companyName
                    vatno = profile.vatNumber
                    location = profile.locationAddress
                    photoUrl = profile.photoUrl
                    latitude = profile.locationLatitude
                    longitude = profile.locationLongitude
                }
            }
            is AppResult.Failure -> errorMessage = result.error.message
        }
        isLoadingProfile = false
    }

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
            .safeDrawingPadding()
    ) {
        Spacer(Modifier.height(100.dp))
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Color.White,
                    shape = RoundedCornerShape(topStart = 35.dp, topEnd = 35.dp)
                )
                .padding(horizontal = 40.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.Top,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Edit Profile",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2D2D2D)
                )
                Spacer(Modifier.height(16.dp))

                // Profile Picture Avatar
                Box(
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier
                        .size(80.dp)
                        .clickable { imagePickerLauncher.launch() }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFF3F3F3), shape = CircleShape)
                            .border(BorderStroke(2.dp, Color(0xFF93051B)), shape = CircleShape)
                    ) {
                        when {
                            photoBytes != null -> Text(
                                text = "🖼️",
                                fontSize = 30.sp
                            )
                            photoUrl.isNotBlank() -> AsyncImage(
                                model = photoUrl,
                                contentDescription = "Profile picture",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                            else -> Text(
                                text = "👤",
                                fontSize = 34.sp
                            )
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .background(Color(0xFF93051B), shape = CircleShape)
                            .border(BorderStroke(1.5.dp, Color.White), shape = CircleShape)
                    ) {
                        Text(
                            text = "📷",
                            fontSize = 11.sp,
                            color = Color.White
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (photoBytes != null || photoUrl.isNotBlank()) "Change Profile Picture" else "Add Profile Picture",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF93051B),
                    modifier = Modifier.clickable { imagePickerLauncher.launch() }
                )

                Spacer(Modifier.height(20.dp))

                if (isLoadingProfile) {
                    CircularProgressIndicator(
                        color = Color(0xFF93051B),
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.height(12.dp))
                }

                // Company Field
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Company:",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.Gray
                    )
                    BasicTextField(
                        value = cname,
                        onValueChange = { cname = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                        cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(45.dp)
                            .drawBehind {
                                val stroke = 1.5.dp.toPx()
                                val y = size.height - stroke / 2f
                                drawLine(
                                    color = Color.Black,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = stroke
                                )
                            }
                            .padding(horizontal = 4.dp),
                        decorationBox = { innerTextField ->
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (cname.isEmpty()) {
                                    Text(
                                        text = "Company Name",
                                        fontSize = 14.sp,
                                        color = Color.Gray
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }

                Spacer(Modifier.height(16.dp))
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "VAT No.:",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.Gray
                    )
                    BasicTextField(
                        value = vatno,
                        onValueChange = { vatno = it.filter(Char::isDigit).take(9) },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                        cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(45.dp)
                            .drawBehind {
                                val stroke = 1.5.dp.toPx()
                                val y = size.height - stroke / 2f
                                drawLine(
                                    color = Color.Black,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = stroke
                                )
                            }
                            .padding(horizontal = 4.dp),
                        decorationBox = { innerTextField ->
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (vatno.isEmpty()) {
                                    Text(
                                        text = "VAT Number",
                                        fontSize = 14.sp,
                                        color = Color.Gray
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Location Field
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Location:",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.Gray
                    )
                    BasicTextField(
                        value = location,
                        onValueChange = { location = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                        cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(45.dp)
                            .drawBehind {
                                val stroke = 1.5.dp.toPx()
                                val y = size.height - stroke / 2f
                                drawLine(
                                    color = Color.Black,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = stroke
                                )
                            }
                            .padding(horizontal = 4.dp),
                        decorationBox = { innerTextField ->
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (location.isEmpty()) {
                                    Text(
                                        text = "Location",
                                        fontSize = 14.sp,
                                        color = Color.Gray
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Name Field
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Name:",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.Gray
                    )
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                        cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(45.dp)
                            .drawBehind {
                                val stroke = 1.5.dp.toPx()
                                val y = size.height - stroke / 2f
                                drawLine(
                                    color = Color.Black,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = stroke
                                )
                            }
                            .padding(horizontal = 4.dp),
                        decorationBox = { innerTextField ->
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (name.isEmpty()) {
                                    Text(
                                        text = "Name",
                                        fontSize = 14.sp,
                                        color = Color.Gray
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }

                if (errorMessage.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = errorMessage,
                        fontSize = 13.sp,
                        color = Color(0xFF93051B)
                    )
                }

                Spacer(Modifier.height(28.dp))

                Button(
                    onClick = {
                        scope.launch {
                            if (!isValidVatNumber(vatno)) {
                                errorMessage = "VAT number must be exactly 9 digits."
                                return@launch
                            }
                            isLoading = true
                            errorMessage = ""
                            val uidToUse = uid.takeIf { it.isNotBlank() }
                            val bytes = photoBytes
                            val photoResult =
                                if (uidToUse != null && bytes != null && bytes.isNotEmpty()) {
                                    ProfileRepository.uploadPhoto(uidToUse, bytes)
                                } else {
                                    AppResult.Success(photoUrl)
                                }
                            val saveResult = when (photoResult) {
                                is AppResult.Failure -> photoResult
                                is AppResult.Success -> {
                                    photoUrl = photoResult.value
                                    if (uidToUse != null) {
                                        val coordinates = withTimeoutOrNull(6000) {
                                            locationFetcher.currentLocation()
                                        }
                                        ProfileRepository.saveProfile(
                                            uid = uidToUse,
                                            name = name,
                                            companyName = cname,
                                            vatNumber = vatno,
                                            location = location,
                                            photoUrl = photoResult.value,
                                            latitude = coordinates?.latitude ?: latitude,
                                            longitude = coordinates?.longitude ?: longitude,
                                        )
                                    } else {
                                        AppResult.Success(Unit)
                                    }
                                }
                            }
                            when (saveResult) {
                                is AppResult.Success -> backtoprofile()
                                is AppResult.Failure -> errorMessage = saveResult.error.message
                            }
                            isLoading = false
                        }
                    },
                    enabled = !isLoading && !isLoadingProfile,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF93051B)),
                    shape = RoundedCornerShape(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Save Profile",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
                Spacer(Modifier.size(10.dp))
                Button(
                    onClick = backtoprofile,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF93051B)),
                    shape = RoundedCornerShape(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "Back",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }
        }
    }
}


