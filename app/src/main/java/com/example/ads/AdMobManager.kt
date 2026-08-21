package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object AdMobConfig {
    // Official Google Mobile Ads Test Unit IDs
    const val DEFAULT_TEST_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
    const val DEFAULT_TEST_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    const val DEFAULT_TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

    // Backward compatibility constants
    const val TEST_BANNER_AD_UNIT_ID = DEFAULT_TEST_BANNER_AD_UNIT_ID
    const val TEST_INTERSTITIAL_AD_UNIT_ID = DEFAULT_TEST_INTERSTITIAL_AD_UNIT_ID
    const val TEST_REWARDED_AD_UNIT_ID = DEFAULT_TEST_REWARDED_AD_UNIT_ID

    // Test Mode Switch (Defaults to true: keeps safe Google test ads active until user explicitly enables live ads)
    var isTestModeEnabled: Boolean = true

    fun getBannerAdUnitId(): String {
        if (isTestModeEnabled) return DEFAULT_TEST_BANNER_AD_UNIT_ID
        return runCatching {
            val id = BuildConfig.ADMOB_BANNER_AD_UNIT_ID
            if (!id.isNullOrBlank() && id != "null" && id != "MY_BANNER_ID") id else DEFAULT_TEST_BANNER_AD_UNIT_ID
        }.getOrDefault(DEFAULT_TEST_BANNER_AD_UNIT_ID)
    }

    fun getInterstitialAdUnitId(): String {
        if (isTestModeEnabled) return DEFAULT_TEST_INTERSTITIAL_AD_UNIT_ID
        return runCatching {
            val id = BuildConfig.ADMOB_INTERSTITIAL_AD_UNIT_ID
            if (!id.isNullOrBlank() && id != "null" && id != "MY_INTERSTITIAL_ID") id else DEFAULT_TEST_INTERSTITIAL_AD_UNIT_ID
        }.getOrDefault(DEFAULT_TEST_INTERSTITIAL_AD_UNIT_ID)
    }

    fun getRewardedAdUnitId(): String {
        if (isTestModeEnabled) return DEFAULT_TEST_REWARDED_AD_UNIT_ID
        return runCatching {
            val id = BuildConfig.ADMOB_REWARDED_AD_UNIT_ID
            if (!id.isNullOrBlank() && id != "null" && id != "MY_REWARDED_ID") id else DEFAULT_TEST_REWARDED_AD_UNIT_ID
        }.getOrDefault(DEFAULT_TEST_REWARDED_AD_UNIT_ID)
    }
}

class AdMobManager private constructor(private val context: Context) {
    private val TAG = "AdMobManager"
    private val scope = CoroutineScope(Dispatchers.Main)

    private var rewardedAd: RewardedAd? = null
    private var interstitialAd: InterstitialAd? = null

    private val _isRewardedAdLoaded = MutableStateFlow(false)
    val isRewardedAdLoaded: StateFlow<Boolean> = _isRewardedAdLoaded.asStateFlow()

    private val _isAdLoading = MutableStateFlow(false)
    val isAdLoading: StateFlow<Boolean> = _isAdLoading.asStateFlow()

    private val _isSdkInitialized = MutableStateFlow(false)
    val isSdkInitialized: StateFlow<Boolean> = _isSdkInitialized.asStateFlow()

    init {
        initializeSdk()
    }

    private fun initializeSdk() {
        scope.launch {
            runCatching {
                MobileAds.initialize(context) { status ->
                    Log.d(TAG, "MobileAds initialized: $status")
                    _isSdkInitialized.value = true
                    loadRewardedAd()
                    loadInterstitialAd()
                }
            }.onFailure { e ->
                Log.w(TAG, "AdMob init skipped or failed: ${e.message}. Fallback mode active.")
                _isSdkInitialized.value = false
            }
        }
    }

    fun loadRewardedAd(onLoaded: (() -> Unit)? = null) {
        if (_isAdLoading.value || rewardedAd != null) return
        _isAdLoading.value = true

        val unitId = AdMobConfig.getRewardedAdUnitId()
        runCatching {
            val adRequest = AdRequest.Builder().build()
            RewardedAd.load(
                context,
                unitId,
                adRequest,
                object : RewardedAdLoadCallback() {
                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        Log.e(TAG, "RewardedAd failed to load: ${loadAdError.message}")
                        rewardedAd = null
                        _isRewardedAdLoaded.value = false
                        _isAdLoading.value = false
                    }

                    override fun onAdLoaded(ad: RewardedAd) {
                        Log.d(TAG, "RewardedAd loaded successfully.")
                        rewardedAd = ad
                        _isRewardedAdLoaded.value = true
                        _isAdLoading.value = false
                        onLoaded?.invoke()
                    }
                }
            )
        }.onFailure { e ->
            Log.e(TAG, "Exception loading RewardedAd: ${e.message}")
            rewardedAd = null
            _isRewardedAdLoaded.value = false
            _isAdLoading.value = false
        }
    }

    fun showRewardedAd(
        activity: Activity,
        onUserEarnedReward: (rewardAmount: Int, rewardType: String) -> Unit,
        onAdClosedWithoutReward: () -> Unit,
        onAdFailedToShow: (error: String) -> Unit
    ) {
        val currentAd = rewardedAd

        if (currentAd == null) {
            Log.w(TAG, "Rewarded ad is not ready yet.")
            _isRewardedAdLoaded.value = false
            loadRewardedAd()
            onAdFailedToShow("Sponsored ad is currently loading. Please try again in a moment.")
            return
        }

        val hasRewarded = java.util.concurrent.atomic.AtomicBoolean(false)
        val hasDismissed = java.util.concurrent.atomic.AtomicBoolean(false)

        try {
            currentAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdShowedFullScreenContent() {
                    Log.d(TAG, "Rewarded Ad showed full screen content.")
                    rewardedAd = null
                    _isRewardedAdLoaded.value = false
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    Log.e(TAG, "Rewarded Ad failed to show: ${adError.message}")
                    rewardedAd = null
                    _isRewardedAdLoaded.value = false
                    loadRewardedAd()
                    if (hasDismissed.compareAndSet(false, true)) {
                        onAdFailedToShow("Ad failed to display: ${adError.message}")
                    }
                }

                override fun onAdDismissedFullScreenContent() {
                    Log.d(TAG, "Rewarded Ad dismissed.")
                    rewardedAd = null
                    _isRewardedAdLoaded.value = false
                    loadRewardedAd()
                    if (hasDismissed.compareAndSet(false, true)) {
                        if (!hasRewarded.get()) {
                            onAdClosedWithoutReward()
                        }
                    }
                }
            }

            currentAd.show(activity) { rewardItem ->
                if (hasRewarded.compareAndSet(false, true)) {
                    Log.d(TAG, "User earned reward: ${rewardItem.amount} ${rewardItem.type}")
                    val amount = if (rewardItem.amount > 0) rewardItem.amount else 30
                    onUserEarnedReward(amount, rewardItem.type ?: "Points")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error displaying RewardedAd: ${e.message}")
            rewardedAd = null
            _isRewardedAdLoaded.value = false
            loadRewardedAd()
            if (hasDismissed.compareAndSet(false, true)) {
                onAdFailedToShow("Failed to display ad: ${e.message}")
            }
        }
    }

    fun loadInterstitialAd() {
        if (interstitialAd != null) return
        val unitId = AdMobConfig.getInterstitialAdUnitId()
        runCatching {
            val adRequest = AdRequest.Builder().build()
            InterstitialAd.load(
                context,
                unitId,
                adRequest,
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        interstitialAd = ad
                    }

                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        interstitialAd = null
                    }
                }
            )
        }.onFailure {
            interstitialAd = null
        }
    }

    fun showInterstitialAd(activity: Activity, onDismissed: () -> Unit = {}) {
        val ad = interstitialAd
        if (ad != null) {
            try {
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        interstitialAd = null
                        loadInterstitialAd()
                        onDismissed()
                    }

                    override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                        interstitialAd = null
                        loadInterstitialAd()
                        onDismissed()
                    }
                }
                ad.show(activity)
            } catch (e: Exception) {
                interstitialAd = null
                loadInterstitialAd()
                onDismissed()
            }
        } else {
            loadInterstitialAd()
            onDismissed()
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: AdMobManager? = null

        fun getInstance(context: Context): AdMobManager {
            return INSTANCE ?: synchronized(this) {
                val instance = AdMobManager(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
