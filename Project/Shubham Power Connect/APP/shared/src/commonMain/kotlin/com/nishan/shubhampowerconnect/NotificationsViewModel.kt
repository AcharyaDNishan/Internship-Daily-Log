package com.nishan.shubhampowerconnect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Notification list state. */
data class NotificationsUiState(
    val items: List<AppNotification> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

/** Loads notifications and marks them read through the server. */
class NotificationsViewModel(private val uid: String) : ViewModel() {
    private val _uiState = MutableStateFlow(NotificationsUiState())
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = NotificationsRepository.list(uid)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(items = result.value, isLoading = false)
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.error.message)
                }
            }
        }
    }

    /** Marks one notification read on the server, updating the row right away. */
    fun markRead(item: AppNotification) {
        if (item.isRead) return
        _uiState.update { state ->
            state.copy(
                items = state.items.map {
                    if (it.id == item.id) it.copy(isRead = true) else it
                }
            )
        }
        viewModelScope.launch {
            NotificationsRepository.markRead(uid, item.id).onSuccess {
                NotificationStore.refresh(uid)
            }
            // A failed call leaves the row shown as read; a later reload will
            // tell the truth.
        }
    }

    fun markAllRead() {
        viewModelScope.launch {
            when (val result = NotificationsRepository.markAllRead(uid)) {
                is AppResult.Success -> {
                    _uiState.update { state ->
                        state.copy(items = state.items.map { it.copy(isRead = true) })
                    }
                    NotificationStore.refresh(uid)
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(errorMessage = result.error.message)
                }
            }
        }
    }
}
