package com.nishan.shubhampowerconnect

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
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
import com.nishan.shubhampowerconnect.ui.WaveBG

@Composable
fun SigninScr(
    modifier: Modifier = Modifier,
    onFirstButtonClick: () -> Unit = {},
    onPhoneSubmit: (phoneNumber: String) -> Unit = {},
    termsandcon: ()->Unit={}
) {
    val viewModel: SignInPhoneViewModel = viewModel { SignInPhoneViewModel() }
    val state by viewModel.uiState.collectAsState()
    val phoneno = state.phone
    val errorMessage = state.errorMessage
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        WaveBG()
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = responsiveSidePadding(AppLayout.MaxFormWidth, 32.dp))
        ) {
            Spacer(Modifier.size(25.dp))
            Text(
                text = "Sign Up",
                fontSize = 28.sp, lineHeight = 42.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.size(10.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                BasicTextField(
                    value = phoneno,
                    onValueChange = viewModel::onPhoneChange,
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF212121)),
                    cursorBrush = SolidColor(Color(0xFFD71935)),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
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
                        .padding(horizontal = 8.dp),
                    decorationBox = { innerTextField ->
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (phoneno.isEmpty()) {
                                Text(
                                    text = "Phone number",
                                    fontSize = 14.sp, lineHeight = 21.sp,
                                    color = Color(0xFF6B7280)
                                )
                            }
                            innerTextField()
                        }
                    }
                )
                if (errorMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        color = Color(0xFFB91C1C),
                        fontSize = 12.sp, lineHeight = 18.sp
                    )
                }
                Spacer(Modifier.size(16.dp))
                Text(
                    "Read Terms and Conditions before creating an Account.",
                    Modifier.clickable(onClick = termsandcon),
                    fontSize=10.sp,
                    lineHeight=15.sp,
                    color=Color(0xFFD71935)
                )
                Spacer(Modifier.size(16.dp))
                Button(
                    onClick = {
                        val normalized = viewModel.submit()
                        if (normalized != null) onPhoneSubmit(normalized)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD71935)),
                    shape = RoundedCornerShape(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "Continue",
                        fontSize = 16.sp, lineHeight = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Have an Account?",
                    Modifier.clickable(onClick = onFirstButtonClick)
                )
            }
        }
    }
}
