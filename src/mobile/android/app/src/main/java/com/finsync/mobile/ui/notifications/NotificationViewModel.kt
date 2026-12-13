package com.finsync.mobile.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finsync.mobile.data.remote.NotificationDestinationDto
import com.finsync.mobile.data.remote.NotificationItemDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

data class NotificationUiState(
    val items: List<NotificationItemDto> = emptyList(),
    val nextCursor: String? = null,
    val hasMore: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val openingId: String? = null,
    val destination: NotificationDestinationDto? = null,
    val error: String? = null,
)

class NotificationViewModel(
    private val repository: NotificationRepository = NotificationRepository(),
) : ViewModel() {
    private val _uiState = MutableStateFlow(NotificationUiState())
    val uiState = _uiState.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val response = repository.list()
                _uiState.update {
                    it.copy(
                        items = response.items,
                        nextCursor = response.page?.nextCursor,
                        hasMore = response.page?.hasMore == true,
                        isLoading = false,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(isLoading = false, error = error.toUserMessage()) }
            }
        }
    }

    fun loadMore() {
        val cursor = _uiState.value.nextCursor ?: return
        if (_uiState.value.isLoadingMore) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, error = null) }
            try {
                val response = repository.list(cursor)
                _uiState.update { current ->
                    val knownIds = current.items.mapTo(mutableSetOf()) { it.id }
                    current.copy(
                        items = current.items + response.items.filter { knownIds.add(it.id) },
                        nextCursor = response.page?.nextCursor,
                        hasMore = response.page?.hasMore == true,
                        isLoadingMore = false,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(isLoadingMore = false, error = error.toUserMessage()) }
            }
        }
    }

    fun markRead(notificationId: String) {
        viewModelScope.launch {
            try {
                repository.markRead(notificationId)
                _uiState.update { current ->
                    current.copy(items = current.items.map {
                        if (it.id == notificationId && it.readAt == null) {
                            it.copy(readAt = java.time.Instant.now().toString())
                        } else {
                            it
                        }
                    })
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(error = error.toUserMessage()) }
            }
        }
    }

    fun open(notificationId: String) {
        if (_uiState.value.openingId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(openingId = notificationId, destination = null, error = null) }
            try {
                val destination = repository.resolveDestination(notificationId)
                repository.markRead(notificationId)
                _uiState.update { current ->
                    current.copy(
                        items = current.items.map {
                            if (it.id == notificationId && it.readAt == null) {
                                it.copy(readAt = java.time.Instant.now().toString())
                            } else {
                                it
                            }
                        },
                        destination = destination,
                        openingId = null,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(openingId = null, error = error.toUserMessage())
                }
            }
        }
    }

    fun clearDestination() {
        _uiState.update { it.copy(destination = null) }
    }

    fun clearForSignOut() {
        _uiState.value = NotificationUiState()
    }

    private fun Exception.toUserMessage(): String = when (this) {
        is HttpException -> when (code()) {
            404 -> "This notification or its destination is no longer available."
            else -> "The server returned an error (${code()})."
        }
        is IOException -> "Unable to connect to FinSync. Check the server connection and try again."
        else -> message?.takeIf(String::isNotBlank) ?: "Something went wrong. Please try again."
    }
}
