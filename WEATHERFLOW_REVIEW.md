# WeatherFlow release review

Base f05e8b4. This branch is for device QA only. No production ad IDs. No Android build or profiling performed in the authoring environment. Reviewed 17 supplied images, the five primary Compose destinations, secondary flows, and supporting sources from the GitHub connector. The connector snapshot is partial. A complete file inventory, unused-resource sweep and instrumented verification remain outstanding.

## Screen review

| Screens | Change or decision | Verify |
|---|---|---|
| Onboarding (1) | Increased contrast of city search and privacy text. No ad request during onboarding. | GPS denied, manual lookup, small screen, large type, notification permission before consent. |
| Today (2–6) | Internal navigation inset, opaque bottom surface, filled selected icons, smaller filter corners and text statuses. Standard native after daily forecast when Overview has insights. | Hidden/reordered cards, live versus preview, alert priority, screenshots at sunrise and midnight. Confirm no scroll jump when a creative arrives. |
| Forecast (7–8) | Compact chart selectors and adaptive banner before hourly breakdown. | Check horizontal interaction, timestamp selection, units and banner fit in split-screen. |
| Plan (9–11) | Plain score labels, muted native video before other activities. | Compare times across time zones, chart tap, reminder and Save. Very similar scores warrant a separate calculator review. No score changes made. |
| Places (12) | Clear prior city's data on location switch. Keep search, GPS and results ad free. | Switch A → B offline without cache, then reconnect. Try rapid A → B → A. Same-city refresh should retain its snapshot. |
| You (13–14,17) | Optional rewarded offer and UMP options when required. Settings test button debug only. | Verify reward once and 30-minute suppression across restart. Check consent withdrawal, orientation and dark theme. |
| Trust (15–16) | Debug-only alert simulator. | Confirm release lacks test controls. Verify license, stale state, provider links. |
| Widget hub, customization and settings | Code review only where screenshots were missing. Widget toolbar return can offer a skippable rewarded interstitial once per activity. | Verify system Back, widget pinning, three widget formats and live-only updates during preview. |

## Advertising and performance

- A fourth distinct transition enables an interstitial at a later suitable break, including returning from Forecast or Plan to Today or saving Plan limits. Repeated tab taps scroll normally. Fullscreen impressions reset the counter. Two-minute cooldown for automatic formats. Warm app open requires at least one minute away. Cold opens proceed directly to content.
- Test with no fill, slow connection, rotation, notification entry, background while ad is open, and app return after an ad click. No deferred fullscreen on load. Verify no app-open over dialogs or urgent alerts, no duplicate inventory, and no overlapping fullscreens. Check impressions and paid callbacks in a staging account before relying on revenue. Test creatives generate no revenue.
- Profile startup, frame times while scrolling Living Sky, native video memory and battery on a low-memory API 24 device and API 36. Measure network requests on fresh-cache hits. They can still request alerts and AQI. Offline fallback now skips a second network request. Keep stale data visibly labeled.
- Clock now advances in the foreground. Preview uses the selected instant. Verify cross-city daylight transitions and widgets. Simulate process death, location permission revocation, and Room restore. Room v7 still uses destructive migration fallback. Supply explicit migration paths and test saved cities before any schema change.
- Confirm scheduled notification behavior when the process is dead. A preference or channel alone does not prove delivery. Verify quiet hours and duplicate suppression.

## Before release

1. Configure Android SDK 36.1 and the existing signing credentials externally. Removed fallback passwords were in source history. Assess key exposure and rotate affected secrets through the appropriate Play signing procedure. Never commit keystores or passwords.
2. Run on Windows from repository root with the project's Gradle wrapper and configured JDK.

       .\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
       .\gradlew.bat :app:connectedDebugAndroidTest
       .\gradlew.bat :app:lintRelease :app:bundleRelease

3. Verify debug and minified release installs. Compare launch, memory and frame metrics to the base commit. Check the merged manifest and SDK disclosures. Test gesture and three-button navigation, landscape, 200% fonts, high contrast, reduced motion and OLED.
4. Resolve commercial access for both Open-Meteo services before monetizing. See https://open-meteo.com/en/terms . Keep paid API keys off the device. Review other provider attribution, usage and identification requirements.
5. Configure UMP messages with your own AdMob app. Test EEA and other regions on registered test devices. Verify app-ads.txt publisher ownership and hosting, Play Data safety, privacy page, analytics configuration, age settings and consent. Privacy source was edited only, not deployed. Use real app and unit IDs only in an independently verified production configuration. Update the test-ID assertion to enforce the debug variant. Increment versionCode before upload. Never click live ads to test them.
