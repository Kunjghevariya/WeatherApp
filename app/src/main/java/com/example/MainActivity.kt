package com.example

import androidx.core.content.edit
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.SolarCalculator
import com.example.domain.WeatherConditionType
import com.example.ui.WeatherViewModel
import com.example.ui.components.LivingSkyBackground
import com.example.ui.components.LocationOnboardingDialog
import com.example.ui.components.SkyIntensity
import com.example.ui.screens.MainScreen
import com.example.ui.theme.WeatherFlowTheme

// Re-export for backward compatibility
typealias MainTab = com.example.ui.screens.MainTab

class MainActivity : ComponentActivity() {
    private val weatherViewModel: WeatherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        val ads: com.example.ads.WeatherAds? = try {
            com.example.ads.WeatherAds(this)
        } catch (_: Exception) {
            null
        }
        setContent {
            var permissionPending by rememberSaveable { mutableStateOf(false) }
            val promptHistory = remember { getPreferences(MODE_PRIVATE) }
            val uiState by weatherViewModel.uiState.collectAsStateWithLifecycle()
            var skyIntensity by remember { mutableStateOf(SkyIntensity.IMMERSIVE) }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { _ -> permissionPending = false }

            // A denial must survive relaunch. A later explicit off/on choice can ask again.
            LaunchedEffect(uiState.isOnboarding, uiState.userSettings.notificationsEnabled, permissionPending) {
                if (uiState.isOnboarding || permissionPending) return@LaunchedEffect
                val asked = "asked_for_notifications"
                if (!uiState.userSettings.notificationsEnabled) {
                    promptHistory.edit { remove(asked) }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !promptHistory.getBoolean(asked, false) &&
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    promptHistory.edit { putBoolean(asked, true) }
                    permissionPending = true
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    return@LaunchedEffect
                }
                // Wait for the system prompt to close before showing a consent dialog.
                ads?.enableConsentForm()
            }
            LaunchedEffect(uiState.weatherData != null) {
                if (uiState.weatherData != null) {
                    ads?.markContentVisible()
                }
            }
            val activePoint = uiState.activeForecastPoint
            val targetTimeMillis = com.example.ui.forecastClock(activePoint?.epochMs)

            val city = uiState.currentCity
            val isDaytime = remember(
                activePoint?.isDaylight,
                city.latitude,
                city.longitude,
                city.timezoneId,
                targetTimeMillis
            ) {
                activePoint?.isDaylight ?: if (city.latitude != 0.0 || city.longitude != 0.0) {
                    SolarCalculator.calculate(
                        latitude = city.latitude,
                        longitude = city.longitude,
                        timezoneId = city.timezoneId,
                        targetTimeMillis = targetTimeMillis
                    ).isDaylight
                } else {
                    uiState.weatherData?.astronomy?.isSunUp ?: true
                }
            }

            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = when (uiState.userSettings.themeMode) {
                "day" -> false
                "night" -> true
                "system" -> systemDark
                else -> !isDaytime
            }

            androidx.compose.runtime.SideEffect {
                val insetsController = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                insetsController.isAppearanceLightStatusBars = false
                insetsController.isAppearanceLightNavigationBars = !isDarkTheme && uiState.userSettings.cardStyle != "oled"
                if (Build.VERSION.SDK_INT >= 29) {
                    window.isNavigationBarContrastEnforced = false
                }
            }

            WeatherFlowTheme(
                darkTheme = isDarkTheme,
                highContrast = uiState.userSettings.highContrast,
                cardStyle = uiState.userSettings.cardStyle,
                dynamicColor = false
            ) {
                val condition = activePoint?.conditionType
                    ?: uiState.weatherData?.current?.conditionType
                    ?: WeatherConditionType.CLEAR_DAY

                val symbolCode = activePoint?.symbolCode
                    ?: uiState.weatherData?.current?.symbolCode
                    ?: if (isDaytime) "clearsky_day" else "clearsky_night"

                val cloudCover = activePoint?.cloudCoverPercent
                    ?: uiState.weatherData?.current?.cloudCoverPercent
                    ?: 20

                val windSpeed = activePoint?.windSpeedKmh
                    ?: uiState.weatherData?.current?.windSpeedKmh
                    ?: 10.0

                LivingSkyBackground(
                    condition = condition,
                    isDaytime = isDaytime,
                    reducedMotion = uiState.userSettings.reducedMotion,
                    symbolCode = symbolCode,
                    latitude = city.latitude,
                    longitude = city.longitude,
                    timezoneId = city.timezoneId,
                    targetTimeMillis = targetTimeMillis,
                    cloudCoverPercent = cloudCover,
                    windSpeedKmh = windSpeed,
                    themeOverride = uiState.userSettings.themeMode,
                    intensity = if (uiState.isOnboarding) SkyIntensity.IMMERSIVE else skyIntensity
                ) {
                    if (uiState.isOnboarding) {
                        LocationOnboardingDialog(
                            viewModel = weatherViewModel
                        )
                    } else {
                        androidx.compose.runtime.CompositionLocalProvider(com.example.ads.LocalAds provides ads) {
                            MainScreen(
                                uiState = uiState,
                                viewModel = weatherViewModel,
                                onSkyIntensityChanged = { skyIntensity = it },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}
