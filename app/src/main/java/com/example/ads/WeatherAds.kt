package com.example.ads

import android.os.SystemClock
import android.view.ViewGroup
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
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import java.util.UUID
import kotlin.random.Random

val LocalAds = staticCompositionLocalOf<WeatherAds?> { null }

/**
 * Activity-scoped AdMob coordinator bound to the process-level [AdSdkCoordinator].
 * Decoupled from weather API status; handles per-placement banners/natives, bounded async
 * preloading with request timeouts, fullscreen locking, and intentional reward flows.
 */
class WeatherAds(private val host: ComponentActivity) : DefaultLifecycleObserver {
    private val scope = host.lifecycleScope
    private val appContext = host.applicationContext
    val coordinator: AdSdkCoordinator = AdSdkCoordinator.get(appContext)
    private val rewardStore = AdRewardStore(appContext)
    internal val frequencyManager = AdFrequencyManager()
    private val preloadSemaphore = Semaphore(AdConfig.MAX_CONCURRENT_PRELOADS)

    private val _sdkState = MutableStateFlow(AdLifecycleState.IDLE)
    val sdkState: StateFlow<AdLifecycleState> = _sdkState.asStateFlow()

    private val _rewardedAdState = MutableStateFlow(
        if (rewardStore.isRewardActive()) AdLifecycleState.REWARD_ACTIVE else AdLifecycleState.IDLE
    )
    val rewardedAdState: StateFlow<AdLifecycleState> = _rewardedAdState.asStateFlow()

    private val _unlockedWidgetThemes = MutableStateFlow(rewardStore.getUnlockedWidgetThemes())
    val unlockedWidgetThemes: StateFlow<Set<String>> = _unlockedWidgetThemes.asStateFlow()

    private var rewardUntilMs by mutableLongStateOf(rewardStore.getUntilEpochMs())
    private var sdkReady by mutableStateOf(coordinator.sdkInitializedSuccessfully.value)
    private var showingFullscreen by mutableStateOf(false)
    private var bonusOfferedThisSession = false
    private var contentAlreadyVisible = false
    private var coldStartAttempted = false
    private var suppressNextAppOpen = false
    private var isOnline by mutableStateOf(coordinator.networkMonitor.state.value.isUsableForAds)

    private var generation = 0
    private var inForeground = false
    private var backgroundedAtMs = 0L

    var inlineSafe by mutableStateOf(false)
    var automaticFullscreenSafe by mutableStateOf(false)

    var safe: Boolean
        get() = inlineSafe && automaticFullscreenSafe
        set(value) {
            inlineSafe = value
            automaticFullscreenSafe = value
        }

    var privacy by mutableStateOf(coordinator.privacyOptionsRequired.value)
        private set
    var offer by mutableStateOf(false)
        private set

    // Fullscreen caches
    private var appOpenAd: AppOpenAd? = null
    private var interstitialAd: InterstitialAd? = null
    private var rewardedAd: RewardedAd? = null
    private var rewardedInterstitialAd: RewardedInterstitialAd? = null

    // Placement-scoped NativeAd & Banner caches
    private val nativeCache = mutableStateMapOf<AdPlacementKey, NativeAd>()
    private val bannerPool = mutableStateMapOf<AdPlacementKey, AdView>()
    private val placementStates = mutableStateMapOf<AdPlacementKey, AdLifecycleState>()

    private val pendingKeys = mutableSetOf<String>()
    private val timeoutJobs = mutableMapOf<String, Job>()
    private val expiryJobs = mutableMapOf<String, Job>()
    private val failureCounts = mutableMapOf<String, Int>()
    private val nonRetryableKeys = mutableSetOf<String>()
    private var rewardExpiryJob: Job? = null

    private var activeRewardRequestId: String? = null
    private var pendingWidgetContinuation: (() -> Unit)? = null

    private fun elapsedNow() = SystemClock.elapsedRealtime()

    val isRewardActive: Boolean
        get() = rewardUntilMs > System.currentTimeMillis()

    val rewardRemainingMinutes: Int
        get() = ((rewardUntilMs - System.currentTimeMillis()).coerceAtLeast(0L) / 60_000L).toInt()
            .coerceAtLeast(if (isRewardActive) 1 else 0)

    val canInitializeSdk: Boolean
        get() = !host.isDestroyed && !host.isFinishing

    val canRequestAds: Boolean
        get() = sdkReady && coordinator.consentCanRequestAds.value && isOnline

    val canPreloadAds: Boolean
        get() = canRequestAds && inForeground

    val canRenderInlineAds: Boolean
        get() = sdkReady && coordinator.consentCanRequestAds.value && !isRewardActive && inlineSafe

    val canShowInlineAds: Boolean
        get() = canRenderInlineAds

    val canShowAutomaticFullscreen: Boolean
        get() = sdkReady && coordinator.consentCanRequestAds.value && !isRewardActive &&
            automaticFullscreenSafe && !showingFullscreen && !offer

    val canShowUserInitiatedReward: Boolean
        get() = sdkReady && coordinator.consentCanRequestAds.value && !showingFullscreen

    val canReward: Boolean
        get() = canShowUserInitiatedReward && rewardedAd != null

    fun isWidgetThemeUnlocked(themeName: String): Boolean {
        if (rewardStore.isWidgetThemeUnlocked(themeName)) return true
        return _unlockedWidgetThemes.value.contains(themeName.lowercase())
    }

    fun placementState(placement: AdPlacementKey): AdLifecycleState {
        return placementStates[placement] ?: AdLifecycleState.IDLE
    }

    init {
        host.lifecycle.addObserver(this)
        if (isRewardActive) {
            _rewardedAdState.value = AdLifecycleState.REWARD_ACTIVE
            scheduleRewardExpiry()
        } else if (!isOnline) {
            _rewardedAdState.value = AdLifecycleState.OFFLINE
        }

        // Observe process-level consent, SDK init, and network state reactively
        scope.launch {
            combine(
                coordinator.consentState,
                coordinator.consentCanRequestAds,
                coordinator.sdkInitializedSuccessfully,
                coordinator.privacyOptionsRequired,
                coordinator.networkMonitor.state
            ) { cState, canReq, sdkOk, privReq, netState ->
                CoordinatorSnapshot(cState, canReq, sdkOk, privReq, netState)
            }.collect { snap ->
                privacy = snap.privacyRequired
                val wasOnline = isOnline
                isOnline = snap.networkState.isUsableForAds
                sdkReady = snap.sdkInitialized && snap.canRequestAds

                _sdkState.value = when {
                    !snap.networkState.isUsableForAds -> AdLifecycleState.OFFLINE
                    !snap.canRequestAds -> AdLifecycleState.WAITING_FOR_CONSENT
                    !snap.sdkInitialized -> AdLifecycleState.INITIALIZING
                    else -> AdLifecycleState.READY
                }

                if (!snap.canRequestAds) {
                    clearInventory()
                } else if (snap.sdkInitialized) {
                    if (!wasOnline && snap.networkState.isUsableForAds) {
                        failureCounts.clear()
                    }
                    updateRewardedObservableState()
                    if (inForeground && snap.networkState.isUsableForAds) {
                        preloadByPriority()
                    }
                }
            }
        }
    }

    private data class CoordinatorSnapshot(
        val consentState: ConsentState,
        val canRequestAds: Boolean,
        val sdkInitialized: Boolean,
        val privacyRequired: Boolean,
        val networkState: AdNetworkState
    )

    fun start() {
        if (!canInitializeSdk) return
        coordinator.requestConsentAndInit(host)
    }

    fun retryInitializationAndPreload() {
        failureCounts.clear()
        nonRetryableKeys.clear()
        coordinator.retryAll(host)
        if (canPreloadAds) {
            preloadByPriority()
        }
    }

    fun options() {
        if (showingFullscreen || !privacy) return
        clearInventory()
        coordinator.showPrivacyOptionsForm(host) {
            updateRewardedObservableState()
            if (canPreloadAds) preloadByPriority()
        }
    }

    fun markContentVisible() {
        contentAlreadyVisible = true
    }

    fun suppressNextWarmOpen() {
        suppressNextAppOpen = true
    }

    fun buildDiagnosticReport(): String {
        return AdDiagnostics.buildDiagnosticReport(appContext, coordinator, this)
    }

    private fun updateRewardedObservableState() {
        _rewardedAdState.value = when {
            isRewardActive -> AdLifecycleState.REWARD_ACTIVE
            !isOnline && rewardedAd == null -> AdLifecycleState.OFFLINE
            rewardedAd != null -> AdLifecycleState.READY
            pendingKeys.contains("fs_${AdFormat.REWARDED.name}") -> AdLifecycleState.LOADING
            (failureCounts["fs_${AdFormat.REWARDED.name}"] ?: 0) > 0 -> AdLifecycleState.FAILED
            else -> AdLifecycleState.IDLE
        }
    }

    private fun scheduleRewardExpiry() {
        rewardExpiryJob?.cancel()
        val remaining = (rewardUntilMs - System.currentTimeMillis()).coerceAtLeast(1L)
        rewardExpiryJob = scope.launch {
            delay(remaining)
            rewardUntilMs = 0L
            rewardStore.grantAdFreeReward(0L)
            _rewardedAdState.value = AdLifecycleState.EXPIRED
            updateRewardedObservableState()
            if (inForeground && canRequestAds) {
                preloadByPriority()
            }
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        inForeground = true
        coordinator.onActivityResumed(host)
        isOnline = coordinator.networkMonitor.refresh().isUsableForAds
        bannerPool.values.forEach { it.resume() }

        pendingRewardContinuationRun()

        val awayAt = backgroundedAtMs
        backgroundedAtMs = 0L

        if (awayAt > 0L) {
            failureCounts.clear()
            val shouldSuppress = suppressNextAppOpen
            suppressNextAppOpen = false
            if (!shouldSuppress && canShowAutomaticFullscreen && frequencyManager.canShowAppOpen(awayAt, elapsedNow())) {
                displayFullscreen(AdFormat.APP_OPEN)
            }
        }
        if (canPreloadAds) {
            updateRewardedObservableState()
            preloadByPriority()
        }
    }

    private fun pendingRewardContinuationRun() {
        val cont = pendingWidgetContinuation ?: return
        pendingWidgetContinuation = null
        cont.invoke()
    }

    override fun onPause(owner: LifecycleOwner) {
        inForeground = false
        coordinator.onActivityPaused(host)
        bannerPool.values.forEach { it.pause() }
    }

    override fun onStop(owner: LifecycleOwner) {
        AdDiagnosticStore.persistCurrentSession(appContext)
        backgroundedAtMs = if (canShowAutomaticFullscreen && !host.isChangingConfigurations) {
            elapsedNow()
        } else {
            0L
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        coordinator.onActivityPaused(host)
        rewardExpiryJob?.cancel()
        pendingWidgetContinuation = null
        clearInventory()
    }

    private fun clearInventory() {
        generation++
        timeoutJobs.values.forEach { it.cancel() }
        timeoutJobs.clear()
        expiryJobs.values.forEach { it.cancel() }
        expiryJobs.clear()
        appOpenAd = null
        interstitialAd = null
        rewardedAd = null
        rewardedInterstitialAd = null
        nativeCache.values.forEach { it.destroy() }
        nativeCache.clear()
        bannerPool.values.forEach {
            (it.parent as? ViewGroup)?.removeView(it)
            it.destroy()
        }
        bannerPool.clear()
        placementStates.clear()
        pendingKeys.clear()
        failureCounts.clear()
        updateRewardedObservableState()
    }

    /**
     * Proactively preloads fullscreen, native, and banner inventory in priority order.
     * Permits are held until async load callbacks complete (or timeout).
     */
    fun preloadByPriority(activeScreenHint: String? = null) {
        if (!canPreloadAds) return
        val epoch = generation
        AdDiagnosticStore.recordEvent("WF_ADS_LOAD", "preload_started hint=${activeScreenHint ?: "ALL"}", dedupeKey = "preload_${activeScreenHint ?: "ALL"}")

        // Keep Rewarded ready even during ad-free reward (for WidgetsHub)
        launchPreload {
            if (epoch == generation) loadFullscreen(AdFormat.REWARDED)
        }

        if (isRewardActive) return

        launchPreload { if (epoch == generation) loadFullscreen(AdFormat.APP_OPEN) }
        launchPreload { if (epoch == generation) loadFullscreen(AdFormat.INTERSTITIAL) }

        val orderedPlacements = AdPlacementKey.entries.sortedWith(
            compareBy<AdPlacementKey> { placement ->
                if (activeScreenHint != null && placement.name.startsWith(activeScreenHint)) 1 else placement.priority
            }
        )

        orderedPlacements.forEach { placement ->
            launchPreload {
                if (epoch == generation) {
                    when (placement.format) {
                        AdFormat.ADAPTIVE_BANNER -> preloadBanner(placement)
                        AdFormat.NATIVE_ADVANCED, AdFormat.NATIVE_VIDEO -> requestNative(placement)
                        else -> Unit
                    }
                }
            }
        }

        launchPreload { if (epoch == generation) loadFullscreen(AdFormat.REWARDED_INTERSTITIAL) }
    }

    private fun launchPreload(block: suspend () -> Unit) {
        scope.launch {
            preloadSemaphore.acquire()
            try {
                block()
            } finally {
                // Note: async SDK callbacks release their own request tracking; semaphore bounds burst starts
                preloadSemaphore.release()
            }
        }
    }

    private fun armRequestTimeout(key: String, epoch: Int, onTimeout: () -> Unit) {
        timeoutJobs[key]?.cancel()
        timeoutJobs[key] = scope.launch {
            delay(AdConfig.AD_REQUEST_TIMEOUT_MS)
            if (epoch == generation && pendingKeys.remove(key)) {
                onTimeout()
            }
        }
    }

    internal fun bannerFor(placement: AdPlacementKey, widthDp: Int): AdView? {
        if (!canRenderInlineAds) return null
        val cached = bannerPool[placement]
        if (cached != null) {
            AdDiagnostics.logCacheHit(AdFormat.ADAPTIVE_BANNER, placement.name)
            return cached
        }
        AdDiagnostics.logCacheMiss(AdFormat.ADAPTIVE_BANNER, placement.name)
        preloadBanner(placement, widthDp)
        return bannerPool[placement]
    }

    internal fun preloadBanner(
        placement: AdPlacementKey,
        widthDp: Int = (host.resources.configuration.screenWidthDp - 32).coerceAtLeast(300)
    ) {
        val key = "banner_${placement.name}"
        if (!canPreloadAds || isRewardActive) return
        if (bannerPool.containsKey(placement) || nonRetryableKeys.contains(key)) return
        if ((failureCounts[key] ?: 0) > AdConfig.MAX_RETRY_ATTEMPTS || !pendingKeys.add(key)) return

        val epoch = generation
        val startMs = elapsedNow()
        val attempt = (failureCounts[key] ?: 0) + 1
        placementStates[placement] = AdLifecycleState.LOADING
        AdDiagnosticStore.updatePlacement(placement) {
            it.copy(
                requestAttempted = true,
                state = AdLifecycleState.LOADING.name,
                lastRequestEpochMs = System.currentTimeMillis(),
                retryCount = attempt - 1
            )
        }
        AdDiagnostics.logRequestStart(AdFormat.ADAPTIVE_BANNER, placement.name, attempt)

        val adSize = AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(host, widthDp)
        val adView = AdView(host).apply {
            adUnitId = placement.format.unitId
            setAdSize(adSize)
            setOnPaidEventListener { adValue ->
                AdDiagnostics.logPaidEvent(appContext, placement.name, AdFormat.ADAPTIVE_BANNER, adValue)
            }
        }

        armRequestTimeout(key, epoch) {
            placementStates[placement] = AdLifecycleState.FAILED
            AdDiagnostics.logLoadFailure(AdFormat.ADAPTIVE_BANNER, placement.name, AdFailureDomain.TIMEOUT, -1, "request_timeout", attempt)
            adView.destroy()
        }

        adView.adListener = object : AdListener() {
            override fun onAdLoaded() {
                timeoutJobs.remove(key)?.cancel()
                pendingKeys.remove(key)
                if (epoch != generation || host.isDestroyed || isRewardActive) {
                    adView.destroy()
                    return
                }
                failureCounts.remove(key)
                bannerPool[placement] = adView
                placementStates[placement] = AdLifecycleState.READY
                val dur = elapsedNow() - startMs
                AdDiagnosticStore.updatePlacement(placement) {
                    it.copy(
                        state = AdLifecycleState.READY.name,
                        loadingDurationMs = dur,
                        errorCode = null,
                        errorDomain = null,
                        errorMessage = null
                    )
                }
                AdDiagnostics.logLoadSuccess(AdFormat.ADAPTIVE_BANNER, placement.name, dur, adView.responseInfo)
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                timeoutJobs.remove(key)?.cancel()
                pendingKeys.remove(key)
                adView.destroy()
                if (epoch != generation || host.isDestroyed) return
                val domain = AdDiagnostics.classifyError(error.code)
                placementStates[placement] = AdLifecycleState.FAILED
                AdDiagnosticStore.updatePlacement(placement) {
                    it.copy(
                        state = AdLifecycleState.FAILED.name,
                        loadingDurationMs = elapsedNow() - startMs,
                        errorCode = error.code,
                        errorDomain = domain.name,
                        errorMessage = error.message,
                        retryCount = attempt
                    )
                }
                AdDiagnostics.logLoadFailure(AdFormat.ADAPTIVE_BANNER, placement.name, domain, error.code, error.message, attempt)
                if (AdDiagnostics.isRetryable(domain)) {
                    scheduleRetry(key, epoch) { preloadBanner(placement, widthDp) }
                } else {
                    nonRetryableKeys.add(key)
                }
            }

            override fun onAdImpression() {
                AdDiagnosticStore.updatePlacement(placement) {
                    it.copy(actualDisplay = true, impressionRecorded = true)
                }
                AdDiagnostics.logImpression(appContext, placement.name, AdFormat.ADAPTIVE_BANNER)
            }

            override fun onAdClicked() {
                suppressNextAppOpen = true
            }
        }

        adView.loadAd(AdRequest.Builder().build())
    }

    internal fun nativeFor(placement: AdPlacementKey): NativeAd? {
        if (!canRenderInlineAds) return null
        val cached = nativeCache[placement]
        if (cached != null) {
            AdDiagnostics.logCacheHit(placement.format, placement.name)
            return cached
        }
        AdDiagnostics.logCacheMiss(placement.format, placement.name)
        requestNative(placement)
        return null
    }

    internal fun requestNative(placement: AdPlacementKey) {
        val key = "native_${placement.name}"
        if (!canPreloadAds || isRewardActive) return
        if (nativeCache.containsKey(placement) || nonRetryableKeys.contains(key)) return
        if ((failureCounts[key] ?: 0) > AdConfig.MAX_RETRY_ATTEMPTS || !pendingKeys.add(key)) return

        val epoch = generation
        val startMs = elapsedNow()
        val attempt = (failureCounts[key] ?: 0) + 1
        placementStates[placement] = AdLifecycleState.LOADING
        AdDiagnosticStore.updatePlacement(placement) {
            it.copy(
                requestAttempted = true,
                state = AdLifecycleState.LOADING.name,
                lastRequestEpochMs = System.currentTimeMillis(),
                retryCount = attempt - 1
            )
        }
        AdDiagnostics.logRequestStart(placement.format, placement.name, attempt)

        armRequestTimeout(key, epoch) {
            placementStates[placement] = AdLifecycleState.FAILED
            AdDiagnostics.logLoadFailure(placement.format, placement.name, AdFailureDomain.TIMEOUT, -1, "request_timeout", attempt)
        }

        AdLoader.Builder(host, placement.format.unitId)
            .forNativeAd { nativeAd ->
                timeoutJobs.remove(key)?.cancel()
                pendingKeys.remove(key)
                if (epoch != generation || host.isDestroyed || isRewardActive) {
                    nativeAd.destroy()
                    return@forNativeAd
                }
                failureCounts.remove(key)
                placementStates[placement] = AdLifecycleState.READY
                val dur = elapsedNow() - startMs
                AdDiagnosticStore.updatePlacement(placement) {
                    it.copy(
                        state = AdLifecycleState.READY.name,
                        loadingDurationMs = dur,
                        errorCode = null,
                        errorDomain = null,
                        errorMessage = null
                    )
                }
                AdDiagnostics.logLoadSuccess(placement.format, placement.name, dur, nativeAd.responseInfo)

                nativeAd.setOnPaidEventListener(OnPaidEventListener { adValue ->
                    AdDiagnostics.logPaidEvent(appContext, placement.name, placement.format, adValue)
                })

                nativeCache.put(placement, nativeAd)?.destroy()
                expiryJobs[key]?.cancel()
                expiryJobs[key] = scope.launch {
                    delay(AdConfig.DEFAULT_AD_EXPIRY_MS)
                    if (nativeCache[placement] === nativeAd) {
                        AdDiagnostics.logInventoryExpired(placement.format, placement.name)
                        placementStates[placement] = AdLifecycleState.EXPIRED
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
                    timeoutJobs.remove(key)?.cancel()
                    pendingKeys.remove(key)
                    if (epoch != generation || host.isDestroyed) return
                    val domain = AdDiagnostics.classifyError(error.code)
                    placementStates[placement] = AdLifecycleState.FAILED
                    AdDiagnosticStore.updatePlacement(placement) {
                        it.copy(
                            state = AdLifecycleState.FAILED.name,
                            loadingDurationMs = elapsedNow() - startMs,
                            errorCode = error.code,
                            errorDomain = domain.name,
                            errorMessage = error.message,
                            retryCount = attempt
                        )
                    }
                    AdDiagnostics.logLoadFailure(placement.format, placement.name, domain, error.code, error.message, attempt)
                    if (AdDiagnostics.isRetryable(domain)) {
                        scheduleRetry(key, epoch) { requestNative(placement) }
                    } else {
                        nonRetryableKeys.add(key)
                    }
                }

                override fun onAdImpression() {
                    AdDiagnosticStore.updatePlacement(placement) {
                        it.copy(actualDisplay = true, impressionRecorded = true)
                    }
                    AdDiagnostics.logImpression(appContext, placement.name, placement.format)
                }

                override fun onAdClicked() {
                    suppressNextAppOpen = true
                }
            })
            .build()
            .loadAd(AdRequest.Builder().build())
    }

    fun retryRewardedAd() {
        val key = "fs_${AdFormat.REWARDED.name}"
        failureCounts.remove(key)
        nonRetryableKeys.remove(key)
        isOnline = coordinator.networkMonitor.refresh().isUsableForAds
        if (!coordinator.consentCanRequestAds.value || !coordinator.sdkInitializedSuccessfully.value) {
            coordinator.retryAll(host)
            return
        }
        loadFullscreen(AdFormat.REWARDED)
    }

    private fun loadFullscreen(format: AdFormat) {
        val key = "fs_${format.name}"
        if (!canPreloadAds) return
        if (isRewardActive && format != AdFormat.REWARDED) return

        val alreadyLoaded = when (format) {
            AdFormat.APP_OPEN -> appOpenAd != null
            AdFormat.INTERSTITIAL -> interstitialAd != null
            AdFormat.REWARDED -> rewardedAd != null
            AdFormat.REWARDED_INTERSTITIAL -> rewardedInterstitialAd != null
            else -> true
        }
        if (alreadyLoaded || nonRetryableKeys.contains(key)) return
        if ((failureCounts[key] ?: 0) > AdConfig.MAX_RETRY_ATTEMPTS || !pendingKeys.add(key)) return

        val epoch = generation
        val startMs = elapsedNow()
        val attempt = (failureCounts[key] ?: 0) + 1
        if (format == AdFormat.REWARDED && !isRewardActive) {
            _rewardedAdState.value = AdLifecycleState.LOADING
        }
        AdDiagnostics.logRequestStart(format, format.name, attempt)
        val request = AdRequest.Builder().build()

        armRequestTimeout(key, epoch) {
            AdDiagnostics.logLoadFailure(format, format.name, AdFailureDomain.TIMEOUT, -1, "request_timeout", attempt)
            if (format == AdFormat.REWARDED && !isRewardActive) {
                _rewardedAdState.value = AdLifecycleState.FAILED
            }
        }

        fun onLoaded(ad: Any) {
            timeoutJobs.remove(key)?.cancel()
            pendingKeys.remove(key)
            if (epoch != generation || host.isDestroyed || (isRewardActive && format != AdFormat.REWARDED)) {
                return
            }
            failureCounts.remove(key)

            when (ad) {
                is AppOpenAd -> {
                    appOpenAd = ad
                    AdDiagnostics.logLoadSuccess(format, format.name, elapsedNow() - startMs, ad.responseInfo)
                    ad.setOnPaidEventListener { AdDiagnostics.logPaidEvent(appContext, "app_open", format, it) }
                    if (!coldStartAttempted && !contentAlreadyVisible && canShowAutomaticFullscreen) {
                        coldStartAttempted = true
                        displayFullscreen(AdFormat.APP_OPEN)
                    }
                }
                is InterstitialAd -> {
                    interstitialAd = ad
                    AdDiagnostics.logLoadSuccess(format, format.name, elapsedNow() - startMs, ad.responseInfo)
                    ad.setOnPaidEventListener { AdDiagnostics.logPaidEvent(appContext, "interstitial_nav", format, it) }
                }
                is RewardedAd -> {
                    rewardedAd = ad
                    AdDiagnostics.logLoadSuccess(format, format.name, elapsedNow() - startMs, ad.responseInfo)
                    ad.setOnPaidEventListener { AdDiagnostics.logPaidEvent(appContext, "rewarded_ad", format, it) }
                    updateRewardedObservableState()
                }
                is RewardedInterstitialAd -> {
                    rewardedInterstitialAd = ad
                    AdDiagnostics.logLoadSuccess(format, format.name, elapsedNow() - startMs, ad.responseInfo)
                    ad.setOnPaidEventListener { AdDiagnostics.logPaidEvent(appContext, "rewarded_interstitial", format, it) }
                }
            }

            val expiryMs = if (format == AdFormat.APP_OPEN) AdConfig.APP_OPEN_EXPIRY_MS else AdConfig.DEFAULT_AD_EXPIRY_MS
            expiryJobs[key]?.cancel()
            expiryJobs[key] = scope.launch {
                delay(expiryMs)
                AdDiagnostics.logInventoryExpired(format, format.name)
                when (format) {
                    AdFormat.APP_OPEN -> if (appOpenAd === ad) { appOpenAd = null; loadFullscreen(format) }
                    AdFormat.INTERSTITIAL -> if (interstitialAd === ad) { interstitialAd = null; loadFullscreen(format) }
                    AdFormat.REWARDED -> if (rewardedAd === ad) {
                        rewardedAd = null
                        updateRewardedObservableState()
                        loadFullscreen(format)
                    }
                    AdFormat.REWARDED_INTERSTITIAL -> if (rewardedInterstitialAd === ad) {
                        rewardedInterstitialAd = null
                        loadFullscreen(format)
                    }
                    else -> Unit
                }
            }
        }

        fun onFailed(error: LoadAdError) {
            timeoutJobs.remove(key)?.cancel()
            pendingKeys.remove(key)
            if (epoch != generation || host.isDestroyed) return
            val domain = AdDiagnostics.classifyError(error.code)
            AdDiagnostics.logLoadFailure(format, format.name, domain, error.code, error.message, attempt)
            if (format == AdFormat.REWARDED && !isRewardActive) {
                _rewardedAdState.value = AdLifecycleState.FAILED
            }
            if (AdDiagnostics.isRetryable(domain)) {
                scheduleRetry(key, epoch) { loadFullscreen(format) }
            } else {
                nonRetryableKeys.add(key)
            }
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
                if (epoch == generation && inForeground && canRequestAds) {
                    block()
                }
            }
        }
    }

    fun onNavigationTransition(eligibleBreak: Boolean = true, destinationHint: String? = null) {
        val now = elapsedNow()
        val counted = frequencyManager.recordMeaningfulTransition(now)
        val eligible = counted && eligibleBreak && frequencyManager.isInterstitialEligible(now)
        AdDiagnostics.logNavigation(
            count = frequencyManager.currentTransitionCount,
            threshold = AdConfig.NAVIGATION_THRESHOLD,
            eligible = eligible,
            remainingCooldownMs = frequencyManager.remainingInterstitialCooldownMs(now)
        )
        if (eligible && canShowAutomaticFullscreen) {
            displayFullscreen(AdFormat.INTERSTITIAL)
        } else if (destinationHint != null) {
            preloadByPriority(destinationHint)
        }
    }

    fun onDashboardCustomizationCompleted() {
        if (!bonusOfferedThisSession &&
            canShowAutomaticFullscreen &&
            rewardedInterstitialAd != null &&
            frequencyManager.canShowRewardedInterstitial(elapsedNow())
        ) {
            bonusOfferedThisSession = true
            offer = true
        }
    }

    fun dismissBonusOffer() {
        offer = false
    }

    fun watchBonusOffer() {
        offer = false
        requestRewardedAd(RewardPurpose.AD_FREE_30_MINUTES, useRewardedInterstitial = true)
    }

    fun requestRewardedAd(
        purpose: RewardPurpose,
        widgetTheme: String? = null,
        useRewardedInterstitial: Boolean = false,
        onCompleted: (Boolean) -> Unit = {}
    ) {
        if (!canShowUserInitiatedReward) {
            AdDiagnostics.logRewardSuppressed(purpose, "sdk_not_ready_or_fullscreen_active")
            onCompleted(false)
            return
        }
        val format = if (useRewardedInterstitial) AdFormat.REWARDED_INTERSTITIAL else AdFormat.REWARDED
        val requestId = UUID.randomUUID().toString()
        activeRewardRequestId = requestId
        displayFullscreen(
            format = format,
            rewardPurpose = purpose,
            rewardRequestId = requestId,
            widgetTheme = widgetTheme,
            onRewardFlowFinished = onCompleted
        )
    }

    private fun displayFullscreen(
        format: AdFormat,
        rewardPurpose: RewardPurpose = RewardPurpose.AD_FREE_30_MINUTES,
        rewardRequestId: String? = null,
        widgetTheme: String? = null,
        onRewardFlowFinished: (Boolean) -> Unit = {}
    ) {
        val isUserReward = format == AdFormat.REWARDED || (format == AdFormat.REWARDED_INTERSTITIAL && rewardRequestId != null)
        val allowed = if (isUserReward) canShowUserInitiatedReward else canShowAutomaticFullscreen

        if (!inForeground || !allowed || host.isFinishing || host.isDestroyed || !coordinator.consentCanRequestAds.value) {
            AdDiagnostics.logSuppressed(format, format.name, "eligibility_or_lifecycle_blocked")
            if (isUserReward) onRewardFlowFinished(false)
            return
        }

        val now = elapsedNow()
        if (!isUserReward && format == AdFormat.INTERSTITIAL && !frequencyManager.isInterstitialEligible(now)) {
            AdDiagnostics.logSuppressed(format, format.name, "cooldown_or_threshold")
            return
        }

        val ad: Any? = when (format) {
            AdFormat.APP_OPEN -> appOpenAd?.also { appOpenAd = null }
            AdFormat.INTERSTITIAL -> interstitialAd?.also { interstitialAd = null }
            AdFormat.REWARDED -> rewardedAd?.also { rewardedAd = null }
            AdFormat.REWARDED_INTERSTITIAL -> rewardedInterstitialAd?.also { rewardedInterstitialAd = null }
            else -> null
        }

        if (ad == null) {
            AdDiagnostics.logSuppressed(format, format.name, "not_loaded")
            loadFullscreen(format)
            if (isUserReward) onRewardFlowFinished(false)
            return
        }

        expiryJobs.remove("fs_${format.name}")?.cancel()
        showingFullscreen = true
        if (format == AdFormat.REWARDED) {
            _rewardedAdState.value = AdLifecycleState.SHOWING
        }
        AdDiagnostics.logDisplayAttempt(format, format.name)

        var rewardEarned = false

        fun grantRewardOnce() {
            if (rewardEarned) return
            if (rewardRequestId != null && activeRewardRequestId != rewardRequestId) return
            rewardEarned = true
            AdDiagnostics.logRewardEarned(rewardPurpose, rewardRequestId ?: "direct")
            when (rewardPurpose) {
                RewardPurpose.AD_FREE_30_MINUTES -> {
                    rewardUntilMs = rewardStore.grantAdFreeReward()
                    _rewardedAdState.value = AdLifecycleState.REWARD_ACTIVE
                    scheduleRewardExpiry()
                }
                RewardPurpose.PREMIUM_WIDGET_APPEARANCE -> {
                    if (!widgetTheme.isNullOrBlank()) {
                        _unlockedWidgetThemes.value = rewardStore.unlockWidgetTheme(widgetTheme)
                    }
                }
            }
        }

        fun finishFullscreen(wasFailure: Boolean) {
            showingFullscreen = false
            activeRewardRequestId = null
            updateRewardedObservableState()
            if (inForeground && canRequestAds) {
                preloadByPriority()
            }
            if (isUserReward) {
                val earned = !wasFailure && rewardEarned
                if (inForeground) {
                    onRewardFlowFinished(earned)
                } else {
                    pendingWidgetContinuation = { onRewardFlowFinished(earned) }
                }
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
                AdDiagnostics.logActualDisplay(format, format.name)
                AdDiagnostics.logImpression(appContext, format.name.lowercase(), format)
            }

            override fun onAdClicked() {
                suppressNextAppOpen = true
            }

            override fun onAdDismissedFullScreenContent() {
                AdDiagnostics.logDismissal(format, format.name)
                finishFullscreen(wasFailure = false)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                val domain = AdDiagnostics.classifyError(error.code)
                AdDiagnostics.logDisplayFailure(format, domain, error.code, error.message)
                finishFullscreen(wasFailure = true)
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
                else -> finishFullscreen(wasFailure = true)
            }
        } catch (e: RuntimeException) {
            AdDiagnostics.logDisplayFailure(format, AdFailureDomain.INVALID_ACTIVITY, -1, e.message ?: "runtime_error")
            finishFullscreen(wasFailure = true)
        }
    }
}
