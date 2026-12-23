package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.CurrentWeather
import com.example.ui.theme.WeatherFlowThemeTokens
import java.util.Locale

@Composable
fun MetricCardsGrid(
    current: CurrentWeather,
    windUnit: String,
    tempUnit: String,
    modifier: Modifier = Modifier
) {
    val displayWind = when (windUnit) {
        "mph" -> "${(current.windSpeedKmh * 0.621371).toInt()} mph"
        "ms" -> "${(current.windSpeedKmh / 3.6).toInt()} m/s"
        else -> "${current.windSpeedKmh.toInt()} km/h"
    }

    val displayDew = if (tempUnit == "F") {
        "${((current.dewPointC * 9 / 5) + 32).toInt()}°F"
    } else {
        "${current.dewPointC.toInt()}°C"
    }

    val displayFeelsLike = if (tempUnit == "F") {
        "${((current.feelsLikeC * 9 / 5) + 32).toInt()}°F"
    } else {
        "${current.feelsLikeC.toInt()}°C"
    }

    val uvRiskLabel = when {
        current.uvIndex < 3 -> "Low"
        current.uvIndex < 6 -> "Moderate"
        current.uvIndex < 8 -> "High"
        current.uvIndex < 11 -> "Very High"
        else -> "Extreme"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("metric_cards_grid"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                title = "Wind",
                value = "$displayWind ${current.windCardinal}",
                subtitle = "Direction ${current.windDirectionDeg.toInt()}°",
                icon = Icons.Default.Navigation,
                iconRotation = current.windDirectionDeg.toFloat(),
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                title = "Humidity",
                value = "${current.humidityPercent}%",
                subtitle = "Dew point $displayDew",
                icon = Icons.Default.WaterDrop,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                title = "UV Index",
                value = String.format(Locale.US, "%.1f", current.uvIndex),
                subtitle = "$uvRiskLabel exposure",
                icon = Icons.Default.WbSunny,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                title = "Pressure",
                value = "${current.airPressureHpa.toInt()} hPa",
                subtitle = "Sea-level baseline",
                icon = Icons.Default.Speed,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                title = "Cloud Cover",
                value = "${current.cloudCoverPercent}%",
                subtitle = if (current.cloudCoverPercent > 70) "Mostly overcast" else "Scattered breaks",
                icon = Icons.Default.Cloud,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                title = "Feels Like",
                value = displayFeelsLike,
                subtitle = current.conditionLabel,
                icon = Icons.Default.Thermostat,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    iconRotation: Float = 0f,
) {
    val tokens = WeatherFlowThemeTokens.colors
    AtmosphericCard(
        modifier = modifier,
        cornerRadius = WeatherFlowThemeTokens.spacing.tileRadius
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(color = tokens.textTertiary)
            )
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = tokens.accent,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(iconRotation)
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                color = tokens.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
        )
    }
}
