package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.HourlyPoint
import com.example.ui.theme.WeatherFlowThemeTokens

/**
 * Compact dark translucent "Explore the forecast" card matching Screenshot 4.
 */
@Composable
fun TimeTravelScrubber(
    hourlyList: List<HourlyPoint>,
    selectedHourIndex: Int?,
    tempUnit: String,
    onHourChanged: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    sunriseLabel: String? = null,
    sunsetLabel: String? = null,
    reducedMotion: Boolean = false
) {
    val window = remember(hourlyList) { hourlyList.take(24) }
    if (window.isEmpty()) return

    val tokens = WeatherFlowThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    val activeIndex = (selectedHourIndex ?: 0).coerceIn(0, (window.size - 1).coerceAtLeast(0))
    val isPreviewing = selectedHourIndex != null && selectedHourIndex > 0
    val currentPoint = window.getOrNull(activeIndex)
    val maxHours = (window.size - 1).coerceAtLeast(1)

    val textMain = tokens.exploreCardText
    val textSub = tokens.exploreCardTextSecondary
    val activeTrack = tokens.exploreSliderActive

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("time_travel_scrubber"),
        shape = RoundedCornerShape(WeatherFlowThemeTokens.spacing.cardRadius),
        color = tokens.exploreCardSurface,
        border = BorderStroke(
            1.dp,
            if (isPreviewing) activeTrack.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Explore the forecast",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = textMain,
                        fontWeight = FontWeight.Medium
                    )
                )

                AnimatedVisibility(visible = isPreviewing) {
                    TextButton(
                        onClick = { onHourChanged(null) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .testTag("reset_time_travel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset to now",
                            tint = activeTrack,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Now",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = activeTrack,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }

            val slider = remember(maxHours) {
                SliderState(activeIndex.toFloat(), trackRange = 0f..maxHours.toFloat())
            }
            slider.value = activeIndex.toFloat()
            Slider(
                state = slider,
                onValueChange = { raw ->
                    val next = raw.toInt().coerceIn(0, maxHours)
                    if (next != activeIndex) {
                        if (!reducedMotion) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onHourChanged(if (next == 0) null else next)
                    }
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = activeTrack,
                    inactiveTrackColor = Color.White.copy(alpha = 0.24f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .testTag("time_travel_slider")
            )

            // Accessible tap markers (Now, +3h, +6h, +12h, +24h)
            val markerOffsets = remember(maxHours) {
                listOf(0, 3, 6, 12, maxHours).distinct().filter { it <= maxHours }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                markerOffsets.forEach { offset ->
                    val label = if (offset == 0) "Now" else "+${offset}h"
                    val isMarkerActive = activeIndex == offset
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isMarkerActive) activeTrack else textSub,
                            fontWeight = if (isMarkerActive) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onHourChanged(if (offset == 0) null else offset) }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }

            val instructionText = if (isPreviewing && currentPoint != null) {
                val t = if (tempUnit == "F") {
                    "${((currentPoint.temperatureC * 9 / 5) + 32).toInt()}°F"
                } else {
                    "${currentPoint.temperatureC.toInt()}°C"
                }
                "Forecast for ${currentPoint.hourLabel} • $t • Chance of rain ${currentPoint.precipProbability}%"
            } else {
                "Slide to watch the sky and weather change"
            }

            Text(
                text = instructionText,
                style = MaterialTheme.typography.bodySmall.copy(color = textSub),
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
