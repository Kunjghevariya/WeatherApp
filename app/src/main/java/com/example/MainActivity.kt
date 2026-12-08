package com.example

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
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            val uiState by weatherViewModel.uiState.collectAsStateWithLifecycle()
            var skyIntensity by remember { mutableStateOf(SkyIntensity.IMMERSIVE) }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { _ -> }

            // Request notification permission contextually after onboarding when notifications are enabled
            LaunchedEffect(uiState.isOnboarding, uiState.userSettings.notificationsEnabled) {
                if (!uiState.isOnboarding &&
                    uiState.userSettings.notificationsEnabled &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    if (ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            val activePoint = uiState.activeForecastPoint
            val targetTimeMillis = remember(activePoint?.epochMs, uiState.weatherData?.freshness?.lastFetchedEpochMs) {
                val epoch = activePoint?.epochMs ?: 0L
                if (epoch > 0L) epoch else System.currentTimeMillis()
            }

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
