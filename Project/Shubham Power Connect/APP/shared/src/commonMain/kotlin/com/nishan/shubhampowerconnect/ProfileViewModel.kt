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
}
