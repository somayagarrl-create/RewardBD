package com.example.ui.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettingsEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserEntity
import com.example.data.local.WalletEntity
import com.example.data.local.WithdrawalEntity
import com.example.domain.model.PaymentMethod
import com.example.domain.model.TransactionType
import com.example.domain.repository.AdminRepository
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.WalletRepository
import com.example.domain.repository.WalletResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class WalletUiEvent {
    data class ShowToast(val message: String) : WalletUiEvent()
    data class WithdrawalSubmitted(val id: String, val bdt: Double) : WalletUiEvent()
}

class WalletViewModel(
    private val authRepository: AuthRepository,
    private val walletRepository: WalletRepository,
    private val adminRepository: AdminRepository
) : ViewModel() {

    val currentUser: StateFlow<UserEntity?> = authRepository.currentUserState

    val wallet: StateFlow<WalletEntity?> = currentUser.flatMapLatest { user ->
        if (user != null) walletRepository.getWalletFlow(user.id) else flowOf(null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val transactions: StateFlow<List<TransactionEntity>> = currentUser.flatMapLatest { user ->
        if (user != null) walletRepository.getTransactionsFlow(user.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userWithdrawals: StateFlow<List<WithdrawalEntity>> = currentUser.flatMapLatest { user ->
        if (user != null) walletRepository.getUserWithdrawalsFlow(user.id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appSettings: StateFlow<AppSettingsEntity?> = adminRepository.getSettingsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _selectedFilter = MutableStateFlow<TransactionType?>(null)
    val selectedFilter: StateFlow<TransactionType?> = _selectedFilter.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _uiEvents = MutableSharedFlow<WalletUiEvent>()
    val uiEvents: SharedFlow<WalletUiEvent> = _uiEvents.asSharedFlow()

    fun setFilter(type: TransactionType?) {
        _selectedFilter.value = type
    }

    fun submitWithdrawal(
        paymentMethod: PaymentMethod,
        accountNumber: String,
        accountType: String,
        bdtAmount: Double
    ) {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            when (val result = walletRepository.requestWithdrawal(user.id, paymentMethod, accountNumber, accountType, bdtAmount)) {
                is WalletResult.Success -> {
                    _isLoading.value = false
                    _uiEvents.emit(WalletUiEvent.WithdrawalSubmitted(result.data.id, result.data.bdtAmount))
                }
                is WalletResult.Error -> {
                    _isLoading.value = false
                    _uiEvents.emit(WalletUiEvent.ShowToast(result.message))
                }
            }
        }
    }
}

class WalletViewModelFactory(
    private val context: Context
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val auth = AuthRepository.getInstance(context)
        val wallet = WalletRepository.getInstance(context)
        val admin = AdminRepository.getInstance(context)
        return WalletViewModel(auth, wallet, admin) as T
    }
}
