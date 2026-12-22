package com.example.ads

import com.example.BuildConfig

/**
 * Centralized Google AdMob configuration with compile-time separation
 * between Debug/Diagnostic test inventory and Standard Release production inventory.
 */
object AdConfig {
    val isProductionMode: Boolean
        get() = BuildConfig.USE_PRODUCTION_ADMOB

    val ENABLE_DIAGNOSTIC_LOGS: Boolean
        get() = BuildConfig.DEBUG || BuildConfig.QA_DIAGNOSTICS_ENABLED

    val ENABLE_DIAGNOSTIC_TOOLS: Boolean
        get() = BuildConfig.QA_DIAGNOSTICS_ENABLED

    object Test {
        const val APP_ID = "ca-app-pub-3940256099942544~3347511713"
        const val APP_OPEN = "ca-app-pub-3940256099942544/9257395921"
        const val ADAPTIVE_BANNER = "ca-app-pub-3940256099942544/9214589741"
        const val INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
        const val REWARDED = "ca-app-pub-3940256099942544/5224354917"
        const val REWARDED_INTERSTITIAL = "ca-app-pub-3940256099942544/5354046379"
        const val NATIVE_ADVANCED = "ca-app-pub-3940256099942544/2247696110"
        const val NATIVE_VIDEO = "ca-app-pub-3940256099942544/1044960115"
    }

    object Production {
        const val PUBLISHER_ID = "pub-7787849898368360"
        const val APP_ID = "ca-app-pub-7787849898368360~6231497587"

        // Fullscreen units
        const val APP_OPEN = "ca-app-pub-7787849898368360/5153511798"
        const val INTERSTITIAL = "ca-app-pub-7787849898368360/7723834817"
        const val REWARDED = "ca-app-pub-7787849898368360/9816334041"
        const val REWARDED_INTERSTITIAL = "ca-app-pub-7787849898368360/2815298074"

        // Generic format units (retained as configured inventory; dedicated placements use their own IDs)
        const val BANNER_ADAPTIVE = "ca-app-pub-7787849898368360/1357737012"
        const val NATIVE_ADVANCED = "ca-app-pub-7787849898368360/6410753144"
        const val NATIVE_ADVANCED_VIDEO = "ca-app-pub-7787849898368360/3840430120"

        // Dedicated inline placement units
        const val TODAY_PRIMARY_NATIVE = "ca-app-pub-7787849898368360/5097671477"
        const val TODAY_MID_BANNER = "ca-app-pub-7787849898368360/3784589805"
        const val TODAY_LOWER_VIDEO = "ca-app-pub-7787849898368360/4975070906"
        const val TIMELINE_BANNER = "ca-app-pub-7787849898368360/8742925522"
        const val TIMELINE_NATIVE = "ca-app-pub-7787849898368360/7429843859"
        const val PLAN_BANNER = "ca-app-pub-7787849898368360/1961894753"
        const val PLAN_VIDEO = "ca-app-pub-7787849898368360/1158426468"
        const val PLACES_BANNER = "ca-app-pub-7787849898368360/1214266780"
        const val YOU_BANNER = "ca-app-pub-7787849898368360/6116762180"
        const val WIDGETS_NATIVE = "ca-app-pub-7787849898368360/9648813087"
    }

    fun appId(production: Boolean = isProductionMode): String {
        return if (production) Production.APP_ID else Test.APP_ID
    }

    fun unitIdFor(format: AdFormat, production: Boolean = isProductionMode): String {
        if (!production) return format.testUnitId
        return when (format) {
            AdFormat.APP_OPEN -> Production.APP_OPEN
            AdFormat.ADAPTIVE_BANNER -> Production.BANNER_ADAPTIVE
            AdFormat.INTERSTITIAL -> Production.INTERSTITIAL
            AdFormat.REWARDED -> Production.REWARDED
            AdFormat.REWARDED_INTERSTITIAL -> Production.REWARDED_INTERSTITIAL
            AdFormat.NATIVE_ADVANCED -> Production.NATIVE_ADVANCED
            AdFormat.NATIVE_VIDEO -> Production.NATIVE_ADVANCED_VIDEO
        }
    }

    fun unitIdFor(placement: AdPlacementKey, production: Boolean = isProductionMode): String {
        if (!production) return placement.format.testUnitId
        return when (placement) {
            AdPlacementKey.TODAY_PRIMARY_NATIVE -> Production.TODAY_PRIMARY_NATIVE
            AdPlacementKey.TODAY_MID_BANNER -> Production.TODAY_MID_BANNER
            AdPlacementKey.TODAY_LOWER_VIDEO -> Production.TODAY_LOWER_VIDEO
            AdPlacementKey.TIMELINE_BANNER -> Production.TIMELINE_BANNER
            AdPlacementKey.TIMELINE_NATIVE -> Production.TIMELINE_NATIVE
            AdPlacementKey.PLAN_BANNER -> Production.PLAN_BANNER
            AdPlacementKey.PLAN_VIDEO -> Production.PLAN_VIDEO
            AdPlacementKey.PLACES_BANNER -> Production.PLACES_BANNER
            AdPlacementKey.YOU_BANNER -> Production.YOU_BANNER
            AdPlacementKey.WIDGETS_NATIVE -> Production.WIDGETS_NATIVE
        }
    }

    /**
     * Ensures production builds never resolve Google demo IDs or accidentally fall back
     * to generic format units for dedicated placements.
     */
    fun validateProductionConfig() {
        if (!isProductionMode) return
        require(!appId(true).startsWith("ca-app-pub-3940256099942544")) {
            "Production build must not use Google demo App ID"
        }
        val genericUnits = setOf(
            Production.BANNER_ADAPTIVE,
            Production.NATIVE_ADVANCED,
            Production.NATIVE_ADVANCED_VIDEO
        )
        AdFormat.entries.forEach { fmt ->
            val id = unitIdFor(fmt, true)
            require(!id.startsWith("ca-app-pub-3940256099942544")) {
                "Production format $fmt resolved Google demo ID"
            }
        }
        AdPlacementKey.entries.forEach { key ->
            val id = unitIdFor(key, true)
            require(!id.startsWith("ca-app-pub-3940256099942544")) {
                "Production placement $key resolved Google demo ID"
            }
            require(id !in genericUnits) {
                "Dedicated placement $key must not use generic format ID"
            }
        }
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

enum class AdFormat(val testUnitId: String) {
    APP_OPEN(AdConfig.Test.APP_OPEN),
    ADAPTIVE_BANNER(AdConfig.Test.ADAPTIVE_BANNER),
    INTERSTITIAL(AdConfig.Test.INTERSTITIAL),
    REWARDED(AdConfig.Test.REWARDED),
    REWARDED_INTERSTITIAL(AdConfig.Test.REWARDED_INTERSTITIAL),
    NATIVE_ADVANCED(AdConfig.Test.NATIVE_ADVANCED),
    NATIVE_VIDEO(AdConfig.Test.NATIVE_VIDEO);

    val unitId: String
        get() = AdConfig.unitIdFor(this)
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
    PLACES_BANNER(AdFormat.ADAPTIVE_BANNER, 4);

    val unitId: String
        get() = AdConfig.unitIdFor(this)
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
