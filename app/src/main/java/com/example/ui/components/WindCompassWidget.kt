package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.CurrentWeather
import com.example.domain.WindDynamics
import com.example.ui.theme.WeatherFlowThemeTokens
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WindCompassWidget(
    current: CurrentWeather,
    windDynamics: WindDynamics,
    windUnit: String,
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors
    var showAdvanced by remember { mutableStateOf(false) }

    val displaySpeed = when (windUnit) {
        "mph" -> "${(current.windSpeedKmh * 0.621371).toInt()} mph"
        "ms" -> "${(current.windSpeedKmh / 3.6).toInt()} m/s"
        else -> "${current.windSpeedKmh.toInt()} km/h"
    }

    val displayGust = when (windUnit) {
        "mph" -> "${(windDynamics.gustSpeedKmh * 0.621371).toInt()} mph"
        "ms" -> "${(windDynamics.gustSpeedKmh / 3.6).toInt()} m/s"
        else -> "${windDynamics.gustSpeedKmh.toInt()} km/h"
    }

    val animatedRotation by animateFloatAsState(
        targetValue = current.windDirectionDeg.toFloat(),
        animationSpec = tween(durationMillis = 600),
        label = "WindNeedle"
    )

    AtmosphericCard(modifier = modifier.testTag("wind_compass_widget")) {
        CardSectionHeader(
            title = "Wind & Gusts",
            icon = Icons.Default.Air,
            trailing = { StatusPill(text = "Beaufort ${windDynamics.beaufortScale}", color = tokens.accent) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(112.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.width / 2f - 6.dp.toPx()

                    drawCircle(
                        color = tokens.cardBorder,
                        radius = radius,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )

                    for (i in 0 until 12) {
                        val angleRad = Math.toRadians((i * 30).toDouble())
                        val innerR = if (i % 3 == 0) radius - 9.dp.toPx() else radius - 5.dp.toPx()
                        val start = Offset(
                            center.x + (innerR * sin(angleRad)).toFloat(),
                            center.y - (innerR * cos(angleRad)).toFloat()
                        )
                        val end = Offset(
                            center.x + (radius * sin(angleRad)).toFloat(),
                            center.y - (radius * cos(angleRad)).toFloat()
                        )
                        drawLine(
                            color = if (i % 3 == 0) tokens.accent else tokens.textTertiary.copy(alpha = 0.4f),
                            start = start,
                            end = end,
                            strokeWidth = if (i % 3 == 0) 2.dp.toPx() else 1.dp.toPx()
                        )
                    }
                }

                Text(
                    "N",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.accent, fontWeight = FontWeight.Bold),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
                )
                Icon(
                    imageVector = Icons.Default.Navigation,
                    contentDescription = "Wind direction ${current.windCardinal}",
                    tint = tokens.accent,
                    modifier = Modifier
                        .size(28.dp)
                        .rotate(animatedRotation)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column {
                    Text(
                        text = displaySpeed,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "From ${current.windCardinal} (${current.windDirectionDeg.toInt()}°)",
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                    )
                }
                Text(
                    text = "Estimated gusts: $displayGust",
                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textPrimary, fontWeight = FontWeight.Medium)
                )
                Text(
                    text = windDynamics.beaufortDescription,
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                )
            }
        }

        ExpandableDetailSection(
            title = "Outdoor wind notes",
            expanded = showAdvanced,
            onToggle = { showAdvanced = !showAdvanced }
        ) {
            Text(
                text = "Cycling impact: ${windDynamics.cyclingImpact}",
                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
            )
            Text(
                text = "Note: Wind gust values are model estimates and can vary locally around terrain and buildings.",
                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
            )
        }
    }
}
