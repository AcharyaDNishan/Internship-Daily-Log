package com.nishan.shubhampowerconnect

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What the rest of the app needs to know about the signed-in account. */
data class AuthState(
    val session: SavedSession? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
) {
    val uid: String get() = session?.uid.orEmpty()
    val phoneNumber: String get() = session?.phoneNumber.orEmpty()
    val role: String get() = session?.role ?: Roles.CUSTOMER
    val isAdmin: Boolean get() = role == Roles.ADMIN
    val isSignedIn: Boolean get() = uid.isNotBlank()
}

/**
 * Single source of truth for the signed-in session. It wraps the account RPCs
 * in [UserAuth] and the on-device [SessionStore], and emits every change to
 * [state] so screens follow sign-in and sign-out.
 */
object AuthRepository {
    private val _state = MutableStateFlow(AuthState())
    val state: StateFlow<AuthState> = _state.asStateFlow()

    /** Restores a saved session at launch, refreshing it on the server if needed. */
    suspend fun restore(storage: SessionStorage): SavedSession? {
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        val saved = runCatching { resumeSession(storage) }.getOrNull()
            ?.takeIf { it.accessToken.isNotBlank() && it.refreshToken.isNotBlank() }
        if (saved == null) {
            AppSession.clear()
            SessionStore.clear(storage)
        } else {
            AppSession.setToken(saved.accessToken)
        }
        _state.value = AuthState(session = saved)
        return saved
    }

    /** Checks the password and starts a session. The caller saves it on success. */
    suspend fun signIn(phoneNumber: String, password: String): AppResult<SavedSession> {
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        val result = loginWithPassword(phoneNumber, password)
        when (result) {
            is AppResult.Success -> {
                if (result.value.accessToken.isBlank() || result.value.refreshToken.isBlank()) {
                    AppSession.clear()
                    val failure = AppResult.Failure(
                        AppError.validation("Could not start your session. Please try again.")
                    )
                    _state.update { it.copy(isLoading = false, errorMessage = failure.error.message) }
                    return failure
                }
                AppSession.setToken(result.value.accessToken)
                _state.value = AuthState(session = result.value)
            }
            is AppResult.Failure ->
                _state.update { it.copy(isLoading = false, errorMessage = result.error.message) }
        }
        return result
    }

    /**
     * Creates the customer account and starts its session. A failed session
     * handshake still returns a local session so the new user can continue.
     */
    suspend fun registerAccount(
        uid: String,
        phoneNumber: String,
        password: String,
    ): AppResult<SavedSession> {
        val finalPhone = normalizePhoneNumber(phoneNumber)
            ?: return AppResult.Failure(
                AppError.validation("Enter a valid phone number, e.g. 98XXXXXXXX")
            )
        val finalUid = uid.ifBlank { userIdForPhone(finalPhone) }
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        val result = appResultOf("Failed to save user data") {
            savePasswordCredentials(finalUid, finalPhone, password)
            val session = runCatching { issueSession(finalPhone, password) }.getOrNull()
                ?: throw IllegalStateException("Could not start your session. Please try again.")
            if (session.accessToken.isBlank() || session.refreshToken.isBlank()) {
                throw IllegalStateException("Could not start your session. Please try again.")
            }
            AppSession.setToken(session.accessToken)
            _state.value = AuthState(session = session)
            session
        }
        if (result is AppResult.Failure) {
            _state.update { it.copy(isLoading = false, errorMessage = result.error.message) }
        }
        return result
    }

    /** Stores a session that has already been issued by sign-in or sign-up. */
    fun onSignedIn(session: SavedSession, storage: SessionStorage) {
        if (session.accessToken.isBlank() || session.refreshToken.isBlank()) return
        AppSession.setToken(session.accessToken)
        SessionStore.save(storage, session)
        _state.value = AuthState(session = session)
    }

    /** Clears the saved session on this device and revokes it on the server. */
    suspend fun signOut(storage: SessionStorage) {
        _state.value = AuthState()
        // Keep the access token in memory during the revoke call, so the
        // server can revoke the session from the refresh or access token.
        revokeSession(storage)
        AppSession.clear()
        SessionStore.clear(storage)
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    /** Admin only: resets a customer's password with a one-time code. */
    suspend fun resetPassword(
        phoneNumber: String,
        code: String,
        newPassword: String,
    ): AppResult<Unit> = appResultOf("Could not reset the password.") {
        com.nishan.shubhampowerconnect.resetPasswordWithCode(phoneNumber, code, newPassword)
    }

    /** Admin only: creates another admin account. */
    suspend fun createAdmin(
        adminUid: String,
        phoneNumber: String,
        password: String,
    ): AppResult<Unit> = appResultOf("Could not create the admin account.") {
        com.nishan.shubhampowerconnect.createAdminAccount(adminUid, phoneNumber, password)
    }

    /** Admin only: creates a one-time password reset code. */
    suspend fun createResetCode(
        adminUid: String,
        phoneNumber: String,
        code: String,
    ): AppResult<Unit> = appResultOf("Could not create the reset code.") {
        com.nishan.shubhampowerconnect.createPasswordReset(adminUid, phoneNumber, code)
    }
}
