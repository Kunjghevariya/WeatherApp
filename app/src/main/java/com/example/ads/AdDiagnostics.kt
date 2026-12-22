package com.example.ads

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdValue
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * Privacy-safe, structured diagnostics for AdMob lifecycle, preloading, rewards, and widget pinning.
 * Never logs PII, GPS coordinates, advertising IDs, or signing credentials.
 */
object AdDiagnostics {
    private const val TAG_MAIN = "WF_ADS"
    private const val TAG_LOAD = "WF_ADS_LOAD"
    private const val TAG_SHOW = "WF_ADS_SHOW"
    private const val TAG_REWARD = "WF_ADS_REWARD"
    private const val TAG_NAV = "WF_ADS_NAV"
    private const val TAG_WIDGET = "WF_ADS_WIDGET"
    private const val TAG_ERROR = "WF_ADS_ERROR"

    private fun logD(tag: String, msg: String) {
        if (AdConfig.ENABLE_DIAGNOSTIC_LOGS) Log.d(tag, msg)
    }

    private fun logW(tag: String, msg: String) {
        if (AdConfig.ENABLE_DIAGNOSTIC_LOGS) Log.w(tag, msg)
    }

    fun classifyError(code: Int): AdFailureDomain = when (code) {
        AdRequest.ERROR_CODE_NO_FILL -> AdFailureDomain.NO_FILL
        AdRequest.ERROR_CODE_NETWORK_ERROR -> AdFailureDomain.NETWORK
        AdRequest.ERROR_CODE_INVALID_REQUEST -> AdFailureDomain.INVALID_REQUEST
        AdRequest.ERROR_CODE_APP_ID_MISSING -> AdFailureDomain.CONFIG_ERROR
        else -> AdFailureDomain.UNKNOWN
    }

    fun isRetryable(domain: AdFailureDomain): Boolean = when (domain) {
        AdFailureDomain.INVALID_REQUEST,
        AdFailureDomain.CONFIG_ERROR,
        AdFailureDomain.CONSENT_UNAVAILABLE -> false
        else -> true
    }

    fun logInitStart() = logD(TAG_MAIN, "sdk_init_start")
    fun logInitComplete(durationMs: Long) = logD(TAG_MAIN, "sdk_init_complete durationMs=$durationMs")
    fun logConsentStatus(canRequest: Boolean, privacyRequired: Boolean) =
        logD(TAG_MAIN, "consent_evaluated canRequestAds=$canRequest privacyOptionsRequired=$privacyRequired")

    fun logCacheHit(format: AdFormat, key: String) =
        logD(TAG_LOAD, "cache_hit format=${format.name} key=$key")

    fun logCacheMiss(format: AdFormat, key: String) =
        logD(TAG_LOAD, "cache_miss format=${format.name} key=$key")

    fun logRequestStart(format: AdFormat, key: String, attempt: Int) =
        logD(TAG_LOAD, "request_start format=${format.name} key=$key attempt=$attempt")

    fun logLoadSuccess(format: AdFormat, key: String, latencyMs: Long, readyAtMs: Long) =
        logD(TAG_LOAD, "request_ready format=${format.name} key=$key latencyMs=$latencyMs readyAt=$readyAtMs")

    fun logInventoryExpired(format: AdFormat, key: String) =
        logD(TAG_LOAD, "inventory_expired format=${format.name} key=$key")

    fun logLoadFailure(
        format: AdFormat,
        key: String,
        domain: AdFailureDomain,
        errorCode: Int,
        errorMessage: String,
        retryAttempt: Int
    ) = logW(
        TAG_ERROR,
        "load_failed format=${format.name} key=$key domain=${domain.name} code=$errorCode retry=$retryAttempt msg=$errorMessage"
    )

    fun logDisplayAttempt(format: AdFormat, key: String) =
        logD(TAG_SHOW, "display_attempt format=${format.name} key=$key")

    fun logActualDisplay(format: AdFormat, key: String) =
        logD(TAG_SHOW, "display_shown format=${format.name} key=$key")

    fun logDismissal(format: AdFormat, key: String) =
        logD(TAG_SHOW, "display_dismissed format=${format.name} key=$key")

    fun logSuppressed(format: AdFormat, key: String, reason: String) =
        logD(TAG_SHOW, "display_suppressed format=${format.name} key=$key reason=$reason")

    fun logDisplayFailure(format: AdFormat, domain: AdFailureDomain, errorCode: Int, errorMessage: String) =
        logW(TAG_ERROR, "display_failed format=${format.name} domain=${domain.name} code=$errorCode msg=$errorMessage")

    fun logNavigation(count: Int, threshold: Int, eligible: Boolean, remainingCooldownMs: Long) =
        logD(TAG_NAV, "nav_transition count=$count/$threshold eligible=$eligible remainingCooldownMs=$remainingCooldownMs")

    fun logRewardEarned(purpose: RewardPurpose, requestId: String) =
        logD(TAG_REWARD, "reward_earned purpose=${purpose.name} requestId=$requestId")

    fun logRewardSuppressed(purpose: RewardPurpose, reason: String) =
        logD(TAG_REWARD, "reward_suppressed purpose=${purpose.name} reason=$reason")

    fun logWidgetPinRequest(theme: String, formFactor: Int, supported: Boolean) =
        logD(TAG_WIDGET, "widget_pin_request theme=$theme formFactor=$formFactor supported=$supported")

    fun logWidgetPinConfirmed(theme: String, formFactor: Int) =
        logD(TAG_WIDGET, "widget_pin_confirmed theme=$theme formFactor=$formFactor")

    fun logImpression(context: Context, placementId: String, format: AdFormat) {
        logD(TAG_SHOW, "impression placement=$placementId format=${format.name}")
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
}
