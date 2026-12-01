package com.nishan.shubhampowerconnect

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val CoralPrimary = Color(0xFFFF7E7E)
private val TextDark = Color(0xFF2D2D2D)
private val TextMuted = Color(0xFF8C8C8C)
private val TextFieldBorder = Color(0xFFE5E5E5)

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    onSignInClick: (String, String) -> Unit = { _, _ -> },
    onForgotPasswordClick: () -> Unit = {},
    onSignUpClick: () -> Unit = {}
) {
    var phoneno by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(true) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .verticalScroll(rememberScrollState())
    ) {
        TopographicWaveHeader(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
        ) {
            Text(
                text = "Sign in",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = TextDark
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .width(68.dp)
                    .height(3.dp)
                    .background(CoralPrimary, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.height(32.dp))
            UnderlinedInputField(
                label = "Phone Number",
                value = phoneno,
                onValueChange = { phoneno = it },
                placeholder = "Enter your phone number",
                leadingIcon = { EmailFieldIcon() },
                keyboardType = KeyboardType.Email
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Password Field
            UnderlinedInputField(
                label = "Password",
                value = password,
                onValueChange = { password = it },
                placeholder = "Enter your password",
                leadingIcon = { LockFieldIcon() },
                keyboardType = KeyboardType.Password,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier.size(24.dp)
                    ) {
                        VisibilityFieldIcon(visible = passwordVisible)
                    }
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Remember Me + Forgot Password Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { rememberMe = !rememberMe }
                ) {
                    // Custom Coral Square Checkbox
                    Surface(
                        modifier = Modifier.size(18.dp),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.5.dp, CoralPrimary),
                        color = Color.White
                    ) {
                        if (rememberMe) {
                            Box(
                                modifier = Modifier
                                    .padding(3.dp)
                                    .background(CoralPrimary, RoundedCornerShape(2.dp))
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Remember Me",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextDark
                    )
                }

                Text(
                    text = "Forgot Password?",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoralPrimary,
                    modifier = Modifier.clickable { onForgotPasswordClick() }
                )
            }

            Spacer(modifier = Modifier.height(42.dp))

            // Primary Sign In Button
            Button(
                onClick = { onSignInClick(phoneno, password) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary)
            ) {
                Text(
                    text = "Sign in",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Bottom Sign Up Prompt
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = TextMuted)) {
                            append("Don't have an Account ? ")
                        }
                        withStyle(SpanStyle(color = CoralPrimary, fontWeight = FontWeight.SemiBold)) {
                            append("Sign up")
                        }
                    },
                    fontSize = 13.sp,
                    modifier = Modifier.clickable { onSignUpClick() }
                )
            }
        }
    }
}

@Composable
fun UnderlinedInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    leadingIcon: (@Composable () -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    singleLine: Boolean = true,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = TextDark
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White, RoundedCornerShape(12.dp))
                .border(1.dp, TextFieldBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leadingIcon?.invoke()
            Spacer(modifier = Modifier.width(10.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                textStyle = TextStyle(fontSize = 16.sp, color = TextDark),
                singleLine = singleLine,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                visualTransformation = visualTransformation,
                placeholder = {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 16.sp,
                            color = TextMuted
                        )
                    }
                }
            )
            trailingIcon?.invoke()
        }
        HorizontalDivider(
            color = TextFieldBorder,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

@Composable
private fun EmailFieldIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0f, h * 0.24f)
            lineTo(0f, h * 0.1f)
            lineTo(w * 0.5f, h * 0.1f)
            lineTo(w, h * 0.1f)
            lineTo(w, h * 0.24f)
            close()
        }
        drawPath(path, TextMuted)
    }
}

@Composable
private fun LockFieldIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val shackle = Path().apply {
            addRoundRect(Rect(0f, h * 0.28f, w, h * 0.46f), h * 0.16f, h * 0.16f)
        }
        val body = Path().apply {
            addRoundRect(Rect(0f, h * 0.44f, w, h * 0.84f), h * 0.18f, h * 0.18f)
        }
        drawPath(shackle, TextMuted)
        drawPath(body, TextMuted)
    }
}

@Composable
private fun VisibilityFieldIcon(modifier: Modifier = Modifier, visible: Boolean) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val color = TextMuted
        val eye = Path().apply {
            addCircle(Offset(w / 2f, h / 2f), h * 0.24f)
        }
        drawPath(eye, color)
        val pupil = Path().apply {
            addCircle(Offset(w / 2f, h / 2f), h * 0.11f)
        }
        drawPath(pupil, Color.White)
        if (!visible) {
            drawLine(
                start = Offset(w * 0.3f, h * 0.3f),
                end = Offset(w * 0.7f, h * 0.7f),
                color = color,
                strokeWidth = 0.06.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun TopographicWaveHeader(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // S-Curve Wave Shape
        val wavePath = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.88f)
            cubicTo(
                x1 = w * 0.65f, y1 = h * 1.08f,
                x2 = w * 0.42f, y2 = h * 0.66f,
                x3 = 0f, y3 = h * 0.78f
            )
            close()
        }

        // Fill Coral Background
        drawPath(path = wavePath, color = CoralPrimary)

        // Topographic contour lines clipped to the wave
        val contourCount = 5
        repeat(contourCount) { index ->
            val t = if (contourCount == 1) 0f else index / (contourCount - 1).toFloat()
            val lineY = h * 0.08f + (h * 0.84f) * t
            val contourPath = Path().apply {
                moveTo(0f, lineY)
                lineTo(w, lineY)
            }
            clipPath(path = wavePath)
            drawPath(
                path = contourPath,
                color = Color.White.copy(alpha = 0.12f),
                style = Stroke(width = 1.5f)
            )
            clipPath(path = Path())
        }
    }
}

@Preview(showSystemUi = true)
@Composable
fun LoginScreenPreview() {
    LoginScreen()
}
