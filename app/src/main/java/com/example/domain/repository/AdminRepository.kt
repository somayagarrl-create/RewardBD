package com.example.domain.repository

import android.content.Context
import com.example.data.local.AdminAuditLogEntity
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettingsEntity
import com.example.data.local.FraudFlagEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.TaskEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserEntity
import com.example.data.local.VideoCampaignEntity
import com.example.data.local.WithdrawalEntity
import com.example.domain.model.TransactionStatus
import com.example.domain.model.TransactionType
import com.example.domain.model.WithdrawalStatus
import com.example.security.SecurityEngine
import com.example.security.SecurityResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

data class AdminDashboardMetrics(
    val totalUsers: Int,
    val activeUsers: Int,
    val totalPointsIssued: Long,
    val pendingWithdrawalsCount: Int,
    val completedWithdrawalsCount: Int,
    val fraudFlagsCount: Int
)

sealed class AdminActionResult<out T> {
    data class Success<T>(val data: T) : AdminActionResult<T>()
    data class Error(val message: String) : AdminActionResult<Nothing>()
}

class AdminRepository(
    private val database: AppDatabase,
    private val securityEngine: SecurityEngine
) {
    fun getAllUsersFlow(): Flow<List<UserEntity>> = database.userDao().getAllUsersFlow()
    fun getAllWithdrawalsFlow(): Flow<List<WithdrawalEntity>> = database.withdrawalDao().getAllWithdrawalsFlow()
    fun getAllCampaignsFlow(): Flow<List<VideoCampaignEntity>> = database.videoCampaignDao().getAllCampaignsFlow()
    fun getAllTasksFlow(): Flow<List<TaskEntity>> = database.taskDao().getAllTasksFlow()
    fun getAuditLogsFlow(): Flow<List<AdminAuditLogEntity>> = database.adminAuditDao().getAuditLogsFlow()
    fun getFraudFlagsFlow(): Flow<List<FraudFlagEntity>> = database.fraudDao().getAllFraudFlagsFlow()
    fun getSettingsFlow(): Flow<AppSettingsEntity?> = database.settingsDao().getSettingsFlow()

    suspend fun getMetrics(adminId: String): AdminActionResult<AdminDashboardMetrics> = withContext(Dispatchers.IO) {
        val authCheck = securityEngine.verifyAdminAccess(adminId)
        if (authCheck is SecurityResult.Failure) {
            return@withContext AdminActionResult.Error(authCheck.errorMessage)
        }

        val totalUsers = database.userDao().getUserCount()
        val activeUsers = database.userDao().getActiveUserCount()
        val totalPoints = database.walletDao().getTotalPointsIssued() ?: 0L
        val pendingWithdrawals = database.withdrawalDao().getPendingWithdrawalCount()
        val completedWithdrawals = database.withdrawalDao().getCompletedWithdrawalCount()
        val fraudFlags = database.fraudDao().getFraudFlagsCount()

        return@withContext AdminActionResult.Success(
            AdminDashboardMetrics(
                totalUsers = totalUsers,
                activeUsers = activeUsers,
                totalPointsIssued = totalPoints,
                pendingWithdrawalsCount = pendingWithdrawals,
                completedWithdrawalsCount = completedWithdrawals,
                fraudFlagsCount = fraudFlags
            )
        )
    }

    suspend fun setUserSuspension(
        adminId: String,
        targetUserId: String,
        isSuspended: Boolean
    ): AdminActionResult<String> = withContext(Dispatchers.IO) {
        val authCheck = securityEngine.verifyAdminAccess(adminId)
        if (authCheck is SecurityResult.Failure) {
            return@withContext AdminActionResult.Error(authCheck.errorMessage)
        }

        val admin = database.userDao().getUserById(adminId)
        database.userDao().setSuspended(targetUserId, isSuspended)

        val action = if (isSuspended) "SUSPEND_USER" else "ACTIVATE_USER"
        database.adminAuditDao().insertAuditLog(
            AdminAuditLogEntity(
                id = UUID.randomUUID().toString(),
                adminId = adminId,
                adminEmail = admin?.email ?: "admin@rewardbd.com",
                actionType = action,
                targetUserId = targetUserId,
                details = "User suspension state changed to $isSuspended"
            )
        )

        return@withContext AdminActionResult.Success("User status updated successfully.")
    }

    suspend fun adjustUserBalance(
        adminId: String,
        targetUserId: String,
        pointsDelta: Long,
        reason: String
    ): AdminActionResult<String> = withContext(Dispatchers.IO) {
        val authCheck = securityEngine.verifyAdminAccess(adminId)
        if (authCheck is SecurityResult.Failure) {
            return@withContext AdminActionResult.Error(authCheck.errorMessage)
        }

        if (reason.isBlank()) {
            return@withContext AdminActionResult.Error("Reason is mandatory for wallet balance adjustments.")
        }

        val wallet = database.walletDao().getWallet(targetUserId)
            ?: return@withContext AdminActionResult.Error("Target user wallet not found.")

        val newAvailable = (wallet.availablePoints + pointsDelta).coerceAtLeast(0L)
        val newTotalEarned = if (pointsDelta > 0) wallet.totalEarned + pointsDelta else wallet.totalEarned

        database.walletDao().updateWallet(
            wallet.copy(
                availablePoints = newAvailable,
                totalEarned = newTotalEarned,
                updatedAt = System.currentTimeMillis()
            )
        )

        val txId = "TX-${UUID.randomUUID().toString().take(8).uppercase()}"
        database.transactionDao().insertTransaction(
            TransactionEntity(
                id = txId,
                userId = targetUserId,
                type = TransactionType.ADMIN_ADJUSTMENT,
                description = "Admin Adjustment: $reason",
                pointsAmount = pointsDelta,
                bdtAmount = pointsDelta / 100.0,
                status = TransactionStatus.COMPLETED,
                referenceId = adminId,
                createdAt = System.currentTimeMillis()
            )
        )

        val admin = database.userDao().getUserById(adminId)
        database.adminAuditDao().insertAuditLog(
            AdminAuditLogEntity(
                id = UUID.randomUUID().toString(),
                adminId = adminId,
                adminEmail = admin?.email ?: "admin@rewardbd.com",
                actionType = "ADJUST_WALLET_BALANCE",
                targetUserId = targetUserId,
                details = "Adjusted $pointsDelta points. Reason: $reason"
            )
        )

        database.notificationDao().insertNotification(
            NotificationEntity(
                id = UUID.randomUUID().toString(),
                userId = targetUserId,
                title = "Wallet Balance Adjustment",
                message = "Admin adjusted your points by ${if (pointsDelta >= 0) "+$pointsDelta" else "$pointsDelta"}. Reason: $reason",
                type = "SYSTEM"
            )
        )

        return@withContext AdminActionResult.Success("Balance adjusted successfully.")
    }

    suspend fun markWithdrawalPaid(
        adminId: String,
        withdrawalId: String,
        paymentReference: String
    ): AdminActionResult<String> = withContext(Dispatchers.IO) {
        val authCheck = securityEngine.verifyAdminAccess(adminId)
        if (authCheck is SecurityResult.Failure) {
            return@withContext AdminActionResult.Error(authCheck.errorMessage)
        }

        val withdrawal = database.withdrawalDao().getWithdrawalById(withdrawalId)
            ?: return@withContext AdminActionResult.Error("Withdrawal record not found.")

        if (withdrawal.status == WithdrawalStatus.PAID) {
            return@withContext AdminActionResult.Error("Withdrawal is already marked as Paid.")
        }

        // Update withdrawal
        database.withdrawalDao().updateWithdrawal(
            withdrawal.copy(
                status = WithdrawalStatus.PAID,
                paymentReference = paymentReference.trim(),
                processedAt = System.currentTimeMillis()
            )
        )

        // Update user wallet: release pending points and record total withdrawn
        val wallet = database.walletDao().getWallet(withdrawal.userId)
        if (wallet != null) {
            database.walletDao().updateWallet(
                wallet.copy(
                    pendingPoints = (wallet.pendingPoints - withdrawal.pointsDeducted).coerceAtLeast(0L),
                    totalWithdrawn = wallet.totalWithdrawn + withdrawal.pointsDeducted,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

        val admin = database.userDao().getUserById(adminId)
        database.adminAuditDao().insertAuditLog(
            AdminAuditLogEntity(
                id = UUID.randomUUID().toString(),
                adminId = adminId,
                adminEmail = admin?.email ?: "admin@rewardbd.com",
                actionType = "PAY_WITHDRAWAL",
                targetUserId = withdrawal.userId,
                details = "Marked ৳${withdrawal.bdtAmount} BDT (${withdrawal.paymentMethod.displayName}) as Paid. Ref: $paymentReference"
            )
        )

        database.notificationDao().insertNotification(
            NotificationEntity(
                id = UUID.randomUUID().toString(),
                userId = withdrawal.userId,
                title = "Payment Sent! 💸",
                message = "Your withdrawal of ৳${withdrawal.bdtAmount} BDT to ${withdrawal.paymentMethod.displayName} (${withdrawal.accountNumber}) has been sent! TrxID: $paymentReference",
                type = "WITHDRAWAL"
            )
        )

        return@withContext AdminActionResult.Success("Withdrawal marked as Paid.")
    }

    /**
     * Reject Withdrawal & Restore Reserved Balance
     */
    suspend fun rejectWithdrawal(
        adminId: String,
        withdrawalId: String,
        rejectionReason: String
    ): AdminActionResult<String> = withContext(Dispatchers.IO) {
        val authCheck = securityEngine.verifyAdminAccess(adminId)
        if (authCheck is SecurityResult.Failure) {
            return@withContext AdminActionResult.Error(authCheck.errorMessage)
        }

        val withdrawal = database.withdrawalDao().getWithdrawalById(withdrawalId)
            ?: return@withContext AdminActionResult.Error("Withdrawal record not found.")

        if (withdrawal.status == WithdrawalStatus.REJECTED || withdrawal.status == WithdrawalStatus.PAID) {
            return@withContext AdminActionResult.Error("Withdrawal is already finalized (${withdrawal.status}).")
        }

        // Restore reserved points back to available balance atomically
        val wallet = database.walletDao().getWallet(withdrawal.userId)
        if (wallet != null) {
            database.walletDao().updateWallet(
                wallet.copy(
                    availablePoints = wallet.availablePoints + withdrawal.pointsDeducted,
                    pendingPoints = (wallet.pendingPoints - withdrawal.pointsDeducted).coerceAtLeast(0L),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

        // Update withdrawal record
        database.withdrawalDao().updateWithdrawal(
            withdrawal.copy(
                status = WithdrawalStatus.REJECTED,
                rejectionReason = rejectionReason.trim(),
                processedAt = System.currentTimeMillis()
            )
        )

        // Create transaction record for balance restoration
        database.transactionDao().insertTransaction(
            TransactionEntity(
                id = "TX-${UUID.randomUUID().toString().take(8).uppercase()}",
                userId = withdrawal.userId,
                type = TransactionType.WITHDRAWAL_REJECTED,
                description = "Withdrawal Rejected & Refunded: $rejectionReason",
                pointsAmount = withdrawal.pointsDeducted,
                bdtAmount = withdrawal.bdtAmount,
                status = TransactionStatus.REJECTED,
                referenceId = withdrawal.id,
                createdAt = System.currentTimeMillis()
            )
        )

        val admin = database.userDao().getUserById(adminId)
        database.adminAuditDao().insertAuditLog(
            AdminAuditLogEntity(
                id = UUID.randomUUID().toString(),
                adminId = adminId,
                adminEmail = admin?.email ?: "admin@rewardbd.com",
                actionType = "REJECT_WITHDRAWAL",
                targetUserId = withdrawal.userId,
                details = "Rejected ৳${withdrawal.bdtAmount} BDT. Points restored: ${withdrawal.pointsDeducted}. Reason: $rejectionReason"
            )
        )

        database.notificationDao().insertNotification(
            NotificationEntity(
                id = UUID.randomUUID().toString(),
                userId = withdrawal.userId,
                title = "Withdrawal Request Rejected",
                message = "Your withdrawal of ৳${withdrawal.bdtAmount} BDT was rejected (${rejectionReason}). ${withdrawal.pointsDeducted} points have been refunded to your wallet.",
                type = "WITHDRAWAL"
            )
        )

        return@withContext AdminActionResult.Success("Withdrawal rejected and balance restored successfully.")
    }

    suspend fun saveVideoCampaign(
        adminId: String,
        campaign: VideoCampaignEntity
    ): AdminActionResult<String> = withContext(Dispatchers.IO) {
        val authCheck = securityEngine.verifyAdminAccess(adminId)
        if (authCheck is SecurityResult.Failure) {
            return@withContext AdminActionResult.Error(authCheck.errorMessage)
        }
        database.videoCampaignDao().insertCampaign(campaign)
        return@withContext AdminActionResult.Success("Video campaign saved.")
    }

    suspend fun deleteVideoCampaign(adminId: String, videoId: String): AdminActionResult<String> = withContext(Dispatchers.IO) {
        val authCheck = securityEngine.verifyAdminAccess(adminId)
        if (authCheck is SecurityResult.Failure) {
            return@withContext AdminActionResult.Error(authCheck.errorMessage)
        }
        database.videoCampaignDao().deleteCampaign(videoId)
        return@withContext AdminActionResult.Success("Video campaign deleted.")
    }

    suspend fun saveTask(adminId: String, task: TaskEntity): AdminActionResult<String> = withContext(Dispatchers.IO) {
        val authCheck = securityEngine.verifyAdminAccess(adminId)
        if (authCheck is SecurityResult.Failure) {
            return@withContext AdminActionResult.Error(authCheck.errorMessage)
        }
        database.taskDao().insertTask(task)
        return@withContext AdminActionResult.Success("Task saved.")
    }

    suspend fun deleteTask(adminId: String, taskId: String): AdminActionResult<String> = withContext(Dispatchers.IO) {
        val authCheck = securityEngine.verifyAdminAccess(adminId)
        if (authCheck is SecurityResult.Failure) {
            return@withContext AdminActionResult.Error(authCheck.errorMessage)
        }
        database.taskDao().deleteTask(taskId)
        return@withContext AdminActionResult.Success("Task deleted.")
    }

    suspend fun updateSettings(adminId: String, settings: AppSettingsEntity): AdminActionResult<String> = withContext(Dispatchers.IO) {
        val authCheck = securityEngine.verifyAdminAccess(adminId)
        if (authCheck is SecurityResult.Failure) {
            return@withContext AdminActionResult.Error(authCheck.errorMessage)
        }
        database.settingsDao().insertSettings(settings)
        return@withContext AdminActionResult.Success("Application settings updated.")
    }

    companion object {
        @Volatile
        private var INSTANCE: AdminRepository? = null

        fun getInstance(context: Context): AdminRepository {
            return INSTANCE ?: synchronized(this) {
                val db = AppDatabase.getInstance(context)
                val security = SecurityEngine(db)
                val instance = AdminRepository(db, security)
                INSTANCE = instance
                instance
            }
        }
    }
}
