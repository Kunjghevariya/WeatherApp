# WeatherFlow — Google Play Store Production & ASO Kit

**Package Name:** `com.osquareapps.weather`  
**Developer Name:** `O Square Apps`  
**Official Developer Website:** `https://weatherflow-3f663.web.app/`  
**Privacy Policy URL:** `https://weatherflow-3f663.web.app/privacy.html`  
**How to Use Guide:** `https://weatherflow-3f663.web.app/how-to-use.html`  
**app-ads.txt URL:** `https://weatherflow-3f663.web.app/app-ads.txt`  
**AdMob Publisher ID:** `pub-7787849898368360`

---

## 1. Google Play Store Listing & ASO Metadata

### App Title (Max 30 characters)

WeatherFlow: City Forecast

### Short Description (Max 80 characters)

Choose a city, check the forecast and see when it was last updated.

### Full Description (Up to 4,000 characters)

Planning a walk or deciding when to head out? Search for a city and check the location shown above the forecast. You can choose a city manually if you prefer to leave location access off.

Compare forecast periods for the city you selected. Check the update time before relying on a reading, especially after a connection interruption or a change of city.

A saved forecast may be older than the conditions outside. Reconnect and check the timestamp again when you need a newer forecast.

WeatherFlow uses forecast data from MET Norway. Forecasts are estimates and can change. Check local authorities for weather warnings.

### Category

Weather. Verify the rating and the live listing for the intended track before submission.

## 2. Data safety review for the standard build

Review the installed artifact and SDK configuration with the release owner. Record the tested version, consent state and network observations before transferring answers into Play Console.

- Check manual city search with device location denied. Search terms go to Open-Meteo for geocoding. Forecast and air-quality requests can include coordinates. Test location granted, denied and revoked.
- Verify MET Norway attribution, displayed city and update time after a city change, a failed refresh and reconnecting.
- Inspect Firebase Analytics and Google Mobile Ads separately, including identifiers, app interactions, diagnostics, ad choices, recipients and retention. Record actual behavior before and after a choice. The build file alone cannot determine Play answers.
- Clearing app storage removes local data. Verify processor retention and requests for deletion separately.

## 3. AdMob app-ads.txt Setup & Verification

1. **File Location:**  
   The `app-ads.txt` file is located at the root of your developer web domain:  
   `https://weatherflow-3f663.web.app/app-ads.txt`
2. **Exact Content:**  
   ```text
   google.com, pub-7787849898368360, DIRECT, f08c47fec0942fa0
   ```
3. **Verification Steps:**  
   - In Google Play Console &gt; Store presence &gt; Store settings, set your **Website** to:  
     `https://weatherflow-3f663.web.app/`
   - In Google AdMob &gt; Apps &gt; View all apps &gt; **app-ads.txt**, confirm status. AdMob automatically crawls your website's `/app-ads.txt` within 24 hours.

---

## 4. Deploying Web Landing Page to Firebase Hosting

To publish your developer website, Privacy Policy, How-to-Use guide, and `app-ads.txt` to `https://weatherflow-3f663.web.app`:

```bash
# 1. Login to Firebase (one-time)
npx firebase-tools login

# 2. Deploy hosting from the project root
npx firebase-tools deploy --only hosting
```

All static files are pre-configured in `public/` and ready for instant deployment!
