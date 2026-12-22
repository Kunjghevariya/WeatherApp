package com.example.ads

/**
 * Centralized Google AdMob configuration.
 * Uses OFFICIAL GOOGLE TEST IDS ONLY for this build.
 * Replace with production IDs only in a verified release configuration.
 */
object AdConfig {
    const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"

    // Enable sanitized Logcat diagnostics & independent QA diagnostics UI in this test-ID APK.
    // Set QA_DIAGNOSTICS_ENABLED to false in future real-ad production builds.
    const val ENABLE_DIAGNOSTIC_LOGS = true
    val ENABLE_DIAGNOSTIC_TOOLS: Boolean
        get() = com.example.BuildConfig.QA_DIAGNOSTICS_ENABLED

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
    const val GLOBAL_FULLSCREEN_COOLDOWN_MS = 30_000L
    const val INTERSTITIAL_COOLDOWN_MS = 45_000L
    const val NAVIGATION_THRESHOLD = 3
    const val NAVIGATION_DEBOUNCE_MS = 350L
    const val REWARD_DURATION_MS = 1_800_000L // 30 minutes

    // Consent, SDK Init & Inventory Policy
    const val SDK_INIT_TIMEOUT_MS = 15_000L
    const val AD_REQUEST_TIMEOUT_MS = 20_000L
    const val CONSENT_MAX_RETRIES = 4
    const val CONSENT_RETRY_BASE_MS = 4_000L
    const val APP_OPEN_EXPIRY_MS = 13_800_000L // 3h 50m (< 4h limit)
    const val DEFAULT_AD_EXPIRY_MS = 3_300_000L // 55m
    const val MAX_RETRY_ATTEMPTS = 3
    const val BASE_RETRY_DELAY_MS = 4_000L
    const val MAX_CONCURRENT_PRELOADS = 3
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

enum class AdPlacementKey(val format: AdFormat, val priority: Int) {
    // Priority 1–2
    TODAY_PRIMARY_NATIVE(AdFormat.NATIVE_ADVANCED, 2),
    TIMELINE_BANNER(AdFormat.ADAPTIVE_BANNER, 2),
    YOU_BANNER(AdFormat.ADAPTIVE_BANNER, 2),

    // Priority 3
    PLAN_VIDEO(AdFormat.NATIVE_VIDEO, 3),
    TIMELINE_NATIVE(AdFormat.NATIVE_ADVANCED, 3),
    TODAY_MID_BANNER(AdFormat.ADAPTIVE_BANNER, 3),
    WIDGETS_NATIVE(AdFormat.NATIVE_ADVANCED, 3),

    // Priority 4
    TODAY_LOWER_VIDEO(AdFormat.NATIVE_VIDEO, 4),
    PLAN_BANNER(AdFormat.ADAPTIVE_BANNER, 4),
    PLACES_BANNER(AdFormat.ADAPTIVE_BANNER, 4)
}

enum class ConsentState {
    NOT_STARTED,
    UPDATING,
    FORM_REQUIRED,
    FORM_SHOWING,
    ELIGIBLE,
    NOT_ELIGIBLE,
    TRANSIENT_ERROR,
    WAITING_FOR_NETWORK,
    RETRY_SCHEDULED
}

enum class AdLifecycleState {
    IDLE,
    WAITING_FOR_CONSENT,
    INITIALIZING,
    LOADING,
    READY,
    SHOWING,
    FAILED,
    COOLDOWN,
    OFFLINE,
    REWARD_ACTIVE,
    EXPIRED
}

enum class RewardPurpose {
    AD_FREE_30_MINUTES,
    PREMIUM_WIDGET_APPEARANCE
}

enum class AdFailureDomain {
    NO_FILL,
    NETWORK,
    INVALID_REQUEST,
    CONFIG_ERROR,
    SDK_INIT,
    CONSENT_UNAVAILABLE,
    TIMEOUT,
    INVALID_ACTIVITY,
    EXPIRED,
    INTERNAL_ERROR,
    UNKNOWN
}
