package com.example.ads

/**
 * Pure-Kotlin frequency, cooldown, and debounce coordinator for fullscreen ads.
 * Independently unit-testable without Android dependencies.
 */
class AdFrequencyManager(
    private val navigationThreshold: Int = AdConfig.NAVIGATION_THRESHOLD,
    private val navigationDebounceMs: Long = AdConfig.NAVIGATION_DEBOUNCE_MS,
    private val interstitialCooldownMs: Long = AdConfig.INTERSTITIAL_COOLDOWN_MS,
    private val globalFullscreenCooldownMs: Long = AdConfig.GLOBAL_FULLSCREEN_COOLDOWN_MS,
    private val warmReturnThresholdMs: Long = AdConfig.WARM_RETURN_THRESHOLD_MS
) {
    private var transitionCount = 0
    private var lastTransitionAtMs = -navigationDebounceMs
    private var lastInterstitialAtMs = -interstitialCooldownMs
    private var lastAnyFullscreenAtMs = -globalFullscreenCooldownMs

    val currentTransitionCount: Int get() = transitionCount

    fun recordMeaningfulTransition(nowMs: Long): Boolean {
        if (nowMs - lastTransitionAtMs < navigationDebounceMs) {
            return false
        }
        lastTransitionAtMs = nowMs
        transitionCount = (transitionCount + 1).coerceAtMost(navigationThreshold + 10)
        return true
    }

    fun isInterstitialEligible(nowMs: Long): Boolean {
        return transitionCount >= navigationThreshold &&
            (nowMs - lastInterstitialAtMs >= interstitialCooldownMs) &&
            (nowMs - lastAnyFullscreenAtMs >= globalFullscreenCooldownMs)
    }

    fun canShowAppOpen(backgroundedAtMs: Long, nowMs: Long): Boolean {
        if (backgroundedAtMs <= 0L) return false
        return (nowMs - backgroundedAtMs >= warmReturnThresholdMs) &&
            (nowMs - lastAnyFullscreenAtMs >= globalFullscreenCooldownMs)
    }

    fun canShowRewardedInterstitial(nowMs: Long): Boolean {
        return nowMs - lastAnyFullscreenAtMs >= globalFullscreenCooldownMs
    }

    fun recordFullscreenShown(isInterstitial: Boolean, nowMs: Long) {
        lastAnyFullscreenAtMs = nowMs
        if (isInterstitial) {
            lastInterstitialAtMs = nowMs
            transitionCount = 0
        }
    }

    fun resetTransitions() {
        transitionCount = 0
    }
}
