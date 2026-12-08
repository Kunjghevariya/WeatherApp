package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.DEFAULT_HOME_CARDS
import com.example.ui.WeatherUiState
import com.example.ui.WeatherViewModel
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.WeatherFlowThemeTokens
import java.util.Locale

data class CardMetadata(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

val CARD_REGISTRY = mapOf(
    "time_travel" to CardMetadata("time_travel", "Explore Forecast", "Interactive forecast time slider", Icons.Default.Timeline),
    "hourly" to CardMetadata("hourly", "Hourly Forecast", "24-hour temperature and rain timeline", Icons.Default.Schedule),
    "rain_window" to CardMetadata("rain_window", "Rain Forecast", "Expected precipitation start, stop, and volume", Icons.Default.WaterDrop),
    "daily" to CardMetadata("daily", "7-Day Forecast", "Multi-day temperature range and outlook", Icons.Default.DateRange),
    "metrics" to CardMetadata("metrics", "Essential Metrics", "Wind, humidity, UV index, pressure, clouds", Icons.Default.GridView),
    "air_health" to CardMetadata("air_health", "Air Quality", "AQI, health guidance, and pollutant details", Icons.Default.Air),
    "activity" to CardMetadata("activity", "Activity Planner", "Outdoor suitability scores and best windows", Icons.AutoMirrored.Filled.DirectionsRun),
    "wardrobe" to CardMetadata("wardrobe", "What to Wear", "Clothing layers and umbrella guidance", Icons.Default.Checkroom),
    "sun_moon" to CardMetadata("sun_moon", "Sun & Moon", "Sunrise, sunset, golden hour, and moon phase", Icons.Default.WbSunny),
    "wind_pressure" to CardMetadata("wind_pressure", "Wind & Gusts", "Wind compass, gusts, and Beaufort scale", Icons.Default.Explore),
    "barometer" to CardMetadata("barometer", "Air Pressure", "Barometric baseline and 3-hour trend", Icons.Default.Speed),
    "radar" to CardMetadata("radar", "Weather outlook", "Hourly rain, clouds, and wind charts", Icons.Default.Public)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeCustomizationSheet(
    uiState: WeatherUiState,
    viewModel: WeatherViewModel,
    onDismiss: () -> Unit
) {
    val tokens = WeatherFlowThemeTokens.colors
    val saved = uiState.userSettings

    var draftOrder by remember(saved.cardOrder) { mutableStateOf(saved.cardOrder) }
    var draftHidden by remember(saved.hiddenCards) { mutableStateOf(saved.hiddenCards) }
    var draftStyle by remember(saved.cardStyle) { mutableStateOf(saved.cardStyle) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.sheetSurface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = tokens.textTertiary) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customize Today",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "Reorder cards, toggle visibility, or change card style",
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                    )
                }
                TextButton(
                    onClick = {
                        draftOrder = DEFAULT_HOME_CARDS
                        draftHidden = emptySet()
                        draftStyle = "atmospheric"
                    }
                ) {
                    Text("Reset", color = tokens.accent, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Card style",
                style = MaterialTheme.typography.titleSmall.copy(
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "atmospheric" to "Atmospheric",
                    "compact" to "Minimal",
                    "oled" to "OLED"
                ).forEach { (styleKey, label) ->
                    val isSelected = draftStyle == styleKey
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) tokens.selectedChipBg else tokens.unselectedChipBg,
                        border = BorderStroke(1.dp, if (isSelected) tokens.selectedChipBg else tokens.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { draftStyle = styleKey }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (isSelected) tokens.selectedChipContent else tokens.unselectedChipContent,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Cards (${draftOrder.size - draftHidden.size} visible)",
                style = MaterialTheme.typography.titleSmall.copy(
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(draftOrder, key = { _, id -> id }) { index, cardId ->
                    val fallbackTitle = cardId.replace("_", " ").replaceFirstChar {
                        if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
                    }
                    val meta = CARD_REGISTRY[cardId] ?: CardMetadata(cardId, fallbackTitle, "", Icons.Default.Widgets)
                    val isVisible = !draftHidden.contains(cardId)

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isVisible) tokens.cardSurfaceElevated else tokens.cardSubtleSurface,
                        border = BorderStroke(1.dp, tokens.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            val mutable = draftOrder.toMutableList()
                                            val moved = mutable.removeAt(index)
                                            mutable.add(index - 1, moved)
                                            draftOrder = mutable
                                        }
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Move ${meta.title} up",
                                        tint = if (index > 0) tokens.textSecondary else tokens.textTertiary.copy(alpha = 0.3f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (index < draftOrder.size - 1) {
                                            val mutable = draftOrder.toMutableList()
                                            val moved = mutable.removeAt(index)
                                            mutable.add(index + 1, moved)
                                            draftOrder = mutable
                                        }
                                    },
                                    enabled = index < draftOrder.size - 1,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Move ${meta.title} down",
                                        tint = if (index < draftOrder.size - 1) tokens.textSecondary else tokens.textTertiary.copy(alpha = 0.3f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            Icon(
                                imageVector = meta.icon,
                                contentDescription = null,
                                tint = if (isVisible) tokens.accent else tokens.textTertiary,
                                modifier = Modifier.size(22.dp)
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = meta.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = if (isVisible) tokens.textPrimary else tokens.textTertiary,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                                if (meta.subtitle.isNotEmpty()) {
                                    Text(
                                        text = meta.subtitle,
                                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
                                    )
                                }
                            }

                            Switch(
                                checked = isVisible,
                                onCheckedChange = { checked ->
                                    draftHidden = if (checked) draftHidden - cardId else draftHidden + cardId
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = tokens.onAccent,
                                    checkedTrackColor = tokens.accent
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel", color = tokens.textPrimary)
                }
                Button(
                    onClick = {
                        viewModel.updateSettings(
                            saved.copy(
                                cardOrder = draftOrder,
                                hiddenCards = draftHidden,
                                cardStyle = draftStyle
                            )
                        )
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Apply & Save", color = tokens.onAccent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
