package com.example.ads

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Centralized singleton AdMob & UMP Consent manager.
 *
 * Enforces:
 * - UMP consent initialization prior to ad loading
 * - Immediate preloading and post-dismissal reloading of Interstitial & Rewarded ads
 * - First-diagnostic-session interstitial skip (`completedDiagnosesCount < 1`)
 * - Strict 90-second cooldown between interstitials
 * - Silent offline / no-fill fallbacks without blocking navigation or error popups
 * - Complete ad suppression when `isAdFreeUser == true`
 */
object AdManager {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val isMobileAdsInitialized = AtomicBoolean(false)
    private val isMobileAdsInitializing = AtomicBoolean(false)

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var interstitialAd: InterstitialAd? = null

    @Volatile
    private var rewardedAd: RewardedAd? = null

    @Volatile
    private var isLoadingInterstitial: Boolean = false

    @Volatile
    private var isLoadingRewarded: Boolean = false

    @Volatile
    private var onPersistMetrics: ((completedDiagnosesCount: Int, lastInterstitialTimestamp: Long) -> Unit)? = null

    private val evaluatedFirstSessionKeys = mutableSetOf<String>()

    internal var clockMillis: () -> Long = { System.currentTimeMillis() }

    private val _isInterstitialReady = MutableStateFlow(false)
    val isInterstitialReady: StateFlow<Boolean> = _isInterstitialReady.asStateFlow()

    private val _isRewardedReady = MutableStateFlow(false)
    val isRewardedReady: StateFlow<Boolean> = _isRewardedReady.asStateFlow()

    private val _isAdFreeUser = MutableStateFlow(false)
    val isAdFreeUser: StateFlow<Boolean> = _isAdFreeUser.asStateFlow()

    private val _isPrivacyOptionsRequired = MutableStateFlow(false)
    val isPrivacyOptionsRequired: StateFlow<Boolean> = _isPrivacyOptionsRequired.asStateFlow()

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _completedDiagnosesCount = MutableStateFlow(0)
    val completedDiagnosesCount: StateFlow<Int> = _completedDiagnosesCount.asStateFlow()

    private val _lastInterstitialTimestamp = MutableStateFlow(0L)
    val lastInterstitialTimestamp: StateFlow<Long> = _lastInterstitialTimestamp.asStateFlow()

    fun setPersistenceCallback(
        callback: (completedDiagnosesCount: Int, lastInterstitialTimestamp: Long) -> Unit,
    ) {
        onPersistMetrics = callback
    }

    fun syncPersistedState(
        isAdFree: Boolean,
        completedDiagnoses: Int,
        lastInterstitialTs: Long,
    ) {
        _completedDiagnosesCount.value = maxOf(_completedDiagnosesCount.value, completedDiagnoses)
        _lastInterstitialTimestamp.value = maxOf(_lastInterstitialTimestamp.value, lastInterstitialTs)
        setAdFreeUser(isAdFree)
    }

    fun setAdFreeUser(enabled: Boolean) {
        val prev = _isAdFreeUser.value
        _isAdFreeUser.value = enabled
        if (enabled) {
            clearCachedAds()
        } else if (prev && _canRequestAds.value) {
            appContext?.let { ctx ->
                preloadInterstitial(ctx)
                preloadRewarded(ctx)
            }
        }
    }

    fun initializeConsentAndAds(activity: Activity) {
        val ctx = activity.applicationContext
        appContext = ctx

        // In test mode (IS_PRODUCTION = false), initialize MobileAds immediately
        // without waiting for UMP consent. Google's official test ad units do not
        // require consent in development/QA. UMP consent is still attempted for
        // compliance tracking but does not block ad initialization.
        if (!AdConstants.IS_PRODUCTION) {
            _canRequestAds.value = true
            initializeMobileAds(ctx)
        }

        runCatching {
            val params = ConsentRequestParameters.Builder()
                .setTagForUnderAgeOfConsent(false)
                .build()
            val consentInformation = UserMessagingPlatform.getConsentInformation(activity)
            updatePrivacyState(consentInformation)

            consentInformation.requestConsentInfoUpdate(
                activity,
                params,
                {
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                            updatePrivacyState(consentInformation)
                            if (consentInformation.canRequestAds() || !AdConstants.IS_PRODUCTION) {
                                _canRequestAds.value = true
                                if (!AdConstants.IS_PRODUCTION && !isMobileAdsInitialized.get()) {
                                    initializeMobileAds(ctx)
                                }
                            }
                        }
                    }
                },
                {
                    // Silent offline / UMP fallback — never show error popups or block startup
                    updatePrivacyState(consentInformation)
                    if (consentInformation.canRequestAds() || !AdConstants.IS_PRODUCTION) {
                        _canRequestAds.value = true
                        if (!AdConstants.IS_PRODUCTION && !isMobileAdsInitialized.get()) {
                            initializeMobileAds(ctx)
                        }
                    }
                },
            )

            if (consentInformation.canRequestAds() || !AdConstants.IS_PRODUCTION) {
                _canRequestAds.value = true
                if (!AdConstants.IS_PRODUCTION && !isMobileAdsInitialized.get()) {
                    initializeMobileAds(ctx)
                }
            }
        }
    }

    fun showPrivacyOptionsForm(
        activity: Activity?,
        onUnavailable: () -> Unit = {},
        onDismissed: () -> Unit = {},
    ) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onUnavailable()
            return
        }
        runOnMainThread {
            runCatching {
                val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
                updatePrivacyState(consentInfo)
                if (consentInfo.privacyOptionsRequirementStatus != ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) {
                    onUnavailable()
                    return@runOnMainThread
                }
                UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
                    updatePrivacyState(consentInfo)
                    if (consentInfo.canRequestAds()) {
                        initializeMobileAds(activity.applicationContext)
                    }
                    if (formError != null) {
                        onUnavailable()
                    } else {
                        onDismissed()
                    }
                }
            }.onFailure {
                onUnavailable()
            }
        }
    }

    private fun updatePrivacyState(consentInformation: ConsentInformation) {
        _isPrivacyOptionsRequired.value =
            consentInformation.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        _canRequestAds.value = consentInformation.canRequestAds()
    }

    private fun initializeMobileAds(context: Context) {
        appContext = context.applicationContext
        if (_isAdFreeUser.value) return
        if (isMobileAdsInitialized.get() || isMobileAdsInitializing.getAndSet(true)) {
            if (isMobileAdsInitialized.get()) {
                preloadInterstitial(context)
                preloadRewarded(context)
            }
            return
        }
        runOnMainThread {
            runCatching {
                MobileAds.initialize(context) {
                    isMobileAdsInitialized.set(true)
                    isMobileAdsInitializing.set(false)
                    if (!_isAdFreeUser.value && _canRequestAds.value) {
                        preloadInterstitial(context)
                        preloadRewarded(context)
                    }
                }
            }.onFailure {
                isMobileAdsInitializing.set(false)
            }
        }
    }

    fun preloadInterstitial(context: Context? = appContext) {
        val ctx = context?.applicationContext ?: return
        appContext = ctx
        if (_isAdFreeUser.value || !_canRequestAds.value || !isMobileAdsInitialized.get()) return
        if (interstitialAd != null || isLoadingInterstitial) return
        if (!isNetworkAvailable(ctx)) {
            _isInterstitialReady.value = false
            return
        }

        isLoadingInterstitial = true
        runOnMainThread {
            runCatching {
                InterstitialAd.load(
                    ctx,
                    AdConstants.interstitialAdUnitId,
                    AdRequest.Builder().build(),
                    object : InterstitialAdLoadCallback() {
                        override fun onAdLoaded(ad: InterstitialAd) {
                            isLoadingInterstitial = false
                            if (_isAdFreeUser.value) {
                                interstitialAd = null
                                _isInterstitialReady.value = false
                                return
                            }
                            interstitialAd = ad
                            _isInterstitialReady.value = true
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            isLoadingInterstitial = false
                            interstitialAd = null
                            _isInterstitialReady.value = false
                        }
                    },
                )
            }.onFailure {
                isLoadingInterstitial = false
                interstitialAd = null
                _isInterstitialReady.value = false
            }
        }
    }

    fun preloadRewarded(context: Context? = appContext) {
        val ctx = context?.applicationContext ?: return
        appContext = ctx
        if (_isAdFreeUser.value || !_canRequestAds.value || !isMobileAdsInitialized.get()) return
        if (rewardedAd != null || isLoadingRewarded) return
        if (!isNetworkAvailable(ctx)) {
            _isRewardedReady.value = false
            return
        }

        isLoadingRewarded = true
        runOnMainThread {
            runCatching {
                RewardedAd.load(
                    ctx,
                    AdConstants.rewardedAdUnitId,
                    AdRequest.Builder().build(),
                    object : RewardedAdLoadCallback() {
                        override fun onAdLoaded(ad: RewardedAd) {
                            isLoadingRewarded = false
                            if (_isAdFreeUser.value) {
                                rewardedAd = null
                                _isRewardedReady.value = false
                                return
                            }
                            rewardedAd = ad
                            _isRewardedReady.value = true
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            isLoadingRewarded = false
                            rewardedAd = null
                            _isRewardedReady.value = false
                        }
                    },
                )
            }.onFailure {
                isLoadingRewarded = false
                rewardedAd = null
                _isRewardedReady.value = false
            }
        }
    }

    /**
     * Evaluates retention and frequency guardrails (ad-free suppression, first-session skip,
     * and 90-second cooldown). Returns true only if all policy/UX rules allow showing now.
     */
    fun isInterstitialEligibleNow(nowMillis: Long = clockMillis()): Boolean {
        if (_isAdFreeUser.value) return false
        if (_completedDiagnosesCount.value < AdConstants.MIN_DIAGNOSES_BEFORE_INTERSTITIAL) return false
        val lastTs = _lastInterstitialTimestamp.value
        if (lastTs > 0L && (nowMillis - lastTs) < AdConstants.INTERSTITIAL_COOLDOWN_MS) return false
        return true
    }

    /**
     * Triggers an interstitial ONLY at natural post-diagnosis completion transitions
     * ("Done" / "Save Repair Report"). Never blocks navigation if offline, unfilled, or skipped.
     */
    fun showInterstitialIfEligible(
        activity: Activity?,
        sessionKey: String? = null,
        onComplete: () -> Unit = {},
    ): Boolean {
        if (_isAdFreeUser.value) {
            onComplete()
            return false
        }

        val currentCount = _completedDiagnosesCount.value
        if (currentCount < AdConstants.MIN_DIAGNOSES_BEFORE_INTERSTITIAL) {
            // Very first diagnostic session: never show an interstitial.
            val nextCount = currentCount + 1
            _completedDiagnosesCount.value = nextCount
            if (sessionKey != null) {
                evaluatedFirstSessionKeys.add(sessionKey)
            }
            onPersistMetrics?.invoke(nextCount, _lastInterstitialTimestamp.value)
            onComplete()
            return false
        }

        if (sessionKey != null && evaluatedFirstSessionKeys.contains(sessionKey)) {
            // Still on the very first diagnostic session report after saving -> keep skipping
            onComplete()
            return false
        }

        val now = clockMillis()
        if (!isInterstitialEligibleNow(now)) {
            onComplete()
            return false
        }

        val ad = interstitialAd
        if (ad == null || activity == null || activity.isFinishing || activity.isDestroyed) {
            preloadInterstitial(activity?.applicationContext ?: appContext)
            onComplete()
            return false
        }

        var completionDispatched = false
        fun finishOnce() {
            if (!completionDispatched) {
                completionDispatched = true
                onComplete()
            }
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                val shownAt = clockMillis()
                _lastInterstitialTimestamp.value = shownAt
                val nextCount = _completedDiagnosesCount.value + 1
                _completedDiagnosesCount.value = nextCount
                onPersistMetrics?.invoke(nextCount, shownAt)
            }

            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                _isInterstitialReady.value = false
                preloadInterstitial(activity.applicationContext)
                finishOnce()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                interstitialAd = null
                _isInterstitialReady.value = false
                preloadInterstitial(activity.applicationContext)
                finishOnce()
            }
        }

        runCatching {
            ad.show(activity)
        }.onFailure {
            interstitialAd = null
            _isInterstitialReady.value = false
            preloadInterstitial(activity.applicationContext)
            finishOnce()
            return false
        }
        return true
    }

    /**
     * Shows a preloaded Rewarded ad for explicit user opt-in.
     * Grants reward ONLY inside [onUserEarnedReward] and reloads immediately on dismissal.
     */
    fun showRewardedAd(
        activity: Activity?,
        onUserEarnedReward: (bonusScans: Int) -> Unit,
        onAdClosedWithoutReward: () -> Unit = {},
    ): Boolean {
        if (_isAdFreeUser.value || activity == null || activity.isFinishing || activity.isDestroyed) {
            onAdClosedWithoutReward()
            return false
        }
        val ad = rewardedAd
        if (ad == null) {
            _isRewardedReady.value = false
            preloadRewarded(activity.applicationContext)
            onAdClosedWithoutReward()
            return false
        }

        var earnedReward = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                _isRewardedReady.value = false
                preloadRewarded(activity.applicationContext)
                if (!earnedReward) {
                    onAdClosedWithoutReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                rewardedAd = null
                _isRewardedReady.value = false
                preloadRewarded(activity.applicationContext)
                if (!earnedReward) {
                    onAdClosedWithoutReward()
                }
            }
        }

        runCatching {
            ad.show(activity) {
                earnedReward = true
                onUserEarnedReward(AdConstants.REWARDED_SCAN_BONUS)
            }
        }.onFailure {
            rewardedAd = null
            _isRewardedReady.value = false
            preloadRewarded(activity.applicationContext)
            onAdClosedWithoutReward()
            return false
        }
        return true
    }

    private fun clearCachedAds() {
        interstitialAd = null
        rewardedAd = null
        isLoadingInterstitial = false
        isLoadingRewarded = false
        _isInterstitialReady.value = false
        _isRewardedReady.value = false
    }

    private fun isNetworkAvailable(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    private fun runOnMainThread(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    internal fun resetForTesting() {
        clearCachedAds()
        _isAdFreeUser.value = false
        _isPrivacyOptionsRequired.value = false
        _canRequestAds.value = false
        _completedDiagnosesCount.value = 0
        _lastInterstitialTimestamp.value = 0L
        evaluatedFirstSessionKeys.clear()
        isMobileAdsInitialized.set(false)
        isMobileAdsInitializing.set(false)
        clockMillis = { System.currentTimeMillis() }
    }

    internal fun setTestState(
        isAdFreeUser: Boolean = _isAdFreeUser.value,
        isInterstitialReady: Boolean = _isInterstitialReady.value,
        isRewardedReady: Boolean = _isRewardedReady.value,
        isPrivacyOptionsRequired: Boolean = _isPrivacyOptionsRequired.value,
        canRequestAds: Boolean = _canRequestAds.value,
        completedDiagnosesCount: Int = _completedDiagnosesCount.value,
        lastInterstitialTimestamp: Long = _lastInterstitialTimestamp.value,
    ) {
        _isAdFreeUser.value = isAdFreeUser
        _isInterstitialReady.value = isInterstitialReady
        _isRewardedReady.value = isRewardedReady
        _isPrivacyOptionsRequired.value = isPrivacyOptionsRequired
        _canRequestAds.value = canRequestAds
        _completedDiagnosesCount.value = completedDiagnosesCount
        _lastInterstitialTimestamp.value = lastInterstitialTimestamp
    }
}
