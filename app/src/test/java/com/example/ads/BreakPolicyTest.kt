package com.example.ads

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BreakPolicyTest {

    @Test
    fun onlyOfficialGoogleTestInventoryIsConfigured() {
        assertEquals("ca-app-pub-3940256099942544~3347511713", AdConfig.TEST_APP_ID)
        assertEquals(7, AdFormat.entries.map { it.unitId }.distinct().size)
        assertTrue(AdFormat.entries.all { it.unitId.startsWith("ca-app-pub-3940256099942544/") })
    }

    @Test
    fun navigationThresholdDebounceAndCooldownsEnforced() {
        val manager = AdFrequencyManager(
            navigationThreshold = 3,
            navigationDebounceMs = 500L,
            interstitialCooldownMs = 90_000L,
            globalFullscreenCooldownMs = 60_000L,
            warmReturnThresholdMs = 30_000L
        )

        // Rapid duplicate transitions within 500ms are debounced
        assertTrue(manager.recordMeaningfulTransition(1_000L))
        assertFalse(manager.recordMeaningfulTransition(1_200L))
        assertEquals(1, manager.currentTransitionCount)

        assertTrue(manager.recordMeaningfulTransition(2_000L))
        assertFalse(manager.isInterstitialEligible(2_000L))

        assertTrue(manager.recordMeaningfulTransition(3_000L))
        assertTrue(manager.isInterstitialEligible(3_000L))

        // Showing interstitial resets counter and enforces 90s interstitial cooldown
        manager.recordFullscreenShown(isInterstitial = true, nowMs = 3_000L)
        assertEquals(0, manager.currentTransitionCount)

        assertTrue(manager.recordMeaningfulTransition(10_000L))
        assertTrue(manager.recordMeaningfulTransition(20_000L))
        assertTrue(manager.recordMeaningfulTransition(30_000L))
        assertFalse(manager.isInterstitialEligible(92_999L))
        assertTrue(manager.isInterstitialEligible(93_000L))
    }

    @Test
    fun warmAppOpenRespectsThresholdAndGlobalFullscreenCooldown() {
        val manager = AdFrequencyManager()
        val bgAt = 10_000L

        assertFalse(manager.canShowAppOpen(bgAt, 39_999L))
        assertTrue(manager.canShowAppOpen(bgAt, 40_000L))

        // Another fullscreen ad shown at 35_000L blocks App Open until 60s later
        manager.recordFullscreenShown(isInterstitial = false, nowMs = 35_000L)
        assertFalse(manager.canShowAppOpen(bgAt, 94_999L))
        assertTrue(manager.canShowAppOpen(bgAt, 95_000L))
    }

    @Test
    fun rewardStorePersistsAndExpiresCorrectly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AdRewardStore(context)
        store.clear()

        assertFalse(store.isRewardActive(100_000L))
        store.grantReward(durationMs = 1_800_000L, nowEpochMs = 100_000L)
        assertTrue(store.isRewardActive(100_001L))
        assertTrue(store.isRewardActive(1_899_999L))
        assertFalse(store.isRewardActive(1_900_000L))
        assertEquals(0L, store.remainingMillis(1_900_000L))
    }
}
