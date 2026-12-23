package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.HourlyPoint
import com.example.domain.WeatherIconService
import com.example.ui.theme.WeatherFlowThemeTokens

/**
 * Compact Hourly Forecast card matching Screenshot 4:
 * Header ("Hourly forecast" + "24 hours") and clean horizontal row of Time + Icon + Temp.
 */
@Composable
fun HourlyTimelineCard(
    hourlyList: List<HourlyPoint>,
    selectedHourIndex: Int?,
    tempUnit: String,
    windUnit: String,
    onHourSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onViewFullForecast: (() -> Unit)? = null,
) {
    val tokens = WeatherFlowThemeTokens.colors
    val window = remember(hourlyList) { hourlyList.take(24) }

    AtmosphericCard(modifier = modifier.testTag("hourly_timeline_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Hourly forecast",
                style = MaterialTheme.typography.titleSmall.copy(
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
            if (onViewFullForecast != null) {
                Text(
                    text = "24 hours",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = tokens.accent,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onViewFullForecast)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hourly_timeline_row")
        ) {
            itemsIndexed(
                items = window,
                key = { _, pt -> pt.timeIso }
            ) { index, point ->
                val isSelected = (selectedHourIndex ?: 0) == index
                val displayTemp = if (tempUnit == "F") {
                    "${((point.temperatureC * 9 / 5) + 32).toInt()}°"
                } else {
                    "${point.temperatureC.toInt()}°"
                }

                Column(
                    modifier = Modifier
                        .widthIn(min = 54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) tokens.accentSoft else Color.Transparent)
                        .clickable { onHourSelected(index) }
                        .padding(vertical = 8.dp, horizontal = 8.dp)
                        .testTag("hourly_item_$index"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (index == 0) "Now" else point.hourLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) tokens.accent else tokens.textSecondary
                        )
                    )

                    Icon(
                        imageVector = WeatherIconService.getStandardizedIcon(point.symbolCode),
                        contentDescription = point.conditionType.name,
                        tint = WeatherIconService.getIconTint(point.symbolCode),
                        modifier = Modifier
                            .size(22.dp)
                            .testTag("hourly_icon_$index")
                    )

                    Text(
                        text = displayTemp,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Medium,
                            color = tokens.textPrimary
                        )
                    )
                }
            }
        }
    }
}
