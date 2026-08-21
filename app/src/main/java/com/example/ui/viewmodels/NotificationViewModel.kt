package com.example.ui.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.NotificationEntity
import com.example.data.local.UserEntity
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.NotificationRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotificationViewModel(
    private val authRepository: AuthRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    val currentUser: StateFlow<UserEntity?> = authRepository.currentUserState

    val notifications: StateFlow<List<NotificationEntity>> = currentUser.flatMapLatest { user ->
        if (user != null) notificationRepository.getNotificationsFlow(user.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadCount: StateFlow<Int> = currentUser.flatMapLatest { user ->
        if (user != null) notificationRepository.getUnreadCountFlow(user.id) else flowOf(0)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun markAllAsRead() {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            notificationRepository.markAllAsRead(user.id)
        }
    }

    fun clearAll() {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            notificationRepository.clearAll(user.id)
        }
    }
}

class NotificationViewModelFactory(
    private val context: Context
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val auth = AuthRepository.getInstance(context)
        val notif = NotificationRepository.getInstance(context)
        return NotificationViewModel(auth, notif) as T
    }
}
