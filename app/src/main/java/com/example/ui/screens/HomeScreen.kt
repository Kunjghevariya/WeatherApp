package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ActivityCalculator
import com.example.domain.SmartInsightsEngine
import com.example.domain.SolarCalculator
import com.example.domain.WeatherAnalyticsCalculator
import com.example.domain.WeatherConditionType
import com.example.domain.WeatherIconService
import com.example.ui.WeatherUiState
import com.example.ui.WeatherViewModel
import com.example.ui.components.ActivityPlannerCard
import com.example.ui.components.AirQualityHealthWidget
import com.example.ui.components.AtmosphericCard
import com.example.ui.components.BarometerTrendWidget
import com.example.ui.components.DailyForecastCard
import com.example.ui.components.FreshnessBanner
import com.example.ui.components.HomeCustomizationSheet
import com.example.ui.components.HourlyTimelineCard
import com.example.ui.components.MetricCardsGrid
import com.example.ui.components.OfflineIndicatorBanner
import com.example.ui.components.RainWindowCard
import com.example.ui.components.SevereAlertsBanner
import com.example.ui.components.SmartHighlightsCard
import com.example.ui.components.SmartWardrobeWidget
import com.example.ui.components.StatusPill
import com.example.ui.components.SunMoonAstronomyWidget
import com.example.ui.components.TimeTravelScrubber
import com.example.ui.components.WeatherRadarWidget
import com.example.ui.components.WindCompassWidget
import com.example.ui.theme.WeatherFlowThemeTokens

enum class WeatherCategoryFilter(val label: String, val icon: ImageVector) {
    OVERVIEW("Overview", Icons.Default.GridView),
    FORECAST("Forecast", Icons.Default.Schedule),
    RAIN("Rain", Icons.Default.WaterDrop),
    AIR_QUALITY("Air quality", Icons.Default.Air),
    SUN_MOON("Sun & moon", Icons.Default.WbSunny),
    WIND("Wind", Icons.Default.Air),
    LIFESTYLE("Lifestyle", Icons.Default.Checkroom)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: WeatherUiState,
    viewModel: WeatherViewModel,
    onNavigateToPlaces: () -> Unit,
    onNavigateToTrustCenter: () -> Unit,
    onNavigateToPlanner: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToWidgets: () -> Unit = {},
    onNavigateToForecast: () -> Unit = {},
    scrollToTopSignal: Int = 0,
) {
    val weatherData = uiState.weatherData
    val userSettings = uiState.userSettings
    val tokens = WeatherFlowThemeTokens.colors
    val spacing = WeatherFlowThemeTokens.spacing
    val context = LocalContext.current

    var selectedFilter by remember { mutableStateOf(WeatherCategoryFilter.OVERVIEW) }
    var isMenuExpanded by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val previewPoint = if (uiState.isPreviewingForecast) uiState.activeForecastPoint else null
    val targetTimeMillis = com.example.ui.forecastClock(previewPoint?.epochMs)

    val solarState = remember(
        uiState.currentCity.latitude,
        uiState.currentCity.longitude,
        uiState.currentCity.timezoneId,
        targetTimeMillis / 60_000L
    ) {
        SolarCalculator.calculate(
            latitude = uiState.currentCity.latitude,
            longitude = uiState.currentCity.longitude,
            timezoneId = uiState.currentCity.timezoneId,
            targetTimeMillis = targetTimeMillis
        )
    }

    val effectiveCurrent = remember(weatherData?.current, previewPoint) {
        val live = weatherData?.current ?: return@remember null
        if (previewPoint == null) live
        else live.copy(
            temperatureC = previewPoint.temperatureC,
            feelsLikeC = previewPoint.feelsLikeC ?: previewPoint.temperatureC,
            conditionType = previewPoint.conditionType,
            conditionLabel = getConditionLabelFromType(previewPoint.conditionType),
            symbolCode = previewPoint.symbolCode,
            humidityPercent = previewPoint.humidityPercent,
            windSpeedKmh = previewPoint.windSpeedKmh,
            windDirectionDeg = previewPoint.windDirectionDeg,
            windCardinal = previewPoint.windCardinal,
            cloudCoverPercent = previewPoint.cloudCoverPercent ?: live.cloudCoverPercent,
            uvIndex = previewPoint.uvIndex ?: live.uvIndex,
            airPressureHpa = previewPoint.pressureHpa ?: live.airPressureHpa
        )
    }

    val displayTemp = effectiveCurrent?.let {
        formatTemp(it.temperatureC, userSettings.tempUnit)
    } ?: "--°"

    val displayFeelsLike = effectiveCurrent?.let {
        formatTemp(it.feelsLikeC, userSettings.tempUnit)
    } ?: "--°"

    val displayHigh = weatherData?.current?.let {
        formatTemp(it.maxTempTodayC, userSettings.tempUnit)
    } ?: "--°"

    val displayLow = weatherData?.current?.let {
        formatTemp(it.minTempTodayC, userSettings.tempUnit)
    } ?: "--°"

    val conditionLabel = effectiveCurrent?.conditionLabel ?: "Loading..."
    val symbolCode = effectiveCurrent?.symbolCode ?: "clearsky_day"
    val nextChange = weatherData?.current?.nextChangeDescription ?: "Updating forecast..."

    val effectiveAstronomy = remember(
        weatherData?.astronomy,
        uiState.currentCity.latitude,
        uiState.currentCity.longitude,
        uiState.currentCity.timezoneId,
        targetTimeMillis / 60_000L
    ) {
        if (uiState.currentCity.latitude != 0.0 || uiState.currentCity.longitude != 0.0) {
            WeatherAnalyticsCalculator.calculateAstronomy(
                latitude = uiState.currentCity.latitude,
                longitude = uiState.currentCity.longitude,
                timezoneId = uiState.currentCity.timezoneId,
                targetTimeMillis = targetTimeMillis
            )
        } else {
            weatherData?.astronomy
        }
    }

    val effectiveWardrobe = remember(effectiveCurrent, weatherData?.rainWindow, weatherData?.hourly, userSettings) {
        if (effectiveCurrent != null && weatherData != null) {
            WeatherAnalyticsCalculator.calculateWardrobe(
                current = effectiveCurrent,
                rainWindow = weatherData.rainWindow,
                hourly = weatherData.hourly,
                userSettings = userSettings
            )
        } else weatherData?.wardrobe
    }

    val effectiveWindDynamics = remember(effectiveCurrent, weatherData?.hourly) {
        if (effectiveCurrent != null && weatherData != null) {
            WeatherAnalyticsCalculator.calculateWindDynamics(effectiveCurrent, weatherData.hourly)
        } else weatherData?.windDynamics
    }

    val activityRecommendations = remember(weatherData, userSettings, uiState.currentCity.timezoneId) {
        if (weatherData != null) {
            ActivityCalculator.evaluateActivities(
                current = weatherData.current,
                hourly = weatherData.hourly,
                userSettings = userSettings,
                timezoneId = uiState.currentCity.timezoneId
            )
        } else emptyList()
    }

    val smartInsights = remember(
        effectiveCurrent,
        weatherData,
        effectiveAstronomy,
        uiState.activeAlerts,
        userSettings,
        uiState.extendedPrefs.conservativeAqiGuidance,
        previewPoint
    ) {
        if (effectiveCurrent != null && weatherData != null) {
            SmartInsightsEngine.generateInsights(
                current = effectiveCurrent,
                hourly = weatherData.hourly,
                rainWindow = weatherData.rainWindow,
                airQuality = weatherData.airQuality,
                astronomy = effectiveAstronomy,
                alerts = uiState.activeAlerts,
                userSettings = userSettings,
                conservativeAqiGuidance = uiState.extendedPrefs.conservativeAqiGuidance,
                isPreview = previewPoint != null,
                previewHourLabel = previewPoint?.hourLabel
            )
        } else emptyList()
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = { viewModel.refresh() },
        modifier = modifier
            .fillMaxSize()
            .testTag("swipe_refresh_layout")
            .testTag("pull_to_refresh_box")
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_screen_scroll"),
            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.lg)
        ) {
            // 1. Minimal Reference Top Header
            item(key = "home_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .heightIn(min = spacing.minTouchTarget)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onNavigateToPlaces() }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("current_city_header_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "Location",
                            tint = tokens.heroTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = uiState.currentCity.name,
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = tokens.heroTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = "Switch city",
                            tint = tokens.heroTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onNavigateToPlaces,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("home_add_location_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add or manage locations",
                                tint = tokens.heroTextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.22f),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { viewModel.toggleTemperatureUnit() }
                                .testTag("quick_temp_unit_toggle")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "°${userSettings.tempUnit}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = tokens.heroTextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { isMenuExpanded = true },
                                modifier = Modifier
                                    .size(42.dp)
                                    .testTag("home_overflow_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "More options",
                                    tint = tokens.heroTextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = isMenuExpanded,
                                onDismissRequest = { isMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Customize dashboard") },
                                    leadingIcon = { Icon(Icons.Default.DashboardCustomize, contentDescription = null) },
                                    onClick = {
                                        isMenuExpanded = false
                                        viewModel.setCustomizingHome(true)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Home screen widgets") },
                                    leadingIcon = { Icon(Icons.Default.Widgets, contentDescription = null) },
                                    onClick = {
                                        isMenuExpanded = false
                                        onNavigateToWidgets()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("App preferences") },
                                    leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null) },
                                    onClick = {
                                        isMenuExpanded = false
                                        onOpenSettings()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Data & trust center") },
                                    leadingIcon = { Icon(Icons.Default.VerifiedUser, contentDescription = null) },
                                    onClick = {
                                        isMenuExpanded = false
                                        onNavigateToTrustCenter()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share weather") },
                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                    onClick = {
                                        isMenuExpanded = false
                                        val current = weatherData?.current
                                        val temp = current?.let { formatTemp(it.temperatureC, userSettings.tempUnit) } ?: "--"
                                        val feels = current?.let { formatTemp(it.feelsLikeC, userSettings.tempUnit) } ?: "--"
                                        val cond = current?.conditionLabel ?: "WeatherFlow"
                                        val shareText = "Weather in ${uiState.currentCity.name}: $temp (Feels like $feels), $cond — via WeatherFlow"
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                            type = "text/plain"
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share Weather"))
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 2. Offline / Freshness Status
            if (uiState.isOffline || weatherData?.isOffline == true) {
                item(key = "offline_banner") {
                    val ageText = uiState.offlineAgeLabel.ifEmpty {
                        weatherData?.cachedAgeLabel?.ifEmpty { weatherData.freshness.latencyOrAgeText }
                            ?: "Cached snapshot"
                    }
                    OfflineIndicatorBanner(
                        ageLabel = ageText,
                        onRetryClick = { viewModel.refresh() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else if (weatherData != null) {
                item(key = "freshness_banner") {
                    FreshnessBanner(
                        freshness = weatherData.freshness,
                        isRefreshing = uiState.isRefreshing,
                        onRefreshClick = { viewModel.refresh() },
                        onTrustCenterClick = onNavigateToTrustCenter
                    )
                }
            }

            // 3. Immersive Current Weather Hero
            item(key = "weather_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weather_hero_section"),
                    contentAlignment = Alignment.Center
                ) {
                    if (weatherData != null && effectiveCurrent != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (previewPoint != null) {
                                    "Forecast preview • ${previewPoint.hourLabel}"
                                } else {
                                    "${solarState.localDateLabel} • ${solarState.localTimeLabel}"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = tokens.heroTextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                            )

                            AnimatedContent(
                                targetState = displayTemp,
                                transitionSpec = {
                                    val dur = if (userSettings.reducedMotion) 0 else 160
                                    fadeIn(tween(dur)) togetherWith fadeOut(tween(dur))
                                },
                                label = "HeroTemperature"
                            ) { tempText ->
                                Text(
                                    text = tempText,
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        color = tokens.heroTextPrimary,
                                        fontSize = 84.sp,
                                        fontWeight = FontWeight.Light
                                    )
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = WeatherIconService.getStandardizedIcon(symbolCode),
                                    contentDescription = conditionLabel,
                                    tint = tokens.heroTextPrimary,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .testTag("home_weather_material_icon")
                                )
                                Text(
                                    text = conditionLabel,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = tokens.heroTextPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Feels like $displayFeelsLike",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = tokens.heroTextSecondary)
                                )
                                Text(
                                    text = "•",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = tokens.heroTextSecondary)
                                )
                                Text(
                                    text = "H $displayHigh  L $displayLow",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = tokens.heroTextPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }

                            Text(
                                text = if (previewPoint != null) {
                                    "Wind ${previewPoint.windSpeedKmh.toInt()} km/h ${previewPoint.windCardinal} • Rain ${previewPoint.precipProbability}% • Humidity ${previewPoint.humidityPercent}%"
                                } else {
                                    nextChange
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = tokens.heroTextSecondary,
                                    textAlign = TextAlign.Center
                                ),
                                modifier = Modifier.padding(top = 4.dp, start = 16.dp, end = 16.dp)
                            )
                        }
                    } else if (uiState.isLoading) {
                        AtmosphericCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 110.dp, height = 56.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(tokens.cardSubtleSurface)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(width = 180.dp, height = 18.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(tokens.cardSubtleSurface)
                                )
                                Text(
                                    text = "Loading forecast for ${uiState.currentCity.name}...",
                                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textTertiary)
                                )
                            }
                        }
                    } else {
                        AtmosphericCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = "Forecast unavailable",
                                    tint = tokens.textTertiary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Unable to load weather",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = tokens.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Text(
                                    text = uiState.errorMessage ?: "Connect to the internet and tap retry, or select another city.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = tokens.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { viewModel.refresh() },
                                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Retry", color = Color(0xFF061326), fontWeight = FontWeight.SemiBold)
                                    }
                                    OutlinedButton(
                                        onClick = onNavigateToPlaces,
                                        border = BorderStroke(1.dp, tokens.cardBorder),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = tokens.accent)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Select city", color = tokens.textPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Severe Alerts Promoted Above Noncritical Content
            if (uiState.activeAlerts.isNotEmpty()) {
                item(key = "severe_alerts") {
                    SevereAlertsBanner(
                        alerts = uiState.activeAlerts,
                        onDismissAlert = { viewModel.dismissAlert(it) }
                    )
                }
            }

            // 5. Category Strip (kept compact below primary forecast flow)
            if (weatherData != null) {
                item(key = "category_strip") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WeatherCategoryFilter.values().forEach { filter ->
                            val isSelected = selectedFilter == filter
                            val bg = if (isSelected) tokens.selectedChipBg else tokens.unselectedChipBg
                            val fg = if (isSelected) tokens.selectedChipContent else tokens.unselectedChipContent
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = bg,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) tokens.selectedChipBg else tokens.cardBorder
                                ),
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { selectedFilter = filter }
                                    .testTag("filter_chip_${filter.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = filter.icon,
                                        contentDescription = null,
                                        tint = fg,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = filter.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = fg,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Dynamic Dashboard Cards (respecting saved cardOrder & hiddenCards)
            if (weatherData != null && effectiveCurrent != null) {
                val visibleCards = userSettings.cardOrder.filter {
                    !userSettings.hiddenCards.contains(it) && shouldShowCardForFilter(it, selectedFilter)
                }
                val primaryNativeAnchor = when {
                    "daily" in visibleCards -> "daily"
                    "hourly" in visibleCards -> "hourly"
                    else -> null
                }
                val midBannerAnchor = when {
                    "metrics" in visibleCards -> "metrics"
                    "air_health" in visibleCards -> "air_health"
                    else -> null
                }
                val lowerVideoAnchor = when {
                    "wardrobe" in visibleCards -> "wardrobe"
                    "sun_moon" in visibleCards -> "sun_moon"
                    "wind_pressure" in visibleCards -> "wind_pressure"
                    else -> null
                }

                visibleCards.forEach { cardId ->
                        when (cardId) {
                            "time_travel" -> if (weatherData.hourly.isNotEmpty()) {
                                item(key = "card_time_travel") {
                                    TimeTravelScrubber(
                                        hourlyList = weatherData.hourly,
                                        selectedHourIndex = uiState.selectedTimeTravelHourIndex,
                                        tempUnit = userSettings.tempUnit,
                                        sunriseLabel = effectiveAstronomy?.sunriseTime,
                                        sunsetLabel = effectiveAstronomy?.sunsetTime,
                                        reducedMotion = userSettings.reducedMotion,
                                        onHourChanged = { viewModel.setTimeTravelHour(it) }
                                    )
                                }
                            }
                            "hourly" -> {
                                item(key = "card_hourly") {
                                    HourlyTimelineCard(
                                        hourlyList = weatherData.hourly,
                                        selectedHourIndex = uiState.selectedTimeTravelHourIndex,
                                        tempUnit = userSettings.tempUnit,
                                        windUnit = userSettings.windUnit,
                                        onHourSelected = { idx ->
                                            viewModel.setTimeTravelHour(if (idx == 0) null else idx)
                                        },
                                        onViewFullForecast = onNavigateToForecast
                                    )
                                }
                                if (primaryNativeAnchor == "hourly" && visibleCards.size >= 2) {
                                    item(key = "ads_TODAY_PRIMARY_NATIVE") {
                                        com.example.ads.Placement(com.example.ads.AdPlacementKey.TODAY_PRIMARY_NATIVE)
                                    }
                                }
                            }
                            "rain_window" -> item(key = "card_rain_window") {
                                RainWindowCard(
                                    rainWindow = weatherData.rainWindow,
                                    precipUnit = userSettings.precipUnit
                                )
                            }
                            "daily" -> {
                                item(key = "card_daily") {
                                    DailyForecastCard(
                                        dailyList = weatherData.daily,
                                        tempUnit = userSettings.tempUnit
                                    )
                                }
                                if (primaryNativeAnchor == "daily" && visibleCards.size >= 2) {
                                    item(key = "ads_TODAY_PRIMARY_NATIVE") {
                                        com.example.ads.Placement(com.example.ads.AdPlacementKey.TODAY_PRIMARY_NATIVE)
                                    }
                                }
                                if (smartInsights.isNotEmpty() && selectedFilter == WeatherCategoryFilter.OVERVIEW) {
                                    item(key = "smart_highlights") {
                                        SmartHighlightsCard(
                                            insights = smartInsights,
                                            isPreview = previewPoint != null
                                        )
                                    }
                                }
                            }
                            "metrics" -> {
                                item(key = "card_metrics") {
                                    MetricCardsGrid(
                                        current = effectiveCurrent,
                                        windUnit = userSettings.windUnit,
                                        tempUnit = userSettings.tempUnit
                                    )
                                }
                                if (midBannerAnchor == "metrics" && visibleCards.size >= 4) {
                                    item(key = "ads_TODAY_MID_BANNER") {
                                        com.example.ads.Placement(com.example.ads.AdPlacementKey.TODAY_MID_BANNER)
                                    }
                                }
                            }
                            "air_health" -> if (weatherData.airQuality != null) {
                                item(key = "card_air_health") {
                                    AirQualityHealthWidget(
                                        airQuality = weatherData.airQuality,
                                        conservativeGuidance = uiState.extendedPrefs.conservativeAqiGuidance,
                                        onConservativeGuidanceChanged = { enabled ->
                                            viewModel.updateExtendedPrefs(
                                                uiState.extendedPrefs.copy(conservativeAqiGuidance = enabled)
                                            )
                                        }
                                    )
                                }
                                if (midBannerAnchor == "air_health" && visibleCards.size >= 4) {
                                    item(key = "ads_TODAY_MID_BANNER") {
                                        com.example.ads.Placement(com.example.ads.AdPlacementKey.TODAY_MID_BANNER)
                                    }
                                }
                            }
                            "activity" -> if (activityRecommendations.isNotEmpty()) {
                                item(key = "card_activity") {
                                    ActivityPlannerCard(
                                        recommendations = activityRecommendations,
                                        selectedActivity = uiState.selectedActivity,
                                        onActivitySelected = { viewModel.selectActivity(it) },
                                        onTunePreferencesClick = onNavigateToPlanner
                                    )
                                }
                            }
                            "wardrobe" -> if (effectiveWardrobe != null) {
                                item(key = "card_wardrobe") {
                                    SmartWardrobeWidget(wardrobe = effectiveWardrobe)
                                }
                                if (lowerVideoAnchor == "wardrobe" && visibleCards.size >= 6) {
                                    item(key = "ads_TODAY_LOWER_VIDEO") {
                                        com.example.ads.Placement(com.example.ads.AdPlacementKey.TODAY_LOWER_VIDEO)
                                    }
                                }
                            }
                            "sun_moon" -> if (effectiveAstronomy != null) {
                                item(key = "card_sun_moon") {
                                    SunMoonAstronomyWidget(astronomy = effectiveAstronomy)
                                }
                                if (lowerVideoAnchor == "sun_moon" && visibleCards.size >= 6) {
                                    item(key = "ads_TODAY_LOWER_VIDEO") {
                                        com.example.ads.Placement(com.example.ads.AdPlacementKey.TODAY_LOWER_VIDEO)
                                    }
                                }
                            }
                            "wind_pressure" -> if (effectiveWindDynamics != null) {
                                item(key = "card_wind_pressure") {
                                    WindCompassWidget(
                                        current = effectiveCurrent,
                                        windDynamics = effectiveWindDynamics,
                                        windUnit = userSettings.windUnit
                                    )
                                }
                                if (lowerVideoAnchor == "wind_pressure" && visibleCards.size >= 6) {
                                    item(key = "ads_TODAY_LOWER_VIDEO") {
                                        com.example.ads.Placement(com.example.ads.AdPlacementKey.TODAY_LOWER_VIDEO)
                                    }
                                }
                            }
                            "barometer" -> if (weatherData.barometerTrend != null) {
                                item(key = "card_barometer") {
                                    BarometerTrendWidget(trend = weatherData.barometerTrend)
                                }
                            }
                            "radar" -> item(key = "card_radar") {
                                WeatherRadarWidget(
                                    current = effectiveCurrent,
                                    rainWindow = weatherData.rainWindow,
                                    cityName = uiState.currentCity.name,
                                    hourly = weatherData.hourly,
                                    precipUnit = userSettings.precipUnit,
                                    windUnit = userSettings.windUnit,
                                    onExploreForecast = onNavigateToForecast
                                )
                            }
                        }
                }
            }

            // 7. Attribution Footer
            item(key = "trust_footer") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onNavigateToTrustCenter() }
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Forecast data by MET Norway (CC BY 4.0) • Air quality by Open-Meteo",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = tokens.textTertiary,
                            textAlign = TextAlign.Center
                        )
                    )
                    Text(
                        text = "Open Data & Trust Center",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = tokens.accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }
    }

    if (uiState.isCustomizingHome) {
        HomeCustomizationSheet(
            uiState = uiState,
            viewModel = viewModel,
            onDismiss = { viewModel.setCustomizingHome(false) }
        )
    }
}

private fun shouldShowCardForFilter(cardId: String, filter: WeatherCategoryFilter): Boolean {
    return when (filter) {
        WeatherCategoryFilter.OVERVIEW -> true
        WeatherCategoryFilter.FORECAST -> cardId in setOf("time_travel", "hourly", "daily")
        WeatherCategoryFilter.RAIN -> cardId in setOf("rain_window", "radar", "hourly")
        WeatherCategoryFilter.AIR_QUALITY -> cardId == "air_health"
        WeatherCategoryFilter.SUN_MOON -> cardId == "sun_moon"
        WeatherCategoryFilter.WIND -> cardId in setOf("wind_pressure", "barometer", "metrics")
        WeatherCategoryFilter.LIFESTYLE -> cardId in setOf("activity", "wardrobe")
    }
}

private fun formatTemp(tempC: Double, unit: String): String {
    return if (unit == "F") "${((tempC * 9 / 5) + 32).toInt()}°" else "${tempC.toInt()}°"
}

private fun getConditionLabelFromType(type: WeatherConditionType): String {
    return when (type) {
        WeatherConditionType.CLEAR_DAY -> "Clear Sky"
        WeatherConditionType.CLEAR_NIGHT -> "Clear Night"
        WeatherConditionType.PARTLY_CLOUDY_DAY -> "Partly Cloudy"
        WeatherConditionType.PARTLY_CLOUDY_NIGHT -> "Partly Cloudy"
        WeatherConditionType.CLOUDY -> "Overcast"
        WeatherConditionType.LIGHT_RAIN -> "Light Rain"
        WeatherConditionType.HEAVY_RAIN -> "Heavy Rain"
        WeatherConditionType.THUNDERSTORM -> "Thunderstorms"
        WeatherConditionType.SNOW -> "Snow"
        WeatherConditionType.SLEET -> "Sleet"
        WeatherConditionType.FOG -> "Fog"
        WeatherConditionType.WINDY -> "Breezy"
    }
}
