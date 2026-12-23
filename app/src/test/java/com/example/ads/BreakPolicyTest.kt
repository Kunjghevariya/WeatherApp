package com.example.ads

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.ads.components.RewardedAdCard
import com.example.ui.theme.WeatherFlowTheme
import com.google.android.gms.ads.AdRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BreakPolicyTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun debugBuildResolvesOfficialGoogleTestInventory() {
        assertFalse(AdConfig.isProductionMode)
        assertEquals("ca-app-pub-3940256099942544~3347511713", AdConfig.appId())
        assertEquals(7, AdFormat.entries.map { AdConfig.unitIdFor(it, production = false) }.distinct().size)
        assertTrue(AdFormat.entries.all { AdConfig.unitIdFor(it, production = false).startsWith("ca-app-pub-3940256099942544/") })
        assertTrue(AdPlacementKey.entries.all { AdConfig.unitIdFor(it, production = false).startsWith("ca-app-pub-3940256099942544/") })
    }

    @Test
    fun productionInventoryMatchesExactSuppliedIdsAndPlacementMappings() {
        assertEquals("ca-app-pub-7787849898368360~6231497587", AdConfig.appId(production = true))

        // Fullscreen units
        assertEquals("ca-app-pub-7787849898368360/5153511798", AdConfig.unitIdFor(AdFormat.APP_OPEN, production = true))
        assertEquals("ca-app-pub-7787849898368360/7723834817", AdConfig.unitIdFor(AdFormat.INTERSTITIAL, production = true))
        assertEquals("ca-app-pub-7787849898368360/9816334041", AdConfig.unitIdFor(AdFormat.REWARDED, production = true))
        assertEquals("ca-app-pub-7787849898368360/2815298074", AdConfig.unitIdFor(AdFormat.REWARDED_INTERSTITIAL, production = true))

        // Generic format units
        assertEquals("ca-app-pub-7787849898368360/1357737012", AdConfig.unitIdFor(AdFormat.ADAPTIVE_BANNER, production = true))
        assertEquals("ca-app-pub-7787849898368360/6410753144", AdConfig.unitIdFor(AdFormat.NATIVE_ADVANCED, production = true))
        assertEquals("ca-app-pub-7787849898368360/3840430120", AdConfig.unitIdFor(AdFormat.NATIVE_VIDEO, production = true))

        // Dedicated placement units
        val expectedPlacements = mapOf(
            AdPlacementKey.TODAY_PRIMARY_NATIVE to "ca-app-pub-7787849898368360/5097671477",
            AdPlacementKey.TODAY_MID_BANNER to "ca-app-pub-7787849898368360/3784589805",
            AdPlacementKey.TODAY_LOWER_VIDEO to "ca-app-pub-7787849898368360/4975070906",
            AdPlacementKey.TIMELINE_BANNER to "ca-app-pub-7787849898368360/8742925522",
            AdPlacementKey.TIMELINE_NATIVE to "ca-app-pub-7787849898368360/7429843859",
            AdPlacementKey.PLAN_BANNER to "ca-app-pub-7787849898368360/1961894753",
            AdPlacementKey.PLAN_VIDEO to "ca-app-pub-7787849898368360/1158426468",
            AdPlacementKey.PLACES_BANNER to "ca-app-pub-7787849898368360/1214266780",
            AdPlacementKey.YOU_BANNER to "ca-app-pub-7787849898368360/6116762180",
            AdPlacementKey.WIDGETS_NATIVE to "ca-app-pub-7787849898368360/9648813087"
        )
        assertEquals(AdPlacementKey.entries.size, expectedPlacements.size)
        expectedPlacements.forEach { (key, expectedId) ->
            assertEquals(expectedId, AdConfig.unitIdFor(key, production = true))
        }

        // All 17 production unit IDs are unique, start with publisher ID, and never use demo or generic IDs for placements
        val all17ProductionUnits = AdFormat.entries.map { AdConfig.unitIdFor(it, production = true) } +
            AdPlacementKey.entries.map { AdConfig.unitIdFor(it, production = true) }
        assertEquals(17, all17ProductionUnits.size)
        assertEquals(17, all17ProductionUnits.distinct().size)
        assertTrue(all17ProductionUnits.all { it.startsWith("ca-app-pub-7787849898368360/") })
        assertTrue(all17ProductionUnits.none { it.startsWith("ca-app-pub-3940256099942544") })

        val genericIds = setOf(
            AdConfig.Production.BANNER_ADAPTIVE,
            AdConfig.Production.NATIVE_ADVANCED,
            AdConfig.Production.NATIVE_ADVANCED_VIDEO
        )
        assertTrue(AdPlacementKey.entries.none { AdConfig.unitIdFor(it, production = true) in genericIds })
    }

    @Test
    fun navigationThresholdDebounceAndCooldownsEnforced() {
        val manager = AdFrequencyManager(
            navigationThreshold = 3,
            navigationDebounceMs = 350L,
            interstitialCooldownMs = 45_000L,
            globalFullscreenCooldownMs = 30_000L,
            warmReturnThresholdMs = 30_000L
        )

        assertTrue(manager.recordMeaningfulTransition(1_000L))
        assertFalse(manager.recordMeaningfulTransition(1_200L))
        assertEquals(1, manager.currentTransitionCount)

        assertTrue(manager.recordMeaningfulTransition(2_000L))
        assertFalse(manager.isInterstitialEligible(2_000L))

        assertTrue(manager.recordMeaningfulTransition(3_000L))
        assertTrue(manager.isInterstitialEligible(3_000L))

        manager.recordFullscreenShown(isInterstitial = true, nowMs = 3_000L)
        assertEquals(0, manager.currentTransitionCount)

        assertTrue(manager.recordMeaningfulTransition(10_000L))
        assertTrue(manager.recordMeaningfulTransition(20_000L))
        assertTrue(manager.recordMeaningfulTransition(30_000L))
        assertFalse(manager.isInterstitialEligible(47_999L))
        assertTrue(manager.isInterstitialEligible(48_000L))
    }

    @Test
    fun warmAppOpenRespectsThresholdAnd30sGlobalFullscreenCooldown() {
        val manager = AdFrequencyManager()
        val bgAt = 10_000L

        assertFalse(manager.canShowAppOpen(bgAt, 39_999L))
        assertTrue(manager.canShowAppOpen(bgAt, 40_000L))

        manager.recordFullscreenShown(isInterstitial = false, nowMs = 35_000L)
        assertFalse(manager.canShowAppOpen(bgAt, 64_999L))
        assertTrue(manager.canShowAppOpen(bgAt, 65_000L))
    }

    @Test
    fun rewardStoreSeparatesPurposesAndRejectsCorruptedFutureTimestamps() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AdRewardStore(context)
        store.clear()

        assertTrue(store.isWidgetThemeUnlocked("frosted"))
        assertTrue(store.isWidgetThemeUnlocked("oled"))
        assertFalse(store.isWidgetThemeUnlocked("aurora"))
        assertFalse(store.isWidgetThemeUnlocked("cyber"))

        store.unlockWidgetTheme("aurora")
        assertTrue(store.isWidgetThemeUnlocked("aurora"))
        assertFalse(store.isRewardActive(100_000L))

        // Valid 30-min reward persists and expires
        store.grantAdFreeReward(durationMs = 1_800_000L, nowEpochMs = 100_000L)
        assertTrue(store.isRewardActive(100_001L))
        assertFalse(store.isRewardActive(1_900_000L))

        // Corrupted / clock-skewed far-future timestamp is rejected and cleared
        val prefs = context.getSharedPreferences("weather_ad_breaks", Context.MODE_PRIVATE)
        prefs.edit().putLong("until", 100_000L + (AdConfig.REWARD_DURATION_MS * 10)).apply()
        assertFalse(store.isRewardActive(100_000L))
        assertEquals(0L, store.getUntilEpochMs(100_000L))
    }

    @Test
    fun errorClassificationCoversAllDomains() {
        assertEquals(AdFailureDomain.NO_FILL, AdDelivery.classifyError(AdRequest.ERROR_CODE_NO_FILL))
        assertEquals(AdFailureDomain.NETWORK, AdDelivery.classifyError(AdRequest.ERROR_CODE_NETWORK_ERROR))
        assertEquals(AdFailureDomain.INTERNAL_ERROR, AdDelivery.classifyError(AdRequest.ERROR_CODE_INTERNAL_ERROR))
        assertEquals(AdFailureDomain.INVALID_REQUEST, AdDelivery.classifyError(AdRequest.ERROR_CODE_INVALID_REQUEST))
        assertEquals(AdFailureDomain.CONFIG_ERROR, AdDelivery.classifyError(AdRequest.ERROR_CODE_APP_ID_MISSING))

        assertTrue(AdDelivery.isRetryable(AdFailureDomain.NO_FILL))
        assertTrue(AdDelivery.isRetryable(AdFailureDomain.NETWORK))
        assertTrue(AdDelivery.isRetryable(AdFailureDomain.INTERNAL_ERROR))
        assertFalse(AdDelivery.isRetryable(AdFailureDomain.INVALID_REQUEST))
        assertFalse(AdDelivery.isRetryable(AdFailureDomain.CONFIG_ERROR))
    }

    @Test
    fun coordinatorIsProcessSingletonAndTracksNetworkState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = AdSdkCoordinator.get(context)
        val second = AdSdkCoordinator.get(context)
        assertSame(first, second)

        val netState = AdNetworkState(isOnline = true, isValidated = true, isCaptivePortal = false, transport = "WIFI")
        assertTrue(netState.isUsableForAds)
        assertFalse(netState.copy(isCaptivePortal = true).isUsableForAds)
        assertFalse(netState.copy(isOnline = false).isUsableForAds)
    }

    @Test
    fun eachInlinePlacementHasDistinctKey() {
        assertEquals(10, AdPlacementKey.entries.size)
        assertEquals(10, AdPlacementKey.entries.map { it.name }.distinct().size)
    }

    @Test
    fun rewardedAdCardRendersAllStatesWithoutHiding() {
        var watchClicked = false
        var retryClicked = false
        var state by mutableStateOf(AdLifecycleState.LOADING)

        composeRule.setContent {
            WeatherFlowTheme {
                RewardedAdCard(
                    adState = state,
                    remainingMinutes = 28,
                    onWatchAdClick = { watchClicked = true },
                    onRetryClick = { retryClicked = true }
                )
            }
        }

        composeRule.onNodeWithText("Enjoy WeatherFlow without ads").assertIsDisplayed()
        composeRule.onNodeWithText("Preparing ad…").assertIsDisplayed()
        composeRule.onNodeWithTag("rewarded_loading_button").assertIsNotEnabled()

        state = AdLifecycleState.READY
        composeRule.onNodeWithTag("rewarded_watch_button").assertIsEnabled().performClick()
        assertTrue(watchClicked)

        state = AdLifecycleState.FAILED
        composeRule.onNodeWithTag("rewarded_retry_button").assertIsEnabled().performClick()
        assertTrue(retryClicked)

        state = AdLifecycleState.REWARD_ACTIVE
        composeRule.onNodeWithText("Ad-free experience active").assertIsDisplayed()
        composeRule.onNodeWithText("Uninterrupted weather active • 28 min remaining").assertIsDisplayed()
    }
}
