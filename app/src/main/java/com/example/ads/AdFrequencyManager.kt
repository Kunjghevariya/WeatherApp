package com.example.ads

/**
 * Pure-Kotlin frequency, cooldown, and debounce coordinator for fullscreen ads.
 * Separates automatic fullscreen cooldowns from user-initiated rewarded ads.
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

    fun remainingInterstitialCooldownMs(nowMs: Long): Long {
        val interRem = (interstitialCooldownMs - (nowMs - lastInterstitialAtMs)).coerceAtLeast(0L)
        val globalRem = (globalFullscreenCooldownMs - (nowMs - lastAnyFullscreenAtMs)).coerceAtLeast(0L)
        return maxOf(interRem, globalRem)
    }

    fun remainingGlobalCooldownMs(nowMs: Long): Long {
        return (globalFullscreenCooldownMs - (nowMs - lastAnyFullscreenAtMs)).coerceAtLeast(0L)
    }

    fun isInterstitialEligible(nowMs: Long): Boolean {
        return transitionCount >= navigationThreshold &&
            remainingInterstitialCooldownMs(nowMs) == 0L
    }

    fun canShowAppOpen(backgroundedAtMs: Long, nowMs: Long): Boolean {
        if (backgroundedAtMs <= 0L) return false
        return (nowMs - backgroundedAtMs >= warmReturnThresholdMs) &&
            remainingGlobalCooldownMs(nowMs) == 0L
    }

    fun canShowRewardedInterstitial(nowMs: Long): Boolean {
        return remainingGlobalCooldownMs(nowMs) == 0L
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
