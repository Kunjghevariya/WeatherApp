package com.example.ads

import android.content.Context
import android.os.Bundle
import com.example.BuildConfig
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdValue
import com.google.firebase.analytics.FirebaseAnalytics

internal object AdDelivery {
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

    fun logImpression(context: Context, placementId: String, format: AdFormat) {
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
}
