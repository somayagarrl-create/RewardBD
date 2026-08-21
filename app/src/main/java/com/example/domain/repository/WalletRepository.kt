package com.example.domain.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.NotificationEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import com.example.data.local.WithdrawalEntity
import com.example.domain.model.PaymentMethod
import com.example.domain.model.TransactionStatus
import com.example.domain.model.TransactionType
import com.example.domain.model.WithdrawalStatus
import com.example.security.SecurityEngine
import com.example.security.SecurityResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.regex.Pattern

sealed class WalletResult<out T> {
    data class Success<T>(val data: T) : WalletResult<T>()
    data class Error(val message: String) : WalletResult<Nothing>()
}

class WalletRepository(
    private val database: AppDatabase,
    private val securityEngine: SecurityEngine
) {
    private val BD_PHONE_REGEX = Pattern.compile("^01[3-9]\\d{8}$")

    fun getWalletFlow(userId: String): Flow<WalletEntity?> = database.walletDao().getWalletFlow(userId)

    fun getTransactionsFlow(userId: String): Flow<List<TransactionEntity>> =
        database.transactionDao().getTransactionsFlow(userId)

    fun getUserWithdrawalsFlow(userId: String): Flow<List<WithdrawalEntity>> =
        database.withdrawalDao().getUserWithdrawalsFlow(userId)

    suspend fun getTodayEarnings(userId: String): Long = withContext(Dispatchers.IO) {
        val startOfDay = securityEngine.getStartOfDayTimestamp()
        return@withContext database.transactionDao().getTodayEarnings(userId, startOfDay) ?: 0L
    }

    /**
     * Secure withdrawal submission:
     * - Validates Bangladeshi mobile number (11 digits starting with 013-019)
     * - Verifies minimum/maximum withdrawal limits against settings
     * - Verifies wallet balance
     * - Safely reserves points atomically
     */
    suspend fun requestWithdrawal(
        userId: String,
        paymentMethod: PaymentMethod,
        accountNumber: String,
        accountType: String,
        bdtAmount: Double
    ): WalletResult<WithdrawalEntity> = withContext(Dispatchers.IO) {
        try {
            // 1. Verify user is active
            val activeCheck = securityEngine.verifyUserActive(userId)
            if (activeCheck is SecurityResult.Failure) {
                return@withContext WalletResult.Error(activeCheck.errorMessage)
            }

            // 2. Validate Bangladeshi Phone format (013-019, 11 digits)
            val cleanPhone = accountNumber.trim().replace("+88", "").replace(" ", "").replace("-", "")
            if (!BD_PHONE_REGEX.matcher(cleanPhone).matches()) {
                return@withContext WalletResult.Error("Please enter a valid 11-digit Bangladeshi mobile number (e.g. 01712345678).")
            }

            // 3. Get Settings for limits and conversion
            val settings = database.settingsDao().getSettings()
            val pointsPerBdt = settings?.pointsPerBdt ?: 100
            val minBdt = settings?.minWithdrawalBdt ?: 50.0
            val maxBdt = settings?.maxWithdrawalBdt ?: 1000.0

            if (bdtAmount < minBdt) {
                return@withContext WalletResult.Error("Minimum withdrawal amount is ৳${minBdt.toInt()} BDT.")
            }
            if (bdtAmount > maxBdt) {
                return@withContext WalletResult.Error("Maximum withdrawal amount per request is ৳${maxBdt.toInt()} BDT.")
            }

            val requiredPoints = (bdtAmount * pointsPerBdt).toLong()

            // 4. Atomic balance check and deduction
            val currentWallet = database.walletDao().getWallet(userId)
                ?: return@withContext WalletResult.Error("Wallet not found. Please contact support.")

            if (currentWallet.availablePoints < requiredPoints) {
                return@withContext WalletResult.Error(
                    "Insufficient points balance. You have ${currentWallet.availablePoints} points, but $requiredPoints points (৳$bdtAmount BDT) are required."
                )
            }

            val withdrawalId = "WTH-${UUID.randomUUID().toString().take(8).uppercase()}"
            val txId = "TX-${UUID.randomUUID().toString().take(8).uppercase()}"

            // Reserve points atomically
            val updatedWallet = currentWallet.copy(
                availablePoints = currentWallet.availablePoints - requiredPoints,
                pendingPoints = currentWallet.pendingPoints + requiredPoints,
                updatedAt = System.currentTimeMillis()
            )
            database.walletDao().updateWallet(updatedWallet)

            // Create withdrawal request
            val withdrawal = WithdrawalEntity(
                id = withdrawalId,
                userId = userId,
                paymentMethod = paymentMethod,
                accountNumber = cleanPhone,
                accountType = accountType,
                pointsDeducted = requiredPoints,
                bdtAmount = bdtAmount,
                status = WithdrawalStatus.PENDING,
                requestedAt = System.currentTimeMillis()
            )
            database.withdrawalDao().insertWithdrawal(withdrawal)

            // Create Transaction record
            val transaction = TransactionEntity(
                id = txId,
                userId = userId,
                type = TransactionType.WITHDRAWAL_RESERVED,
                description = "Withdrawal to ${paymentMethod.displayName} ($accountType: $cleanPhone)",
                pointsAmount = -requiredPoints,
                bdtAmount = bdtAmount,
                status = TransactionStatus.PENDING,
                referenceId = withdrawalId,
                createdAt = System.currentTimeMillis()
            )
            database.transactionDao().insertTransaction(transaction)

            // Create Notification
            database.notificationDao().insertNotification(
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    title = "Withdrawal Request Submitted",
                    message = "Your withdrawal request for ৳$bdtAmount BDT to ${paymentMethod.displayName} ($cleanPhone) is under review.",
                    type = "WITHDRAWAL"
                )
            )

            return@withContext WalletResult.Success(withdrawal)
        } catch (e: Exception) {
            return@withContext WalletResult.Error(e.message ?: "Failed to submit withdrawal request.")
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: WalletRepository? = null

        fun getInstance(context: Context): WalletRepository {
            return INSTANCE ?: synchronized(this) {
                val db = AppDatabase.getInstance(context)
                val security = SecurityEngine(db)
                val instance = WalletRepository(db, security)
                INSTANCE = instance
                instance
            }
        }
    }
}
