# WeatherFlow Release Report

- **Branch**: `feature/weatherflow-production-optimization-v2`
- **Application ID**: `com.osquareapps.weather`
- **Version**: `1.0.2` (`versionCode = 3`)
- **Primary Release APK**: `app/build/outputs/apk/release/app-release.apk`
- **Copied Release APK**: `release-output/WeatherFlow-Release-TestAds.apk`
- **APK Size**: `7,654,257` bytes
- **SHA-256**: `7CB3AFC59960D94DEA807A3D54C372A1F82097EDDB50C3FFBB35641EFE05ADFC`
- **Signature Verification (`apksigner`)**: Verified (v2 scheme, `CN=WeatherFlow, OU=Mobile, O=OSquareApps`, RSA 2048-bit)
- **AdMob App ID**: `ca-app-pub-3940256099942544~3347511713` (Official Google Test ID)

## Verification Summary
- `:app:testDebugUnitTest`: **Passed** (all unit & Robolectric tests including `BreakPolicyTest` for AdConfig, AdFrequencyManager, and AdRewardStore)
- `:app:lintDebug`: **Passed**
- `:app:lintRelease`: **Passed**
- `:app:assembleRelease`: **Passed** (R8 minification & resource shrinking enabled)

## Production Blockers Before Play Store Launch
1. Replace official Google test AdMob App ID and unit IDs with production AdMob IDs and configure UMP privacy messages in the AdMob console.
2. Resolve commercial licensing for Open-Meteo APIs (`https://open-meteo.com/en/terms`) before enabling real ads.
3. Deploy updated `public/privacy.html` and `public/app-ads.txt` to Firebase Hosting.
4. Perform manual device testing per `docs/MANUAL_TESTING.md` (runtime ad fill, UMP form, gesture/3-button nav, and reward persistence cannot be verified without a physical device).
