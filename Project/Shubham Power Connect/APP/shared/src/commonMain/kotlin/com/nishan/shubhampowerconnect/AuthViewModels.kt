package com.nishan.shubhampowerconnect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Splash state: ready becomes true after the saved session is restored. */
data class SplashUiState(
    val ready: Boolean = false,
    val session: SavedSession? = null,
    val needsProfileSetup: Boolean = false,
)

/** Restores the saved sign-in during the splash animation. */
class SplashViewModel(private val storage: SessionStorage) : ViewModel() {
    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            delay(1000L)
            val session = AuthRepository.restore(storage)
            val needsProfileSetup = if (session == null || session.uid.isBlank()) {
                false
            } else {
                when (val result = ProfileRepository.loadProfile(session.uid)) {
                    is AppResult.Success -> result.value.needsProfileSetup()
                    // On a network error, do not force the setup screen.
                    is AppResult.Failure -> false
                }
            }
            _uiState.value = SplashUiState(
                ready = true,
                session = session,
                needsProfileSetup = needsProfileSetup,
            )
        }
    }
}

/** Login form state, validation and the sign-in call. */
data class LoginUiState(
    val phone: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val loggedInSession: SavedSession? = null,
)

class LoginViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onPhoneChange(value: String) {
        _uiState.update { it.copy(phone = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun signIn() {
        val state = _uiState.value
        if (state.isLoading) return
        if (state.phone.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter your phone number") }
            return
        }
        if (!isValidPhoneNumber(state.phone)) {
            _uiState.update { it.copy(errorMessage = "Enter your 10-digit phone number") }
            return
        }
        if (state.password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter your password") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = AuthRepository.signIn(state.phone, state.password)) {
                is AppResult.Success ->
                    _uiState.update { it.copy(isLoading = false, loggedInSession = result.value) }
                is AppResult.Failure ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.error.message) }
            }
        }
    }

    fun consumeSession() {
        _uiState.update { it.copy(loggedInSession = null) }
    }
}

/** Phone step of sign-up: checks the number before the password screen. */
data class SignInPhoneUiState(
    val phone: String = "",
    val errorMessage: String? = null,
)

class SignInPhoneViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(SignInPhoneUiState())
    val uiState: StateFlow<SignInPhoneUiState> = _uiState.asStateFlow()

    fun onPhoneChange(value: String) {
        _uiState.update { it.copy(phone = value, errorMessage = null) }
    }

    /**
     * Validates the phone number and returns the normalized value, or null
     * when the error is shown instead.
     */
    fun submit(): String? {
        val phone = _uiState.value.phone
        if (phone.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter a valid phone number") }
            return null
        }
        if (!isValidPhoneNumber(phone)) {
            _uiState.update {
                it.copy(errorMessage = "Enter your 10-digit phone number, e.g. 98XXXXXXXX")
            }
            return null
        }
        val normalized = normalizePhoneNumber(phone)
        if (normalized == null) {
            _uiState.update {
                it.copy(errorMessage = "Enter your 10-digit phone number, e.g. 98XXXXXXXX")
            }
            return null
        }
        return normalized
    }
}

/** Sign-up password form state and account creation. */
data class SetPasswordUiState(
    val password: String = "",
    val passwordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val session: SavedSession? = null,
)

class SetPasswordViewModel(
    private val uid: String,
    private val phoneNumber: String,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SetPasswordUiState())
    val uiState: StateFlow<SetPasswordUiState> = _uiState.asStateFlow()

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isLoading) return
        if (state.password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please set a password") }
            return
        }
        if (!isValidPassword(state.password)) {
            _uiState.update { it.copy(errorMessage = PASSWORD_RULE_MESSAGE) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            // The account exists now, so log it in without asking for the
            // password again. A failed handshake still lets the user in
            // locally and retries on the next login.
            when (val result = AuthRepository.registerAccount(
                uid = uid,
                phoneNumber = phoneNumber,
                password = state.password,
            )) {
                is AppResult.Success ->
                    _uiState.update { it.copy(isLoading = false, session = result.value) }
                is AppResult.Failure ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = result.error.message)
                    }
            }
        }
    }

    fun consumeSession() {
        _uiState.update { it.copy(session = null) }
    }
}

/** Forgot-password form state, input rules and the reset call. */
data class ForgotPasswordUiState(
    val phone: String = "",
    val code: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
)

class ForgotPasswordViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(ForgotPasswordUiState())
    val uiState: StateFlow<ForgotPasswordUiState> = _uiState.asStateFlow()

    fun onPhoneChange(value: String) {
        _uiState.update {
            it.copy(phone = value.filter { it in '0'..'9' }.take(10), errorMessage = null)
        }
    }

    fun onCodeChange(value: String) {
        _uiState.update {
            it.copy(code = value.filter { it in '0'..'9' }.take(6), errorMessage = null)
        }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update { it.copy(confirmPassword = value, errorMessage = null) }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isLoading) return
        val validation = when {
            !isValidPhoneNumber(state.phone) -> "Enter your 10-digit phone number"
            state.code.length != 6 -> "Enter the 6-digit code from Shubham Power"
            state.password.isBlank() -> "Please set a new password"
            !isValidPassword(state.password) -> PASSWORD_RULE_MESSAGE
            state.password != state.confirmPassword -> "The two passwords do not match"
            else -> null
        }
        if (validation != null) {
            _uiState.update { it.copy(errorMessage = validation) }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, errorMessage = null, successMessage = null)
            }
            when (val result = AuthRepository.resetPassword(state.phone, state.code, state.password)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        successMessage = "Password reset. You can log in now.",
                        code = "",
                        password = "",
                        confirmPassword = "",
                    )
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.error.message)
                }
            }
        }
    }
}
