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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nishan.shubhampowerconnect.rememberLocationFetcher
import com.nishan.shubhampowerconnect.rememberProfileUploader
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

@Serializable
internal data class ProfileDraft(
    val companyName: String = "",
    val vatNumber: String = "",
    val location: String = "",
    val name: String = "",
)

@Composable
fun ProfileSet(
    modifier: Modifier = Modifier,
    uid: String = "",
    phoneNumber: String = "",
    home: () -> Unit = {}
) {
    val draftStorage = rememberDraftStorage()
    val draftKey = "profile_set_${uid.ifBlank { phoneNumber }}"
    val draft = remember(draftKey) { DraftStore.load<ProfileDraft>(draftStorage, draftKey) }
    var cname by remember(draftKey) { mutableStateOf(draft?.companyName.orEmpty()) }
    var vatno by remember(draftKey) { mutableStateOf(draft?.vatNumber.orEmpty()) }
    var location by remember(draftKey) { mutableStateOf(draft?.location.orEmpty()) }
    var name by remember(draftKey) { mutableStateOf(draft?.name.orEmpty()) }
    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var photoUrl by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(cname, vatno, location, name) {
        if (cname.isBlank() && vatno.isBlank() && location.isBlank() && name.isBlank()) {
            DraftStore.clear(draftStorage, draftKey)
        } else {
            DraftStore.save(
                draftStorage,
                draftKey,
                ProfileDraft(
                    companyName = cname,
                    vatNumber = vatno,
                    location = location,
                    name = name,
                ),
            )
        }
    }
    val scrollState = rememberScrollState()
    val locationFetcher = rememberLocationFetcher()
    val imagePickerLauncher = rememberImagePickerLauncher { bytes ->
        photoBytes = bytes
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFD71935))
            .safeDrawingPadding()
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxFormWidth))
    ) {
        Spacer(Modifier.height(100.dp))
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Color.White,
                    shape = RoundedCornerShape(topStart = 35.dp, topEnd = 35.dp)
                )
                .padding(horizontal = 32.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.Top,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Set Profile",
                    fontSize = 28.sp, lineHeight = 42.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF212121)
                )
                Spacer(Modifier.height(16.dp))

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
                            .background(Color(0xFFF5F5F5), shape = CircleShape)
                            .border(BorderStroke(2.dp, Color(0xFFD71935)), shape = CircleShape)
                    ) {
                        if (photoBytes != null) {
                            Text(
                                text = "🖼️",
                                fontSize = 30.sp, lineHeight = 45.sp
                            )
                        } else {
                            Text(
                                text = "👤",
                                fontSize = 34.sp, lineHeight = 51.sp
                            )
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .background(Color(0xFFD71935), shape = CircleShape)
                            .border(BorderStroke(1.5.dp, Color.White), shape = CircleShape)
                    ) {
                        Text(
                            text = "📷",
                            fontSize = 11.sp, lineHeight = 16.5.sp,
                            color = Color.White
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (photoBytes != null) "Change Profile Picture" else "Add Profile Picture",
                    fontSize = 12.sp, lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFD71935),
                    modifier = Modifier.clickable { imagePickerLauncher.launch() }
                )
                Spacer(Modifier.height(24.dp))
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Company:",
                        fontSize = 14.sp, lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF6B7280)
                    )
                    BasicTextField(
                        value = cname,
                        onValueChange = { cname = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF212121)),
                        cursorBrush = SolidColor(Color(0xFFD71935)),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(45.dp)
                            .drawBehind {
                                val stroke = 1.5.dp.toPx()
                                val y = size.height - stroke / 2f
                                drawLine(
                                    color = Color(0xFF212121),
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
                                        fontSize = 14.sp, lineHeight = 21.sp,
                                        color = Color(0xFF6B7280)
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
                        fontSize = 14.sp, lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF6B7280)
                    )
                    BasicTextField(
                        value = vatno,
                        onValueChange = { vatno = it.filter { c -> c in '0'..'9' }.take(9) },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF212121)),
                        cursorBrush = SolidColor(Color(0xFFD71935)),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(45.dp)
                            .drawBehind {
                                val stroke = 1.5.dp.toPx()
                                val y = size.height - stroke / 2f
                                drawLine(
                                    color = Color(0xFF212121),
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
                                        fontSize = 14.sp, lineHeight = 21.sp,
                                        color = Color(0xFF6B7280)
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
                        fontSize = 14.sp, lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF6B7280)
                    )
                    BasicTextField(
                        value = location,
                        onValueChange = { location = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF212121)),
                        cursorBrush = SolidColor(Color(0xFFD71935)),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(45.dp)
                            .drawBehind {
                                val stroke = 1.5.dp.toPx()
                                val y = size.height - stroke / 2f
                                drawLine(
                                    color = Color(0xFF212121),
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
                                        fontSize = 14.sp, lineHeight = 21.sp,
                                        color = Color(0xFF6B7280)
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
                        fontSize = 14.sp, lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF6B7280)
                    )
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF212121)),
                        cursorBrush = SolidColor(Color(0xFFD71935)),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(45.dp)
                            .drawBehind {
                                val stroke = 1.5.dp.toPx()
                                val y = size.height - stroke / 2f
                                drawLine(
                                    color = Color(0xFF212121),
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
                                        fontSize = 14.sp, lineHeight = 21.sp,
                                        color = Color(0xFF6B7280)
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
                        fontSize = 13.sp, lineHeight = 19.5.sp,
                        color = Color(0xFFD71935)
                    )
                }

                Spacer(Modifier.height(32.dp))

                Button(
                    onClick = {
                        scope.launch {
                            val nameError = profileNameError(name)
                            if (nameError != null) {
                                errorMessage = nameError
                                return@launch
                            }
                            val vatError = vatNumberError(vatno)
                            if (vatError != null) {
                                errorMessage = vatError
                                return@launch
                            }
                            isLoading = true
                            errorMessage = ""
                            val uidToUse = uid.takeIf { it.isNotBlank() }
                            val bytes = photoBytes
                            val photoResult = if (uidToUse != null && bytes != null && bytes.isNotEmpty()) {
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
                                            latitude = coordinates?.latitude ?: 0.0,
                                            longitude = coordinates?.longitude ?: 0.0,
                                        )
                                    } else {
                                        AppResult.Success(Unit)
                                    }
                                }
                            }
                            when (saveResult) {
                                is AppResult.Success -> {
                                    DraftStore.clear(draftStorage, draftKey)
                                    home()
                                }
                                is AppResult.Failure -> errorMessage = saveResult.error.message
                            }
                            isLoading = false
                        }
                    },
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD71935)),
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
                            fontSize = 16.sp, lineHeight = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
