package com.example.ads

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.BuildConfig
import com.example.ads.components.RewardedAdCard
import com.example.ui.screens.AdDiagnosticsScreen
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
    fun onlyOfficialGoogleTestInventoryIsConfigured() {
        assertEquals("ca-app-pub-3940256099942544~3347511713", AdConfig.TEST_APP_ID)
        assertEquals(7, AdFormat.entries.map { it.unitId }.distinct().size)
        assertTrue(AdFormat.entries.all { it.unitId.startsWith("ca-app-pub-3940256099942544/") })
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
        assertEquals(AdFailureDomain.NO_FILL, AdDiagnostics.classifyError(AdRequest.ERROR_CODE_NO_FILL))
        assertEquals(AdFailureDomain.NETWORK, AdDiagnostics.classifyError(AdRequest.ERROR_CODE_NETWORK_ERROR))
        assertEquals(AdFailureDomain.INTERNAL_ERROR, AdDiagnostics.classifyError(AdRequest.ERROR_CODE_INTERNAL_ERROR))
        assertEquals(AdFailureDomain.INVALID_REQUEST, AdDiagnostics.classifyError(AdRequest.ERROR_CODE_INVALID_REQUEST))
        assertEquals(AdFailureDomain.CONFIG_ERROR, AdDiagnostics.classifyError(AdRequest.ERROR_CODE_APP_ID_MISSING))

        assertTrue(AdDiagnostics.isRetryable(AdFailureDomain.NO_FILL))
        assertTrue(AdDiagnostics.isRetryable(AdFailureDomain.NETWORK))
        assertTrue(AdDiagnostics.isRetryable(AdFailureDomain.INTERNAL_ERROR))
        assertFalse(AdDiagnostics.isRetryable(AdFailureDomain.INVALID_REQUEST))
        assertFalse(AdDiagnostics.isRetryable(AdFailureDomain.CONFIG_ERROR))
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

    @Test
    fun independentDiagnosticsWorksWithoutAdManagerConsentOrInternet() {
        assertTrue(AdConfig.ENABLE_DIAGNOSTIC_TOOLS)
        assertTrue(BuildConfig.QA_BUILD_ID == "WEATHERFLOW-V7-STANDARD" || BuildConfig.QA_BUILD_ID == "WEATHERFLOW-V7-INDEPENDENT")
        assertEquals("1.0.4", BuildConfig.VERSION_NAME)
        assertEquals(5, BuildConfig.VERSION_CODE)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = AdDiagnosticStore.collectSnapshot(context, ads = null, localAdsAvailable = false)
        assertFalse(snapshot.managerAvailable)
        assertFalse(snapshot.localAdsProviderAvailable)
        assertEquals("Advertisement manager missing", snapshot.rootCauseSummary)
        assertEquals(10, snapshot.placements.size)

        val report = snapshot.toFormattedReport()
        assertTrue(report.contains("QA Build ID: ${BuildConfig.QA_BUILD_ID}"))
        assertTrue(report.contains("Version Name: 1.0.4"))
        assertTrue(report.contains("Version Code: 5"))
        assertTrue(report.contains("Manager Available: false"))

        composeRule.setContent {
            WeatherFlowTheme {
                AdDiagnosticsScreen(ads = null, onBack = {})
            }
        }
        composeRule.onNodeWithText("Ad diagnostics").assertIsDisplayed()
        composeRule.onNodeWithText("Advertisement manager missing").assertIsDisplayed()
        composeRule.onNodeWithText("Retry Ad Init").assertIsDisplayed()
        composeRule.onNodeWithText("Copy").assertIsDisplayed()
        composeRule.onNodeWithText("Share").assertIsDisplayed()
        composeRule.onNodeWithText("Export .txt").assertIsDisplayed()
    }
}
