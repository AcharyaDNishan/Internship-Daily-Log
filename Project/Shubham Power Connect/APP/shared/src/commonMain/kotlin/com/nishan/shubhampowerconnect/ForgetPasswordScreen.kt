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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nishan.shubhampowerconnect.ui.WaveBG
import kotlinx.coroutines.launch

/**
 * Customer side of the forget-password flow. There is no SMS provider, so the
 * customer calls Shubham Power, an admin generates a 6-digit code in the admin
 * panel, and the customer enters that code here with a new password.
 */
@Composable
fun ForgetPasswordScreen(
    modifier: Modifier = Modifier,
    onBackToLogin: () -> Unit = {},
) {
    var phoneno by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 40.dp, vertical = 24.dp)
        ) {
            Text(
                text = "Forget Password",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.size(5.dp))
            Text(
                text = "Contact Shubham Power for Password Reset before Proceeding.\n" +
                    "9851143617\n" +
                    "9761611492",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Spacer(Modifier.size(2.dp))
            Text(
                text = "The code is valid for 15 minutes and can be used only once.",
                fontSize = 12.sp,
                color = Color.White
            )
            Spacer(Modifier.size(24.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                UnderlinedField(
                    value = phoneno,
                    onValueChange = {
                        phoneno = it.filter(Char::isDigit).take(10)
                        errorMessage = null
                    },
                    placeholder = "Phone number",
                    keyboardType = KeyboardType.Phone,
                )
                Spacer(Modifier.height(12.dp))
                UnderlinedField(
                    value = code,
                    onValueChange = {
                        code = it.filter(Char::isDigit).take(6)
                        errorMessage = null
                    },
                    placeholder = "6-digit code from Shubham Power",
                    keyboardType = KeyboardType.Number,
                )
                Spacer(Modifier.height(12.dp))
                UnderlinedField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    placeholder = "New password",
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                )
                Spacer(Modifier.height(12.dp))
                UnderlinedField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorMessage = null
                    },
                    placeholder = "Confirm new password",
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                )
                if (errorMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        color = Color.Red,
                        fontSize = 12.sp
                    )
                }
                if (successMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = successMessage!!,
                        color = Color(0xFF2E7D32),
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.height(28.dp))
                Button(
                    onClick = {
                        when {
                            phoneno.length != 10 -> {
                                errorMessage = "Enter your 10-digit phone number"
                                return@Button
                            }

                            code.length != 6 -> {
                                errorMessage = "Enter the 6-digit code from Shubham Power"
                                return@Button
                            }

                            password.isBlank() -> {
                                errorMessage = "Please set a new password"
                                return@Button
                            }

                            password != confirmPassword -> {
                                errorMessage = "The two passwords do not match"
                                return@Button
                            }
                        }
                        scope.launch {
                            isLoading = true
                            errorMessage = null
                            successMessage = null
                            try {
                                resetPasswordWithCode(phoneno, code, password)
                                successMessage = "Password reset. You can log in now."
                                code = ""
                                password = ""
                                confirmPassword = ""
                            } catch (e: Exception) {
                                errorMessage = e.message ?: "Could not reset the password."
                            } finally {
                                isLoading = false
                            }
                        }
                    },
                    enabled = !isLoading,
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
                            text = "Reset Password",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Back to Log In",
                    Modifier.clickable(onClick = onBackToLogin),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF93051B)
                )
            }
        }
    }
}

@Composable
private fun UnderlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    isPassword: Boolean = false,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
        cursorBrush = SolidColor(Color(0xFFEC5F5F)),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (isPassword) {
            PasswordVisualTransformation()
        } else {
            androidx.compose.ui.text.input.VisualTransformation.None
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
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
            .padding(horizontal = 8.dp),
        decorationBox = { innerTextField ->
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.fillMaxSize()
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                }
                innerTextField()
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
fun ForgetPasswordScreenPreview(modifier: Modifier = Modifier) {
    ForgetPasswordScreen(Modifier)
}
