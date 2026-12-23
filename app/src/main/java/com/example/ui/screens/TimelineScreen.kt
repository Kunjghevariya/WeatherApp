package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.HourlyPoint
import com.example.domain.SolarCalculator
import com.example.domain.WeatherIconService
import com.example.ui.WeatherUiState
import com.example.ui.WeatherViewModel
import com.example.ui.components.AtmosphericCard
import com.example.ui.components.AtmosphericLineChart
import com.example.ui.components.ChartLinePoint
import com.example.ui.components.StatusPill
import com.example.ui.theme.RainBlue
import com.example.ui.theme.WeatherFlowThemeTokens
import java.util.Locale

private enum class ForecastChartMetric(val label: String) {
    TEMPERATURE("Temperature"),
    RAIN("Rain"),
    WIND("Wind"),
    HUMIDITY("Humidity")
}

@Composable
fun TimelineScreen(
    uiState: WeatherUiState,
    viewModel: WeatherViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    scrollToTopSignal: Int = 0,
) {
    val weatherData = uiState.weatherData
    val hourlyList = remember(weatherData?.hourly) { weatherData?.hourly?.take(24).orEmpty() }
    val tempUnit = uiState.userSettings.tempUnit
    val windUnit = uiState.userSettings.windUnit
    val tokens = WeatherFlowThemeTokens.colors
    val spacing = WeatherFlowThemeTokens.spacing

    var selectedMetric by remember { mutableStateOf(ForecastChartMetric.TEMPERATURE) }
    val inspectedIndex = (uiState.selectedTimeTravelHourIndex ?: 0).coerceIn(0, (hourlyList.size - 1).coerceAtLeast(0))
    val inspectedPoint = hourlyList.getOrNull(inspectedIndex)
    val isPreviewing = uiState.isPreviewingForecast
    val listState = rememberLazyListState()

    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val solarState = remember(uiState.currentCity, inspectedPoint?.epochMs) {
        val targetMs = inspectedPoint?.epochMs?.takeIf { it > 0L } ?: System.currentTimeMillis()
        SolarCalculator.calculate(
            latitude = uiState.currentCity.latitude,
            longitude = uiState.currentCity.longitude,
            timezoneId = uiState.currentCity.timezoneId,
            targetTimeMillis = targetMs
        )
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("timeline_screen_list"),
        contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.lg)
    ) {
        // Screen Title Header (Root tab — no back arrow)
        item(key = "forecast_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Forecast",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            color = tokens.heroTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "${uiState.currentCity.name} • ${solarState.localDateLabel}",
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.heroTextSecondary)
                    )
                }
                if (isPreviewing) {
                    TextButton(
                        onClick = { viewModel.setTimeTravelHour(null) },
                        modifier = Modifier.testTag("timeline_reset_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Back to now",
                            tint = tokens.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Back to now", color = tokens.accent)
                    }
                }
            }
        }

        if (hourlyList.isEmpty()) {
            item(key = "forecast_empty") {
                AtmosphericCard {
                    Text(
                        text = "Hourly forecast data is currently unavailable.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textSecondary)
                    )
                }
            }
        } else {
            // Inspected Hour Card
            if (inspectedPoint != null) {
                item(key = "inspected_hour") {
                    val displayTemp = formatForecastTemp(inspectedPoint.temperatureC, tempUnit)
                    val displayWind = formatForecastWind(inspectedPoint.windSpeedKmh, windUnit)

                    AtmosphericCard(
                        elevated = true,
                        accentBorderColor = if (isPreviewing) tokens.accent else null,
                        modifier = Modifier.testTag("inspected_hour_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(tokens.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = WeatherIconService.getStandardizedIcon(inspectedPoint.symbolCode),
                                        contentDescription = inspectedPoint.conditionType.name,
                                        tint = WeatherIconService.getIconTint(inspectedPoint.symbolCode),
                                        modifier = Modifier
                                            .size(26.dp)
                                            .testTag("timeline_inspected_weather_icon")
                                    )
                                }
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (inspectedIndex == 0) "Now (${inspectedPoint.hourLabel})" else inspectedPoint.hourLabel,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                color = tokens.textPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                        if (isPreviewing) {
                                            StatusPill(text = "Preview", color = tokens.accent)
                                        }
                                    }
                                    Text(
                                        text = if (inspectedPoint.isDaylight) "Daylight" else "Night",
                                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                                    )
                                }
                            }

                            Text(
                                text = displayTemp,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    color = tokens.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }

                        HorizontalDivider(color = tokens.divider)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            ForecastMetricColumn(
                                label = "Rain",
                                value = "${inspectedPoint.precipProbability}% (${String.format(Locale.US, "%.1f", inspectedPoint.precipAmountMm)} mm)"
                            )
                            ForecastMetricColumn(
                                label = "Wind",
                                value = "$displayWind ${inspectedPoint.windCardinal}"
                            )
                            ForecastMetricColumn(
                                label = "Humidity",
                                value = "${inspectedPoint.humidityPercent}%"
                            )
                        }
                    }
                }
            }

            // Interactive Chart Card
            item(key = "interactive_chart") {
                AtmosphericCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ForecastChartMetric.values().forEach { metric ->
                            val isSelected = selectedMetric == metric
                            val chipBg = if (isSelected) tokens.selectedChipBg else tokens.unselectedChipBg
                            val chipFg = if (isSelected) tokens.selectedChipContent else tokens.unselectedChipContent
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = chipBg,
                                border = BorderStroke(1.dp, if (isSelected) tokens.selectedChipBg else tokens.cardBorder),
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { selectedMetric = metric }
                            ) {
                                Text(
                                    text = metric.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = chipFg,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    val values = remember(hourlyList, selectedMetric, tempUnit, windUnit) {
                        hourlyList.map { pt ->
                            when (selectedMetric) {
                                ForecastChartMetric.TEMPERATURE -> {
                                    if (tempUnit == "F") (pt.temperatureC * 9 / 5) + 32 else pt.temperatureC
                                }
                                ForecastChartMetric.RAIN -> pt.precipProbability.toDouble()
                                ForecastChartMetric.WIND -> {
                                    when (windUnit) {
                                        "mph" -> pt.windSpeedKmh * 0.621371
                                        "ms" -> pt.windSpeedKmh / 3.6
                                        else -> pt.windSpeedKmh
                                    }
                                }
                                ForecastChartMetric.HUMIDITY -> pt.humidityPercent.toDouble()
                            }
                        }
                    }

                    val minVal = values.minOrNull() ?: 0.0
                    val maxVal = values.maxOrNull() ?: 1.0
                    val unitSuffix = when (selectedMetric) {
                        ForecastChartMetric.TEMPERATURE -> "°"
                        ForecastChartMetric.RAIN -> "%"
                        ForecastChartMetric.WIND -> ""
                        ForecastChartMetric.HUMIDITY -> "%"
                    }

                    val chartColor = when (selectedMetric) {
                        ForecastChartMetric.TEMPERATURE -> tokens.accent
                        ForecastChartMetric.RAIN -> RainBlue
                        ForecastChartMetric.WIND -> Color(0xFF158A63)
                        ForecastChartMetric.HUMIDITY -> Color(0xFF6B72B8)
                    }

                    val linePoints = remember(hourlyList, values) {
                        hourlyList.mapIndexed { i, pt ->
                            ChartLinePoint(
                                label = pt.hourLabel.take(2),
                                value = values[i].toFloat()
                            )
                        }
                    }

                    val yMinF = if (selectedMetric == ForecastChartMetric.RAIN || selectedMetric == ForecastChartMetric.HUMIDITY || selectedMetric == ForecastChartMetric.WIND) 0f else (minVal.toFloat() - 2f)
                    val yMaxF = when (selectedMetric) {
                        ForecastChartMetric.RAIN, ForecastChartMetric.HUMIDITY -> 100f
                        else -> (maxVal.toFloat() + 2f).coerceAtLeast(yMinF + 4f)
                    }
                    val yTicks = listOf(yMinF, (yMinF + yMaxF) / 2f, yMaxF)

                    AtmosphericLineChart(
                        points = linePoints,
                        yMin = yMinF,
                        yMax = yMaxF,
                        yTicks = yTicks,
                        unitSuffix = unitSuffix,
                        lineColor = chartColor,
                        selectedIndex = inspectedIndex,
                        onSelectIndex = { idx ->
                            viewModel.setTimeTravelHour(if (idx == 0) null else idx)
                        },
                        chartDescription = "${selectedMetric.label} forecast chart"
                    )
                }
            }

            // Sunrise & Sunset Marker Card
            item(key = "sun_markers") {
                AtmosphericCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.WbSunny, contentDescription = "Sunrise", tint = Color(0xFFFBBF24))
                            Column {
                                Text(text = "Sunrise", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary))
                                Text(
                                    text = weatherData?.astronomy?.sunriseTime ?: "--:--",
                                    style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.NightsStay, contentDescription = "Sunset", tint = Color(0xFF818CF8))
                            Column {
                                Text(text = "Sunset", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary))
                                Text(
                                    text = weatherData?.astronomy?.sunsetTime ?: "--:--",
                                    style = MaterialTheme.typography.titleSmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
            }

            // 24-Hour List Header
            item(key = "ads_TIMELINE_BANNER") {
                com.example.ads.Placement(com.example.ads.AdPlacementKey.TIMELINE_BANNER)
            }
            item(key = "hourly_list_header") {
                Text(
                    text = "Hourly breakdown",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = tokens.heroTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }

            itemsIndexed(
                items = hourlyList,
                key = { _, pt -> pt.timeIso }
            ) { index, point ->
                val isSelected = index == inspectedIndex
                HourlyForecastRow(
                    point = point,
                    isNow = index == 0,
                    isSelected = isSelected,
                    tempUnit = tempUnit,
                    windUnit = windUnit,
                    onClick = { viewModel.setTimeTravelHour(if (index == 0) null else index) }
                )
                if (index == 11 && hourlyList.size >= 16) {
                    com.example.ads.Placement(com.example.ads.AdPlacementKey.TIMELINE_NATIVE)
                }
            }
        }
    }
}

@Composable
private fun ForecastMetricColumn(label: String, value: String) {
    val tokens = WeatherFlowThemeTokens.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary))
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = tokens.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}

@Composable
private fun HourlyForecastRow(
    point: HourlyPoint,
    isNow: Boolean,
    isSelected: Boolean,
    tempUnit: String,
    windUnit: String,
    onClick: () -> Unit
) {
    val tokens = WeatherFlowThemeTokens.colors
    val tempStr = formatForecastTemp(point.temperatureC, tempUnit)
    val windStr = formatForecastWind(point.windSpeedKmh, windUnit)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) tokens.accentSoft else tokens.cardSurface,
        border = BorderStroke(1.dp, if (isSelected) tokens.accent else tokens.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isNow) "Now" else point.hourLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = if (isSelected) tokens.accent else tokens.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.width(52.dp)
                )
                Icon(
                    imageVector = WeatherIconService.getStandardizedIcon(point.symbolCode),
                    contentDescription = point.conditionType.name,
                    tint = WeatherIconService.getIconTint(point.symbolCode),
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "$windStr ${point.windCardinal}",
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                    )
                    Text(
                        text = "Humidity ${point.humidityPercent}%",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (point.precipProbability > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WaterDrop,
                            contentDescription = "Rain probability",
                            tint = RainBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${point.precipProbability}%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = RainBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
                Text(
                    text = tempStr,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

private fun formatForecastTemp(tempC: Double, unit: String): String {
    return if (unit == "F") "${((tempC * 9 / 5) + 32).toInt()}°F" else "${tempC.toInt()}°C"
}

private fun formatForecastWind(speedKmh: Double, unit: String): String {
    return when (unit) {
        "mph" -> "${(speedKmh * 0.621371).toInt()} mph"
        "ms" -> "${(speedKmh / 3.6).toInt()} m/s"
        else -> "${speedKmh.toInt()} km/h"
    }
}
