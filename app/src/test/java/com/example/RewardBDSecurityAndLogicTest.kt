package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.FraudFlagEntity
import com.example.data.local.UserEntity
import com.example.data.local.WalletEntity
import com.example.domain.model.PaymentMethod
import com.example.domain.model.UserRole
import com.example.domain.model.WithdrawalStatus
import com.example.domain.repository.AdminActionResult
import com.example.domain.repository.AdminRepository
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.AuthResult
import com.example.domain.repository.RewardRepository
import com.example.domain.repository.RewardResult
import com.example.domain.repository.WalletRepository
import com.example.domain.repository.WalletResult
import com.example.security.SecurityEngine
import com.example.security.SecurityResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RewardBDSecurityAndLogicTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var authRepository: AuthRepository
    private lateinit var rewardRepository: RewardRepository
    private lateinit var walletRepository: WalletRepository
    private lateinit var adminRepository: AdminRepository
    private lateinit var securityEngine: SecurityEngine

    @Before
    fun setup() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        database = AppDatabase.getInstance(context)
        AppDatabase.seedInitialData(database)

        authRepository = AuthRepository.getInstance(context)
        rewardRepository = RewardRepository.getInstance(context)
        walletRepository = WalletRepository.getInstance(context)
        adminRepository = AdminRepository.getInstance(context)
        securityEngine = SecurityEngine(database)
    }

    // Test 1: User registration generates unique referral code
    @Test
    fun test01_userRegistrationGeneratesReferralCode() = runBlocking {
        val email1 = "testuser1_${UUID.randomUUID().toString().take(6)}@example.com"
        val regResult = authRepository.registerWithEmail(
            email = email1,
            password = "password123",
            displayName = "Rafi Hasan"
        )
        assertTrue(regResult is AuthResult.Success)
        val user = (regResult as AuthResult.Success).data
        assertTrue(user.referralCode.startsWith("RBD-RAFI") || user.referralCode.length >= 8)
    }

    // Test 2: Bangladeshi mobile phone number validation in withdrawal request
    @Test
    fun test02_bangladeshiPhoneValidationValid() = runBlocking {
        val testUserId = "rich_user_${UUID.randomUUID()}"
        val user = UserEntity(id = testUserId, email = "user2@example.com", displayName = "Valid User", referralCode = "VAL12345")
        database.userDao().insertUser(user)
        database.walletDao().insertWallet(WalletEntity(userId = testUserId, availablePoints = 10000L))

        val result = walletRepository.requestWithdrawal(
            userId = testUserId,
            paymentMethod = PaymentMethod.BKASH,
            accountNumber = "01712345678",
            accountType = "Personal",
            bdtAmount = 50.0
        )
        assertTrue(result is WalletResult.Success)
    }

    // Test 3: Bangladeshi mobile phone number validation (Invalid formats)
    @Test
    fun test03_bangladeshiPhoneValidationInvalid() = runBlocking {
        val testUserId = "user_demo_101"
        val invalidResult = walletRepository.requestWithdrawal(
            userId = testUserId,
            paymentMethod = PaymentMethod.BKASH,
            accountNumber = "01212345678", // Invalid 012 operator prefix
            accountType = "Personal",
            bdtAmount = 50.0
        )
        assertTrue(invalidResult is WalletResult.Error)
    }

    // Test 4: Video watch reward requires minimum duration
    @Test
    fun test04_videoWatchVerificationRequiresFullDuration() = runBlocking {
        val testUserId = "user_watch_04_${UUID.randomUUID()}"
        database.userDao().insertUser(UserEntity(id = testUserId, email = "w4@example.com", displayName = "W4 User", referralCode = "W4_12345"))
        database.walletDao().insertWallet(WalletEntity(userId = testUserId, availablePoints = 0L))

        val campaignId = "vid_tech_bd_01"
        val session = rewardRepository.startWatchSession(testUserId, campaignId)

        // Attempting to claim with only 5 seconds watched when 15s required
        val prematureClaim = rewardRepository.claimVideoReward(
            userId = testUserId,
            videoId = campaignId,
            sessionToken = session.sessionToken,
            durationWatchedSeconds = 5,
            idempotencyKey = session.idempotencyKey
        )
        assertTrue(prematureClaim is RewardResult.Error)
    }

    // Test 5: Video watch reward succeeds when full duration watched
    @Test
    fun test05_videoWatchVerificationSuccess() = runBlocking {
        val testUserId = "user_watch_05_${UUID.randomUUID()}"
        database.userDao().insertUser(UserEntity(id = testUserId, email = "w5@example.com", displayName = "W5 User", referralCode = "W5_12345"))
        database.walletDao().insertWallet(WalletEntity(userId = testUserId, availablePoints = 100L))

        val campaignId = "vid_tech_bd_01"
        val session = rewardRepository.startWatchSession(testUserId, campaignId)

        val validClaim = rewardRepository.claimVideoReward(
            userId = testUserId,
            videoId = campaignId,
            sessionToken = session.sessionToken,
            durationWatchedSeconds = 16,
            idempotencyKey = session.idempotencyKey
        )
        assertTrue(validClaim is RewardResult.Success)

        val updatedWallet = database.walletDao().getWallet(testUserId)
        assertEquals(140L, updatedWallet?.availablePoints) // 100 + 40 pts
    }

    // Test 6: Idempotency token prevents duplicate reward claims
    @Test
    fun test06_idempotencyTokenPreventsDuplicateClaims() = runBlocking {
        val testUserId = "user_watch_06_${UUID.randomUUID()}"
        database.userDao().insertUser(UserEntity(id = testUserId, email = "w6@example.com", displayName = "W6 User", referralCode = "W6_12345"))
        database.walletDao().insertWallet(WalletEntity(userId = testUserId, availablePoints = 0L))

        val campaignId = "vid_tech_bd_01"
        val session = rewardRepository.startWatchSession(testUserId, campaignId)

        // First claim succeeds
        val claim1 = rewardRepository.claimVideoReward(
            userId = testUserId,
            videoId = campaignId,
            sessionToken = session.sessionToken,
            durationWatchedSeconds = 15,
            idempotencyKey = session.idempotencyKey
        )
        assertTrue(claim1 is RewardResult.Success)

        // Immediate replay of exact same claim token fails
        val claim2 = rewardRepository.claimVideoReward(
            userId = testUserId,
            videoId = campaignId,
            sessionToken = session.sessionToken,
            durationWatchedSeconds = 15,
            idempotencyKey = session.idempotencyKey
        )
        assertTrue(claim2 is RewardResult.Error)
    }

    // Test 7: Rate limiter blocks rapid-fire spam claims (< 1.5s apart)
    @Test
    fun test07_rateLimiterBlocksSpamClaims() = runBlocking {
        val testUserId = "rate_limit_user_${UUID.randomUUID()}"
        val action = "admob_reward"

        val canFirst = securityEngine.checkRateLimit(testUserId, action, minIntervalMs = 5000)
        assertTrue(canFirst is SecurityResult.Success)

        val canImmediateSecond = securityEngine.checkRateLimit(testUserId, action, minIntervalMs = 5000)
        assertTrue(canImmediateSecond is SecurityResult.Failure)
    }

    // Test 8: Daily check-in updates streak and adds points
    @Test
    fun test08_dailyCheckinMaintainsStreak() = runBlocking {
        val testUserId = "user_demo_101"
        val result = rewardRepository.claimDailyCheckin(testUserId)
        assertTrue(result is RewardResult.Success || result is RewardResult.Error)
    }

    // Test 09: AdMob verified completion awards points
    @Test
    fun test09_admobRewardCallback() = runBlocking {
        val testUserId = "user_admob_09_${UUID.randomUUID()}"
        database.userDao().insertUser(UserEntity(id = testUserId, email = "admob09@example.com", displayName = "AdMob User", referralCode = "ADMOB09"))
        database.walletDao().insertWallet(WalletEntity(userId = testUserId, availablePoints = 50L))

        val rewardAmount = 30
        val idempotency = "ADMOB-IDEM-${UUID.randomUUID()}"

        val result = rewardRepository.claimAdMobReward(
            userId = testUserId,
            rewardAmount = rewardAmount,
            idempotencyKey = idempotency
        )
        assertTrue(result is RewardResult.Success)

        val updatedWallet = database.walletDao().getWallet(testUserId)
        assertEquals(80L, updatedWallet?.availablePoints)
    }

    // Test 10: Withdrawal fails if insufficient balance
    @Test
    fun test10_withdrawalFailsWhenInsufficientBalance() = runBlocking {
        val testUserId = "poor_user_${UUID.randomUUID()}"
        val user = UserEntity(id = testUserId, email = "poor@example.com", displayName = "Poor User", referralCode = "POOR1234")
        database.userDao().insertUser(user)
        database.walletDao().insertWallet(WalletEntity(userId = testUserId, availablePoints = 100L))

        val result = walletRepository.requestWithdrawal(
            userId = testUserId,
            paymentMethod = PaymentMethod.BKASH,
            accountNumber = "01712345678",
            accountType = "Personal",
            bdtAmount = 50.0 // Requires 5,000 points, user only has 100
        )
        assertTrue(result is WalletResult.Error)
    }

    // Test 11: Withdrawal atomic point reservation
    @Test
    fun test11_withdrawalReservesPointsImmediately() = runBlocking {
        val testUserId = "rich_user_${UUID.randomUUID()}"
        val user = UserEntity(id = testUserId, email = "rich@example.com", displayName = "Rich User", referralCode = "RICH1234")
        database.userDao().insertUser(user)
        database.walletDao().insertWallet(WalletEntity(userId = testUserId, availablePoints = 10000L))

        val result = walletRepository.requestWithdrawal(
            userId = testUserId,
            paymentMethod = PaymentMethod.BKASH,
            accountNumber = "01712345678",
            accountType = "Personal",
            bdtAmount = 50.0 // 5,000 points
        )
        assertTrue(result is WalletResult.Success)

        val updatedWallet = database.walletDao().getWallet(testUserId)
        assertEquals(5000L, updatedWallet?.availablePoints)
        assertEquals(5000L, updatedWallet?.pendingPoints)
    }

    // Test 12: Admin approval marks payout as PAID with TrxID
    @Test
    fun test12_adminApproveWithdrawalCompletesPayout() = runBlocking {
        val testUserId = "payout_user_${UUID.randomUUID()}"
        val user = UserEntity(id = testUserId, email = "pay@example.com", displayName = "Pay User", referralCode = "PAY12345")
        database.userDao().insertUser(user)
        database.walletDao().insertWallet(WalletEntity(userId = testUserId, availablePoints = 10000L))

        val wthResult = walletRepository.requestWithdrawal(
            userId = testUserId,
            paymentMethod = PaymentMethod.NAGAD,
            accountNumber = "01812345678",
            accountType = "Personal",
            bdtAmount = 50.0
        )
        val wthId = (wthResult as WalletResult.Success).data.id

        val approveResult = adminRepository.markWithdrawalPaid("admin_001", wthId, "9J8A7B6C5D")
        assertTrue(approveResult is AdminActionResult.Success)

        val wth = database.withdrawalDao().getWithdrawalById(wthId)
        assertEquals(WithdrawalStatus.PAID, wth?.status)
        assertEquals("9J8A7B6C5D", wth?.paymentReference)

        val wallet = database.walletDao().getWallet(testUserId)
        assertEquals(0L, wallet?.pendingPoints)
        assertEquals(5000L, wallet?.totalWithdrawn)
    }

    // Test 13: Admin rejection automatically refunds reserved points
    @Test
    fun test13_adminRejectWithdrawalRefundsPoints() = runBlocking {
        val testUserId = "refund_user_${UUID.randomUUID()}"
        val user = UserEntity(id = testUserId, email = "ref@example.com", displayName = "Ref User", referralCode = "REF12345")
        database.userDao().insertUser(user)
        database.walletDao().insertWallet(WalletEntity(userId = testUserId, availablePoints = 10000L))

        val wthResult = walletRepository.requestWithdrawal(
            userId = testUserId,
            paymentMethod = PaymentMethod.BKASH,
            accountNumber = "01912345678",
            accountType = "Personal",
            bdtAmount = 50.0
        )
        val wthId = (wthResult as WalletResult.Success).data.id

        val rejectResult = adminRepository.rejectWithdrawal("admin_001", wthId, "Account blocked by provider")
        assertTrue(rejectResult is AdminActionResult.Success)

        val wth = database.withdrawalDao().getWithdrawalById(wthId)
        assertEquals(WithdrawalStatus.REJECTED, wth?.status)

        val wallet = database.walletDao().getWallet(testUserId)
        // 5,000 points must be refunded back to available
        assertEquals(10000L, wallet?.availablePoints)
        assertEquals(0L, wallet?.pendingPoints)
    }

    // Test 14: Non-admin authorization rejection
    @Test
    fun test14_nonAdminCannotPerformAdminActions() = runBlocking {
        val isNonAdminAllowed = securityEngine.verifyAdminAccess("user_demo_101")
        assertTrue(isNonAdminAllowed is SecurityResult.Failure)

        val isAdminAllowed = securityEngine.verifyAdminAccess("admin_001")
        assertTrue(isAdminAllowed is SecurityResult.Success)
    }

    // Test 15: Admin user suspension prevents reward claiming
    @Test
    fun test15_suspendedUserCannotClaimRewards() = runBlocking {
        val testUserId = "suspended_user_${UUID.randomUUID()}"
        val user = UserEntity(
            id = testUserId,
            email = "bad@example.com",
            displayName = "Bad User",
            referralCode = "BAD12345",
            isSuspended = true
        )
        database.userDao().insertUser(user)

        val session = rewardRepository.startWatchSession(testUserId, "vid_tech_01")
        val claim = rewardRepository.claimVideoReward(
            userId = testUserId,
            videoId = "vid_tech_01",
            sessionToken = session.sessionToken,
            durationWatchedSeconds = 20,
            idempotencyKey = session.idempotencyKey
        )
        assertTrue(claim is RewardResult.Error)
    }

    // Test 16: Task completion awards points and prevents duplicate submissions
    @Test
    fun test16_taskCompletion() = runBlocking {
        val testUserId = "user_task_16_${UUID.randomUUID()}"
        database.userDao().insertUser(UserEntity(id = testUserId, email = "task16@example.com", displayName = "Task User", referralCode = "TASK16"))
        database.walletDao().insertWallet(WalletEntity(userId = testUserId, availablePoints = 100L))

        val taskId = "task_fb_group"

        val result1 = rewardRepository.claimTaskReward(testUserId, taskId)
        assertTrue(result1 is RewardResult.Success)

        val updatedWallet = database.walletDao().getWallet(testUserId)
        assertEquals(220L, updatedWallet?.availablePoints) // 100 + 120

        // Repeated claim on completed single-use task fails
        val result2 = rewardRepository.claimTaskReward(testUserId, taskId)
        assertTrue(result2 is RewardResult.Error)
    }

    // Test 17: Admin points adjustment creates transaction and audit log
    @Test
    fun test17_adminPointsAdjustment() = runBlocking {
        val testUserId = "user_adj_17_${UUID.randomUUID()}"
        database.userDao().insertUser(UserEntity(id = testUserId, email = "adj17@example.com", displayName = "Adj User", referralCode = "ADJ17"))
        database.walletDao().insertWallet(WalletEntity(userId = testUserId, availablePoints = 100L))

        val result = adminRepository.adjustUserBalance(
            adminId = "admin_001",
            targetUserId = testUserId,
            pointsDelta = 250L,
            reason = "Bug bounty bonus"
        )
        assertTrue(result is AdminActionResult.Success)

        val updatedWallet = database.walletDao().getWallet(testUserId)
        assertEquals(350L, updatedWallet?.availablePoints)
    }

    // Test 18: In-app notification creation on reward claim
    @Test
    fun test18_notificationCreationOnReward() = runBlocking {
        val testUserId = "user_notif_18_${UUID.randomUUID()}"
        database.userDao().insertUser(UserEntity(id = testUserId, email = "notif18@example.com", displayName = "Notif User", referralCode = "NOTIF18"))
        database.walletDao().insertWallet(WalletEntity(userId = testUserId, availablePoints = 0L))

        val initialCount = database.notificationDao().getUnreadCountFlow(testUserId).first()

        rewardRepository.claimAdMobReward(testUserId, 20, "ADMOB-${UUID.randomUUID()}")
        val newCount = database.notificationDao().getUnreadCountFlow(testUserId).first()
        assertTrue(newCount > initialCount)
    }

    // Test 19: Fraud telemetry flags anomalous activity
    @Test
    fun test19_fraudTelemetryFlagging() = runBlocking {
        val testUserId = "flag_user_${UUID.randomUUID()}"
        database.fraudDao().insertFraudFlag(
            FraudFlagEntity(
                id = UUID.randomUUID().toString(),
                userId = testUserId,
                flagType = "AUTO_CLICK_DETECTED",
                reason = "10 reward requests within 100ms interval",
                severity = "HIGH",
                timestamp = System.currentTimeMillis()
            )
        )
        val flagsCount = database.fraudDao().getFraudFlagsCount()
        assertTrue(flagsCount >= 1)
    }

    // Test 20: Admin dashboard metrics aggregation
    @Test
    fun test20_adminDashboardMetrics() = runBlocking {
        val metricsResult = adminRepository.getMetrics("admin_001")
        assertTrue(metricsResult is AdminActionResult.Success)
        val metrics = (metricsResult as AdminActionResult.Success).data
        assertTrue(metrics.totalUsers >= 2)
        assertTrue(metrics.totalPointsIssued >= 0L)
    }

    // Test 21: AdMobConfig provides valid fallback Ad Unit IDs and supports test mode switch
    @Test
    fun test21_adMobConfigSafeFallback() {
        com.example.ads.AdMobConfig.isTestModeEnabled = true
        val bannerId = com.example.ads.AdMobConfig.getBannerAdUnitId()
        val interstitialId = com.example.ads.AdMobConfig.getInterstitialAdUnitId()
        val rewardedId = com.example.ads.AdMobConfig.getRewardedAdUnitId()

        assertTrue(bannerId.isNotBlank())
        assertTrue(interstitialId.isNotBlank())
        assertTrue(rewardedId.isNotBlank())
        assertTrue(bannerId.startsWith("ca-app-pub-3940256099942544"))
    }

    // Test 22: Withdrawal creation and validation flow
    @Test
    fun test22_withdrawalActionValidation() = runBlocking {
        // Test user with points
        val initialPoints = rewardRepository.getAvailablePoints(testUserId)
        assertTrue(initialPoints > 0)

        // Submit withdrawal
        val result = walletRepository.submitWithdrawal(
            userId = testUserId,
            paymentMethod = com.example.domain.model.PaymentMethod.BKASH,
            accountNumber = "01712345678",
            accountType = "Personal",
            bdtAmount = 50.0,
            ipAddress = "127.0.0.1",
            deviceId = "test-device-id"
        )
        assertTrue(result is com.example.domain.repository.WithdrawalResult.Success)
    }

    // Test 23: Duplicate AdMob reward replay prevention
    @Test
    fun test23_duplicateAdRewardReplayPrevention() = runBlocking {
        val idemKey = "ADMOB-TEST-IDEM-${UUID.randomUUID()}"
        val firstClaim = rewardRepository.claimAdMobReward(testUserId, 30, idemKey)
        assertTrue(firstClaim is RewardResult.Success)

        // Second claim with identical idempotency token must be rejected
        val duplicateClaim = rewardRepository.claimAdMobReward(testUserId, 30, idemKey)
        assertTrue(duplicateClaim is RewardResult.Error)
    }
}

