package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.UserSettings
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.WeatherFlowThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDialog(
    settings: UserSettings,
    onSettingsChanged: (UserSettings) -> Unit,
    onDismiss: () -> Unit,
    onOpenCustomization: () -> Unit = {},
    onSendTestNotification: (String) -> Unit = {},
    analyticsEnabled: Boolean = false,
    onAnalyticsChange: (Boolean) -> Unit = {}
) {
    val tokens = WeatherFlowThemeTokens.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.sheetSurface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = tokens.textTertiary) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "App preferences",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = tokens.textPrimary
                    )
                }
            }

            // Theme Mode
            SectionTitle("Appearance")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UnitOption(
                    label = "Auto",
                    isSelected = settings.themeMode == "auto",
                    onClick = { onSettingsChanged(settings.copy(themeMode = "auto")) },
                    modifier = Modifier.weight(1f)
                )
                UnitOption(
                    label = "Day",
                    isSelected = settings.themeMode == "day",
                    onClick = { onSettingsChanged(settings.copy(themeMode = "day")) },
                    modifier = Modifier.weight(1f)
                )
                UnitOption(
                    label = "Night",
                    isSelected = settings.themeMode == "night",
                    onClick = { onSettingsChanged(settings.copy(themeMode = "night")) },
                    modifier = Modifier.weight(1f)
                )
                UnitOption(
                    label = "System",
                    isSelected = settings.themeMode == "system",
                    onClick = { onSettingsChanged(settings.copy(themeMode = "system")) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Home Customization Shortcut
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = tokens.accentSoft,
                border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenCustomization() }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DashboardCustomize,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Customize home dashboard",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = tokens.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Text(
                            text = "Reorder cards and choose card style",
                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = tokens.accent
                    )
                }
            }

            HorizontalDivider(color = tokens.divider)

            // Temperature Unit
            SectionTitle("Temperature unit")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UnitOption(
                    label = "Celsius (°C)",
                    isSelected = settings.tempUnit == "C",
                    onClick = { onSettingsChanged(settings.copy(tempUnit = "C")) },
                    modifier = Modifier.weight(1f).testTag("unit_temp_c")
                )
                UnitOption(
                    label = "Fahrenheit (°F)",
                    isSelected = settings.tempUnit == "F",
                    onClick = { onSettingsChanged(settings.copy(tempUnit = "F")) },
                    modifier = Modifier.weight(1f).testTag("unit_temp_f")
                )
            }

            // Wind Unit
            SectionTitle("Wind speed unit")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UnitOption(
                    label = "km/h",
                    isSelected = settings.windUnit == "kmh",
                    onClick = { onSettingsChanged(settings.copy(windUnit = "kmh")) },
                    modifier = Modifier.weight(1f).testTag("unit_wind_kmh")
                )
                UnitOption(
                    label = "mph",
                    isSelected = settings.windUnit == "mph",
                    onClick = { onSettingsChanged(settings.copy(windUnit = "mph")) },
                    modifier = Modifier.weight(1f).testTag("unit_wind_mph")
                )
                UnitOption(
                    label = "m/s",
                    isSelected = settings.windUnit == "ms",
                    onClick = { onSettingsChanged(settings.copy(windUnit = "ms")) },
                    modifier = Modifier.weight(1f).testTag("unit_wind_ms")
                )
            }

            // Precipitation Unit
            SectionTitle("Precipitation unit")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UnitOption(
                    label = "Millimeters (mm)",
                    isSelected = settings.precipUnit == "mm",
                    onClick = { onSettingsChanged(settings.copy(precipUnit = "mm")) },
                    modifier = Modifier.weight(1f).testTag("unit_precip_mm")
                )
                UnitOption(
                    label = "Inches (in)",
                    isSelected = settings.precipUnit == "in",
                    onClick = { onSettingsChanged(settings.copy(precipUnit = "in")) },
                    modifier = Modifier.weight(1f).testTag("unit_precip_in")
                )
            }

            HorizontalDivider(color = tokens.divider)

            // Notification Channels
            SectionTitle("Notifications")
            SettingsSwitchRow(
                label = "Daily weather briefing",
                checked = settings.dailyBriefingEnabled,
                onCheckedChange = { onSettingsChanged(settings.copy(dailyBriefingEnabled = it)) }
            )
            SettingsSwitchRow(
                label = "Rain alerts",
                checked = settings.rainAlertsEnabled,
                onCheckedChange = { onSettingsChanged(settings.copy(rainAlertsEnabled = it)) }
            )
            SettingsSwitchRow(
                label = "Severe weather alerts",
                checked = settings.severeAlertsEnabled,
                onCheckedChange = { onSettingsChanged(settings.copy(severeAlertsEnabled = it)) }
            )

            if (com.example.BuildConfig.DEBUG) OutlinedButton(
                onClick = { onSendTestNotification("daily") },
                border = BorderStroke(1.dp, tokens.cardBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text("Send test notification", color = tokens.textPrimary)
            }

            HorizontalDivider(color = tokens.divider)

            SectionTitle("Privacy")
            SettingsSwitchRow(
                label = "Usage analytics",
                checked = analyticsEnabled,
                onCheckedChange = onAnalyticsChange
            )
            Text(
                text = "Optional. Allow Google Firebase Analytics to measure app usage, including whether forecasts load and how fresh they are. Forecast events exclude your city and coordinates. You can switch this off at any time.",
                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
            )
            HorizontalDivider(color = tokens.divider)

            // Accessibility
            SectionTitle("Accessibility")
            SettingsSwitchRow(
                label = "Reduced motion",
                checked = settings.reducedMotion,
                onCheckedChange = { onSettingsChanged(settings.copy(reducedMotion = it)) }
            )
            SettingsSwitchRow(
                label = "High contrast",
                checked = settings.highContrast,
                onCheckedChange = { onSettingsChanged(settings.copy(highContrast = it)) }
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    val tokens = WeatherFlowThemeTokens.colors
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            color = tokens.textPrimary,
            fontWeight = FontWeight.SemiBold
        )
    )
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = WeatherFlowThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(color = tokens.textSecondary)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = tokens.onAccent,
                checkedTrackColor = tokens.accent
            )
        )
    }
}

@Composable
private fun UnitOption(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) tokens.selectedChipBg else tokens.unselectedChipBg,
        border = BorderStroke(1.dp, if (isSelected) tokens.selectedChipBg else tokens.cardBorder),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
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
