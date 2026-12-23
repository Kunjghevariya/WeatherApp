package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AirQualityData
import com.example.ui.theme.AqiGood
import com.example.ui.theme.AqiHazardous
import com.example.ui.theme.AqiModerate
import com.example.ui.theme.AqiSensitive
import com.example.ui.theme.AqiUnhealthy
import com.example.ui.theme.AqiVeryUnhealthy
import com.example.ui.theme.WeatherFlowThemeTokens
import java.util.Locale

@Composable
fun AirQualityHealthWidget(
    airQuality: AirQualityData,
    modifier: Modifier = Modifier,
    conservativeGuidance: Boolean = false,
    onConservativeGuidanceChanged: ((Boolean) -> Unit)? = null,
) {
    val tokens = WeatherFlowThemeTokens.colors
    var showPollutants by remember { mutableStateOf(false) }

    if (!airQuality.isAvailable) {
        AtmosphericCard(modifier = modifier.testTag("air_quality_health_widget")) {
            CardSectionHeader(
                title = "Air Quality",
                icon = Icons.Default.Air,
                iconTint = tokens.textTertiary,
                trailing = { StatusPill(text = "Unavailable", color = tokens.textTertiary) }
            )
            Text(
                text = airQuality.healthAdvisory,
                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
            )
            Text(
                text = "Source: ${airQuality.dataSource}",
                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
            )
        }
        return
    }

    val aqiColor = Color(airQuality.categoryColorHex)
    val scaleFraction = (airQuality.aqi / 300f).coerceIn(0.04f, 1f)
    val effectiveGuidance = if (conservativeGuidance && airQuality.aqi > 50) {
        airQuality.sensitiveGroupsAdvisory
    } else {
        airQuality.healthAdvisory
    }

    AtmosphericCard(
        modifier = modifier.testTag("air_quality_health_widget"),
        accentBorderColor = aqiColor
    ) {
        CardSectionHeader(
            title = "Air Quality",
            icon = Icons.Default.Air,
            iconTint = aqiColor,
            subtitle = "Primary pollutant: ${airQuality.primaryPollutant}",
            trailing = { StatusPill(text = airQuality.category, color = aqiColor) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${airQuality.aqi}",
                    style = MaterialTheme.typography.displaySmall.copy(
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "US EPA AQI",
                    style = MaterialTheme.typography.labelMedium.copy(color = tokens.textTertiary),
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Model: Open-Meteo CAMS",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                )
                if (airQuality.updatedAtIso.isNotBlank()) {
                    Text(
                        text = airQuality.updatedAtIso.take(16).replace("T", " "),
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(AqiGood, AqiModerate, AqiSensitive, AqiUnhealthy, AqiVeryUnhealthy, AqiHazardous)
                        )
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(scaleFraction)
                        .fillMaxHeight()
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("0 Good", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary))
                Text("150 Unhealthy", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary))
                Text("300+ Haz.", style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary))
            }
        }

        Text(
            text = effectiveGuidance,
            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
        )

        ExpandableDetailSection(
            title = "Pollutants & guidance options",
            expanded = showPollutants,
            onToggle = { showPollutants = !showPollutants }
        ) {
            if (onConservativeGuidanceChanged != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Conservative outdoor guidance",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = tokens.textPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        )
                        Text(
                            text = "Show earlier advisories when AQI rises above 50",
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                        )
                    }
                    Switch(
                        checked = conservativeGuidance,
                        onCheckedChange = onConservativeGuidanceChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = tokens.onAccent,
                            checkedTrackColor = tokens.accent
                        )
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = tokens.cardSubtleSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PollutantStat("PM2.5", airQuality.pm25?.let { String.format(Locale.US, "%.1f", it) } ?: "--")
                        PollutantStat("PM10", airQuality.pm10?.let { String.format(Locale.US, "%.1f", it) } ?: "--")
                        PollutantStat("O₃", airQuality.o3?.let { String.format(Locale.US, "%.1f", it) } ?: "--")
                        PollutantStat("NO₂", airQuality.no2?.let { String.format(Locale.US, "%.1f", it) } ?: "--")
                    }
                    Text(
                        text = "PM2.5 & PM10 are airborne particles (µg/m³); O₃ (ozone) and NO₂ are ground-level gases (µg/m³). Values come from atmospheric chemistry models, not local street sensors.",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                    )
                }
            }
        }
    }
}

@Composable
private fun PollutantStat(name: String, value: String) {
    val tokens = WeatherFlowThemeTokens.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = name, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                color = tokens.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}
