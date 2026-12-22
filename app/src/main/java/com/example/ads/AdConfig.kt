package com.example.ads

/**
 * Centralized Google AdMob configuration.
 * Uses OFFICIAL GOOGLE TEST IDS ONLY for this build.
 * Replace with production IDs only in a verified release configuration.
 */
object AdConfig {
    const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"

    object Units {
        const val APP_OPEN = "ca-app-pub-3940256099942544/9257395921"
        const val ADAPTIVE_BANNER = "ca-app-pub-3940256099942544/9214589741"
        const val INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
        const val REWARDED = "ca-app-pub-3940256099942544/5224354917"
        const val REWARDED_INTERSTITIAL = "ca-app-pub-3940256099942544/5354046379"
        const val NATIVE_ADVANCED = "ca-app-pub-3940256099942544/2247696110"
        const val NATIVE_VIDEO = "ca-app-pub-3940256099942544/1044960115"
    }

    // Scheduling & Cooldown Policy
    const val WARM_RETURN_THRESHOLD_MS = 30_000L
    const val GLOBAL_FULLSCREEN_COOLDOWN_MS = 60_000L
    const val INTERSTITIAL_COOLDOWN_MS = 90_000L
    const val NAVIGATION_THRESHOLD = 3
    const val NAVIGATION_DEBOUNCE_MS = 500L
    const val REWARD_DURATION_MS = 1_800_000L // 30 minutes

    // Inventory & Retry Policy
    const val APP_OPEN_EXPIRY_MS = 13_800_000L // 3h 50m (< 4h limit)
    const val DEFAULT_AD_EXPIRY_MS = 3_300_000L // 55m
    const val MAX_RETRY_ATTEMPTS = 3
    const val BASE_RETRY_DELAY_MS = 5_000L
}

enum class AdFormat(val unitId: String) {
    APP_OPEN(AdConfig.Units.APP_OPEN),
    ADAPTIVE_BANNER(AdConfig.Units.ADAPTIVE_BANNER),
    INTERSTITIAL(AdConfig.Units.INTERSTITIAL),
    REWARDED(AdConfig.Units.REWARDED),
    REWARDED_INTERSTITIAL(AdConfig.Units.REWARDED_INTERSTITIAL),
    NATIVE_ADVANCED(AdConfig.Units.NATIVE_ADVANCED),
    NATIVE_VIDEO(AdConfig.Units.NATIVE_VIDEO)
}

enum class AdPlacementKey(val format: AdFormat) {
    TODAY_PRIMARY_NATIVE(AdFormat.NATIVE_ADVANCED),
    TODAY_MID_BANNER(AdFormat.ADAPTIVE_BANNER),
    TODAY_LOWER_VIDEO(AdFormat.NATIVE_VIDEO),
    TIMELINE_BANNER(AdFormat.ADAPTIVE_BANNER),
    TIMELINE_NATIVE(AdFormat.NATIVE_ADVANCED),
    PLAN_VIDEO(AdFormat.NATIVE_VIDEO),
    PLAN_BANNER(AdFormat.ADAPTIVE_BANNER),
    PLACES_BANNER(AdFormat.ADAPTIVE_BANNER),
    YOU_BANNER(AdFormat.ADAPTIVE_BANNER),
    WIDGETS_NATIVE(AdFormat.NATIVE_ADVANCED)
}
