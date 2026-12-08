package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DryCleaning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.WardrobeRecommendation
import com.example.ui.theme.RainBlue
import com.example.ui.theme.WeatherFlowThemeTokens

@Composable
fun SmartWardrobeWidget(
    wardrobe: WardrobeRecommendation,
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors

    AtmosphericCard(modifier = modifier.testTag("smart_wardrobe_widget")) {
        CardSectionHeader(
            title = "What to Wear",
            icon = Icons.Default.Checkroom,
            trailing = if (wardrobe.umbrellaNeeded) {
                { StatusPill(text = "Bring umbrella", color = RainBlue) }
            } else null
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = wardrobe.headline,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Text(
                text = wardrobe.summary,
                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WardrobeLayerRow("Top", wardrobe.topLayer, Icons.Default.DryCleaning)
            WardrobeLayerRow("Bottom", wardrobe.bottomLayer, Icons.Default.Accessibility)
            WardrobeLayerRow("Footwear", wardrobe.footwear, Icons.AutoMirrored.Filled.DirectionsWalk)
        }

        if (wardrobe.accessories.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                wardrobe.accessories.take(3).forEach { acc ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = tokens.cardSubtleSurface,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = acc,
                            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textPrimary),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WardrobeLayerRow(
    label: String,
    value: String,
    icon: ImageVector
) {
    val tokens = WeatherFlowThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tokens.cardSubtleSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.accent,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(text = label, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary))
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }
}
