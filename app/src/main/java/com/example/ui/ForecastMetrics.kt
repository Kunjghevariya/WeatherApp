package com.example.ui

import androidx.core.content.edit
import android.app.Application
import android.os.Bundle
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.domain.FreshnessStatus
import com.google.firebase.analytics.FirebaseAnalytics

/** Main thread only. Remember the last displayed result across rotation and tab changes. */
internal class ForecastViews {
    private var last = 0L

    fun discardThrough(revision: Long) {
        last = maxOf(last, revision)
    }

    fun take(revision: Long, allowed: Boolean, failed: Boolean, status: FreshnessStatus?): String? {
        if (revision <= last) return null
        last = revision
        if (!allowed) return null
        if (failed) return "failed"
        return when (status) {
            FreshnessStatus.LIVE -> "live"
            FreshnessStatus.CACHED -> "cached"
            FreshnessStatus.STALE -> "stale"
            else -> null
        }
    }
}

class ForecastMetrics(private val app: Application) {
    private val prefs = app.getSharedPreferences("usage_choice", Application.MODE_PRIVATE)
    private val views = ForecastViews()
    private var generation = 0
    var enabled by mutableStateOf(prefs.getBoolean("enabled", false))
        private set

    fun activeChoice(): Int? = if (enabled) generation else null

    fun change(allow: Boolean, revision: Long) {
        views.discardThrough(revision)
        generation++
        try {
            FirebaseAnalytics.getInstance(app).setAnalyticsCollectionEnabled(allow)
            enabled = allow
        } catch (_: RuntimeException) {
            enabled = false
            Log.w("ForecastMetrics", "Analytics choice could not be applied to Firebase")
        }
        prefs.edit { putBoolean("enabled", enabled) }
    }

    fun visible(state: WeatherUiState) {
        val result = views.take(
            state.forecastRevision,
            enabled && state.measuredFetch,
            state.errorMessage != null,
            if (state.isOffline) FreshnessStatus.STALE else state.weatherData?.freshness?.status
        ) ?: return
        try {
            val analytics = FirebaseAnalytics.getInstance(app)
            if (result == "failed") {
                analytics.logEvent("forecast_load_failed", null)
            } else {
                analytics.logEvent("forecast_view", Bundle().apply { putString("freshness", result) })
            }
        } catch (_: RuntimeException) {
            Log.w("ForecastMetrics", "Usage measurement unavailable")
        }
    }
}
