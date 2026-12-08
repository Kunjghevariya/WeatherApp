package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.DailyPoint
import com.example.domain.WeatherIconService
import com.example.ui.theme.AmberSunDark
import com.example.ui.theme.WeatherFlowThemeTokens
import java.util.Locale

@Composable
fun DailyForecastCard(
    dailyList: List<DailyPoint>,
    tempUnit: String,
    modifier: Modifier = Modifier
) {
    if (dailyList.isEmpty()) return

    val tokens = WeatherFlowThemeTokens.colors
    val minGlobal = remember(dailyList) { dailyList.minOfOrNull { it.minTempC } ?: 10.0 }
    val maxGlobal = remember(dailyList) { dailyList.maxOfOrNull { it.maxTempC } ?: 30.0 }
    val totalRange = (maxGlobal - minGlobal).coerceAtLeast(1.0)
    var expandedIndex by remember { mutableStateOf<Int?>(null) }

    AtmosphericCard(modifier = modifier.testTag("daily_forecast_card")) {
        Text(
            text = "7-day forecast",
            style = MaterialTheme.typography.titleSmall.copy(
                color = tokens.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            dailyList.forEachIndexed { idx, day ->
                val minFormatted = if (tempUnit == "F") "${((day.minTempC * 9 / 5) + 32).toInt()}°" else "${day.minTempC.toInt()}°"
                val maxFormatted = if (tempUnit == "F") "${((day.maxTempC * 9 / 5) + 32).toInt()}°" else "${day.maxTempC.toInt()}°"

                val leftFraction = ((day.minTempC - minGlobal) / totalRange).toFloat().coerceIn(0f, 0.85f)
                val widthFraction = ((day.maxTempC - day.minTempC) / totalRange).toFloat().coerceIn(0.12f, 1f - leftFraction)
                val isExpanded = expandedIndex == idx

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { expandedIndex = if (isExpanded) null else idx }
                        .padding(vertical = 4.dp)
                        .testTag("daily_item_$idx")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = day.dayLabel,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = tokens.textPrimary,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = Modifier.width(72.dp)
                        )

                        Icon(
                            imageVector = WeatherIconService.getStandardizedIcon(day.symbolCode),
                            contentDescription = day.conditionLabel,
                            tint = WeatherIconService.getIconTint(day.symbolCode),
                            modifier = Modifier
                                .size(20.dp)
                                .testTag("daily_icon_$idx")
                        )

                        Text(
                            text = minFormatted,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = tokens.textSecondary
                            ),
                            modifier = Modifier.width(34.dp)
                        )

                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(tokens.textPrimary.copy(alpha = 0.12f))
                        ) {
                            val totalW = maxWidth
                            val barOffset = totalW * leftFraction
                            val barW = totalW * widthFraction
                            Box(
                                modifier = Modifier
                                    .offset(x = barOffset)
                                    .width(barW)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(tokens.accent, AmberSunDark)
                                        )
                                    )
                            )
                        }

                        Text(
                            text = maxFormatted,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = tokens.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.width(34.dp)
                        )
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, start = 2.dp, end = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${day.dateDisplay} • ${day.conditionLabel}",
                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                            )
                            Text(
                                text = if (day.precipProbability > 0) {
                                    "Chance of rain ${day.precipProbability}% (${String.format(Locale.US, "%.1f", day.precipTotalMm)} mm)"
                                } else {
                                    "Dry"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                            )
                        }
                    }
                }

                if (idx < dailyList.size - 1) {
                    HorizontalDivider(color = tokens.divider, thickness = 0.5.dp)
                }
            }
        }
    }
}
