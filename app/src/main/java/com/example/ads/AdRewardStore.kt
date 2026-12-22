package com.example.ads

import android.content.Context

/**
 * Persists earned ad-free reward expiration across app restarts.
 */
class AdRewardStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("weather_ad_breaks", Context.MODE_PRIVATE)

    fun getUntilEpochMs(): Long = prefs.getLong(KEY_UNTIL, 0L)

    fun isRewardActive(nowEpochMs: Long = System.currentTimeMillis()): Boolean {
        return getUntilEpochMs() > nowEpochMs
    }

    fun remainingMillis(nowEpochMs: Long = System.currentTimeMillis()): Long {
        return (getUntilEpochMs() - nowEpochMs).coerceAtLeast(0L)
    }

    fun grantReward(
        durationMs: Long = AdConfig.REWARD_DURATION_MS,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Long {
        val until = nowEpochMs + durationMs
        prefs.edit().putLong(KEY_UNTIL, until).apply()
        return until
    }

    fun clear() {
        prefs.edit().remove(KEY_UNTIL).apply()
    }

    companion object {
        private const val KEY_UNTIL = "until"
    }
}
