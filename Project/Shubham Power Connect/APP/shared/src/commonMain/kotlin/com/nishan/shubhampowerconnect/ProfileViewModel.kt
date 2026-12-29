package com.nishan.shubhampowerconnect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Profile screen state: the loaded profile and where the chat button leads. */
data class ProfileUiState(
    val profile: UserProfile? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val openChatId: String? = null,
    val openChatList: Boolean = false,
    val isDeleting: Boolean = false,
    val deleteError: String? = null,
    val accountDeleted: Boolean = false,
    val isSavingEmail: Boolean = false,
    val emailError: String? = null,
    val emailSaved: Boolean = false,
)

/** Loads the signed-in profile and picks the right chat target. */
class ProfileViewModel(private val uid: String) : ViewModel() {
    private val _uiState = MutableStateFlow(
        ProfileUiState(isLoading = uid.isNotBlank())
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { NotificationStore.refresh(uid) }
        fetchProfile()
    }

    private fun fetchProfile() {
        if (uid.isBlank()) {
            _uiState.update { it.copy(isLoading = false) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = ProfileRepository.loadProfile(uid)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(profile = result.value, isLoading = false)
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.error.message)
                }
            }
        }
    }

    /**
     * Opens the customer's latest chat, or asks for the chat list when there
     * is no chat yet.
     */
    fun onMessageClick() {
        viewModelScope.launch {
            val id = ChatRepository.latestChatId(uid).getOrNull()
            if (id != null) {
                _uiState.update { it.copy(openChatId = id) }
            } else {
                _uiState.update { it.copy(openChatList = true) }
            }
        }
    }

    fun consumeChatTarget() {
        _uiState.update { it.copy(openChatId = null, openChatList = false) }
    }

    /** Saves the optional contact email. An empty value clears it. */
    fun saveEmail(email: String) {
        if (uid.isBlank() || _uiState.value.isSavingEmail) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingEmail = true, emailError = null, emailSaved = false) }
            when (val result = ProfileRepository.saveEmail(uid, email.trim())) {
                is AppResult.Success -> {
                    val saved = email.trim().lowercase()
                    _uiState.update { state ->
                        state.copy(
                            profile = state.profile?.copy(email = saved),
                            isSavingEmail = false,
                            emailSaved = true,
                        )
                    }
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isSavingEmail = false, emailError = result.error.message)
                }
            }
        }
    }

    fun consumeEmailSaved() {
        _uiState.update { it.copy(emailSaved = false, emailError = null) }
    }

    /** Closes the signed-in account after the user types the password. */
    fun deleteAccount(password: String) {
        if (uid.isBlank() || _uiState.value.isDeleting) return
        if (password.isEmpty()) {
            _uiState.update { it.copy(deleteError = "Enter your password.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, deleteError = null) }
            when (val result = ProfileRepository.deleteAccount(uid, password)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isDeleting = false, accountDeleted = true)
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isDeleting = false, deleteError = result.error.message)
                }
            }
        }
    }
}
