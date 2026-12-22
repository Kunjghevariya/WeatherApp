package com.example.ads

import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.lifecycle.*
import com.google.android.gms.ads.*
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.*
import com.google.android.gms.ads.rewarded.*
import com.google.android.gms.ads.rewardedinterstitial.*
import com.google.android.gms.ads.nativead.*
import com.google.android.ump.*
import kotlinx.coroutines.*

val LocalAds = staticCompositionLocalOf<WeatherAds?> { null }

internal class BreakPolicy {
    private var changes = 0
    private var last = -120_000L
    fun changed() { changes = (changes + 1).coerceAtMost(4) }
    fun due(now: Long) = changes >= 4 && now - last >= 120_000L
    fun shown(now: Long) { last = now; changes = 0 }
}

internal enum class Format(val unit: String) {
    OPEN("9257395921"), BREAK("1033173712"), REWARD("5224354917"),
    BONUS("5354046379"), NATIVE("2247696110"), VIDEO("1044960115"), BANNER("9214589741");
    val id get() = "ca-app-pub-3940256099942544/" + unit
}

class WeatherAds(private val host: ComponentActivity) : DefaultLifecycleObserver {
    private val scope = host.lifecycleScope
    private val consent = UserMessagingPlatform.getConsentInformation(host)
    private val prefs = host.getSharedPreferences("weather_ad_breaks", 0)
    private val policy = BreakPolicy()
    private var until by mutableLongStateOf(prefs.getLong("until", 0))
    private var ready by mutableStateOf(false)
    private var showing by mutableStateOf(false)
    private var generation = 0
    private var started = false
    private var initialized = false
    private var foreground = false
    private var stopped = 0L
    private var lastFull by mutableLongStateOf(-120_000L)
    private var rewardCooling by mutableStateOf(false)
    private var offered = false
    var safe by mutableStateOf(false)
    var privacy by mutableStateOf(false)
        private set
    var offer by mutableStateOf(false)
        private set
    private val cache = mutableStateMapOf<Format, Any>()
    private val pending = mutableSetOf<Format>()
    private val expiry = mutableMapOf<Format, Job>()
    private val failures = mutableMapOf<Format, Int>()
    private fun now() = SystemClock.elapsedRealtime()
    private val enabled get() = ready && until <= System.currentTimeMillis()
    private val available get() = enabled && safe && !showing && !offer
    val canReward get() = available && cache.containsKey(Format.REWARD) && !rewardCooling
    internal fun inline(f: Format): Any? = if (available) cache[f] else null

    init {
        host.lifecycle.addObserver(this)
        if (until > System.currentTimeMillis()) resumeAfterReward()
    }
    private fun resumeAfterReward() {
        scope.launch {
            delay((until - System.currentTimeMillis()).coerceAtLeast(1L))
            until = 0
            preload()
        }
    }

    fun start() {
        if (started) return
        started = true
        consent.requestConsentInfoUpdate(host, ConsentRequestParameters.Builder().build(), {
            if (!host.isDestroyed && !host.isFinishing)
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(host) { refreshConsent() }
        }, { refreshConsent() })
    }

    fun options() {
        if (showing || !privacy) return
        clear()
        UserMessagingPlatform.showPrivacyOptionsForm(host) { refreshConsent() }
    }

    private fun refreshConsent() {
        if (host.isDestroyed || host.isFinishing) return
        privacy = consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (!consent.canRequestAds()) return
        if (initialized) { ready = true; preload(); return }
        scope.launch {
            val result = CompletableDeferred<Unit>()
            withContext(Dispatchers.IO) {
                MobileAds.initialize(host.applicationContext) { result.complete(Unit) }
            }
            result.await()
            if (consent.canRequestAds()) { initialized = true; ready = true; preload() }
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        foreground = true
        (cache[Format.BANNER] as? AdView)?.resume()
        val away = stopped
        stopped = 0
        if (away > 0) failures.clear()
        if (away > 0 && now() - away >= 60_000 && now() - lastFull >= 120_000)
            display(Format.OPEN)
        preload()
    }
    override fun onPause(owner: LifecycleOwner) { foreground = false; (cache[Format.BANNER] as? AdView)?.pause() }
    override fun onStop(owner: LifecycleOwner) {
        stopped = if (available && !host.isChangingConfigurations) now() else 0
    }
    override fun onDestroy(owner: LifecycleOwner) = clear()

    private fun dispose(ad: Any?) {
        when (ad) {
            is NativeAd -> ad.destroy()
            is AdView -> ad.destroy()
        }
    }
    private fun clear() {
        generation++
        ready = false
        expiry.values.forEach { it.cancel() }
        expiry.clear()
        cache.values.forEach(::dispose)
        cache.clear()
        pending.clear()
        failures.clear()
    }
    private fun preload() {
        if (!foreground || !enabled) return
        val epoch = generation
        Format.entries.forEachIndexed { index, f ->
            scope.launch {
                delay(index * 350L)
                if (epoch == generation) load(f)
            }
        }
    }
    private fun load(f: Format) {
        if (!foreground || !enabled || !consent.canRequestAds() || cache.containsKey(f) || (failures[f] ?: 0) >= 4 || !pending.add(f)) return
        val epoch = generation
        val request = AdRequest.Builder().build()
        fun done(ad: Any?) {
            if (epoch != generation || host.isDestroyed) { dispose(ad); return }
            pending.remove(f)
            if (ad == null) {
                val n = (failures[f] ?: 0) + 1
                failures[f] = n
                if (n <= 3) scope.launch {
                    delay(5000L * n * n)
                    if (epoch == generation) load(f)
                }
                return
            }
            failures.remove(f)
            cache[f] = ad
            expiry[f] = scope.launch {
                delay(if (f == Format.OPEN) 13_800_000L else 3_300_000L)
                if (cache[f] === ad) { dispose(cache.remove(f)); load(f) }
            }
        }
        when (f) {
            Format.OPEN -> AppOpenAd.load(host, f.id, request, object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) = done(ad)
                override fun onAdFailedToLoad(error: LoadAdError) = done(null)
            })
            Format.BREAK -> InterstitialAd.load(host, f.id, request, object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) = done(ad)
                override fun onAdFailedToLoad(error: LoadAdError) = done(null)
            })
            Format.REWARD -> RewardedAd.load(host, f.id, request, object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) = done(ad)
                override fun onAdFailedToLoad(error: LoadAdError) = done(null)
            })
            Format.BONUS -> RewardedInterstitialAd.load(host, f.id, request, object : RewardedInterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedInterstitialAd) = done(ad)
                override fun onAdFailedToLoad(error: LoadAdError) = done(null)
            })
            Format.NATIVE, Format.VIDEO -> AdLoader.Builder(host, f.id)
                .forNativeAd { done(it) }
                .withNativeAdOptions(NativeAdOptions.Builder().setVideoOptions(VideoOptions.Builder().setStartMuted(true).build()).build())
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) = done(null)
                }).build().loadAd(request)
            Format.BANNER -> {
                val banner = AdView(host)
                banner.adUnitId = f.id
                val width = (host.resources.configuration.screenWidthDp - 48).coerceAtLeast(1)
                banner.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(host, width))
                banner.adListener = object : AdListener() {
                    override fun onAdLoaded() { banner.adListener = object : AdListener() {}; done(banner) }
                    override fun onAdFailedToLoad(error: LoadAdError) { banner.destroy(); done(null) }
                }
                banner.loadAd(request)
            }
        }
    }

    fun changed() = policy.changed()
    fun finishPlanning() {
        if (policy.due(now())) display(Format.BREAK)
    }
    fun widgetDone() {
        if (!offered && available && now() - lastFull >= 120_000 && cache.containsKey(Format.BONUS)) {
            offered = true
            offer = true
        }
    }
    fun dismiss() { offer = false }
    fun watch() {
        val format = if (offer) Format.BONUS else Format.REWARD
        offer = false
        if (now() - lastFull >= 30_000) display(format)
    }
    private fun display(f: Format) {
        if (!available || !foreground || host.isFinishing || host.isDestroyed || !consent.canRequestAds()) return
        val ad = cache.remove(f) ?: return
        expiry.remove(f)?.cancel()
        showing = true
        var granted = false
        fun grant() {
            if (granted) return
            granted = true
            until = System.currentTimeMillis() + 1_800_000L
            prefs.edit().putLong("until", until).apply()
            resumeAfterReward()
        }
        fun finish() { showing = false; preload() }
        val callback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                lastFull = now()
                policy.shown(lastFull)
                rewardCooling = true
                scope.launch { delay(30_000); rewardCooling = false }
            }
            override fun onAdDismissedFullScreenContent() = finish()
            override fun onAdFailedToShowFullScreenContent(error: AdError) = finish()
        }
        try {
            when (ad) {
                is AppOpenAd -> { ad.fullScreenContentCallback = callback; ad.show(host) }
                is InterstitialAd -> { ad.fullScreenContentCallback = callback; ad.show(host) }
                is RewardedAd -> { ad.fullScreenContentCallback = callback; ad.show(host) { grant() } }
                is RewardedInterstitialAd -> { ad.fullScreenContentCallback = callback; ad.show(host) { grant() } }
                else -> finish()
            }
        } catch (_: RuntimeException) { finish() }
    }
}
