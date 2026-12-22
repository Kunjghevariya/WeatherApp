package com.example.ads

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.OnPaidEventListener
import com.google.android.gms.ads.VideoOptions
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

val LocalAds = staticCompositionLocalOf<WeatherAds?> { null }

/**
 * Centralized Google Mobile Ads & UMP Consent lifecycle engine for WeatherFlow.
 */
class WeatherAds(private val host: ComponentActivity) : DefaultLifecycleObserver {
    private val scope = host.lifecycleScope
    private val appContext = host.applicationContext
    private val consentInfo = UserMessagingPlatform.getConsentInformation(host)
    private val rewardStore = AdRewardStore(appContext)
    internal val frequencyManager = AdFrequencyManager()

    private var rewardUntilMs by mutableLongStateOf(rewardStore.getUntilEpochMs())
    private var sdkReady by mutableStateOf(false)
    private var showingFullscreen by mutableStateOf(false)
    private var rewardCooling by mutableStateOf(false)
    private var bonusOfferedThisSession = false
    private var contentAlreadyVisible = false
    private var coldStartAttempted = false
    private var suppressNextAppOpen = false

    private var generation = 0
    private var started = false
    private var sdkInitialized = false
    private var inForeground = false
    private var backgroundedAtMs = 0L

    var safe by mutableStateOf(false)
    var privacy by mutableStateOf(false)
        private set
    var offer by mutableStateOf(false)
        private set

    // Fullscreen caches
    private var appOpenAd: AppOpenAd? = null
    private var interstitialAd: InterstitialAd? = null
    private var rewardedAd: RewardedAd? = null
    private var rewardedInterstitialAd: RewardedInterstitialAd? = null

    // Per-placement NativeAd inventory (prevents one NativeAdView.destroy() from breaking another)
    private val nativeCache = mutableStateMapOf<AdPlacementKey, NativeAd>()

    private val pendingKeys = mutableSetOf<String>()
    private val expiryJobs = mutableMapOf<String, Job>()
    private val failureCounts = mutableMapOf<String, Int>()
    private var rewardExpiryJob: Job? = null

    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private var networkCallbackRegistered = false
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            scope.launch(Dispatchers.Main) {
                if (inForeground && enabled) {
                    failureCounts.clear()
                    preloadCoreInventory()
                }
            }
        }
    }

    private fun elapsedNow() = SystemClock.elapsedRealtime()

    val isRewardActive: Boolean
        get() = rewardUntilMs > System.currentTimeMillis()

    val rewardRemainingMinutes: Int
        get() = ((rewardUntilMs - System.currentTimeMillis()).coerceAtLeast(0L) / 60_000L).toInt()
            .coerceAtLeast(if (isRewardActive) 1 else 0)

    private val enabled: Boolean
        get() = sdkReady && !isRewardActive

    val isSafeForAds: Boolean
        get() = enabled && safe && !showingFullscreen && !offer

    val canRequestAds: Boolean
        get() = sdkReady && consentInfo.canRequestAds() && !isRewardActive

    val canReward: Boolean
        get() = isSafeForAds && rewardedAd != null && !rewardCooling

    init {
        host.lifecycle.addObserver(this)
        if (isRewardActive) {
            scheduleRewardExpiry()
        }
    }

    fun start() {
        if (started) return
        started = true
        val params = ConsentRequestParameters.Builder().build()
        consentInfo.requestConsentInfoUpdate(
            host,
            params,
            {
                if (!host.isDestroyed && !host.isFinishing) {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(host) {
                        refreshConsentAndInit()
                    }
                }
            },
            { refreshConsentAndInit() }
        )
    }

    fun options() {
        if (showingFullscreen || !privacy) return
        clearInventory()
        UserMessagingPlatform.showPrivacyOptionsForm(host) {
            refreshConsentAndInit()
        }
    }

    fun markContentVisible() {
        contentAlreadyVisible = true
    }

    fun suppressNextWarmOpen() {
        suppressNextAppOpen = true
    }

    private fun refreshConsentAndInit() {
        if (host.isDestroyed || host.isFinishing) return
        privacy = consentInfo.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

        if (!consentInfo.canRequestAds()) {
            clearInventory()
            return
        }
        if (sdkInitialized) {
            sdkReady = true
            preloadCoreInventory()
            return
        }
        scope.launch {
            val initDone = CompletableDeferred<Unit>()
            withContext(Dispatchers.IO) {
                MobileAds.initialize(appContext) { initDone.complete(Unit) }
            }
            initDone.await()
            if (!host.isDestroyed && consentInfo.canRequestAds()) {
                sdkInitialized = true
                sdkReady = true
                preloadCoreInventory()
            }
        }
    }

    private fun scheduleRewardExpiry() {
        rewardExpiryJob?.cancel()
        val remaining = (rewardUntilMs - System.currentTimeMillis()).coerceAtLeast(1L)
        rewardExpiryJob = scope.launch {
            delay(remaining)
            rewardUntilMs = 0L
            rewardStore.clear()
            if (inForeground && sdkReady) {
                preloadCoreInventory()
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        registerNetworkCallback()
    }

    override fun onResume(owner: LifecycleOwner) {
        inForeground = true
        val awayAt = backgroundedAtMs
        backgroundedAtMs = 0L

        if (awayAt > 0L) {
            failureCounts.clear()
            val shouldSuppress = suppressNextAppOpen
            suppressNextAppOpen = false
            if (!shouldSuppress && frequencyManager.canShowAppOpen(awayAt, elapsedNow())) {
                displayFullscreen(AdFormat.APP_OPEN)
            }
        }
        preloadCoreInventory()
    }

    override fun onPause(owner: LifecycleOwner) {
        inForeground = false
    }

    override fun onStop(owner: LifecycleOwner) {
        unregisterNetworkCallback()
        backgroundedAtMs = if (isSafeForAds && !host.isChangingConfigurations) {
            elapsedNow()
        } else {
            0L
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        unregisterNetworkCallback()
        rewardExpiryJob?.cancel()
        clearInventory()
    }

    private fun registerNetworkCallback() {
        if (networkCallbackRegistered) return
        try {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
            networkCallbackRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun unregisterNetworkCallback() {
        if (!networkCallbackRegistered) return
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
        networkCallbackRegistered = false
    }

    private fun hasNetworkConnection(): Boolean {
        val cm = connectivityManager ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun clearInventory() {
        generation++
        sdkReady = false
        expiryJobs.values.forEach { it.cancel() }
        expiryJobs.clear()
        appOpenAd = null
        interstitialAd = null
        rewardedAd = null
        rewardedInterstitialAd = null
        nativeCache.values.forEach { it.destroy() }
        nativeCache.clear()
        pendingKeys.clear()
        failureCounts.clear()
    }

    private fun preloadCoreInventory() {
        if (!inForeground || !enabled || !consentInfo.canRequestAds()) return
        val epoch = generation
        val formats = listOf(
            AdFormat.APP_OPEN,
            AdFormat.INTERSTITIAL,
            AdFormat.REWARDED,
            AdFormat.REWARDED_INTERSTITIAL
        )
        formats.forEachIndexed { idx, format ->
            scope.launch {
                delay(idx * 250L)
                if (epoch == generation) loadFullscreen(format)
            }
        }
    }

    internal fun nativeFor(placement: AdPlacementKey): NativeAd? {
        if (!isSafeForAds) return null
        val cached = nativeCache[placement]
        if (cached == null) {
            requestNative(placement)
        }
        return cached
    }

    internal fun requestNative(placement: AdPlacementKey) {
        val key = "native_${placement.name}"
        if (!inForeground || !enabled || !consentInfo.canRequestAds()) return
        if (nativeCache.containsKey(placement) || (failureCounts[key] ?: 0) > AdConfig.MAX_RETRY_ATTEMPTS) return
        if (!hasNetworkConnection() || !pendingKeys.add(key)) return

        val epoch = generation
        val startMs = elapsedNow()
        val request = AdRequest.Builder().build()

        AdLoader.Builder(host, placement.format.unitId)
            .forNativeAd { nativeAd ->
                if (epoch != generation || host.isDestroyed || isRewardActive) {
                    nativeAd.destroy()
                    pendingKeys.remove(key)
                    return@forNativeAd
                }
                pendingKeys.remove(key)
                failureCounts.remove(key)
                AdDiagnostics.logLoadSuccess(placement.format, placement.name, elapsedNow() - startMs)

                nativeAd.setOnPaidEventListener(OnPaidEventListener { adValue ->
                    AdDiagnostics.logPaidEvent(appContext, placement.name, placement.format, adValue)
                })

                nativeCache.put(placement, nativeAd)?.destroy()
                expiryJobs[key]?.cancel()
                expiryJobs[key] = scope.launch {
                    delay(AdConfig.DEFAULT_AD_EXPIRY_MS)
                    if (nativeCache[placement] === nativeAd) {
                        nativeCache.remove(placement)?.destroy()
                        requestNative(placement)
                    }
                }
            }
            .withNativeAdOptions(
                NativeAdOptions.Builder()
                    .setVideoOptions(VideoOptions.Builder().setStartMuted(true).build())
                    .build()
            )
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    pendingKeys.remove(key)
                    if (epoch != generation || host.isDestroyed) return
                    AdDiagnostics.logLoadFailure(placement.format, placement.name, error.code, error.message)
                    scheduleRetry(key, epoch) { requestNative(placement) }
                }

                override fun onAdImpression() {
                    AdDiagnostics.logImpression(appContext, placement.name, placement.format)
                }

                override fun onAdClicked() {
                    suppressNextAppOpen = true
                }
            })
            .build()
            .loadAd(request)
    }

    private fun loadFullscreen(format: AdFormat) {
        val key = "fs_${format.name}"
        if (!inForeground || !enabled || !consentInfo.canRequestAds()) return
        val alreadyLoaded = when (format) {
            AdFormat.APP_OPEN -> appOpenAd != null
            AdFormat.INTERSTITIAL -> interstitialAd != null
            AdFormat.REWARDED -> rewardedAd != null
            AdFormat.REWARDED_INTERSTITIAL -> rewardedInterstitialAd != null
            else -> true
        }
        if (alreadyLoaded || (failureCounts[key] ?: 0) > AdConfig.MAX_RETRY_ATTEMPTS) return
        if (!hasNetworkConnection() || !pendingKeys.add(key)) return

        val epoch = generation
        val startMs = elapsedNow()
        val request = AdRequest.Builder().build()

        fun onLoaded(ad: Any) {
            if (epoch != generation || host.isDestroyed || isRewardActive) {
                pendingKeys.remove(key)
                return
            }
            pendingKeys.remove(key)
            failureCounts.remove(key)
            AdDiagnostics.logLoadSuccess(format, format.name, elapsedNow() - startMs)

            when (ad) {
                is AppOpenAd -> {
                    appOpenAd = ad
                    ad.setOnPaidEventListener { AdDiagnostics.logPaidEvent(appContext, "app_open", format, it) }
                    if (!coldStartAttempted && !contentAlreadyVisible && isSafeForAds) {
                        coldStartAttempted = true
                        displayFullscreen(AdFormat.APP_OPEN)
                    }
                }
                is InterstitialAd -> {
                    interstitialAd = ad
                    ad.setOnPaidEventListener { AdDiagnostics.logPaidEvent(appContext, "interstitial_nav", format, it) }
                }
                is RewardedAd -> {
                    rewardedAd = ad
                    ad.setOnPaidEventListener { AdDiagnostics.logPaidEvent(appContext, "rewarded_you", format, it) }
                }
                is RewardedInterstitialAd -> {
                    rewardedInterstitialAd = ad
                    ad.setOnPaidEventListener { AdDiagnostics.logPaidEvent(appContext, "rewarded_widgets", format, it) }
                }
            }

            val expiryMs = if (format == AdFormat.APP_OPEN) AdConfig.APP_OPEN_EXPIRY_MS else AdConfig.DEFAULT_AD_EXPIRY_MS
            expiryJobs[key]?.cancel()
            expiryJobs[key] = scope.launch {
                delay(expiryMs)
                when (format) {
                    AdFormat.APP_OPEN -> if (appOpenAd === ad) { appOpenAd = null; loadFullscreen(format) }
                    AdFormat.INTERSTITIAL -> if (interstitialAd === ad) { interstitialAd = null; loadFullscreen(format) }
                    AdFormat.REWARDED -> if (rewardedAd === ad) { rewardedAd = null; loadFullscreen(format) }
                    AdFormat.REWARDED_INTERSTITIAL -> if (rewardedInterstitialAd === ad) { rewardedInterstitialAd = null; loadFullscreen(format) }
                    else -> Unit
                }
            }
        }

        fun onFailed(error: LoadAdError) {
            pendingKeys.remove(key)
            if (epoch != generation || host.isDestroyed) return
            AdDiagnostics.logLoadFailure(format, format.name, error.code, error.message)
            scheduleRetry(key, epoch) { loadFullscreen(format) }
        }

        when (format) {
            AdFormat.APP_OPEN -> AppOpenAd.load(host, format.unitId, request, object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) = onLoaded(ad)
                override fun onAdFailedToLoad(error: LoadAdError) = onFailed(error)
            })
            AdFormat.INTERSTITIAL -> InterstitialAd.load(host, format.unitId, request, object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) = onLoaded(ad)
                override fun onAdFailedToLoad(error: LoadAdError) = onFailed(error)
            })
            AdFormat.REWARDED -> RewardedAd.load(host, format.unitId, request, object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) = onLoaded(ad)
                override fun onAdFailedToLoad(error: LoadAdError) = onFailed(error)
            })
            AdFormat.REWARDED_INTERSTITIAL -> RewardedInterstitialAd.load(host, format.unitId, request, object : RewardedInterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedInterstitialAd) = onLoaded(ad)
                override fun onAdFailedToLoad(error: LoadAdError) = onFailed(error)
            })
            else -> pendingKeys.remove(key)
        }
    }

    private fun scheduleRetry(key: String, epoch: Int, block: () -> Unit) {
        val attempt = (failureCounts[key] ?: 0) + 1
        failureCounts[key] = attempt
        if (attempt <= AdConfig.MAX_RETRY_ATTEMPTS) {
            val backoff = AdConfig.BASE_RETRY_DELAY_MS * (1L shl (attempt - 1))
            val jitter = Random.nextLong(0L, 1_500L)
            scope.launch {
                delay(backoff + jitter)
                if (epoch == generation && inForeground && enabled) {
                    block()
                }
            }
        }
    }

    fun onNavigationTransition(eligibleBreak: Boolean = true) {
        val now = elapsedNow()
        val counted = frequencyManager.recordMeaningfulTransition(now)
        if (counted && eligibleBreak && frequencyManager.isInterstitialEligible(now)) {
            displayFullscreen(AdFormat.INTERSTITIAL)
        }
    }

    fun finishPlanning() {
        val now = elapsedNow()
        if (frequencyManager.isInterstitialEligible(now)) {
            displayFullscreen(AdFormat.INTERSTITIAL)
        }
    }

    fun widgetDone() {
        if (!bonusOfferedThisSession &&
            isSafeForAds &&
            rewardedInterstitialAd != null &&
            frequencyManager.canShowRewardedInterstitial(elapsedNow())
        ) {
            bonusOfferedThisSession = true
            offer = true
        }
    }

    fun dismiss() {
        offer = false
    }

    fun watch() {
        val format = if (offer) AdFormat.REWARDED_INTERSTITIAL else AdFormat.REWARDED
        offer = false
        displayFullscreen(format, bypassCooldownForUserReward = true)
    }

    private fun displayFullscreen(format: AdFormat, bypassCooldownForUserReward: Boolean = false) {
        if (!inForeground || !enabled || !safe || showingFullscreen || host.isFinishing || host.isDestroyed || !consentInfo.canRequestAds()) {
            return
        }
        val now = elapsedNow()
        if (!bypassCooldownForUserReward && format == AdFormat.INTERSTITIAL && !frequencyManager.isInterstitialEligible(now)) {
            return
        }
        val ad: Any = when (format) {
            AdFormat.APP_OPEN -> appOpenAd?.also { appOpenAd = null }
            AdFormat.INTERSTITIAL -> interstitialAd?.also { interstitialAd = null }
            AdFormat.REWARDED -> rewardedAd?.also { rewardedAd = null }
            AdFormat.REWARDED_INTERSTITIAL -> rewardedInterstitialAd?.also { rewardedInterstitialAd = null }
            else -> null
        } ?: return

        expiryJobs.remove("fs_${format.name}")?.cancel()
        showingFullscreen = true
        var rewardGranted = false

        fun grantRewardOnce() {
            if (rewardGranted) return
            rewardGranted = true
            rewardUntilMs = rewardStore.grantReward()
            scheduleRewardExpiry()
        }

        fun releaseLock() {
            showingFullscreen = false
            if (inForeground && enabled) {
                preloadCoreInventory()
            }
        }

        val callback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                val shownAt = elapsedNow()
                frequencyManager.recordFullscreenShown(
                    isInterstitial = (format == AdFormat.INTERSTITIAL),
                    nowMs = shownAt
                )
                suppressNextAppOpen = true
                rewardCooling = true
                scope.launch {
                    delay(30_000L)
                    rewardCooling = false
                }
                AdDiagnostics.logImpression(appContext, format.name.lowercase(), format)
            }

            override fun onAdClicked() {
                suppressNextAppOpen = true
            }

            override fun onAdDismissedFullScreenContent() = releaseLock()

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                AdDiagnostics.logDisplayFailure(format, error.code, error.message)
                releaseLock()
            }
        }

        try {
            when (ad) {
                is AppOpenAd -> {
                    ad.fullScreenContentCallback = callback
                    ad.show(host)
                }
                is InterstitialAd -> {
                    ad.fullScreenContentCallback = callback
                    ad.show(host)
                }
                is RewardedAd -> {
                    ad.fullScreenContentCallback = callback
                    ad.show(host) { grantRewardOnce() }
                }
                is RewardedInterstitialAd -> {
                    ad.fullScreenContentCallback = callback
                    ad.show(host) { grantRewardOnce() }
                }
                else -> releaseLock()
            }
        } catch (_: RuntimeException) {
            releaseLock()
        }
    }
}
