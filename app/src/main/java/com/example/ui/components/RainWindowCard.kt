package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WaterDrop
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.RainWindow
import com.example.ui.theme.RainBlue
import com.example.ui.theme.WeatherFlowThemeTokens
import java.util.Locale

/**
 * Compact Rain Summary card matching Screenshot 4 ("No rain expected / Next 24 hours").
 * Technical uncertainty details remain collapsed under "About this forecast".
 */
@Composable
fun RainWindowCard(
    rainWindow: RainWindow,
    precipUnit: String,
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors
    var expanded by remember { mutableStateOf(false) }

    val displayHeadline = when {
        rainWindow.hasRain -> rainWindow.summaryHeadline
        rainWindow.summaryHeadline.contains("unavailable", ignoreCase = true) -> "Rain forecast unavailable"
        else -> "No rain expected"
    }

    val subtitle = if (rainWindow.hasRain) {
        val vol = if (precipUnit == "in") {
            String.format(Locale.US, "%.2f in", rainWindow.totalEstimatedMm * 0.03937)
        } else {
            String.format(Locale.US, "%.1f mm", rainWindow.totalEstimatedMm)
        }
        "Expected ${rainWindow.startHour}–${rainWindow.endHour} • ${rainWindow.peakProbability}% chance ($vol)"
    } else {
        "Next 24 hours"
    }

    AtmosphericCard(
        modifier = modifier.testTag("rain_window_planner_card"),
        onClick = { expanded = !expanded }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (rainWindow.hasRain) Icons.Default.WaterDrop else Icons.Default.Umbrella,
                    contentDescription = null,
                    tint = if (rainWindow.hasRain) RainBlue else tokens.accent,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = displayHeadline,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                    )
                }
            }

            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse details" else "About this forecast",
                tint = tokens.textTertiary,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "About this forecast",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = tokens.accent,
                        fontWeight = FontWeight.Medium
                    )
                )
                Text(
                    text = rainWindow.detailedReasoning,
                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                )
                Text(
                    text = "Hourly forecasts show expected windows; local showers may start slightly earlier or later.",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                )
            }
        }
    }
}
