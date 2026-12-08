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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.InsightPriority
import com.example.domain.SmartInsight
import com.example.ui.theme.DangerRed
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WeatherFlowThemeTokens

/**
 * Compact Smart Highlights card showing 2-3 concise insights without nested boxes.
 */
@Composable
fun SmartHighlightsCard(
    insights: List<SmartInsight>,
    isPreview: Boolean,
    modifier: Modifier = Modifier
) {
    if (insights.isEmpty()) return
    val tokens = WeatherFlowThemeTokens.colors
    var showAll by remember { mutableStateOf(false) }
    var expandedId by remember { mutableStateOf<String?>(null) }

    val visibleInsights = if (showAll) insights else insights.take(2)

    AtmosphericCard(modifier = modifier.testTag("smart_highlights_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = tokens.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isPreview) "Forecast highlights" else "Smart highlights",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
            if (insights.size > 2) {
                Text(
                    text = if (showAll) "Show less" else "See all insights",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = tokens.accent,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showAll = !showAll }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            visibleInsights.forEachIndexed { idx, insight ->
                val isExpanded = expandedId == insight.id
                val tint = when (insight.priority) {
                    InsightPriority.SEVERE_ALERT -> DangerRed
                    InsightPriority.WEATHER_RISK -> WarningAmber
                    else -> tokens.accent
                }
                val icon = when (insight.priority) {
                    InsightPriority.SEVERE_ALERT, InsightPriority.WEATHER_RISK -> Icons.Default.Warning
                    else -> Icons.Default.Info
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { expandedId = if (isExpanded) null else insight.id }
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = insight.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = tokens.textPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    AnimatedVisibility(visible = isExpanded) {
                        Text(
                            text = insight.detail,
                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary),
                            modifier = Modifier.padding(start = 26.dp, top = 4.dp)
                        )
                    }
                }

                if (idx < visibleInsights.size - 1) {
                    HorizontalDivider(color = tokens.divider, thickness = 0.5.dp)
                }
            }
        }
    }
}
