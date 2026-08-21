package com.example.ui.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AdminAuditLogEntity
import com.example.data.local.AppSettingsEntity
import com.example.data.local.FraudFlagEntity
import com.example.data.local.TaskEntity
import com.example.data.local.UserEntity
import com.example.data.local.VideoCampaignEntity
import com.example.data.local.WithdrawalEntity
import com.example.domain.model.WithdrawalStatus
import com.example.domain.repository.AdminActionResult
import com.example.domain.repository.AdminDashboardMetrics
import com.example.domain.repository.AdminRepository
import com.example.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class AdminUiEvent {
    data class ShowToast(val message: String) : AdminUiEvent()
}

class AdminViewModel(
    private val authRepository: AuthRepository,
    private val adminRepository: AdminRepository
) : ViewModel() {

    val currentUser: StateFlow<UserEntity?> = authRepository.currentUserState

    val allUsers: StateFlow<List<UserEntity>> = adminRepository.getAllUsersFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allWithdrawals: StateFlow<List<WithdrawalEntity>> = adminRepository.getAllWithdrawalsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCampaigns: StateFlow<List<VideoCampaignEntity>> = adminRepository.getAllCampaignsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTasks: StateFlow<List<TaskEntity>> = adminRepository.getAllTasksFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AdminAuditLogEntity>> = adminRepository.getAuditLogsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val fraudFlags: StateFlow<List<FraudFlagEntity>> = adminRepository.getFraudFlagsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appSettings: StateFlow<AppSettingsEntity?> = adminRepository.getSettingsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _metrics = MutableStateFlow<AdminDashboardMetrics?>(null)
    val metrics: StateFlow<AdminDashboardMetrics?> = _metrics.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _withdrawalStatusFilter = MutableStateFlow<WithdrawalStatus?>(null)
    val withdrawalStatusFilter: StateFlow<WithdrawalStatus?> = _withdrawalStatusFilter.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _uiEvents = MutableSharedFlow<AdminUiEvent>()
    val uiEvents: SharedFlow<AdminUiEvent> = _uiEvents.asSharedFlow()

    init {
        refreshMetrics()
    }

    fun refreshMetrics() {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            when (val res = adminRepository.getMetrics(user.id)) {
                is AdminActionResult.Success -> _metrics.value = res.data
                is AdminActionResult.Error -> _uiEvents.emit(AdminUiEvent.ShowToast(res.message))
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setWithdrawalFilter(status: WithdrawalStatus?) {
        _withdrawalStatusFilter.value = status
    }

    fun toggleUserSuspension(targetUser: UserEntity) {
        val admin = currentUser.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            when (val res = adminRepository.setUserSuspension(admin.id, targetUser.id, !targetUser.isSuspended)) {
                is AdminActionResult.Success -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast("User suspension updated."))
                    refreshMetrics()
                }
                is AdminActionResult.Error -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast(res.message))
                }
            }
        }
    }

    fun adjustUserPoints(targetUserId: String, pointsDelta: Long, reason: String) {
        val admin = currentUser.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            when (val res = adminRepository.adjustUserBalance(admin.id, targetUserId, pointsDelta, reason)) {
                is AdminActionResult.Success -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast("Points adjusted successfully."))
                    refreshMetrics()
                }
                is AdminActionResult.Error -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast(res.message))
                }
            }
        }
    }

    fun markWithdrawalPaid(withdrawalId: String, reference: String) {
        val admin = currentUser.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            when (val res = adminRepository.markWithdrawalPaid(admin.id, withdrawalId, reference)) {
                is AdminActionResult.Success -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast("Withdrawal marked as Paid."))
                    refreshMetrics()
                }
                is AdminActionResult.Error -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast(res.message))
                }
            }
        }
    }

    fun rejectWithdrawal(withdrawalId: String, reason: String) {
        val admin = currentUser.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            when (val res = adminRepository.rejectWithdrawal(admin.id, withdrawalId, reason)) {
                is AdminActionResult.Success -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast("Withdrawal rejected. Reserved points refunded."))
                    refreshMetrics()
                }
                is AdminActionResult.Error -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast(res.message))
                }
            }
        }
    }

    fun saveVideoCampaign(campaign: VideoCampaignEntity) {
        val admin = currentUser.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            when (val res = adminRepository.saveVideoCampaign(admin.id, campaign)) {
                is AdminActionResult.Success -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast("Video campaign saved."))
                }
                is AdminActionResult.Error -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast(res.message))
                }
            }
        }
    }

    fun deleteVideoCampaign(videoId: String) {
        val admin = currentUser.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            when (val res = adminRepository.deleteVideoCampaign(admin.id, videoId)) {
                is AdminActionResult.Success -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast("Video campaign deleted."))
                }
                is AdminActionResult.Error -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast(res.message))
                }
            }
        }
    }

    fun saveTask(task: TaskEntity) {
        val admin = currentUser.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            when (val res = adminRepository.saveTask(admin.id, task)) {
                is AdminActionResult.Success -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast("Task saved."))
                }
                is AdminActionResult.Error -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast(res.message))
                }
            }
        }
    }

    fun deleteTask(taskId: String) {
        val admin = currentUser.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            when (val res = adminRepository.deleteTask(admin.id, taskId)) {
                is AdminActionResult.Success -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast("Task deleted."))
                }
                is AdminActionResult.Error -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast(res.message))
                }
            }
        }
    }

    fun updateSettings(settings: AppSettingsEntity) {
        val admin = currentUser.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            when (val res = adminRepository.updateSettings(admin.id, settings)) {
                is AdminActionResult.Success -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast("Settings updated."))
                }
                is AdminActionResult.Error -> {
                    _isLoading.value = false
                    _uiEvents.emit(AdminUiEvent.ShowToast(res.message))
                }
            }
        }
    }
}

class AdminViewModelFactory(
    private val context: Context
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val auth = AuthRepository.getInstance(context)
        val admin = AdminRepository.getInstance(context)
        return AdminViewModel(auth, admin) as T
    }
}
