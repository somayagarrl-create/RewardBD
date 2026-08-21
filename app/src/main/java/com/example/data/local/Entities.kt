package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.PaymentMethod
import com.example.domain.model.TaskType
import com.example.domain.model.TransactionStatus
import com.example.domain.model.TransactionType
import com.example.domain.model.UserRole
import com.example.domain.model.WithdrawalStatus

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val email: String,
    val displayName: String,
    val photoUrl: String = "",
    val role: UserRole = UserRole.USER,
    val referralCode: String,
    val referredBy: String? = null,
    val isSuspended: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey val userId: String,
    val availablePoints: Long = 0,
    val pendingPoints: Long = 0,
    val totalEarned: Long = 0,
    val totalWithdrawn: Long = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val type: TransactionType,
    val description: String,
    val pointsAmount: Long,
    val bdtAmount: Double,
    val status: TransactionStatus = TransactionStatus.COMPLETED,
    val referenceId: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "video_campaigns")
data class VideoCampaignEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val thumbnailUrl: String,
    val videoUrl: String,
    val requiredWatchDurationSeconds: Int = 30,
    val rewardPoints: Long = 25,
    val dailyLimit: Int = 20,
    val active: Boolean = true,
    val startDate: Long = 0,
    val endDate: Long = Long.MAX_VALUE
)

@Entity(tableName = "watch_sessions")
data class WatchSessionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val videoId: String,
    val sessionToken: String,
    val startedAt: Long = System.currentTimeMillis(),
    val completedAt: Long = 0,
    val durationWatchedSeconds: Int = 0,
    val isRewarded: Boolean = false,
    val idempotencyKey: String = ""
)

@Entity(tableName = "daily_checkins")
data class DailyCheckinEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val dateString: String, // YYYY-MM-DD
    val streakDay: Int,
    val rewardPoints: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val rewardPoints: Long,
    val taskType: TaskType,
    val actionUrl: String = "",
    val completionLimit: Int = 1,
    val active: Boolean = true
)

@Entity(tableName = "task_completions")
data class TaskCompletionEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val userId: String,
    val completedAt: Long = System.currentTimeMillis(),
    val rewardPoints: Long
)

@Entity(tableName = "withdrawals")
data class WithdrawalEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val paymentMethod: PaymentMethod,
    val accountNumber: String,
    val accountType: String = "Personal", // Personal / Agent
    val pointsDeducted: Long,
    val bdtAmount: Double,
    val status: WithdrawalStatus = WithdrawalStatus.PENDING,
    val rejectionReason: String = "",
    val paymentReference: String = "",
    val requestedAt: Long = System.currentTimeMillis(),
    val processedAt: Long = 0
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val message: String,
    val type: String = "SYSTEM", // REWARD, WITHDRAWAL, ANNOUNCEMENT, STREAK
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "admin_audit_logs")
data class AdminAuditLogEntity(
    @PrimaryKey val id: String,
    val adminId: String,
    val adminEmail: String,
    val actionType: String,
    val targetUserId: String,
    val details: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "fraud_flags")
data class FraudFlagEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val flagType: String,
    val reason: String,
    val severity: String = "MEDIUM",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: String = "global_settings",
    val pointsPerBdt: Int = 100, // 100 points = 1 BDT
    val minWithdrawalBdt: Double = 50.0,
    val maxWithdrawalBdt: Double = 1000.0,
    val dailyVideoLimit: Int = 20,
    val dailyAdLimit: Int = 20,
    val checkinRewardBase: Long = 20,
    val referralRewardPoints: Long = 100,
    val maintenanceMode: Boolean = false,
    val announcementMessage: String = "Welcome to RewardBD! Watch videos, complete daily tasks, and withdraw seamlessly to bKash/Nagad."
)
