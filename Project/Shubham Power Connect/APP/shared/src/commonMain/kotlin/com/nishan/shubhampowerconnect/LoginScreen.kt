package com.nishan.shubhampowerconnect

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nishan.shubhampowerconnect.ui.WaveBG

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    onSecondButtonClick: () -> Unit = {},
    onForgotPassword: () -> Unit = {},
    onLoggedIn: (SavedSession) -> Unit = {},
    ) {
    val viewModel: LoginViewModel = viewModel { LoginViewModel() }
    val state by viewModel.uiState.collectAsState()
    val phoneno = state.phone
    val password = state.password
    val passwordVisible = state.passwordVisible
    val isLoading = state.isLoading
    val errorMessage = state.errorMessage

    LaunchedEffect(state.loggedInSession) {
        val session = state.loggedInSession ?: return@LaunchedEffect
        viewModel.consumeSession()
        onLoggedIn(session)
    }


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
            Spacer(Modifier.size(100.dp))
            Text(
                text = "Log In",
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
                Spacer(Modifier.height(4.dp))
                BasicTextField(
                    value = password,
                    onValueChange = viewModel::onPasswordChange,
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF212121)),
                    cursorBrush = SolidColor(Color(0xFFD71935)),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (password.isEmpty()) {
                                    Text(
                                        text = "Password",
                                        fontSize = 14.sp, lineHeight = 21.sp,
                                        color = Color(0xFF6B7280)
                                    )
                                }
                                innerTextField()
                            }
                            Text(
                                text = if (passwordVisible) "Hide" else "Show",
                                fontSize = 13.sp, lineHeight = 19.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFD71935),
                                modifier = Modifier
                                    .clickable { viewModel.togglePasswordVisibility() }
                                    .padding(start = 8.dp)
                            )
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
                Spacer(Modifier.height(32.dp))
                Button(
                    onClick = { viewModel.signIn() },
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
                            text = "Log In",
                            fontSize = 16.sp, lineHeight = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Forgot Password?",
                    Modifier.clickable(onClick = onForgotPassword),
                    fontSize = 14.sp, lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFD71935)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Don't have an Account?",
                    Modifier.clickable(onClick = onSecondButtonClick)
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun LoginScreenPreview(modifier: Modifier = Modifier) {
    LoginScreen(Modifier)
}
