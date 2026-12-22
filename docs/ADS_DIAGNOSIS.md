# WeatherFlow AdMob v3 Root-Cause Diagnosis & Architecture

## 1. Root Causes Identified
1. **Late / Missing Inline Ads**: `preloadCoreInventory()` only preloaded fullscreen formats. Banners were not requested until `AdaptiveBannerPlacement` entered composition, and Native ads were requested lazily inside `nativeFor()`.
2. **Missing Rewarded Card**: `rewardedAd` was a plain nullable field that did not trigger Compose recomposition on load, and `AdChoicesRow()` hid the offer behind `if (ads.canReward)` at the bottom of `YouScreen`.
3. **Unreliable Widget Ad**: `WidgetsHubScreen` exit (`onBack`) triggered `widgetDone()` while `MainScreen` set `ads.safe = false` whenever `isWidgetsHubOpen` was true.
4. **Infrequent Interstitials & Cooldown Conflicts**: `INTERSTITIAL_COOLDOWN_MS` (90s) and `GLOBAL_FULLSCREEN_COOLDOWN_MS` (60s) were overly conservative, and `Rewarded` shared cooldown logic with automatic formats.

## 2. Changes Implemented
- **Observable State Engine (`WeatherAds.kt`, `AdConfig.kt`)**: Added `AdLifecycleState` (`IDLE`, `WAITING_FOR_CONSENT`, `INITIALIZING`, `LOADING`, `READY`, `SHOWING`, `FAILED`, `COOLDOWN`, `OFFLINE`, `REWARD_ACTIVE`, `EXPIRED`) exposed via `StateFlow` and `SnapshotStateMap`.
- **Separated Capability Flags**: Split `canRequestAds`, `canPreloadAds`, `canShowInlineAds`, `canShowAutomaticFullscreen`, and `canShowUserInitiatedReward`.
- **Priority Preloading (`preloadByPriority`)**: Uses `Semaphore(3)` to proactively preload Priority 1 (App Open, Interstitial, Rewarded) and Priority 2–4 inline banners & natives before screens open.
- **Placement-Scoped Banner Pool**: Each `AdPlacementKey` banner owns an independent `AdView` preloaded using `screenWidthDp - 32` and detached cleanly on `onDispose`.
- **Permanent `RewardedAdCard` (`ads/components/RewardedAdCard.kt`)**: Placed directly below the profile card on `YouScreen` with reactive `LOADING`, `READY`, `FAILED`, `OFFLINE`, and `REWARD_ACTIVE` states.
- **Intentional Widget Reward Flow (`WidgetsHubScreen.kt`, `WeatherAppWidgetProvider.kt`)**: Removed exit-triggered ads; added `RewardPurpose.PREMIUM_WIDGET_APPEARANCE` for `Aurora` and `Cyber` styles with `"Watch Ad & Add Widget"`, deferred continuation after ad dismissal + Activity resume, and `BroadcastReceiver` pin confirmation.
- **Tuned Frequency (`AdFrequencyManager.kt`)**: `NAVIGATION_THRESHOLD = 3`, `NAVIGATION_DEBOUNCE_MS = 350ms`, `INTERSTITIAL_COOLDOWN_MS = 45_000ms`, `GLOBAL_FULLSCREEN_COOLDOWN_MS = 30_000ms`, `WARM_RETURN_THRESHOLD_MS = 30_000ms`.

## 3. Windows Logcat Capture Command
```powershell
adb logcat -v time WF_ADS:D WF_ADS_LOAD:D WF_ADS_SHOW:D WF_ADS_REWARD:D WF_ADS_NAV:D WF_ADS_WIDGET:D WF_ADS_ERROR:W *:S
```
