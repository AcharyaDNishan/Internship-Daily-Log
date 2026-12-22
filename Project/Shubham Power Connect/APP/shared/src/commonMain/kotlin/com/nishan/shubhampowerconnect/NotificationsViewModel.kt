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
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val loadMoreError: String? = null,
)

/** Loads notifications in pages and marks them read through the server. */
class NotificationsViewModel(private val uid: String) : ViewModel() {
    private val _uiState = MutableStateFlow(NotificationsUiState())
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    isLoadingMore = false,
                    hasMore = false,
                    loadMoreError = null,
                )
            }
            when (val result = NotificationsRepository.list(uid, NOTIFICATION_PAGE_SIZE, 0)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        items = result.value,
                        isLoading = false,
                        hasMore = result.value.size >= NOTIFICATION_PAGE_SIZE,
                    )
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.error.message)
                }
            }
        }
    }

    /** Fetches the next page and appends it to the list. */
    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.hasMore) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
            val offset = state.items.size
            when (val result = NotificationsRepository.list(uid, NOTIFICATION_PAGE_SIZE, offset)) {
                is AppResult.Success -> _uiState.update { current ->
                    val known = current.items.mapTo(mutableSetOf()) { it.id }
                    val added = result.value.filter { known.add(it.id) }
                    current.copy(
                        items = current.items + added,
                        isLoadingMore = false,
                        hasMore = result.value.size >= NOTIFICATION_PAGE_SIZE,
                    )
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isLoadingMore = false, loadMoreError = result.error.message)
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
