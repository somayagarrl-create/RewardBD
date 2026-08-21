package com.example.ui.viewmodels

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ads.AdMobManager
import com.example.data.local.AppSettingsEntity
import com.example.data.local.DailyCheckinEntity
import com.example.data.local.TaskCompletionEntity
import com.example.data.local.TaskEntity
import com.example.data.local.VideoCampaignEntity
import com.example.domain.repository.AdminRepository
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.RewardRepository
import com.example.domain.repository.RewardResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed class EarnUiEvent {
    data class ShowToast(val message: String) : EarnUiEvent()
    data class RewardClaimed(val title: String, val points: Long) : EarnUiEvent()
}

class EarnViewModel(
    private val authRepository: AuthRepository,
    private val rewardRepository: RewardRepository,
    private val adminRepository: AdminRepository,
    private val adMobManager: AdMobManager
) : ViewModel() {

    val activeCampaigns: StateFlow<List<VideoCampaignEntity>> = rewardRepository.getActiveCampaignsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeTasks: StateFlow<List<TaskEntity>> = rewardRepository.getActiveTasksFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appSettings: StateFlow<AppSettingsEntity?> = adminRepository.getSettingsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _completedTasks = MutableStateFlow<List<TaskCompletionEntity>>(emptyList())
    val completedTasks: StateFlow<List<TaskCompletionEntity>> = _completedTasks.asStateFlow()

    private val _isCheckedInToday = MutableStateFlow(false)
    val isCheckedInToday: StateFlow<Boolean> = _isCheckedInToday.asStateFlow()

    private val _currentStreak = MutableStateFlow(0)
    val currentStreak: StateFlow<Int> = _currentStreak.asStateFlow()

    private val _todayVideoRewards = MutableStateFlow(0)
    val todayVideoRewards: StateFlow<Int> = _todayVideoRewards.asStateFlow()

    private val _todayAdMobRewards = MutableStateFlow(0)
    val todayAdMobRewards: StateFlow<Int> = _todayAdMobRewards.asStateFlow()

    private val _referralCount = MutableStateFlow(0)
    val referralCount: StateFlow<Int> = _referralCount.asStateFlow()

    private val _referralEarnings = MutableStateFlow(0L)
    val referralEarnings: StateFlow<Long> = _referralEarnings.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _uiEvents = MutableSharedFlow<EarnUiEvent>()
    val uiEvents: SharedFlow<EarnUiEvent> = _uiEvents.asSharedFlow()

    init {
        refreshState()
    }

    fun refreshState() {
        val user = authRepository.currentUserState.value ?: return
        viewModelScope.launch {
            _completedTasks.value = rewardRepository.getUserTaskCompletions(user.id)
            val (checkedIn, streak) = rewardRepository.getDailyCheckinStatus(user.id)
            _isCheckedInToday.value = checkedIn
            _currentStreak.value = streak

            _todayVideoRewards.value = rewardRepository.getTodayVideoRewardCount(user.id)
            _todayAdMobRewards.value = rewardRepository.getTodayAdMobRewardCount(user.id)

            val (refs, earnings) = rewardRepository.getReferralStats(user.referralCode)
            _referralCount.value = refs
            _referralEarnings.value = earnings
        }
    }

    fun claimDailyCheckin() {
        val user = authRepository.currentUserState.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            try {
                when (val result = rewardRepository.claimDailyCheckin(user.id)) {
                    is RewardResult.Success -> {
                        _isCheckedInToday.value = true
                        _currentStreak.value = result.data.streakDay
                        _uiEvents.emit(EarnUiEvent.RewardClaimed("Daily Check-in Bonus", result.pointsEarned))
                        refreshState()
                    }
                    is RewardResult.Error -> {
                        _uiEvents.emit(EarnUiEvent.ShowToast(result.message))
                    }
                }
            } catch (e: Exception) {
                _uiEvents.emit(EarnUiEvent.ShowToast("Check-in error: ${e.message}"))
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun claimTask(task: TaskEntity) {
        val user = authRepository.currentUserState.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            try {
                when (val result = rewardRepository.claimTaskReward(user.id, task.id)) {
                    is RewardResult.Success -> {
                        _uiEvents.emit(EarnUiEvent.RewardClaimed(task.title, result.pointsEarned))
                        refreshState()
                    }
                    is RewardResult.Error -> {
                        _uiEvents.emit(EarnUiEvent.ShowToast(result.message))
                    }
                }
            } catch (e: Exception) {
                _uiEvents.emit(EarnUiEvent.ShowToast("Task error: ${e.message}"))
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun watchRewardedAd(activity: Activity) {
        val user = authRepository.currentUserState.value ?: return
        val limit = appSettings.value?.dailyAdLimit ?: 20
        if (_todayAdMobRewards.value >= limit) {
            viewModelScope.launch {
                _uiEvents.emit(EarnUiEvent.ShowToast("You have reached today's limit of $limit Rewarded Ads!"))
            }
            return
        }

        _isLoading.value = true
        try {
            adMobManager.showRewardedAd(
                activity = activity,
                onUserEarnedReward = { rewardAmount, _ ->
                    _isLoading.value = false
                    val idempotencyKey = "IDEM-ADMOB-${user.id}-${UUID.randomUUID().toString().take(6)}-${System.currentTimeMillis()}"
                    viewModelScope.launch {
                        try {
                            val result = rewardRepository.claimAdMobReward(user.id, rewardAmount, idempotencyKey)
                            if (result is RewardResult.Success) {
                                _uiEvents.emit(EarnUiEvent.RewardClaimed("Sponsored Ad Watched", result.pointsEarned))
                                refreshState()
                            } else if (result is RewardResult.Error) {
                                _uiEvents.emit(EarnUiEvent.ShowToast(result.message))
                            }
                        } catch (e: Exception) {
                            _uiEvents.emit(EarnUiEvent.ShowToast("Reward claim error: ${e.message}"))
                        }
                    }
                },
                onAdClosedWithoutReward = {
                    _isLoading.value = false
                    viewModelScope.launch {
                        _uiEvents.emit(EarnUiEvent.ShowToast("Ad was closed before completion. No reward points earned."))
                    }
                },
                onAdFailedToShow = { error ->
                    _isLoading.value = false
                    viewModelScope.launch {
                        _uiEvents.emit(EarnUiEvent.ShowToast(error))
                    }
                }
            )
        } catch (e: Exception) {
            _isLoading.value = false
            viewModelScope.launch {
                _uiEvents.emit(EarnUiEvent.ShowToast("Ad display error: ${e.message}"))
            }
        }
    }

    fun applyReferralCode(code: String) {
        val user = authRepository.currentUserState.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            try {
                when (val result = rewardRepository.applyReferralCode(user.id, code)) {
                    is RewardResult.Success -> {
                        _uiEvents.emit(EarnUiEvent.RewardClaimed("Referral Code Applied", result.pointsEarned))
                        refreshState()
                    }
                    is RewardResult.Error -> {
                        _uiEvents.emit(EarnUiEvent.ShowToast(result.message))
                    }
                }
            } catch (e: Exception) {
                _uiEvents.emit(EarnUiEvent.ShowToast("Referral error: ${e.message}"))
            } finally {
                _isLoading.value = false
            }
        }
    }
}

class EarnViewModelFactory(
    private val context: Context
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val auth = AuthRepository.getInstance(context)
        val reward = RewardRepository.getInstance(context)
        val admin = AdminRepository.getInstance(context)
        val adMob = AdMobManager.getInstance(context)
        return EarnViewModel(auth, reward, admin, adMob) as T
    }
}
