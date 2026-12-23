package com.example.data.local

import androidx.core.content.edit
import android.content.Context
import androidx.compose.runtime.Immutable

@Immutable
data class ExtendedUserPrefs(
    val conservativeAqiGuidance: Boolean = false,
    val morningBriefingHour: Int = 7,
    val morningBriefingMinute: Int = 30,
    val eveningBriefingEnabled: Boolean = false,
    val eveningBriefingHour: Int = 20,
    val aqiAlertsEnabled: Boolean = false,
    val aqiAlertThreshold: Int = 100,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7
)

class ExtendedPreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences("weatherflow_prefs_ext", Context.MODE_PRIVATE)

    fun load(): ExtendedUserPrefs {
        return ExtendedUserPrefs(
            conservativeAqiGuidance = prefs.getBoolean("conservative_aqi", false),
            morningBriefingHour = prefs.getInt("morning_hour", 7),
            morningBriefingMinute = prefs.getInt("morning_minute", 30),
            eveningBriefingEnabled = prefs.getBoolean("evening_enabled", false),
            eveningBriefingHour = prefs.getInt("evening_hour", 20),
            aqiAlertsEnabled = prefs.getBoolean("aqi_alerts", false),
            aqiAlertThreshold = prefs.getInt("aqi_threshold", 100),
            quietHoursEnabled = prefs.getBoolean("quiet_enabled", false),
            quietStartHour = prefs.getInt("quiet_start", 22),
            quietEndHour = prefs.getInt("quiet_end", 7)
        )
    }

    fun save(updated: ExtendedUserPrefs) {
        prefs.edit {
            putBoolean("conservative_aqi", updated.conservativeAqiGuidance)
            putInt("morning_hour", updated.morningBriefingHour)
            putInt("morning_minute", updated.morningBriefingMinute)
            putBoolean("evening_enabled", updated.eveningBriefingEnabled)
            putInt("evening_hour", updated.eveningBriefingHour)
            putBoolean("aqi_alerts", updated.aqiAlertsEnabled)
            putInt("aqi_threshold", updated.aqiAlertThreshold)
            putBoolean("quiet_enabled", updated.quietHoursEnabled)
            putInt("quiet_start", updated.quietStartHour)
            putInt("quiet_end", updated.quietEndHour)
        }
    }
}
