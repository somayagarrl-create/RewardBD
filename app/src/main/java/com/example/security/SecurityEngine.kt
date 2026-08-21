package com.example.security

import com.example.data.local.AppDatabase
import com.example.data.local.FraudFlagEntity
import com.example.domain.model.UserRole
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

sealed class SecurityResult<out T> {
    data class Success<T>(val data: T) : SecurityResult<T>()
    data class Failure(val errorMessage: String, val isFraudSuspicion: Boolean = false) : SecurityResult<Nothing>()
}

class SecurityEngine(private val database: AppDatabase) {
    // In-memory rate limiting tracker (timestamp of last action per user)
    private val lastActionTimestamps = ConcurrentHashMap<String, Long>()
    // Processed idempotency keys cache
    private val processedIdempotencyKeys = ConcurrentHashMap.newKeySet<String>()

    fun getStartOfDayTimestamp(): Long {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return calendar.timeInMillis
    }

    suspend fun verifyAdminAccess(userId: String): SecurityResult<Boolean> {
        val user = database.userDao().getUserById(userId)
        if (user == null || user.role != UserRole.ADMIN) {
            logFraud(userId, "UNAUTHORIZED_ADMIN_ACCESS", "User attempted to access protected Admin API/Dashboard without ADMIN role.")
            return SecurityResult.Failure("Access Denied: You do not have Administrator privileges.", isFraudSuspicion = true)
        }
        if (user.isSuspended) {
            return SecurityResult.Failure("Account is suspended. Please contact support.")
        }
        return SecurityResult.Success(true)
    }

    suspend fun verifyUserActive(userId: String): SecurityResult<Boolean> {
        val user = database.userDao().getUserById(userId)
            ?: return SecurityResult.Failure("User session invalid or user not found.")
        if (user.isSuspended) {
            return SecurityResult.Failure("Your account has been suspended due to policy violations. Contact support.")
        }
        return SecurityResult.Success(true)
    }

    suspend fun checkRateLimit(userId: String, actionType: String, minIntervalMs: Long = 1500): SecurityResult<Boolean> {
        val now = System.currentTimeMillis()
        val key = "$userId:$actionType"
        val lastTime = lastActionTimestamps[key] ?: 0L

        if (now - lastTime < minIntervalMs) {
            logFraud(userId, "RAPID_ACTION_RATE_LIMIT", "Action $actionType executed too rapidly (${now - lastTime}ms < ${minIntervalMs}ms)")
            return SecurityResult.Failure("Please wait a moment before trying again.", isFraudSuspicion = true)
        }
        lastActionTimestamps[key] = now
        return SecurityResult.Success(true)
    }

    suspend fun verifyIdempotency(idempotencyKey: String, userId: String): SecurityResult<Boolean> {
        if (idempotencyKey.isBlank()) {
            return SecurityResult.Failure("Invalid request: Missing idempotency token.")
        }

        if (processedIdempotencyKeys.contains(idempotencyKey)) {
            logFraud(userId, "DUPLICATE_IDEMPOTENCY_REPLAY", "Idempotency key replayed: $idempotencyKey")
            return SecurityResult.Failure("Duplicate reward request detected. Reward already granted.", isFraudSuspicion = true)
        }

        val existingSession = database.watchSessionDao().getSessionByIdempotencyKey(idempotencyKey)
        if (existingSession != null && existingSession.isRewarded) {
            processedIdempotencyKeys.add(idempotencyKey)
            return SecurityResult.Failure("Duplicate reward claim for this session.", isFraudSuspicion = true)
        }

        return SecurityResult.Success(true)
    }

    fun markIdempotencyCompleted(idempotencyKey: String) {
        processedIdempotencyKeys.add(idempotencyKey)
    }

    suspend fun checkDailyVideoRewardLimit(userId: String): SecurityResult<Int> {
        val startOfDay = getStartOfDayTimestamp()
        val todayCount = database.transactionDao().getTodayVideoRewardCount(userId, startOfDay)
        val settings = database.settingsDao().getSettings()
        val limit = settings?.dailyVideoLimit ?: 20

        if (todayCount >= limit) {
            return SecurityResult.Failure("You have reached your daily limit of $limit video rewards for today. Come back tomorrow!")
        }
        return SecurityResult.Success(limit - todayCount)
    }

    suspend fun checkDailyAdMobRewardLimit(userId: String): SecurityResult<Int> {
        val startOfDay = getStartOfDayTimestamp()
        val todayCount = database.transactionDao().getTodayAdMobRewardCount(userId, startOfDay)
        val settings = database.settingsDao().getSettings()
        val limit = settings?.dailyAdLimit ?: 20

        if (todayCount >= limit) {
            return SecurityResult.Failure("You have reached your daily limit of $limit Rewarded Ads for today. Check back tomorrow!")
        }
        return SecurityResult.Success(limit - todayCount)
    }

    suspend fun logFraud(userId: String, flagType: String, reason: String, severity: String = "MEDIUM") {
        runCatching {
            database.fraudDao().insertFraudFlag(
                FraudFlagEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    flagType = flagType,
                    reason = reason,
                    severity = severity,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }
}
