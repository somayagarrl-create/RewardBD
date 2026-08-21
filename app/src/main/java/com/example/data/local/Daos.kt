package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.domain.model.WithdrawalStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: String): UserEntity?

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE referralCode = :code LIMIT 1")
    suspend fun getUserByReferralCode(code: String): UserEntity?

    @Query("SELECT * FROM users ORDER BY createdAt DESC")
    fun getAllUsersFlow(): Flow<List<UserEntity>>

    @Query("SELECT COUNT(*) FROM users")
    suspend fun getUserCount(): Int

    @Query("SELECT COUNT(*) FROM users WHERE isSuspended = 0")
    suspend fun getActiveUserCount(): Int

    @Query("SELECT COUNT(*) FROM users WHERE referredBy = :referralCode")
    suspend fun getReferredCount(referralCode: String): Int

    @Query("SELECT * FROM users WHERE referredBy = :referralCode ORDER BY createdAt DESC")
    suspend fun getReferredUsers(referralCode: String): List<UserEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("UPDATE users SET isSuspended = :isSuspended WHERE id = :userId")
    suspend fun setSuspended(userId: String, isSuspended: Boolean)
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE userId = :userId LIMIT 1")
    fun getWalletFlow(userId: String): Flow<WalletEntity?>

    @Query("SELECT * FROM wallets WHERE userId = :userId LIMIT 1")
    suspend fun getWallet(userId: String): WalletEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWallet(wallet: WalletEntity)

    @Update
    suspend fun updateWallet(wallet: WalletEntity)

    @Query("SELECT SUM(totalEarned) FROM wallets")
    suspend fun getTotalPointsIssued(): Long?
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE userId = :userId ORDER BY createdAt DESC")
    fun getTransactionsFlow(userId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE userId = :userId ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecentTransactions(userId: String, limit: Int = 10): List<TransactionEntity>

    @Query("SELECT * FROM transactions ORDER BY createdAt DESC LIMIT 50")
    fun getAllRecentTransactionsFlow(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: String): TransactionEntity?

    @Query("SELECT COUNT(*) FROM transactions WHERE userId = :userId AND type = 'VIDEO_REWARD' AND createdAt >= :startOfDayTimestamp")
    suspend fun getTodayVideoRewardCount(userId: String, startOfDayTimestamp: Long): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE userId = :userId AND type = 'ADMOB_REWARD' AND createdAt >= :startOfDayTimestamp")
    suspend fun getTodayAdMobRewardCount(userId: String, startOfDayTimestamp: Long): Int

    @Query("SELECT SUM(pointsAmount) FROM transactions WHERE userId = :userId AND pointsAmount > 0 AND createdAt >= :startOfDayTimestamp")
    suspend fun getTodayEarnings(userId: String, startOfDayTimestamp: Long): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity)
}

@Dao
interface VideoCampaignDao {
    @Query("SELECT * FROM video_campaigns WHERE active = 1 ORDER BY rewardPoints DESC")
    fun getActiveCampaignsFlow(): Flow<List<VideoCampaignEntity>>

    @Query("SELECT * FROM video_campaigns ORDER BY active DESC")
    fun getAllCampaignsFlow(): Flow<List<VideoCampaignEntity>>

    @Query("SELECT * FROM video_campaigns WHERE id = :id LIMIT 1")
    suspend fun getCampaignById(id: String): VideoCampaignEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCampaign(campaign: VideoCampaignEntity)

    @Update
    suspend fun updateCampaign(campaign: VideoCampaignEntity)

    @Query("DELETE FROM video_campaigns WHERE id = :id")
    suspend fun deleteCampaign(id: String)
}

@Dao
interface WatchSessionDao {
    @Query("SELECT * FROM watch_sessions WHERE sessionToken = :token LIMIT 1")
    suspend fun getSessionByToken(token: String): WatchSessionEntity?

    @Query("SELECT * FROM watch_sessions WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getSessionByIdempotencyKey(key: String): WatchSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WatchSessionEntity)

    @Update
    suspend fun updateSession(session: WatchSessionEntity)
}

@Dao
interface DailyCheckinDao {
    @Query("SELECT * FROM daily_checkins WHERE userId = :userId AND dateString = :dateString LIMIT 1")
    suspend fun getCheckinForDate(userId: String, dateString: String): DailyCheckinEntity?

    @Query("SELECT * FROM daily_checkins WHERE userId = :userId ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLastCheckin(userId: String): DailyCheckinEntity?

    @Query("SELECT * FROM daily_checkins WHERE userId = :userId ORDER BY createdAt DESC LIMIT 7")
    suspend fun getRecentCheckins(userId: String): List<DailyCheckinEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCheckin(checkin: DailyCheckinEntity)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE active = 1")
    fun getActiveTasksFlow(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks")
    fun getAllTasksFlow(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: String): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity)

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTask(id: String)

    @Query("SELECT * FROM task_completions WHERE taskId = :taskId AND userId = :userId LIMIT 1")
    suspend fun getCompletion(taskId: String, userId: String): TaskCompletionEntity?

    @Query("SELECT * FROM task_completions WHERE userId = :userId")
    suspend fun getUserCompletions(userId: String): List<TaskCompletionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletion(completion: TaskCompletionEntity)
}

@Dao
interface WithdrawalDao {
    @Query("SELECT * FROM withdrawals WHERE userId = :userId ORDER BY requestedAt DESC")
    fun getUserWithdrawalsFlow(userId: String): Flow<List<WithdrawalEntity>>

    @Query("SELECT * FROM withdrawals ORDER BY requestedAt DESC")
    fun getAllWithdrawalsFlow(): Flow<List<WithdrawalEntity>>

    @Query("SELECT * FROM withdrawals WHERE status = :status ORDER BY requestedAt DESC")
    fun getWithdrawalsByStatusFlow(status: WithdrawalStatus): Flow<List<WithdrawalEntity>>

    @Query("SELECT * FROM withdrawals WHERE id = :id LIMIT 1")
    suspend fun getWithdrawalById(id: String): WithdrawalEntity?

    @Query("SELECT COUNT(*) FROM withdrawals WHERE status = 'PENDING'")
    suspend fun getPendingWithdrawalCount(): Int

    @Query("SELECT COUNT(*) FROM withdrawals WHERE status = 'PAID' OR status = 'APPROVED'")
    suspend fun getCompletedWithdrawalCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWithdrawal(withdrawal: WithdrawalEntity)

    @Update
    suspend fun updateWithdrawal(withdrawal: WithdrawalEntity)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE userId = :userId OR userId = 'ALL' ORDER BY createdAt DESC")
    fun getNotificationsFlow(userId: String): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE (userId = :userId OR userId = 'ALL') AND isRead = 0")
    fun getUnreadCountFlow(userId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity)

    @Query("UPDATE notifications SET isRead = 1 WHERE userId = :userId OR userId = 'ALL'")
    suspend fun markAllAsRead(userId: String)

    @Query("DELETE FROM notifications WHERE userId = :userId")
    suspend fun clearUserNotifications(userId: String)
}

@Dao
interface AdminAuditDao {
    @Query("SELECT * FROM admin_audit_logs ORDER BY timestamp DESC LIMIT 100")
    fun getAuditLogsFlow(): Flow<List<AdminAuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AdminAuditLogEntity)
}

@Dao
interface FraudDao {
    @Query("SELECT * FROM fraud_flags ORDER BY timestamp DESC")
    fun getAllFraudFlagsFlow(): Flow<List<FraudFlagEntity>>

    @Query("SELECT COUNT(*) FROM fraud_flags")
    suspend fun getFraudFlagsCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFraudFlag(flag: FraudFlagEntity)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 'global_settings' LIMIT 1")
    fun getSettingsFlow(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 'global_settings' LIMIT 1")
    suspend fun getSettings(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSettings(settings: AppSettingsEntity)

    @Update
    suspend fun updateSettings(settings: AppSettingsEntity)
}
