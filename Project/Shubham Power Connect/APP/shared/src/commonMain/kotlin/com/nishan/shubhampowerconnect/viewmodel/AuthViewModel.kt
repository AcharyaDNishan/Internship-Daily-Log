package com.nishan.shubhampowerconnect.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nishan.shubhampowerconnect.data.AuthRepository
import com.nishan.shubhampowerconnect.data.AuthResult
import com.nishan.shubhampowerconnect.data.UserRepository
import com.nishan.shubhampowerconnect.model.AppRole
import com.nishan.shubhampowerconnect.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class AuthUiState {
    object Idle : AuthUiState()
    object Loading : AuthUiState()
    data class OtpSent(val verificationId: String) : AuthUiState()
    object ProfileRequired : AuthUiState()
    data class Authenticated(val user: User) : AuthUiState()
    data class Error(val message: String) : AuthUiState()
}

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun checkUserSession() {
        viewModelScope.launch {
            val uid = authRepository.getCurrentUserUid()
            if (uid != null) {
                val profile = userRepository.getUserProfile(uid)
                if (profile != null) {
                    _uiState.value = AuthUiState.Authenticated(profile)
                } else {
                    _uiState.value = AuthUiState.ProfileRequired
                }
            } else {
                _uiState.value = AuthUiState.Idle
            }
        }
    }

    fun onOtpSent(verificationId: String) {
        _uiState.value = AuthUiState.OtpSent(verificationId)
    }

    fun verifyOtp(verificationId: String, code: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            when (val result = authRepository.verifyOtp(verificationId, code)) {
                is AuthResult.Success -> {
                    val profile = userRepository.getUserProfile(result.uid)
                    if (profile != null) {
                        _uiState.value = AuthUiState.Authenticated(profile)
                    } else {
                        _uiState.value = AuthUiState.ProfileRequired
                    }
                }
                is AuthResult.Error -> {
                    _uiState.value = AuthUiState.Error(result.message)
                }
                else -> {}
            }
        }
    }

    fun registerCustomerProfile(
        representativeName: String,
        companyName: String,
        vatNumber: String,
        lat: Double,
        lng: Double,
        address: String,
        phoneNumber: String
    ) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading

            // VAT Validation: BR-02 (exactly 9 digits string)
            val cleanVat = vatNumber.trim()
            if (cleanVat.length != 9 || !cleanVat.all { it.isDigit() }) {
                _uiState.value = AuthUiState.Error("VAT number must contain exactly 9 digits.")
                return@launch
            }

            // BR-03: Unique VAT check
            if (userRepository.checkVatExists(cleanVat)) {
                _uiState.value = AuthUiState.Error("This VAT number is already registered.")
                return@launch
            }

            val uid = authRepository.getCurrentUserUid()
            if (uid == null) {
                _uiState.value = AuthUiState.Error("Session expired. Please verify phone number again.")
                return@launch
            }

            val newUser = User(
                uid = uid,
                representativeName = representativeName.trim(),
                companyName = companyName.trim(),
                vatNumber = cleanVat,
                phoneNumber = phoneNumber,
                locationLatitude = lat,
                locationLongitude = lng,
                locationAddress = address.trim(),
                role = AppRole.CUSTOMER,
                accountStatus = "ACTIVE",
                createdAt = 0L
            )

            val saved = userRepository.saveUserProfile(newUser)
            if (saved) {
                _uiState.value = AuthUiState.Authenticated(newUser)
            } else {
                _uiState.value = AuthUiState.Error("Failed to save customer profile.")
            }
        }
    }

    fun signOut() {
        authRepository.signOut()
        _uiState.value = AuthUiState.Idle
    }
}
