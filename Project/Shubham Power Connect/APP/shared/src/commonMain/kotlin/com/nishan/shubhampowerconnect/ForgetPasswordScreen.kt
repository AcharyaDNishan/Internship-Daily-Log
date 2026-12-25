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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nishan.shubhampowerconnect.ui.WaveBG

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
    val viewModel: ForgotPasswordViewModel = viewModel { ForgotPasswordViewModel() }
    val state by viewModel.uiState.collectAsState()
    val phoneno = state.phone
    val code = state.code
    val password = state.password
    val confirmPassword = state.confirmPassword
    val isLoading = state.isLoading
    val errorMessage = state.errorMessage
    val successMessage = state.successMessage
    val dialer = rememberPhoneDialer()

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
                .padding(horizontal = responsiveSidePadding(AppLayout.MaxFormWidth, 32.dp), vertical = 24.dp)
        ) {
            Text(
                text = "Forget Password",
                fontSize = 28.sp, lineHeight = 42.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.size(8.dp))
            Text(
                text = "Contact Shubham Power for your password reset code before you continue.",
                fontSize = 14.sp, lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF212121)
            )
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("9851143617", "9761611492").forEach { number ->
                    Text(
                        text = number,
                        fontSize = 14.sp, lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.clickable { dialer(number) },
                    )
                }
                InfoTooltip("Tap a number to call Shubham Power.")
            }
            Spacer(Modifier.size(15.dp))
            Text(
                text = "The code is valid for 15 minutes and can be used only once.",
                fontSize = 12.sp, lineHeight = 18.sp,
                color = Color(0xFF6B7280)
            )
            Spacer(Modifier.size(24.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                UnderlinedField(
                    value = phoneno,
                    onValueChange = viewModel::onPhoneChange,
                    placeholder = "Phone number",
                    keyboardType = KeyboardType.Phone,
                )
                Spacer(Modifier.height(12.dp))
                UnderlinedField(
                    value = code,
                    onValueChange = viewModel::onCodeChange,
                    placeholder = "6-digit code from Shubham Power",
                    keyboardType = KeyboardType.Number,
                )
                Spacer(Modifier.height(12.dp))
                UnderlinedField(
                    value = password,
                    onValueChange = viewModel::onPasswordChange,
                    placeholder = "New password",
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                )
                Spacer(Modifier.height(12.dp))
                UnderlinedField(
                    value = confirmPassword,
                    onValueChange = viewModel::onConfirmPasswordChange,
                    placeholder = "Confirm new password",
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                )
                if (errorMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        color = Color(0xFFB91C1C),
                        fontSize = 12.sp, lineHeight = 18.sp
                    )
                }
                if (successMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = successMessage!!,
                        color = Color(0xFF2E7D32),
                        fontSize = 12.sp, lineHeight = 18.sp
                    )
                }
                Spacer(Modifier.height(32.dp))
                Button(
                    onClick = { viewModel.submit() },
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
                            text = "Reset Password",
                            fontSize = 16.sp, lineHeight = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Back to Log In",
                    Modifier.clickable(onClick = onBackToLogin),
                    fontSize = 14.sp, lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFD71935)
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
        textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF212121)),
        cursorBrush = SolidColor(Color(0xFFD71935)),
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
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 14.sp, lineHeight = 21.sp,
                        color = Color(0xFF6B7280)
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
