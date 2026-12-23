package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.CurrentWeather
import com.example.domain.HourlyPoint
import com.example.domain.RainWindow
import com.example.ui.theme.RainBlue
import com.example.ui.theme.WeatherFlowThemeTokens
import java.util.Locale
import kotlin.math.ceil

enum class WeatherModelLayer(val label: String) {
    RAIN("Rain"),
    CLOUDS("Clouds"),
    WIND("Wind")
}

/**
 * Weather outlook card presenting interactive, properly scaled charts for
 * Rain, Clouds, and Wind using local point forecast data.
 */
@Composable
fun WeatherRadarWidget(
    current: CurrentWeather,
    rainWindow: RainWindow,
    cityName: String,
    modifier: Modifier = Modifier,
    hourly: List<HourlyPoint> = emptyList(),
    precipUnit: String = "mm",
    windUnit: String = "kmh",
    onExploreForecast: (() -> Unit)? = null,
) {
    val tokens = WeatherFlowThemeTokens.colors
    var selectedLayer by remember { mutableStateOf(WeatherModelLayer.RAIN) }
    var selectedIndex by remember(hourly.size) { mutableIntStateOf(0) }
    var showForecastNote by remember { mutableStateOf(false) }

    val next12 = remember(hourly) { hourly.take(12) }
    val clampedIdx = selectedIndex.coerceIn(0, (next12.size - 1).coerceAtLeast(0))
    val selectedPoint = next12.getOrNull(clampedIdx)

    AtmosphericCard(modifier = modifier.testTag("weather_radar_widget")) {
        CardSectionHeader(
            title = "Weather outlook",
            icon = Icons.Default.Public,
            subtitle = cityName
        )

        // Segmented Layer Selector (Rain, Clouds, Wind)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WeatherModelLayer.values().forEach { layer ->
                val isSelected = selectedLayer == layer
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) tokens.selectedChipBg else tokens.unselectedChipBg,
                    border = BorderStroke(1.dp, if (isSelected) tokens.selectedChipBg else tokens.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { selectedLayer = layer }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                    ) {
                        Text(
                            text = layer.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (isSelected) tokens.selectedChipContent else tokens.unselectedChipContent,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        )
                    }
                }
            }
        }

        if (next12.isEmpty()) {
            Text(
                text = "Hourly outlook is currently unavailable.",
                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
            )
        } else {
            when (selectedLayer) {
                WeatherModelLayer.RAIN -> {
                    val isInches = precipUnit == "in"
                    val unitLabel = if (isInches) "in" else "mm"
                    val rainValues = remember(next12, isInches) {
                        next12.map { pt ->
                            val raw = if (isInches) pt.precipAmountMm * 0.03937 else pt.precipAmountMm
                            raw.toFloat()
                        }
                    }
                    val totalRain = rainValues.sum()

                    if (totalRain <= 0.005f) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = tokens.cardSubtleSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Umbrella,
                                        contentDescription = null,
                                        tint = tokens.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "No rain expected",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                color = tokens.textPrimary,
                                                fontWeight = FontWeight.Medium
                                            )
                                        )
                                        Text(
                                            text = "Dry weather over the next ${next12.size} hours",
                                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                                        )
                                    }
                                }
                                if (onExploreForecast != null) {
                                    Text(
                                        text = "24h chart",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = tokens.accent,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = onExploreForecast)
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        val rawMax = rainValues.maxOrNull() ?: 1f
                        val yMax = if (isInches) {
                            (ceil((rawMax * 4f).toDouble()) / 4.0).toFloat().coerceAtLeast(0.5f)
                        } else {
                            ceil((rawMax * 1.15f).toDouble()).toFloat().coerceAtLeast(2f)
                        }
                        val yTicks = listOf(0f, yMax / 2f, yMax)

                        val barItems = remember(next12, rainValues) {
                            next12.mapIndexed { idx, pt ->
                                ChartBarItem(
                                    label = pt.hourLabel.take(2),
                                    value = rainValues[idx],
                                    color = RainBlue
                                )
                            }
                        }

                        AtmosphericBarChart(
                            items = barItems,
                            yMax = yMax,
                            yTicks = yTicks,
                            unitSuffix = if (isInches) "\"" else "",
                            selectedIndex = clampedIdx,
                            onSelectIndex = { selectedIndex = it },
                            chartDescription = "Hourly rainfall chart in $unitLabel"
                        )

                        if (selectedPoint != null) {
                            val amtText = if (isInches) {
                                String.format(Locale.US, "%.2f in", selectedPoint.precipAmountMm * 0.03937)
                            } else {
                                String.format(Locale.US, "%.1f mm", selectedPoint.precipAmountMm)
                            }
                            OutlookInspectionStrip(
                                timeLabel = selectedPoint.hourLabel,
                                primaryText = "Rainfall: $amtText",
                                secondaryText = "Chance of rain: ${selectedPoint.precipProbability}%",
                                canStepPrev = clampedIdx > 0,
                                canStepNext = clampedIdx < next12.lastIndex,
                                onStepPrev = { selectedIndex = (clampedIdx - 1).coerceAtLeast(0) },
                                onStepNext = { selectedIndex = (clampedIdx + 1).coerceAtMost(next12.lastIndex) }
                            )
                        }
                    }
                }

                WeatherModelLayer.CLOUDS -> {
                    val cloudItems = remember(next12, current.cloudCoverPercent) {
                        next12.map { pt ->
                            val pct = (pt.cloudCoverPercent ?: current.cloudCoverPercent).coerceIn(0, 100)
                            ChartBarItem(
                                label = pt.hourLabel.take(2),
                                value = pct.toFloat(),
                                color = tokens.accent
                            )
                        }
                    }
                    AtmosphericBarChart(
                        items = cloudItems,
                        yMax = 100f,
                        yTicks = listOf(0f, 25f, 50f, 75f, 100f),
                        unitSuffix = "%",
                        selectedIndex = clampedIdx,
                        onSelectIndex = { selectedIndex = it },
                        chartDescription = "Hourly cloud cover percentage chart"
                    )

                    if (selectedPoint != null) {
                        val pct = (selectedPoint.cloudCoverPercent ?: current.cloudCoverPercent).coerceIn(0, 100)
                        val skyLabel = when {
                            pct < 15 -> "Clear skies"
                            pct < 35 -> "Mostly clear"
                            pct < 65 -> "Partly cloudy"
                            pct < 85 -> "Cloudy"
                            else -> "Overcast"
                        }
                        OutlookInspectionStrip(
                            timeLabel = selectedPoint.hourLabel,
                            primaryText = "$skyLabel ($pct%)",
                            secondaryText = "Cloud cover",
                            canStepPrev = clampedIdx > 0,
                            canStepNext = clampedIdx < next12.lastIndex,
                            onStepPrev = { selectedIndex = (clampedIdx - 1).coerceAtLeast(0) },
                            onStepNext = { selectedIndex = (clampedIdx + 1).coerceAtMost(next12.lastIndex) }
                        )
                    }
                }

                WeatherModelLayer.WIND -> {
                    val windUnitLabel = when (windUnit) {
                        "mph" -> "mph"
                        "ms" -> "m/s"
                        else -> "km/h"
                    }
                    fun convertWind(kmh: Double): Float {
                        return when (windUnit) {
                            "mph" -> (kmh * 0.621371).toFloat()
                            "ms" -> (kmh / 3.6).toFloat()
                            else -> kmh.toFloat()
                        }
                    }

                    val linePoints = remember(next12, windUnit) {
                        next12.map { pt ->
                            val speed = convertWind(pt.windSpeedKmh)
                            val gust = convertWind(pt.windSpeedKmh * 1.4)
                            ChartLinePoint(
                                label = pt.hourLabel.take(2),
                                value = speed,
                                secondaryValue = gust
                            )
                        }
                    }

                    val maxVal = linePoints.maxOfOrNull { maxOf(it.value, it.secondaryValue ?: 0f) } ?: 20f
                    val yMax = (ceil((maxVal * 1.15f / 10f).toDouble()) * 10.0).toFloat().coerceAtLeast(20f)
                    val yTicks = listOf(0f, yMax / 2f, yMax)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ChartLegendItem(color = tokens.accent, label = "Wind ($windUnitLabel)")
                        ChartLegendItem(color = tokens.textTertiary, label = "Est. gusts")
                    }

                    AtmosphericLineChart(
                        points = linePoints,
                        yMin = 0f,
                        yMax = yMax,
                        yTicks = yTicks,
                        unitSuffix = "",
                        lineColor = tokens.accent,
                        secondaryLineColor = tokens.textTertiary,
                        selectedIndex = clampedIdx,
                        onSelectIndex = { selectedIndex = it },
                        chartDescription = "Hourly wind speed and gust chart in $windUnitLabel"
                    )

                    if (selectedPoint != null) {
                        val spd = convertWind(selectedPoint.windSpeedKmh).toInt()
                        val gst = convertWind(selectedPoint.windSpeedKmh * 1.4).toInt()
                        OutlookInspectionStrip(
                            timeLabel = selectedPoint.hourLabel,
                            primaryText = "$spd $windUnitLabel (${selectedPoint.windCardinal})",
                            secondaryText = "Est. gusts $gst $windUnitLabel",
                            canStepPrev = clampedIdx > 0,
                            canStepNext = clampedIdx < next12.lastIndex,
                            onStepPrev = { selectedIndex = (clampedIdx - 1).coerceAtLeast(0) },
                            onStepNext = { selectedIndex = (clampedIdx + 1).coerceAtMost(next12.lastIndex) }
                        )
                    }
                }
            }
        }

        ExpandableDetailSection(
            title = "About this forecast",
            expanded = showForecastNote,
            onToggle = { showForecastNote = !showForecastNote }
        ) {
            Text(
                text = "These charts show local hourly forecast values for $cityName from MET Norway. Live ground radar map tiles are not connected in this version.",
                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
            )
        }
    }
}

@Composable
private fun OutlookInspectionStrip(
    timeLabel: String,
    primaryText: String,
    secondaryText: String,
    canStepPrev: Boolean,
    canStepNext: Boolean,
    onStepPrev: () -> Unit,
    onStepNext: () -> Unit
) {
    val tokens = WeatherFlowThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tokens.cardSubtleSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onStepPrev,
                enabled = canStepPrev,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Previous hour",
                    tint = if (canStepPrev) tokens.textPrimary else tokens.textTertiary.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "$timeLabel • $primaryText",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = secondaryText,
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                )
            }

            IconButton(
                onClick = onStepNext,
                enabled = canStepNext,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Next hour",
                    tint = if (canStepNext) tokens.textPrimary else tokens.textTertiary.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
