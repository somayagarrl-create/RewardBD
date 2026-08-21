package com.example.ui.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettingsEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserEntity
import com.example.data.local.WalletEntity
import com.example.domain.repository.AdminRepository
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.RewardRepository
import com.example.domain.repository.WalletRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val currentUser: UserEntity? = null,
    val wallet: WalletEntity? = null,
    val todayEarnings: Long = 0,
    val videosWatchedToday: Int = 0,
    val maxDailyVideos: Int = 20,
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val appSettings: AppSettingsEntity? = null,
    val isLoading: Boolean = false
)

class HomeViewModel(
    private val authRepository: AuthRepository,
    private val walletRepository: WalletRepository,
    private val rewardRepository: RewardRepository,
    private val adminRepository: AdminRepository
) : ViewModel() {

    val currentUser: StateFlow<UserEntity?> = authRepository.currentUserState

    val wallet: StateFlow<WalletEntity?> = currentUser.flatMapLatest { user ->
        if (user != null) walletRepository.getWalletFlow(user.id) else flowOf(null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val recentTransactions: StateFlow<List<TransactionEntity>> = currentUser.flatMapLatest { user ->
        if (user != null) walletRepository.getTransactionsFlow(user.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appSettings: StateFlow<AppSettingsEntity?> = adminRepository.getSettingsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _todayEarnings = MutableStateFlow(0L)
    val todayEarnings: StateFlow<Long> = _todayEarnings.asStateFlow()

    private val _todayVideoCount = MutableStateFlow(0)
    val todayVideoCount: StateFlow<Int> = _todayVideoCount.asStateFlow()

    init {
        refreshDailyStats()
    }

    fun refreshDailyStats() {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            _todayEarnings.value = walletRepository.getTodayEarnings(user.id)
            _todayVideoCount.value = rewardRepository.getTodayVideoRewardCount(user.id)
        }
    }
}

class HomeViewModelFactory(
    private val context: Context
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val auth = AuthRepository.getInstance(context)
        val wallet = WalletRepository.getInstance(context)
        val reward = RewardRepository.getInstance(context)
        val admin = AdminRepository.getInstance(context)
        return HomeViewModel(auth, wallet, reward, admin) as T
    }
}
