# WeatherFlow Cross-Device AdMob Root-Cause Analysis (v5)

## 1. Confirmed Implementation Defects Fixed
1. **One-Shot `WeatherAds.start()` Lockout**: `started = true` blocked all future consent/SDK initialization attempts if the initial UMP request failed (e.g., offline cold start or captive portal). Replaced with `AdSdkCoordinator` state machine (`ConsentState`).
2. **Stale Consent Recovery**: `NetworkCallback.onAvailable` previously called `refreshConsentAndInit()` (reading stale `consentInfo.canRequestAds()`) instead of triggering a fresh `requestConsentInfoUpdate()`. Now `AdNetworkMonitor` triggers `requestConsentAndInit()` whenever usable connectivity returns.
3. **Weather State Coupled to Ad Eligibility**: `MainScreen` suppressed `inlineSafe` when `uiState.isLoading`, `uiState.isOffline`, or `uiState.weatherData == null`. Inline ad eligibility is now decoupled from weather API failures and offline cached weather.
4. **Unbounded Async Preload Burst & Stuck `pendingKeys`**: `preloadSemaphore.withPermit` released permits before async ad callbacks completed, and hung requests could leave `pendingKeys` populated. Added `armRequestTimeout(20s)` to release stuck requests safely.
5. **Process-Level SDK Init & Activity Recreation**: Moved `MobileAds.initialize` into singleton `AdSdkCoordinator` with `Mutex` + `withTimeoutOrNull(15_000L)` and `WeakReference<Activity>`.
6. **Auto Backup Reward Restore Protection**: Excluded `weather_ad_breaks.xml` from `backup_rules.xml` & `data_extraction_rules.xml`, and rejected far-future corrupted timestamps in `AdRewardStore`.
7. **Network Validation**: `AdNetworkMonitor` now handles `onAvailable`, `onCapabilitiesChanged`, `onLost`, and `onUnavailable`, tracking `NET_CAPABILITY_INTERNET`, `NET_CAPABILITY_VALIDATED`, `NET_CAPABILITY_CAPTIVE_PORTAL`, and transport type.

## 2. Suspected External Device-Specific Causes (Verify via Diagnostics)
- Private DNS / Ad-blocking DNS (e.g. AdGuard DNS, NextDNS) or VPN blocking `googleads.g.doubleclick.net`.
- Outdated/missing Google Play Services or Android System WebView on specific devices.
- Captive portal Wi-Fi or OEM background data restrictions.

## 3. Exporting Diagnostics on a Device Where Ads Fail
1. Open **You** tab → **Privacy & about WeatherFlow**.
2. Tap **`WeatherFlow (v1.0.2)`** **7 times** to open **Ad Diagnostics**.
3. Tap **Copy** or **Share** (or **Retry** to re-run UMP + SDK init).
4. **Windows Logcat Capture**:
   ```powershell
   adb logcat -v time WF_ADS:D WF_ADS_LOAD:D WF_ADS_SHOW:D WF_ADS_REWARD:D WF_ADS_NAV:D WF_ADS_WIDGET:D WF_ADS_ERROR:W *:S
   ```
