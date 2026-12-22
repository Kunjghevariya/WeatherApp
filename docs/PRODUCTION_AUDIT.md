# WeatherFlow Production Audit

**Branch**: `feature/weatherflow-production-optimization-v2` (from `feature/weatherflow-ui-admob-qa` @ `9c69745`)

## 1. Critical Build & SDK Findings
- **Kotlin Metadata Mismatch**: `com.google.android.gms:play-services-ads:25.6.0` is compiled with Kotlin `2.4.0` metadata and fails `:app:compileDebugKotlin` under the project's Kotlin `2.2.10`. **Fix**: Use `play-services-ads:24.3.0` and `user-messaging-platform:3.2.0` (compatible with Kotlin `2.1+`/`2.2.x`).

## 2. Navigation & Edge-to-Edge Findings
- **Bottom Navigation & System Bar Contrast (`MainActivity.kt`, `MainScreen.kt`)**: `MainActivity` hardcodes `SystemBarStyle.dark(TRANSPARENT)` for both status and navigation bars regardless of day/night theme, and `MainScreen` applies `WindowInsets.statusBars` padding on `Scaffold` while `NavigationBar` uses `WindowInsets.navigationBars`. **Fix**: Dynamically adapt `SystemBarStyle` (light/dark) to `isDarkTheme`, ensure `Scaffold` `contentWindowInsets = WindowInsets(0)`, and keep `NavigationBar` background extending seamlessly to the physical bottom edge.

## 3. UI/UX & Design Findings
- **Excessive Pill Shapes & Nested Cards**: `StatusPill` (`RoundedCornerShape(999.dp)`), filter chips, and repeated per-hour `AtmosphericCard`s in `TimelineScreen` create visual clutter. **Fix**: Replace decorative `StatusPill` capsules with clean typography/inline accents or `6–10dp` subtle tags where genuinely needed; group `TimelineScreen` hourly rows into a unified card with dividers; polish `HomeScreen`, `PlannerScreen`, `PlacesScreen`, `YouScreen`, `WidgetsHubScreen`, `TrustCenterScreen`, `SettingsDialog`, `LocationOnboardingDialog`.
- **Developer/QA Copy in Production**: `YouScreen` subtitle mentions "alert testing". **Fix**: Remove QA/testing wording from production UI; keep simulation/test buttons strictly `BuildConfig.DEBUG`-only.

## 4. Performance, Networking & Database Findings
- **AQI & Cache Consistency (`WeatherRepository.kt`)**: Fresh-cache hits skip AQI or re-fetch alerts unnecessarily; AQI should be cached/parallelized with structured concurrency without blocking or duplicating concurrent requests.
- **LivingSkyBackground**: Ensure reusable `Path`/`Paint`/gradient allocations are cached and animations pause when lifecycle is not `STARTED` or `reducedMotion` is enabled.
- **Unused Legacy Code**: Root-level `src/` is unreferenced by `:app`; `app/src/main/java/com/example/NotificationManager.kt` is a 3-line legacy typealias (keep only if referenced by tests, otherwise clean up).
- **Room Database**: Preserve schema v7 and user data; avoid destructive schema changes.

## 5. AdMob & Monetization Findings (`ads/WeatherAds.kt`, `ads/Placements.kt`)
- **Banner `AdView` Reuse Bug**: Single `AdView` cached in `WeatherAds` is reparented across screens, breaking concurrent/transitioning banner mounts. **Fix**: Dedicated `BannerAdManager` where each mounted placement owns its own `AdView` lifecycle.
- **NativeAd Destruction Bug**: `AndroidView(onRelease = { it.destroy() })` destroys a shared `NativeAd` still held in `WeatherAds.cache`. **Fix**: Dedicated `NativeAdManager` with bounded per-placement inventory, ownership tracking, and safe disposal; theme-aware `NativeAdView` layout.
- **App Open & Interstitial Scheduling**: Warm return threshold is 60s (target: 30s) and fullscreen cooldown is 120s (target: 60s global, 90s interstitial, 3–4 meaningful transitions with ~500ms debounce).
- **Missing Paid-Event & Diagnostics**: Add `OnPaidEventListener`, load latency/failure tracking, jittered exponential backoff, and UMP consent-gated preloading.
