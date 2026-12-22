# WeatherFlow AdMob Integration & Placement Strategy

All ad units currently use **official Google test IDs** (`App ID: ca-app-pub-3940256099942544~3347511713`).

## 1. Centralized Inventory (`AdConfig.kt`)
| Format | Test Unit ID | Expiration |
|---|---|---|
| App Open | `ca-app-pub-3940256099942544/9257395921` | 3h 50m |
| Adaptive Banner | `ca-app-pub-3940256099942544/9214589741` | Per-view lifecycle |
| Interstitial | `ca-app-pub-3940256099942544/1033173712` | 55m |
| Rewarded | `ca-app-pub-3940256099942544/5224354917` | 55m |
| Rewarded Interstitial | `ca-app-pub-3940256099942544/5354046379` | 55m |
| Native Advanced | `ca-app-pub-3940256099942544/2247696110` | 55m |
| Native Video (muted) | `ca-app-pub-3940256099942544/1044960115` | 55m |

## 2. Inline Placements
| Placement Key | Screen | Position & Conditions |
|---|---|---|
| `TODAY_PRIMARY_NATIVE` | Today (`HomeScreen`) | After `daily` (or `hourly` if `daily` hidden), when >=2 cards visible |
| `TODAY_MID_BANNER` | Today (`HomeScreen`) | After `metrics` (or `air_health`), when >=4 cards visible |
| `TODAY_LOWER_VIDEO` | Today (`HomeScreen`) | After `wardrobe` / `sun_moon` / `wind_pressure`, when >=6 cards visible |
| `TIMELINE_BANNER` | Forecast (`TimelineScreen`) | Below sunrise/sunset card, above hourly list |
| `TIMELINE_NATIVE` | Forecast (`TimelineScreen`) | After index 11 in hourly list when >=16 hours |
| `PLAN_VIDEO` | Plan (`PlannerScreen`) | Between current recommendation and `Other activities` |
| `PLAN_BANNER` | Plan (`PlannerScreen`) | Below `Other activities` when >=4 recommendations |
| `PLACES_BANNER` | Places (`PlacesScreen`) | Between saved locations and popular cities, only when `searchQuery` is blank and not searching |
| `YOU_BANNER` | You (`YouScreen`) | Between Customization and Accessibility sections |
| `WIDGETS_NATIVE` | Widgets Hub (`WidgetsHubScreen`) | Bottom of screen below widget configuration & pinning |

**Ad-Free Surfaces**: Onboarding, permission prompts, severe weather alerts, Time Travel preview, offline mode, Trust Center, Settings bottom sheet, Home customization sheet, active city search, Android home screen widgets, and notifications.

## 3. Fullscreen Scheduling & Cooldowns (`AdFrequencyManager.kt`)
- **Navigation Threshold**: 3 meaningful tab/screen transitions (`NAVIGATION_DEBOUNCE_MS = 500ms`)
- **Interstitial Cooldown**: `90_000ms` (90s)
- **Global Fullscreen Cooldown**: `60_000ms` (60s across App Open, Interstitial, Rewarded, Rewarded Interstitial)
- **Warm App Open Threshold**: `30_000ms` (30s in background; skipped on config change, permission dialogs, and ad clicks)
- **Rewarded Ad Break**: 30 minutes (`1_800_000ms`) persisted via `AdRewardStore`, suppressing all ad formats until expiration.
