package com.nishan.shubhampowerconnect.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.nishan.shubhampowerconnect.viewmodel.AuthUiState
import com.nishan.shubhampowerconnect.viewmodel.AuthViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    authViewModel: AuthViewModel,
    onSendOtpRequested: (phoneNumber: String) -> Unit,
    onAuthSuccess: () -> Unit
) {
    val uiState by authViewModel.uiState.collectAsState()

    var phoneNumber by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var representativeName by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("") }
    var vatNumber by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("Kathmandu Valley") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(uiState) {
        if (uiState is AuthUiState.Authenticated) {
            onAuthSuccess()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shubham Power Connect") }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            when (val state = uiState) {
                is AuthUiState.Idle, is AuthUiState.Error -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Customer Phone Verification",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it },
                            label = { Text("Mobile Phone Number (+977...)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onSendOtpRequested(phoneNumber.trim()) },
                            enabled = phoneNumber.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Send OTP")
                        }
                        if (state is AuthUiState.Error) {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                is AuthUiState.OtpSent -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Enter 6-Digit OTP",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        OutlinedTextField(
                            value = otpCode,
                            onValueChange = { otpCode = it },
                            label = { Text("OTP Code") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { authViewModel.verifyOtp(state.verificationId, otpCode.trim()) },
                            enabled = otpCode.length >= 6,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Verify OTP")
                        }
                    }
                }
                is AuthUiState.ProfileRequired -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Complete Registration Profile",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        OutlinedTextField(
                            value = representativeName,
                            onValueChange = { representativeName = it },
                            label = { Text("Representative Name") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = companyName,
                            onValueChange = { companyName = it },
                            label = { Text("Company Name") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = vatNumber,
                            onValueChange = { if (it.length <= 9) vatNumber = it },
                            label = { Text("VAT Number (Exactly 9 digits)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Delivery Address / Location") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = {},
                            enabled = false,
                            label = { Text("Verified Phone (Non-editable)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password (>8 chars, symbol, number)") },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                TextButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Text(if (passwordVisible) "Hide" else "Show")
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                authViewModel.registerCustomerProfile(
                                    representativeName = representativeName,
                                    companyName = companyName,
                                    vatNumber = vatNumber,
                                    lat = 27.7172,
                                    lng = 85.3240,
                                    address = address,
                                    phoneNumber = phoneNumber
                                )
                            },
                            enabled = representativeName.isNotBlank() && companyName.isNotBlank() && vatNumber.length == 9,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Submit & Create Account")
                        }
                    }
                }
                is AuthUiState.Loading -> {
                    CircularProgressIndicator()
                }
                is AuthUiState.Authenticated -> {
                    Text("Successfully authenticated!")
                }
            }
        }
    }
}
