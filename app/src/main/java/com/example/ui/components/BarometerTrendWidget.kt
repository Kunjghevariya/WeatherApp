package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Speed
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.BarometerTrend
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WeatherFlowThemeTokens

@Composable
fun BarometerTrendWidget(
    trend: BarometerTrend,
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors
    var showDetails by remember { mutableStateOf(false) }

    val trendColor = when {
        trend.change3hHpa < -1.5 -> DangerRed
        trend.change3hHpa < -0.4 -> WarningAmber
        trend.change3hHpa > 1.5 -> tokens.accent
        trend.change3hHpa > 0.4 -> SuccessGreen
        else -> tokens.textSecondary
    }

    val trendIcon = when {
        trend.change3hHpa < -0.4 -> Icons.AutoMirrored.Filled.TrendingDown
        trend.change3hHpa > 0.4 -> Icons.AutoMirrored.Filled.TrendingUp
        else -> Icons.AutoMirrored.Filled.TrendingFlat
    }

    AtmosphericCard(modifier = modifier.testTag("barometer_trend_widget")) {
        CardSectionHeader(
            title = "Air Pressure",
            icon = Icons.Default.Speed,
            iconTint = trendColor,
            trailing = { StatusPill(text = trend.trendLabel, color = trendColor) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${trend.pressureHpa.toInt()} hPa",
                    style = MaterialTheme.typography.displaySmall.copy(
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "Sea-level corrected pressure",
                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(imageVector = trendIcon, contentDescription = null, tint = trendColor)
                val sign = if (trend.change3hHpa > 0) "+" else ""
                Text(
                    text = "$sign${trend.change3hHpa} hPa / 3h",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = trendColor,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        Text(
            text = trend.shortTermImplication,
            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
        )

        ExpandableDetailSection(
            title = "How to read pressure trends",
            expanded = showDetails,
            onToggle = { showDetails = !showDetails }
        ) {
            Text(
                text = "Rising pressure often accompanies stabilizing conditions, while falling pressure can indicate approaching weather systems. Pressure alone does not predict exact rainfall.",
                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textTertiary)
            )
        }
    }
}
