package com.example.ads

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.webkit.WebView
import com.example.BuildConfig
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdValue
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.ResponseInfo
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.firebase.analytics.FirebaseAnalytics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Privacy-safe, structured diagnostics for AdMob lifecycle, UMP consent, network, and widget pinning.
 * Never logs PII, GPS coordinates, Android IDs, advertising IDs, consent strings, or signing credentials.
 */
object AdDiagnostics {
    private const val TAG_MAIN = "WF_ADS"
    private const val TAG_LOAD = "WF_ADS_LOAD"
    private const val TAG_SHOW = "WF_ADS_SHOW"
    private const val TAG_REWARD = "WF_ADS_REWARD"
    private const val TAG_NAV = "WF_ADS_NAV"
    private const val TAG_WIDGET = "WF_ADS_WIDGET"
    private const val TAG_ERROR = "WF_ADS_ERROR"
    private const val MAX_HISTORY = 120

    private val history = ArrayDeque<String>(MAX_HISTORY)
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private fun record(tag: String, msg: String, isWarning: Boolean = false, isStartup: Boolean = false, dedupeKey: String? = null) {
        if (AdConfig.ENABLE_DIAGNOSTIC_LOGS) {
            if (isWarning) Log.w(tag, msg) else Log.d(tag, msg)
        }
        if (AdConfig.ENABLE_DIAGNOSTIC_TOOLS) {
            if (isStartup) {
                AdDiagnosticStore.recordStartupEvent(tag, msg)
            } else {
                AdDiagnosticStore.recordEvent(tag, msg, dedupeKey)
            }
        }
    }

    fun getRecentHistory(): List<String> = AdDiagnosticStore.getRecentHistory()

    fun classifyError(code: Int): AdFailureDomain = when (code) {
        AdRequest.ERROR_CODE_NO_FILL -> AdFailureDomain.NO_FILL
        AdRequest.ERROR_CODE_NETWORK_ERROR -> AdFailureDomain.NETWORK
        AdRequest.ERROR_CODE_INVALID_REQUEST -> AdFailureDomain.INVALID_REQUEST
        AdRequest.ERROR_CODE_APP_ID_MISSING -> AdFailureDomain.CONFIG_ERROR
        AdRequest.ERROR_CODE_INTERNAL_ERROR -> AdFailureDomain.INTERNAL_ERROR
        else -> AdFailureDomain.UNKNOWN
    }

    fun isRetryable(domain: AdFailureDomain): Boolean = when (domain) {
        AdFailureDomain.INVALID_REQUEST,
        AdFailureDomain.CONFIG_ERROR,
        AdFailureDomain.CONSENT_UNAVAILABLE -> false
        else -> true
    }

    fun logInitStart() {
        AdDiagnosticStore.initAttempted = true
        AdDiagnosticStore.markSdkInitStart()
        record(TAG_MAIN, "sdk_init_requested", isStartup = true)
    }

    fun logInitComplete(durationMs: Long, adaptersSummary: String) {
        AdDiagnosticStore.initCompleted = true
        AdDiagnosticStore.initDurationMs = durationMs
        AdDiagnosticStore.markSdkInitComplete()
        record(TAG_MAIN, "sdk_init_callback durationMs=$durationMs adapters=[$adaptersSummary]", isStartup = true)
    }

    fun logInitTimeout(timeoutMs: Long) {
        AdDiagnosticStore.initException = "timeout_${timeoutMs}ms"
        record(TAG_ERROR, "sdk_init_timeout afterMs=$timeoutMs", isWarning = true, isStartup = true)
    }

    fun logConsentUpdateStart(attempt: Int) {
        AdDiagnosticStore.consentUpdateAttempted = true
        AdDiagnosticStore.markConsentUpdateStart()
        record(TAG_MAIN, "consent_update_requested attempt=$attempt", isStartup = true)
    }

    fun logConsentStatus(state: ConsentState, canRequest: Boolean, privacyRequired: Boolean) {
        if (state == ConsentState.ELIGIBLE || state == ConsentState.NOT_ELIGIBLE) {
            AdDiagnosticStore.consentUpdateSuccessful = true
        }
        if (canRequest) {
            AdDiagnosticStore.markConsentEligible()
        }
        record(TAG_MAIN, "consent_callback state=${state.name} canRequestAds=$canRequest privacyOptions=$privacyRequired", isStartup = true)
    }

    fun logConsentFailure(errorCode: Int, message: String, canRequest: Boolean, willRetry: Boolean) =
        record(TAG_ERROR, "consent_failed code=$errorCode msg=$message canRequest=$canRequest willRetry=$willRetry", isWarning = true, isStartup = true)

    fun logNetworkChange(net: AdNetworkState) =
        record(
            TAG_MAIN,
            "network_change online=${net.isOnline} validated=${net.isValidated} captive=${net.isCaptivePortal} transport=${net.transport}",
            isStartup = net.isValidated,
            dedupeKey = "net_${net.isOnline}_${net.isValidated}_${net.transport}"
        )

    fun logCacheHit(format: AdFormat, key: String) =
        record(TAG_LOAD, "cache_hit format=${format.name} key=$key", dedupeKey = "hit_${format.name}_$key")

    fun logCacheMiss(format: AdFormat, key: String) =
        record(TAG_LOAD, "cache_miss format=${format.name} key=$key", dedupeKey = "miss_${format.name}_$key")

    fun logRequestStart(format: AdFormat, key: String, attempt: Int) {
        AdDiagnosticStore.markFirstAdRequest()
        record(TAG_LOAD, "request_start format=${format.name} key=$key attempt=$attempt")
    }

    fun logLoadSuccess(format: AdFormat, key: String, latencyMs: Long, responseInfo: ResponseInfo? = null) {
        AdDiagnosticStore.markFirstAdLoaded()
        val adapter = responseInfo?.mediationAdapterClassName ?: "default"
        record(TAG_LOAD, "request_ready format=${format.name} key=$key latencyMs=$latencyMs adapter=$adapter")
    }

    fun logInventoryExpired(format: AdFormat, key: String) =
        record(TAG_LOAD, "inventory_expired format=${format.name} key=$key")

    fun logLoadFailure(
        format: AdFormat,
        key: String,
        domain: AdFailureDomain,
        errorCode: Int,
        errorMessage: String,
        retryAttempt: Int
    ) = record(
        TAG_ERROR,
        "load_failed format=${format.name} key=$key domain=${domain.name} code=$errorCode retry=$retryAttempt msg=$errorMessage",
        isWarning = true
    )

    fun logDisplayAttempt(format: AdFormat, key: String) =
        record(TAG_SHOW, "display_attempt format=${format.name} key=$key")

    fun logActualDisplay(format: AdFormat, key: String) =
        record(TAG_SHOW, "display_shown format=${format.name} key=$key")

    fun logDismissal(format: AdFormat, key: String) =
        record(TAG_SHOW, "display_dismissed format=${format.name} key=$key")

    fun logSuppressed(format: AdFormat, key: String, reason: String) =
        record(TAG_SHOW, "display_suppressed format=${format.name} key=$key reason=$reason")

    fun logDisplayFailure(format: AdFormat, domain: AdFailureDomain, errorCode: Int, errorMessage: String) =
        record(TAG_ERROR, "display_failed format=${format.name} domain=${domain.name} code=$errorCode msg=$errorMessage", isWarning = true)

    fun logNavigation(count: Int, threshold: Int, eligible: Boolean, remainingCooldownMs: Long) =
        record(TAG_NAV, "nav_transition count=$count/$threshold eligible=$eligible remainingCooldownMs=$remainingCooldownMs")

    fun logRewardEarned(purpose: RewardPurpose, requestId: String) =
        record(TAG_REWARD, "reward_earned purpose=${purpose.name} requestId=$requestId")

    fun logRewardSuppressed(purpose: RewardPurpose, reason: String) =
        record(TAG_REWARD, "reward_suppressed purpose=${purpose.name} reason=$reason")

    fun logWidgetPinRequest(theme: String, formFactor: Int, supported: Boolean) =
        record(TAG_WIDGET, "widget_pin_request theme=$theme formFactor=$formFactor supported=$supported")

    fun logWidgetPinConfirmed(theme: String, formFactor: Int) =
        record(TAG_WIDGET, "widget_pin_confirmed theme=$theme formFactor=$formFactor")

    fun logImpression(context: Context, placementId: String, format: AdFormat) {
        AdDiagnosticStore.markFirstAdImpression()
        record(TAG_SHOW, "impression placement=$placementId format=${format.name}")
        if (!BuildConfig.FIREBASE_ENABLED) return
        try {
            val bundle = Bundle().apply {
                putString("ad_placement", placementId)
                putString("ad_format", format.name)
            }
            FirebaseAnalytics.getInstance(context.applicationContext).logEvent("ad_impression_verified", bundle)
        } catch (_: Exception) {
        }
    }

    fun logPaidEvent(context: Context, placementId: String, format: AdFormat, adValue: AdValue) {
        if (!BuildConfig.FIREBASE_ENABLED) return
        try {
            val bundle = Bundle().apply {
                putString("ad_placement", placementId)
                putString("ad_format", format.name)
                putString(FirebaseAnalytics.Param.CURRENCY, adValue.currencyCode)
                putDouble(FirebaseAnalytics.Param.VALUE, adValue.valueMicros / 1_000_000.0)
                putLong("value_micros", adValue.valueMicros)
                putInt("precision_type", adValue.precisionType)
            }
            FirebaseAnalytics.getInstance(context.applicationContext).logEvent("ad_paid_event", bundle)
        } catch (_: Exception) {
        }
    }

    /**
     * Generates a privacy-safe diagnostic summary from real runtime state,
     * explicitly highlighting the first blocking stage if ads are not loading.
     */
    fun buildDiagnosticReport(
        context: Context,
        coordinator: AdSdkCoordinator,
        ads: WeatherAds
    ): String {
        val net = coordinator.networkMonitor.state.value
        val playServicesStatus = try {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        } catch (_: Exception) {
            -1
        }
        val playServicesLabel = when (playServicesStatus) {
            ConnectionResult.SUCCESS -> "Available"
            ConnectionResult.SERVICE_MISSING -> "Missing"
            ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED -> "UpdateRequired"
            ConnectionResult.SERVICE_DISABLED -> "Disabled"
            else -> "Code($playServicesStatus)"
        }
        val webViewPkg = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WebView.getCurrentWebViewPackage()?.packageName ?: "Unknown"
            } else {
                "Legacy"
            }
        } catch (_: Exception) {
            "Unavailable"
        }

        val consentState = coordinator.consentState.value
        val canRequest = coordinator.consentCanRequestAds.value
        val sdkInit = coordinator.sdkInitializedSuccessfully.value
        val rewardActive = ads.isRewardActive

        val firstBlocker = when {
            !net.isOnline -> "Network offline (${net.transport})"
            net.isCaptivePortal -> "Captive portal detected"
            playServicesStatus != ConnectionResult.SUCCESS -> "Google Play Services: $playServicesLabel"
            webViewPkg == "Unavailable" -> "WebView provider unavailable"
            consentState == ConsentState.TRANSIENT_ERROR || consentState == ConsentState.RETRY_SCHEDULED ->
                "UMP update failure (code=${coordinator.lastConsentErrorCode})"
            !canRequest -> "Consent not eligible (state=${consentState.name})"
            !sdkInit -> "MobileAds SDK not initialized yet"
            rewardActive -> "30-min ad-free reward active (${ads.rewardRemainingMinutes}m left)"
            else -> "None (SDK & consent ready; check per-placement states below)"
        }

        val sb = StringBuilder()
        sb.appendLine("=== WeatherFlow Ad Diagnostics ===")
        sb.appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • ${BuildConfig.BUILD_TYPE}")
        sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} • Android API ${Build.VERSION.SDK_INT}")
        sb.appendLine("GMA SDK: ${MobileAds.getVersion()} • PlayServices: $playServicesLabel • WebView: $webViewPkg")
        sb.appendLine("Network: online=${net.isOnline} validated=${net.isValidated} captive=${net.isCaptivePortal} transport=${net.transport}")
        sb.appendLine("Consent: state=${consentState.name} canRequestAds=$canRequest privacyReq=${coordinator.privacyOptionsRequired.value} errCode=${coordinator.lastConsentErrorCode ?: "none"}")
        sb.appendLine("SDK Init: completed=$sdkInit inProgress=${coordinator.sdkInitInProgress.value} adapters=${coordinator.adapterSummary}")
        sb.appendLine("Reward Active: $rewardActive (${ads.rewardRemainingMinutes}m) • RewardedState: ${ads.rewardedAdState.value.name}")
        sb.appendLine("Capabilities: inlineSafe=${ads.inlineSafe} autoFsSafe=${ads.automaticFullscreenSafe} canRequest=${ads.canRequestAds}")
        sb.appendLine("First Blocking Stage: $firstBlocker")
        sb.appendLine("--- Placement States ---")
        AdPlacementKey.entries.forEach { key ->
            sb.appendLine("${key.name}: ${ads.placementState(key).name}")
        }
        sb.appendLine("--- Recent Events ---")
        getRecentHistory().takeLast(35).forEach { sb.appendLine(it) }
        return sb.toString()
    }
}
