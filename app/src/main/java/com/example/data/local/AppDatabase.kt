package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.model.PaymentMethod
import com.example.domain.model.TaskType
import com.example.domain.model.TransactionStatus
import com.example.domain.model.TransactionType
import com.example.domain.model.UserRole
import com.example.domain.model.WithdrawalStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

@Database(
    entities = [
        UserEntity::class,
        WalletEntity::class,
        TransactionEntity::class,
        VideoCampaignEntity::class,
        WatchSessionEntity::class,
        DailyCheckinEntity::class,
        TaskEntity::class,
        TaskCompletionEntity::class,
        WithdrawalEntity::class,
        NotificationEntity::class,
        AdminAuditLogEntity::class,
        FraudFlagEntity::class,
        AppSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun walletDao(): WalletDao
    abstract fun transactionDao(): TransactionDao
    abstract fun videoCampaignDao(): VideoCampaignDao
    abstract fun watchSessionDao(): WatchSessionDao
    abstract fun dailyCheckinDao(): DailyCheckinDao
    abstract fun taskDao(): TaskDao
    abstract fun withdrawalDao(): WithdrawalDao
    abstract fun notificationDao(): NotificationDao
    abstract fun adminAuditDao(): AdminAuditDao
    abstract fun fraudDao(): FraudDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rewardbd_database.db"
                ).addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialData(getInstance(context))
                        }
                    }
                }).build()
                INSTANCE = instance
                instance
            }
        }

        suspend fun seedInitialData(database: AppDatabase) {
            // Seed Default Settings
            database.settingsDao().insertSettings(
                AppSettingsEntity(
                    id = "global_settings",
                    pointsPerBdt = 100,
                    minWithdrawalBdt = 50.0,
                    maxWithdrawalBdt = 1000.0,
                    dailyVideoLimit = 20,
                    dailyAdLimit = 20,
                    checkinRewardBase = 25,
                    referralRewardPoints = 150,
                    maintenanceMode = false,
                    announcementMessage = "Welcome to RewardBD! Complete daily tasks, watch videos, refer friends, and withdraw directly to your bKash or Nagad wallet."
                )
            )

            // Seed Admin User
            val adminUser = UserEntity(
                id = "admin_001",
                email = "admin@rewardbd.com",
                displayName = "RewardBD Admin",
                photoUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
                role = UserRole.ADMIN,
                referralCode = "RBD-ADMIN",
                isSuspended = false,
                createdAt = System.currentTimeMillis() - 86400000L * 10
            )
            database.userDao().insertUser(adminUser)
            database.walletDao().insertWallet(
                WalletEntity(
                    userId = adminUser.id,
                    availablePoints = 50000,
                    totalEarned = 50000
                )
            )

            // Seed Demo User
            val demoUser = UserEntity(
                id = "user_demo_101",
                email = "user@example.com",
                displayName = "Tanvir Ahmed",
                photoUrl = "https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150",
                role = UserRole.USER,
                referralCode = "RBD-TANVIR",
                isSuspended = false,
                createdAt = System.currentTimeMillis() - 86400000L * 3
            )
            database.userDao().insertUser(demoUser)
            database.walletDao().insertWallet(
                WalletEntity(
                    userId = demoUser.id,
                    availablePoints = 3500, // 35 BDT
                    pendingPoints = 500,
                    totalEarned = 4000,
                    totalWithdrawn = 0
                )
            )

            // Seed Initial Video Campaigns
            val videos = listOf(
                VideoCampaignEntity(
                    id = "vid_tech_bd_01",
                    title = "Digital Bangladesh 2026 Tech Summit Highlights",
                    description = "Watch the full tech keynote to learn about upcoming fintech innovations and earn instant rewards.",
                    thumbnailUrl = "https://images.unsplash.com/photo-1517245386807-bb43f82c33c4?w=600",
                    videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                    requiredWatchDurationSeconds = 15,
                    rewardPoints = 40,
                    dailyLimit = 20,
                    active = true
                ),
                VideoCampaignEntity(
                    id = "vid_fintech_02",
                    title = "bKash & Nagad Smart Financial Tips",
                    description = "Learn how to budget smart, save effortlessly, and protect your digital mobile wallet from scams.",
                    thumbnailUrl = "https://images.unsplash.com/photo-1559526324-4b87b5e36e44?w=600",
                    videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
                    requiredWatchDurationSeconds = 20,
                    rewardPoints = 50,
                    dailyLimit = 20,
                    active = true
                ),
                VideoCampaignEntity(
                    id = "vid_travel_03",
                    title = "Explore Beautiful Bangladesh: Cox's Bazar & Sajek",
                    description = "Take a scenic digital tour through Bangladesh's most scenic hill tracts and long sea beaches.",
                    thumbnailUrl = "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=600",
                    videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                    requiredWatchDurationSeconds = 15,
                    rewardPoints = 35,
                    dailyLimit = 20,
                    active = true
                ),
                VideoCampaignEntity(
                    id = "vid_startup_04",
                    title = "Dhaka Startup Ecosystem & AI Innovations",
                    description = "Discover fast-growing tech companies in Dhaka and new opportunities for young freelancers.",
                    thumbnailUrl = "https://images.unsplash.com/photo-1522071820081-009f0129c71c?w=600",
                    videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                    requiredWatchDurationSeconds = 25,
                    rewardPoints = 60,
                    dailyLimit = 20,
                    active = true
                )
            )
            videos.forEach { database.videoCampaignDao().insertCampaign(it) }

            // Seed Initial Tasks
            val tasks = listOf(
                TaskEntity(
                    id = "task_fb_group",
                    title = "Join Official RewardBD Telegram Community",
                    description = "Join our official community channel for daily bonus codes, promo giveaways, and updates.",
                    rewardPoints = 120,
                    taskType = TaskType.VISIT_AND_RETURN,
                    actionUrl = "https://t.me/rewardbd_official",
                    active = true
                ),
                TaskEntity(
                    id = "task_app_review",
                    title = "Rate RewardBD 5 Stars on Google Play",
                    description = "Leave genuine positive feedback and share your experience with other Bangladeshi earners.",
                    rewardPoints = 200,
                    taskType = TaskType.APP_INTERACTION,
                    actionUrl = "https://play.google.com/store/apps",
                    active = true
                ),
                TaskEntity(
                    id = "task_survey_fintech",
                    title = "Mobile Wallet Usage & Fintech Survey 2026",
                    description = "Complete a quick 2-minute survey regarding your primary payment habits in Bangladesh.",
                    rewardPoints = 150,
                    taskType = TaskType.SURVEY,
                    actionUrl = "https://survey.rewardbd.com/fintech2026",
                    active = true
                ),
                TaskEntity(
                    id = "task_promo_partner",
                    title = "Explore E-commerce Deals on Daraz",
                    description = "Visit today's trending deals page and discover top discounts in Dhaka.",
                    rewardPoints = 80,
                    taskType = TaskType.PROMOTIONAL,
                    actionUrl = "https://www.daraz.com.bd",
                    active = true
                )
            )
            tasks.forEach { database.taskDao().insertTask(it) }

            // Seed Initial Notifications
            val notifications = listOf(
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = "user_demo_101",
                    title = "Welcome Bonus Credited!",
                    message = "Welcome to RewardBD! 500 bonus points have been credited to your wallet. Start earning now!",
                    type = "REWARD",
                    createdAt = System.currentTimeMillis() - 86400000L * 2
                ),
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = "ALL",
                    title = "bKash & Nagad Withdrawals Active",
                    message = "Withdrawal requests are processed promptly within 2-24 hours. Minimum payout is only 50 BDT.",
                    type = "ANNOUNCEMENT",
                    createdAt = System.currentTimeMillis() - 86400000L
                )
            )
            notifications.forEach { database.notificationDao().insertNotification(it) }

            // Seed Initial Transactions for demo user
            val tx1 = TransactionEntity(
                id = "TX-${UUID.randomUUID().toString().take(8).uppercase()}",
                userId = "user_demo_101",
                type = TransactionType.TASK_REWARD,
                description = "Welcome Registration Bonus",
                pointsAmount = 500,
                bdtAmount = 5.0,
                status = TransactionStatus.COMPLETED,
                createdAt = System.currentTimeMillis() - 86400000L * 2
            )
            val tx2 = TransactionEntity(
                id = "TX-${UUID.randomUUID().toString().take(8).uppercase()}",
                userId = "user_demo_101",
                type = TransactionType.DAILY_CHECKIN,
                description = "Day 1 Daily Check-in Bonus",
                pointsAmount = 25,
                bdtAmount = 0.25,
                status = TransactionStatus.COMPLETED,
                createdAt = System.currentTimeMillis() - 86400000L
            )
            val tx3 = TransactionEntity(
                id = "TX-${UUID.randomUUID().toString().take(8).uppercase()}",
                userId = "user_demo_101",
                type = TransactionType.VIDEO_REWARD,
                description = "Watched: Digital Bangladesh 2026 Tech Summit",
                pointsAmount = 40,
                bdtAmount = 0.40,
                status = TransactionStatus.COMPLETED,
                createdAt = System.currentTimeMillis() - 3600000L * 3
            )
            database.transactionDao().insertTransaction(tx1)
            database.transactionDao().insertTransaction(tx2)
            database.transactionDao().insertTransaction(tx3)
        }
    }
}
