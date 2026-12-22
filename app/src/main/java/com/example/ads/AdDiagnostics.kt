package com.example.ads

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.ads.AdValue
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * Sanitized ad diagnostics and official OnPaidEventListener telemetry.
 * Never logs personal information or geographic coordinates.
 */
object AdDiagnostics {
    private const val TAG = "WeatherFlowAds"

    fun logLoadSuccess(format: AdFormat, placement: String, latencyMs: Long) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "Loaded ${format.name} ($placement) in ${latencyMs}ms")
        }
    }

    fun logLoadFailure(format: AdFormat, placement: String, errorCode: Int, errorMessage: String) {
        if (BuildConfig.DEBUG) {
            Log.w(TAG, "Failed load ${format.name} ($placement): code=$errorCode msg=$errorMessage")
        }
    }

    fun logDisplayFailure(format: AdFormat, errorCode: Int, errorMessage: String) {
        if (BuildConfig.DEBUG) {
            Log.w(TAG, "Failed display ${format.name}: code=$errorCode msg=$errorMessage")
        }
    }

    fun logImpression(context: Context, placementId: String, format: AdFormat) {
        try {
            val bundle = Bundle().apply {
                putString("ad_placement", placementId)
                putString("ad_format", format.name)
            }
            FirebaseAnalytics.getInstance(context.applicationContext).logEvent("ad_impression_verified", bundle)
        } catch (_: Exception) {
            // Analytics optional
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
            // Analytics optional
        }
    }
}
