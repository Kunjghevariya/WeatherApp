package com.example.ads

import android.content.Context

/**
 * Persists earned rewards separately by purpose:
 * - AD_FREE_30_MINUTES: timed suppression across app restarts (validated against clock skew/corrupted restore)
 * - PREMIUM_WIDGET_APPEARANCE: unlocked premium widget themes ("aurora", "cyber")
 */
class AdRewardStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("weather_ad_breaks", Context.MODE_PRIVATE)

    fun getUntilEpochMs(nowEpochMs: Long = System.currentTimeMillis()): Long {
        val raw = prefs.getLong(KEY_UNTIL, 0L)
        if (raw <= 0L) return 0L
        // Guard against invalid/corrupted/restored timestamps far in the future
        val maxAllowed = nowEpochMs + (AdConfig.REWARD_DURATION_MS * 2)
        if (raw > maxAllowed) {
            prefs.edit().remove(KEY_UNTIL).apply()
            return 0L
        }
        return raw
    }

    fun isRewardActive(nowEpochMs: Long = System.currentTimeMillis()): Boolean {
        return getUntilEpochMs(nowEpochMs) > nowEpochMs
    }

    fun remainingMillis(nowEpochMs: Long = System.currentTimeMillis()): Long {
        return (getUntilEpochMs(nowEpochMs) - nowEpochMs).coerceAtLeast(0L)
    }

    fun grantAdFreeReward(
        durationMs: Long = AdConfig.REWARD_DURATION_MS,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Long {
        if (durationMs <= 0L) {
            prefs.edit().remove(KEY_UNTIL).apply()
            return 0L
        }
        val until = nowEpochMs + durationMs
        prefs.edit().putLong(KEY_UNTIL, until).apply()
        return until
    }

    fun grantReward(
        durationMs: Long = AdConfig.REWARD_DURATION_MS,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Long = grantAdFreeReward(durationMs, nowEpochMs)

    fun getUnlockedWidgetThemes(): Set<String> {
        return prefs.getStringSet(KEY_UNLOCKED_THEMES, emptySet())?.toSet() ?: emptySet()
    }

    fun isWidgetThemeUnlocked(themeName: String): Boolean {
        val normalized = themeName.lowercase()
        if (normalized == "frosted" || normalized == "oled" || normalized == "obsidian") return true
        return getUnlockedWidgetThemes().contains(normalized)
    }

    fun unlockWidgetTheme(themeName: String): Set<String> {
        val normalized = themeName.lowercase()
        val updated = getUnlockedWidgetThemes().toMutableSet().apply { add(normalized) }
        prefs.edit().putStringSet(KEY_UNLOCKED_THEMES, updated).apply()
        return updated
    }

    fun clear() {
        prefs.edit()
            .remove(KEY_UNTIL)
            .remove(KEY_UNLOCKED_THEMES)
            .apply()
    }

    companion object {
        private const val KEY_UNTIL = "until"
        private const val KEY_UNLOCKED_THEMES = "unlocked_widget_themes"
    }
}
