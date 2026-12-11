package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Commute
import androidx.compose.material.icons.filled.DryCleaning
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.ActivityRecommendation
import com.example.domain.ActivityType
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WeatherFlowThemeTokens

/**
 * Shared vector icon mapper for all eight activities (reused on Home and Plan screens).
 */
fun activityVectorIcon(activity: ActivityType): ImageVector {
    return when (activity) {
        ActivityType.WALKING -> Icons.AutoMirrored.Filled.DirectionsWalk
        ActivityType.RUNNING -> Icons.AutoMirrored.Filled.DirectionsRun
        ActivityType.CYCLING -> Icons.AutoMirrored.Filled.DirectionsBike
        ActivityType.DOG_WALKING -> Icons.Default.Pets
        ActivityType.OUTDOOR_LAUNDRY -> Icons.Default.DryCleaning
        ActivityType.COMMUTE -> Icons.Default.Commute
        ActivityType.GARDENING -> Icons.Default.LocalFlorist
        ActivityType.PHOTOGRAPHY -> Icons.Default.CameraAlt
    }
}

fun activityScoreColor(ratingLabel: String): Color {
    return when (ratingLabel) {
        "Good", "Optimal" -> SuccessGreen
        "Fair", "Moderate" -> WarningAmber
        else -> DangerRed
    }
}

/**
 * Shared horizontal activity selector chip row used by both ActivityPlannerCard and PlannerScreen.
 */
@Composable
fun ActivitySelectorRow(
    selectedActivity: ActivityType,
    onActivitySelected: (ActivityType) -> Unit,
    testTagPrefix: String = "activity_chip_",
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        items(ActivityType.values(), key = { it.name }) { act ->
            val isSelected = act == selectedActivity
            val chipBg = if (isSelected) tokens.selectedChipBg else tokens.unselectedChipBg
            val chipFg = if (isSelected) tokens.selectedChipContent else tokens.unselectedChipContent

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = chipBg,
                border = BorderStroke(1.dp, if (isSelected) tokens.selectedChipBg else tokens.cardBorder),
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onActivitySelected(act) }
                    .testTag("$testTagPrefix${act.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = activityVectorIcon(act),
                        contentDescription = null,
                        tint = chipFg,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = act.displayName,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = chipFg,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    )
                }
            }
        }
    }
}

/**
 * Compact Home Lifestyle card using the unified WeatherFlow atmospheric design system.
 */
@Composable
fun ActivityPlannerCard(
    recommendations: List<ActivityRecommendation>,
    selectedActivity: ActivityType,
    onActivitySelected: (ActivityType) -> Unit,
    onTunePreferencesClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors
    val currentRec = recommendations.firstOrNull { it.activity == selectedActivity }
        ?: recommendations.firstOrNull()

    AtmosphericCard(modifier = modifier.testTag("activity_planner_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = activityVectorIcon(selectedActivity),
                    contentDescription = null,
                    tint = tokens.accent,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Activity planner",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "Best times for your activities",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onTunePreferencesClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("tune_preferences_button")
            ) {
                Text(
                    text = "Plan",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = tokens.accent,
                        fontWeight = FontWeight.Medium
                    )
                )
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Open Activity Planner",
                    tint = tokens.accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        ActivitySelectorRow(
            selectedActivity = selectedActivity,
            onActivitySelected = onActivitySelected,
            testTagPrefix = "activity_chip_",
            modifier = Modifier.testTag("activity_chips_row")
        )

        if (currentRec != null) {
            val ratingColor = activityScoreColor(currentRec.ratingLabel)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = tokens.cardSubtleSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Best upcoming time",
                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                            )
                            Text(
                                text = currentRec.bestWindowLabel,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = tokens.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            if (currentRec.bestWindowSummary.isNotBlank()) {
                                Text(
                                    text = currentRec.bestWindowSummary,
                                    style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            StatusPill(
                                text = "${currentRec.scorePercent}/100 • ${currentRec.ratingLabel}",
                                color = ratingColor
                            )
                            Text(
                                text = "Current weather score",
                                style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                            )
                        }
                    }

                    HorizontalDivider(color = tokens.divider, thickness = 0.5.dp)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        currentRec.factors.take(3).forEach { factor ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (factor.isPositive) Icons.Default.CheckCircle else Icons.Default.Info,
                                    contentDescription = null,
                                    tint = if (factor.isPositive) SuccessGreen else WarningAmber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = factor.text,
                                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
