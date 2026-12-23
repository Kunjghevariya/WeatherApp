package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.ActivityCalculator
import com.example.domain.WeatherIconService
import com.example.notification.ActivityReminderScheduler
import com.example.ui.WeatherUiState
import com.example.ui.WeatherViewModel
import com.example.ui.components.ActivitySelectorRow
import com.example.ui.components.AtmosphericBarChart
import com.example.ui.components.AtmosphericCard
import com.example.ui.components.CardSectionHeader
import com.example.ui.components.ChartBarItem
import com.example.ui.components.ChartLegendItem
import com.example.ui.components.ExpandableDetailSection
import com.example.ui.components.StatusPill
import com.example.ui.components.activityScoreColor
import com.example.ui.components.activityVectorIcon
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WeatherFlowThemeTokens

@Composable
fun PlannerScreen(
    uiState: WeatherUiState,
    viewModel: WeatherViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    scrollToTopSignal: Int = 0,
) {
    val weatherData = uiState.weatherData
    val settings = uiState.userSettings
    val tokens = WeatherFlowThemeTokens.colors
    val spacing = WeatherFlowThemeTokens.spacing
    val context = LocalContext.current

    var minTemp by remember(settings.idealTempMin) { mutableFloatStateOf(settings.idealTempMin) }
    var maxTemp by remember(settings.idealTempMax) { mutableFloatStateOf(settings.idealTempMax.coerceAtLeast(settings.idealTempMin + 2f)) }
    var maxWind by remember(settings.maxWindTolerance) { mutableFloatStateOf(settings.maxWindTolerance) }
    var maxRain by remember(settings.maxRainTolerance) { mutableFloatStateOf(settings.maxRainTolerance) }
    var showComfortLimits by remember { mutableStateOf(false) }
    var reminderStatus by remember { mutableStateOf<String?>(null) }
    var inspectedBarIndex by remember(uiState.selectedActivity, uiState.currentCity.id) { mutableIntStateOf(0) }

    val listState = rememberLazyListState()
    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val effectiveSettings = remember(settings, minTemp, maxTemp, maxWind, maxRain) {
        settings.copy(
            idealTempMin = minTemp,
            idealTempMax = maxTemp,
            maxWindTolerance = maxWind,
            maxRainTolerance = maxRain
        )
    }

    val recommendations = remember(weatherData, effectiveSettings, uiState.currentCity.timezoneId) {
        if (weatherData != null) {
            ActivityCalculator.evaluateActivities(
                current = weatherData.current,
                hourly = weatherData.hourly,
                userSettings = effectiveSettings,
                timezoneId = uiState.currentCity.timezoneId
            )
        } else emptyList()
    }

    val ads = com.example.ads.LocalAds.current
    val currentRec = recommendations.firstOrNull { it.activity == uiState.selectedActivity }
        ?: recommendations.firstOrNull()

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("planner_screen_list"),
        contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.cardSpacing)
    ) {
        item(key = "plan_header") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Plan",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = tokens.heroTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = "Best times for your activities in ${uiState.currentCity.name}",
                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.heroTextSecondary)
                )
            }
        }

        // Shared Activity Selector Row
        item(key = "activity_selector") {
            ActivitySelectorRow(
                selectedActivity = uiState.selectedActivity,
                onActivitySelected = { viewModel.selectActivity(it) },
                testTagPrefix = "planner_chip_",
                modifier = Modifier.testTag("planner_activity_chips")
            )
        }

        if (currentRec != null) {
            val currentRatingColor = activityScoreColor(currentRec.ratingLabel)
            val bestWindowRating = ActivityCalculator.classifyScore(currentRec.bestWindowScore)
            val bestWindowColor = activityScoreColor(bestWindowRating)

            // 1. Current Weather & Score vs. Best Upcoming Window (clearly separated)
            item(key = "current_recommendation") {
                AtmosphericCard(
                    elevated = true,
                    modifier = Modifier.testTag("planner_recommendation_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = activityVectorIcon(currentRec.activity),
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = currentRec.activity.displayName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = tokens.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Text(
                                    text = "Now: ${weatherData?.current?.conditionLabel ?: "--"} • ${formatPlanTemp(weatherData?.current?.temperatureC, settings.tempUnit)}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            StatusPill(
                                text = "${currentRec.scorePercent}/100 • ${currentRec.ratingLabel}",
                                color = currentRatingColor
                            )
                            Text(
                                text = "Current weather score",
                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                            )
                        }
                    }

                    // Best Upcoming Window Box (associated strictly with its own future time & weather)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.cardSubtleSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("planner_weather_context_badge")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = tokens.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Best upcoming time",
                                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                                        )
                                        Text(
                                            text = currentRec.bestWindowLabel,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                color = tokens.textPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                    }
                                }

                                StatusPill(
                                    text = "${currentRec.bestWindowScore}/100 • $bestWindowRating",
                                    color = bestWindowColor
                                )
                            }

                            if (currentRec.bestWindowSummary.isNotBlank()) {
                                val windowSymbol = currentRec.hourlyScores
                                    .getOrNull(currentRec.bestWindowStartIndex)
                                    ?.symbolCode ?: "clearsky_day"
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = WeatherIconService.getStandardizedIcon(windowSymbol),
                                        contentDescription = null,
                                        tint = WeatherIconService.getIconTint(windowSymbol),
                                        modifier = Modifier
                                            .size(16.dp)
                                            .testTag("planner_weather_icon")
                                    )
                                    Text(
                                        text = "Forecast during window: ${currentRec.bestWindowSummary}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                                    )
                                }
                            }

                            if (currentRec.practicalDaytimeWindowLabel.isNotBlank()) {
                                Text(
                                    text = "Daytime option: ${currentRec.practicalDaytimeWindowLabel}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = tokens.accent,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            } else if (currentRec.alternativeWindowLabel.isNotBlank()) {
                                Text(
                                    text = "Another good time: ${currentRec.alternativeWindowLabel}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                                )
                            }
                        }
                    }

                    // 2. Interactive Hourly Suitability Chart (0-100 scale, labels below, semantic legend)
                    if (currentRec.hourlyScores.isNotEmpty()) {
                        val chartSlice = remember(currentRec.hourlyScores) { currentRec.hourlyScores.take(12) }
                        val barItems = remember(chartSlice, currentRec.bestWindowStartIndex, currentRec.bestWindowEndIndex) {
                            chartSlice.mapIndexed { idx, hs ->
                                val barColor = when {
                                    hs.scorePercent >= 75 -> SuccessGreen
                                    hs.scorePercent >= 50 -> WarningAmber
                                    else -> DangerRed
                                }
                                val inBest = idx in currentRec.bestWindowStartIndex..currentRec.bestWindowEndIndex
                                ChartBarItem(
                                    label = hs.hourLabel.take(2),
                                    dateLabel = hs.dateLabel,
                                    value = hs.scorePercent.toFloat(),
                                    color = barColor,
                                    isRecommended = inBest
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Hourly weather score",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = tokens.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ChartLegendItem(color = SuccessGreen, label = "Good")
                                    ChartLegendItem(color = WarningAmber, label = "Fair")
                                    ChartLegendItem(color = DangerRed, label = "Poor")
                                }
                            }

                            AtmosphericBarChart(
                                items = barItems,
                                yMax = 100f,
                                yTicks = listOf(0f, 25f, 50f, 75f, 100f),
                                unitSuffix = "",
                                selectedIndex = inspectedBarIndex,
                                onSelectIndex = { inspectedBarIndex = it },
                                chartDescription = "Hourly activity weather score chart from 0 to 100"
                            )

                            val inspected = chartSlice.getOrNull(inspectedBarIndex.coerceIn(0, chartSlice.lastIndex))
                            if (inspected != null) {
                                val inspCategory = ActivityCalculator.classifyScore(inspected.scorePercent)
                                val inspColor = activityScoreColor(inspCategory)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = tokens.cardSubtleSurface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${inspected.dateLabel}, ${inspected.hourLabel}",
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    color = tokens.textPrimary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            )
                                            StatusPill(
                                                text = "${inspected.scorePercent}/100 • $inspCategory",
                                                color = inspColor
                                            )
                                        }
                                        Text(
                                            text = "${formatPlanTemp(inspected.temperatureC, settings.tempUnit)} • Chance of rain ${inspected.precipProbability}% • Wind ${formatPlanWind(inspected.windSpeedKmh, settings.windUnit)}",
                                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                                        )
                                        if (inspected.reasons.isNotEmpty()) {
                                            Text(
                                                text = "Why this time? ${inspected.reasons.joinToString(" • ")}",
                                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Optional Future Activity Window Reminder
                    if (currentRec.bestWindowEpochMs > System.currentTimeMillis()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = tokens.accentSoft,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    val scheduled = ActivityReminderScheduler.scheduleReminder(
                                        context = context,
                                        activityName = currentRec.activity.displayName,
                                        windowLabel = currentRec.bestWindowLabel,
                                        cityName = uiState.currentCity.name,
                                        triggerAtMillis = currentRec.bestWindowEpochMs
                                    )
                                    reminderStatus = if (scheduled) {
                                        "Reminder set for ${currentRec.bestWindowLabel} (approximate timing under Android battery settings)."
                                    } else {
                                        "Could not schedule reminder for this window."
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Remind me: ${currentRec.bestWindowLabel}",
                                    style = MaterialTheme.typography.labelLarge.copy(color = tokens.accent)
                                )
                            }
                        }
                        if (reminderStatus != null) {
                            Text(
                                text = reminderStatus!!,
                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                            )
                        }
                    }

                    HorizontalDivider(color = tokens.divider)

                    Text(
                        text = "Current weather conditions",
                        style = MaterialTheme.typography.labelLarge.copy(color = tokens.textPrimary)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        currentRec.factors.forEach { factor ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (factor.isPositive) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (factor.isPositive) SuccessGreen else WarningAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = factor.text,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = if (factor.isPositive) tokens.textSecondary else WarningAmber
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // All Activities Summary
        if (recommendations.size > 1) {
            item(key = "ads_PLAN_VIDEO") {
                com.example.ads.Placement(com.example.ads.AdPlacementKey.PLAN_VIDEO)
            }
            item(key = "all_activities_summary") {
                AtmosphericCard {
                    CardSectionHeader(
                        title = "Other activities",
                        icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                        subtitle = "Tap any activity to inspect"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recommendations.filter { it.activity != uiState.selectedActivity }.forEach { rec ->
                            val rColor = activityScoreColor(rec.ratingLabel)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = tokens.cardSubtleSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { viewModel.selectActivity(rec.activity) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = activityVectorIcon(rec.activity),
                                            contentDescription = null,
                                            tint = tokens.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = rec.activity.displayName,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    color = tokens.textPrimary,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            )
                                            Text(
                                                text = "Best: ${rec.bestWindowLabel}",
                                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                                            )
                                        }
                                    }
                                    StatusPill(text = "${rec.scorePercent}/100", color = rColor)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Lower inline banner when sufficient content exists
        if (recommendations.size >= 4) {
            item(key = "ads_PLAN_BANNER") {
                com.example.ads.Placement(com.example.ads.AdPlacementKey.PLAN_BANNER)
            }
        }

        // Expandable Preferred Temperature & Limits
        item(key = "comfort_limits") {
            AtmosphericCard(modifier = Modifier.testTag("planner_preference_tuning_card")) {
                ExpandableDetailSection(
                    title = "Preferred temperature & limits",
                    expanded = showComfortLimits,
                    onToggle = { showComfortLimits = !showComfortLimits }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Adjust your comfort range",
                                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                            )
                        }
                        TextButton(
                            onClick = {
                                viewModel.updateSettings(effectiveSettings)
                                ads?.onNavigationTransition(eligibleBreak = true)
                            },
                            modifier = Modifier.testTag("save_preferences_button")
                        ) {
                            Text("Save", color = tokens.accent, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    val isF = settings.tempUnit == "F"
                    val displayMin = if (isF) "${((minTemp * 9 / 5) + 32).toInt()}°F" else "${minTemp.toInt()}°C"
                    val displayMax = if (isF) "${((maxTemp * 9 / 5) + 32).toInt()}°F" else "${maxTemp.toInt()}°C"

                    SliderRow(
                        label = "Minimum preferred temperature",
                        valueText = displayMin,
                        value = minTemp,
                        range = 0f..25f,
                        onValueChange = { next ->
                            minTemp = next
                            if (maxTemp < next + 2f) {
                                maxTemp = (next + 2f).coerceAtMost(38f)
                            }
                        }
                    )
                    SliderRow(
                        label = "Maximum preferred temperature",
                        valueText = displayMax,
                        value = maxTemp,
                        range = 14f..38f,
                        onValueChange = { next ->
                            maxTemp = next.coerceAtLeast(minTemp + 2f)
                        }
                    )
                    SliderRow(
                        label = "Maximum wind",
                        valueText = "${maxWind.toInt()} km/h",
                        value = maxWind,
                        range = 10f..50f,
                        onValueChange = { maxWind = it }
                    )
                    SliderRow(
                        label = "Maximum chance of rain",
                        valueText = "${maxRain.toInt()}%",
                        value = maxRain,
                        range = 0f..50f,
                        onValueChange = { maxRain = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val tokens = WeatherFlowThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary))
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold)
            )
        }
        val slider = remember(range) { SliderState(value, trackRange = range) }
        slider.value = value
        Slider(
            state = slider,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = tokens.accent,
                activeTrackColor = tokens.accent,
                inactiveTrackColor = tokens.textPrimary.copy(alpha = 0.16f)
            )
        )
    }
}

private fun formatPlanTemp(tempC: Double?, unit: String): String {
    if (tempC == null) return "--"
    return if (unit == "F") "${((tempC * 9 / 5) + 32).toInt()}°F" else "${tempC.toInt()}°C"
}

private fun formatPlanWind(speedKmh: Double, unit: String): String {
    return when (unit) {
        "mph" -> "${(speedKmh * 0.621371).toInt()} mph"
        "ms" -> "${(speedKmh / 3.6).toInt()} m/s"
        else -> "${speedKmh.toInt()} km/h"
    }
}
