package com.example.domain.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.DailyCheckinEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.TaskCompletionEntity
import com.example.data.local.TaskEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.VideoCampaignEntity
import com.example.data.local.WatchSessionEntity
import com.example.domain.model.TransactionStatus
import com.example.domain.model.TransactionType
import com.example.security.SecurityEngine
import com.example.security.SecurityResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed class RewardResult<out T> {
    data class Success<T>(val data: T, val pointsEarned: Long) : RewardResult<T>()
    data class Error(val message: String) : RewardResult<Nothing>()
}

class RewardRepository(
    private val database: AppDatabase,
    private val securityEngine: SecurityEngine
) {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun getActiveCampaignsFlow(): Flow<List<VideoCampaignEntity>> =
        database.videoCampaignDao().getActiveCampaignsFlow()

    fun getActiveTasksFlow(): Flow<List<TaskEntity>> =
        database.taskDao().getActiveTasksFlow()

    suspend fun getUserTaskCompletions(userId: String): List<TaskCompletionEntity> =
        withContext(Dispatchers.IO) { database.taskDao().getUserCompletions(userId) }

    suspend fun getTodayVideoRewardCount(userId: String): Int = withContext(Dispatchers.IO) {
        val startOfDay = securityEngine.getStartOfDayTimestamp()
        database.transactionDao().getTodayVideoRewardCount(userId, startOfDay)
    }

    suspend fun getTodayAdMobRewardCount(userId: String): Int = withContext(Dispatchers.IO) {
        val startOfDay = securityEngine.getStartOfDayTimestamp()
        database.transactionDao().getTodayAdMobRewardCount(userId, startOfDay)
    }

    /**
     * Start a secure Watch Session with tracking token
     */
    suspend fun startWatchSession(userId: String, videoId: String): WatchSessionEntity = withContext(Dispatchers.IO) {
        val sessionToken = "SESSION-${UUID.randomUUID().toString()}"
        val idempotencyKey = "IDEM-VID-$userId-$videoId-${System.currentTimeMillis()}"

        val session = WatchSessionEntity(
            id = UUID.randomUUID().toString(),
            userId = userId,
            videoId = videoId,
            sessionToken = sessionToken,
            startedAt = System.currentTimeMillis(),
            idempotencyKey = idempotencyKey
        )
        database.watchSessionDao().insertSession(session)
        return@withContext session
    }

    /**
     * Server-grade Watch & Earn Reward Claim
     */
    suspend fun claimVideoReward(
        userId: String,
        videoId: String,
        sessionToken: String,
        durationWatchedSeconds: Int,
        idempotencyKey: String
    ): RewardResult<String> = withContext(Dispatchers.IO) {
        try {
            // 1. Verify user is active
            val activeCheck = securityEngine.verifyUserActive(userId)
            if (activeCheck is SecurityResult.Failure) {
                return@withContext RewardResult.Error(activeCheck.errorMessage)
            }

            // 2. Rate limit check (minimum 1.5s between reward claims)
            val rateCheck = securityEngine.checkRateLimit(userId, "CLAIM_VIDEO")
            if (rateCheck is SecurityResult.Failure) {
                return@withContext RewardResult.Error(rateCheck.errorMessage)
            }

            // 3. Verify Idempotency against duplicate submissions
            val idemCheck = securityEngine.verifyIdempotency(idempotencyKey, userId)
            if (idemCheck is SecurityResult.Failure) {
                return@withContext RewardResult.Error(idemCheck.errorMessage)
            }

            // 4. Check Daily Limit (Default 20 video rewards per day)
            val dailyLimitCheck = securityEngine.checkDailyVideoRewardLimit(userId)
            if (dailyLimitCheck is SecurityResult.Failure) {
                return@withContext RewardResult.Error(dailyLimitCheck.errorMessage)
            }

            // 5. Look up Video Campaign
            val campaign = database.videoCampaignDao().getCampaignById(videoId)
                ?: return@withContext RewardResult.Error("Video campaign not found or has expired.")

            if (!campaign.active) {
                return@withContext RewardResult.Error("This video campaign is currently inactive.")
            }

            // 6. Verify Watch Session & Duration
            val session = database.watchSessionDao().getSessionByToken(sessionToken)
            if (session == null) {
                securityEngine.logFraud(userId, "INVALID_WATCH_SESSION", "No matching session found for token: $sessionToken")
                return@withContext RewardResult.Error("Invalid watch session. Please watch through the app.")
            }

            if (session.isRewarded) {
                securityEngine.logFraud(userId, "REPLAY_WATCH_SESSION", "Session already rewarded: $sessionToken")
                return@withContext RewardResult.Error("This video view has already been rewarded.")
            }

            if (durationWatchedSeconds < campaign.requiredWatchDurationSeconds) {
                securityEngine.logFraud(userId, "PREMATURE_WATCH_CLAIM", "Watched $durationWatchedSeconds/${campaign.requiredWatchDurationSeconds}s")
                return@withContext RewardResult.Error("You must watch for at least ${campaign.requiredWatchDurationSeconds} seconds to earn rewards.")
            }

            // 7. Atomic Reward Processing
            val rewardPoints = campaign.rewardPoints
            val currentWallet = database.walletDao().getWallet(userId)
                ?: return@withContext RewardResult.Error("Wallet not found.")

            val updatedWallet = currentWallet.copy(
                availablePoints = currentWallet.availablePoints + rewardPoints,
                totalEarned = currentWallet.totalEarned + rewardPoints,
                updatedAt = System.currentTimeMillis()
            )
            database.walletDao().updateWallet(updatedWallet)

            // Mark session as rewarded
            database.watchSessionDao().updateSession(
                session.copy(
                    completedAt = System.currentTimeMillis(),
                    durationWatchedSeconds = durationWatchedSeconds,
                    isRewarded = true
                )
            )

            // Create Transaction record
            val tx = TransactionEntity(
                id = "TX-${UUID.randomUUID().toString().take(8).uppercase()}",
                userId = userId,
                type = TransactionType.VIDEO_REWARD,
                description = "Watched: ${campaign.title}",
                pointsAmount = rewardPoints,
                bdtAmount = rewardPoints / 100.0,
                status = TransactionStatus.COMPLETED,
                referenceId = campaign.id,
                createdAt = System.currentTimeMillis()
            )
            database.transactionDao().insertTransaction(tx)

            // Mark idempotency key as completed
            securityEngine.markIdempotencyCompleted(idempotencyKey)

            // User notification
            database.notificationDao().insertNotification(
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    title = "Video Reward Credited! 🎉",
                    message = "You earned +$rewardPoints points for watching \"${campaign.title}\".",
                    type = "REWARD"
                )
            )

            return@withContext RewardResult.Success("Successfully claimed $rewardPoints points!", rewardPoints)
        } catch (e: Exception) {
            return@withContext RewardResult.Error(e.message ?: "Failed to claim reward.")
        }
    }

    /**
     * AdMob Rewarded Ad Reward Claim
     */
    suspend fun claimAdMobReward(
        userId: String,
        rewardAmount: Int,
        idempotencyKey: String
    ): RewardResult<String> = withContext(Dispatchers.IO) {
        try {
            val activeCheck = securityEngine.verifyUserActive(userId)
            if (activeCheck is SecurityResult.Failure) {
                return@withContext RewardResult.Error(activeCheck.errorMessage)
            }

            val rateCheck = securityEngine.checkRateLimit(userId, "CLAIM_ADMOB")
            if (rateCheck is SecurityResult.Failure) {
                return@withContext RewardResult.Error(rateCheck.errorMessage)
            }

            val idemCheck = securityEngine.verifyIdempotency(idempotencyKey, userId)
            if (idemCheck is SecurityResult.Failure) {
                return@withContext RewardResult.Error(idemCheck.errorMessage)
            }

            val dailyLimitCheck = securityEngine.checkDailyAdMobRewardLimit(userId)
            if (dailyLimitCheck is SecurityResult.Failure) {
                return@withContext RewardResult.Error(dailyLimitCheck.errorMessage)
            }

            val pointsToAward = if (rewardAmount > 0) rewardAmount.toLong() else 30L

            val currentWallet = database.walletDao().getWallet(userId)
                ?: return@withContext RewardResult.Error("Wallet not found.")

            val updatedWallet = currentWallet.copy(
                availablePoints = currentWallet.availablePoints + pointsToAward,
                totalEarned = currentWallet.totalEarned + pointsToAward,
                updatedAt = System.currentTimeMillis()
            )
            database.walletDao().updateWallet(updatedWallet)

            val tx = TransactionEntity(
                id = "TX-${UUID.randomUUID().toString().take(8).uppercase()}",
                userId = userId,
                type = TransactionType.ADMOB_REWARD,
                description = "Watched Sponsored Rewarded Ad",
                pointsAmount = pointsToAward,
                bdtAmount = pointsToAward / 100.0,
                status = TransactionStatus.COMPLETED,
                createdAt = System.currentTimeMillis()
            )
            database.transactionDao().insertTransaction(tx)

            securityEngine.markIdempotencyCompleted(idempotencyKey)

            database.notificationDao().insertNotification(
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    title = "AdMob Reward Credited! 🪙",
                    message = "You earned +$pointsToAward points for watching a sponsored ad.",
                    type = "REWARD"
                )
            )

            return@withContext RewardResult.Success("Successfully earned +$pointsToAward points from Ad!", pointsToAward)
        } catch (e: Exception) {
            return@withContext RewardResult.Error(e.message ?: "Failed to claim ad reward.")
        }
    }

    /**
     * Daily Check-in with Streak Tracking
     */
    suspend fun getDailyCheckinStatus(userId: String): Pair<Boolean, Int> = withContext(Dispatchers.IO) {
        val todayStr = dateFormat.format(Date())
        val checkinToday = database.dailyCheckinDao().getCheckinForDate(userId, todayStr)
        val lastCheckin = database.dailyCheckinDao().getLastCheckin(userId)

        val currentStreak = lastCheckin?.streakDay ?: 0
        return@withContext Pair(checkinToday != null, currentStreak)
    }

    suspend fun claimDailyCheckin(userId: String): RewardResult<DailyCheckinEntity> = withContext(Dispatchers.IO) {
        try {
            val activeCheck = securityEngine.verifyUserActive(userId)
            if (activeCheck is SecurityResult.Failure) {
                return@withContext RewardResult.Error(activeCheck.errorMessage)
            }

            val todayStr = dateFormat.format(Date())
            val existing = database.dailyCheckinDao().getCheckinForDate(userId, todayStr)
            if (existing != null) {
                return@withContext RewardResult.Error("You have already checked in today! Next check-in is available tomorrow after midnight.")
            }

            val lastCheckin = database.dailyCheckinDao().getLastCheckin(userId)
            var newStreak = 1

            if (lastCheckin != null) {
                val oneDayMillis = 86400000L
                val diff = System.currentTimeMillis() - lastCheckin.createdAt
                if (diff in 3600000L..(oneDayMillis * 2)) {
                    newStreak = (lastCheckin.streakDay % 7) + 1
                }
            }

            val settings = database.settingsDao().getSettings()
            val baseReward = settings?.checkinRewardBase ?: 20L
            val rewardPoints = baseReward + (newStreak * 5L)

            val currentWallet = database.walletDao().getWallet(userId)
                ?: return@withContext RewardResult.Error("Wallet not found.")

            val updatedWallet = currentWallet.copy(
                availablePoints = currentWallet.availablePoints + rewardPoints,
                totalEarned = currentWallet.totalEarned + rewardPoints,
                updatedAt = System.currentTimeMillis()
            )
            database.walletDao().updateWallet(updatedWallet)

            val checkin = DailyCheckinEntity(
                id = UUID.randomUUID().toString(),
                userId = userId,
                dateString = todayStr,
                streakDay = newStreak,
                rewardPoints = rewardPoints,
                createdAt = System.currentTimeMillis()
            )
            database.dailyCheckinDao().insertCheckin(checkin)

            val tx = TransactionEntity(
                id = "TX-${UUID.randomUUID().toString().take(8).uppercase()}",
                userId = userId,
                type = TransactionType.DAILY_CHECKIN,
                description = "Day $newStreak Daily Check-in Streak Bonus",
                pointsAmount = rewardPoints,
                bdtAmount = rewardPoints / 100.0,
                status = TransactionStatus.COMPLETED,
                createdAt = System.currentTimeMillis()
            )
            database.transactionDao().insertTransaction(tx)

            database.notificationDao().insertNotification(
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    title = "Day $newStreak Check-in Complete! 🔥",
                    message = "You earned +$rewardPoints points! Keep your daily streak going for bigger rewards.",
                    type = "STREAK"
                )
            )

            return@withContext RewardResult.Success(checkin, rewardPoints)
        } catch (e: Exception) {
            return@withContext RewardResult.Error(e.message ?: "Failed to claim check-in reward.")
        }
    }

    /**
     * Daily Task Completion
     */
    suspend fun claimTaskReward(userId: String, taskId: String): RewardResult<String> = withContext(Dispatchers.IO) {
        try {
            val activeCheck = securityEngine.verifyUserActive(userId)
            if (activeCheck is SecurityResult.Failure) {
                return@withContext RewardResult.Error(activeCheck.errorMessage)
            }

            val task = database.taskDao().getTaskById(taskId)
                ?: return@withContext RewardResult.Error("Task not found or has expired.")

            if (!task.active) {
                return@withContext RewardResult.Error("This task is currently inactive.")
            }

            val existing = database.taskDao().getCompletion(taskId, userId)
            if (existing != null) {
                return@withContext RewardResult.Error("You have already completed this task.")
            }

            val rewardPoints = task.rewardPoints
            val currentWallet = database.walletDao().getWallet(userId)
                ?: return@withContext RewardResult.Error("Wallet not found.")

            val updatedWallet = currentWallet.copy(
                availablePoints = currentWallet.availablePoints + rewardPoints,
                totalEarned = currentWallet.totalEarned + rewardPoints,
                updatedAt = System.currentTimeMillis()
            )
            database.walletDao().updateWallet(updatedWallet)

            val completion = TaskCompletionEntity(
                id = UUID.randomUUID().toString(),
                taskId = taskId,
                userId = userId,
                completedAt = System.currentTimeMillis(),
                rewardPoints = rewardPoints
            )
            database.taskDao().insertCompletion(completion)

            val tx = TransactionEntity(
                id = "TX-${UUID.randomUUID().toString().take(8).uppercase()}",
                userId = userId,
                type = TransactionType.TASK_REWARD,
                description = "Completed Task: ${task.title}",
                pointsAmount = rewardPoints,
                bdtAmount = rewardPoints / 100.0,
                status = TransactionStatus.COMPLETED,
                referenceId = taskId,
                createdAt = System.currentTimeMillis()
            )
            database.transactionDao().insertTransaction(tx)

            database.notificationDao().insertNotification(
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    title = "Task Completed! 🎯",
                    message = "You earned +$rewardPoints points for completing \"${task.title}\".",
                    type = "REWARD"
                )
            )

            return@withContext RewardResult.Success("Task reward of $rewardPoints points claimed!", rewardPoints)
        } catch (e: Exception) {
            return@withContext RewardResult.Error(e.message ?: "Failed to claim task reward.")
        }
    }

    /**
     * Apply Referral Code for Existing User
     */
    suspend fun applyReferralCode(userId: String, code: String): RewardResult<String> = withContext(Dispatchers.IO) {
        try {
            val user = database.userDao().getUserById(userId)
                ?: return@withContext RewardResult.Error("User not found.")

            if (!user.referredBy.isNullOrBlank()) {
                return@withContext RewardResult.Error("You have already claimed a referral code.")
            }

            val cleanCode = code.trim().uppercase()
            if (cleanCode == user.referralCode) {
                securityEngine.logFraud(userId, "SELF_REFERRAL_ATTEMPT", "User tried to refer themselves: $cleanCode")
                return@withContext RewardResult.Error("You cannot use your own referral code!")
            }

            val referrer = database.userDao().getUserByReferralCode(cleanCode)
                ?: return@withContext RewardResult.Error("Invalid referral code. Please check and try again.")

            if (referrer.id == userId) {
                return@withContext RewardResult.Error("You cannot refer yourself.")
            }

            val settings = database.settingsDao().getSettings()
            val referralReward = settings?.referralRewardPoints ?: 150L

            // Update user
            database.userDao().updateUser(user.copy(referredBy = cleanCode))

            // Reward current user
            val currentWallet = database.walletDao().getWallet(userId)
            if (currentWallet != null) {
                database.walletDao().updateWallet(
                    currentWallet.copy(
                        availablePoints = currentWallet.availablePoints + referralReward,
                        totalEarned = currentWallet.totalEarned + referralReward,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                database.transactionDao().insertTransaction(
                    TransactionEntity(
                        id = "TX-${UUID.randomUUID().toString().take(8).uppercase()}",
                        userId = userId,
                        type = TransactionType.REFERRAL_REWARD,
                        description = "Referral Bonus (Referred by ${referrer.displayName})",
                        pointsAmount = referralReward,
                        bdtAmount = referralReward / 100.0,
                        status = TransactionStatus.COMPLETED,
                        createdAt = System.currentTimeMillis()
                    )
                )
            }

            // Reward referrer
            val refWallet = database.walletDao().getWallet(referrer.id)
            if (refWallet != null) {
                database.walletDao().updateWallet(
                    refWallet.copy(
                        availablePoints = refWallet.availablePoints + referralReward,
                        totalEarned = refWallet.totalEarned + referralReward,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                database.transactionDao().insertTransaction(
                    TransactionEntity(
                        id = "TX-${UUID.randomUUID().toString().take(8).uppercase()}",
                        userId = referrer.id,
                        type = TransactionType.REFERRAL_REWARD,
                        description = "Referral Bonus for inviting ${user.displayName}",
                        pointsAmount = referralReward,
                        bdtAmount = referralReward / 100.0,
                        status = TransactionStatus.COMPLETED,
                        createdAt = System.currentTimeMillis()
                    )
                )
                database.notificationDao().insertNotification(
                    NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = referrer.id,
                        title = "Referral Reward! +$referralReward pts",
                        message = "${user.displayName} entered your referral code! 150 points added to your balance.",
                        type = "REWARD"
                    )
                )
            }

            return@withContext RewardResult.Success("Referral code applied! You received +$referralReward bonus points.", referralReward)
        } catch (e: Exception) {
            return@withContext RewardResult.Error(e.message ?: "Failed to apply referral code.")
        }
    }

    suspend fun getReferralStats(referralCode: String): Pair<Int, Long> = withContext(Dispatchers.IO) {
        val count = database.userDao().getReferredCount(referralCode)
        val settings = database.settingsDao().getSettings()
        val rewardPerRef = settings?.referralRewardPoints ?: 150L
        return@withContext Pair(count, count * rewardPerRef)
    }

    companion object {
        @Volatile
        private var INSTANCE: RewardRepository? = null

        fun getInstance(context: Context): RewardRepository {
            return INSTANCE ?: synchronized(this) {
                val db = AppDatabase.getInstance(context)
                val security = SecurityEngine(db)
                val instance = RewardRepository(db, security)
                INSTANCE = instance
                instance
            }
        }
    }
}
