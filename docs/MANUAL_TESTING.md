# WeatherFlow Manual Device Testing Checklist

1. **Edge-to-Edge & Bottom Navigation**
   - Verify on gesture navigation and 3-button navigation in both Day and Night/OLED themes.
   - Confirm the bottom navigation bar extends continuously to the physical bottom edge with no gap or disconnected strip.
   - Confirm system navigation bar icons/handle have proper contrast in Day and Night modes.

2. **Onboarding & Core Weather Flows**
   - Fresh install: verify onboarding is ad-free, GPS detection works, and manual worldwide search works.
   - Switch between saved cities on Places; verify no stale weather from the prior city appears.
   - Test Time Travel slider on Today and verify Home screen widgets remain on live weather.
   - Test offline mode (airplane mode) and confirm cached snapshot + offline banner appear without fake data.

3. **AdMob Test Ads & UMP Consent**
   - Confirm UMP consent form appears when required (EEA/test device).
   - Confirm inline Adaptive Banners, Native Advanced, and muted Native Video render cleanly in Day and Night themes without scroll jumps or overlapping controls.
   - Switch tabs 3+ times to verify Interstitial cadence (~90s cooldown) and verify navigation is never blocked.
   - Background app for >=30s and return to verify warm App Open ad.
   - In You screen, tap **"Watch an ad for 30 minutes without ads"**, complete the rewarded ad, verify remaining-time label appears and all ads stay suppressed across app restart for 30 minutes.
   - In Widgets Hub, tap Back to verify skippable Rewarded Interstitial offer dialog.
