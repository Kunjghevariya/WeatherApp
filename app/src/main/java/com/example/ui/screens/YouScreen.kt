package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.AdConfig
import com.example.ads.AdLifecycleState
import com.example.ads.LocalAds
import com.example.ads.RewardPurpose
import com.example.ads.components.RewardedAdCard
import com.example.ui.WeatherUiState
import com.example.ui.WeatherViewModel
import com.example.ui.components.AtmosphericCard
import com.example.ui.components.CardSectionHeader
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WeatherFlowThemeTokens

@Composable
fun YouScreen(
    uiState: WeatherUiState,
    viewModel: WeatherViewModel,
    onBack: () -> Unit = {},
    onNavigateToWidgets: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onNavigateToTrustCenter: () -> Unit = {},
    scrollToTopSignal: Int = 0,
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors
    val spacing = WeatherFlowThemeTokens.spacing
    val userSettings = uiState.userSettings
    val ads = LocalAds.current
    val rewardedState = ads?.rewardedAdState?.collectAsStateWithLifecycle()?.value ?: AdLifecycleState.IDLE

    var isPrivacyDialogOpen by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableIntStateOf(0) }
    var isDiagnosticsOpen by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) {
            listState.animateScrollToItem(0)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("you_screen_list"),
        contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.lg)
    ) {
        // Header (Root tab — no back arrow)
        item(key = "you_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "You",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = tokens.heroTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = "Preferences, customization, and data transparency",
                    style = MaterialTheme.typography.bodySmall.copy(color = tokens.heroTextSecondary)
                )
            }
        }

        // Profile Summary Card
        item(key = "you_profile") {
            AtmosphericCard(
                elevated = true,
                modifier = Modifier.testTag("you_profile_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(tokens.accentSoft)
                            .border(1.dp, tokens.accent.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.currentCity.name,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = tokens.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        val minStr = if (userSettings.tempUnit == "F") "${((userSettings.idealTempMin * 9 / 5) + 32).toInt()}°F" else "${userSettings.idealTempMin.toInt()}°C"
                        val maxStr = if (userSettings.tempUnit == "F") "${((userSettings.idealTempMax * 9 / 5) + 32).toInt()}°F" else "${userSettings.idealTempMax.toInt()}°C"
                        Text(
                            text = "${uiState.savedCities.size} saved places • Comfort $minStr–$maxStr",
                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                        )
                    }
                }
            }
        }

        // Permanent Rewarded Ad Card (immediately after profile, before appearance)
        if (ads != null) {
            item(key = "you_rewarded_ad") {
                LaunchedEffect(Unit) {
                    if (rewardedState == AdLifecycleState.IDLE) {
                        ads.preloadByPriority("YOU")
                    }
                }
                RewardedAdCard(
                    adState = rewardedState,
                    remainingMinutes = ads.rewardRemainingMinutes,
                    onWatchAdClick = {
                        ads.requestRewardedAd(RewardPurpose.AD_FREE_30_MINUTES)
                    },
                    onRetryClick = { ads.retryRewardedAd() }
                )
            }
        }

        // Appearance Section
        item(key = "you_appearance") {
            AtmosphericCard {
                CardSectionHeader(
                    title = "Appearance",
                    icon = Icons.Default.Palette,
                    subtitle = "Visual theme only; solar & forecast times stay accurate"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "auto" to "Auto",
                        "day" to "Day",
                        "night" to "Night",
                        "system" to "System"
                    ).forEach { (mode, label) ->
                        val isSelected = userSettings.themeMode == mode
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSelected) tokens.selectedChipBg else tokens.unselectedChipBg,
                            border = BorderStroke(1.dp, if (isSelected) tokens.selectedChipBg else tokens.cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { viewModel.setThemeMode(mode) }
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
            }
        }

        // Weather Units & Preferences Shortcut
        item(key = "you_units") {
            AtmosphericCard {
                CardSectionHeader(
                    title = "Weather units",
                    icon = Icons.Default.Speed,
                    subtitle = "Temperature (°${userSettings.tempUnit}), Wind (${userSettings.windUnit}), Rain (${userSettings.precipUnit})"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("C" to "Celsius (°C)", "F" to "Fahrenheit (°F)").forEach { (unit, label) ->
                        val isSelected = userSettings.tempUnit == unit
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSelected) tokens.selectedChipBg else tokens.unselectedChipBg,
                            border = BorderStroke(1.dp, if (isSelected) tokens.selectedChipBg else tokens.cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { viewModel.setTemperatureUnit(unit) }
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
                NavigationRowItem(
                    icon = Icons.Default.Tune,
                    title = "All units & notification settings",
                    subtitle = "Wind, precipitation, and alert channels",
                    onClick = onOpenSettings,
                    testTag = "you_settings_button"
                )
            }
        }

        // Dashboard & Widgets Section
        item(key = "you_customization") {
            AtmosphericCard {
                CardSectionHeader(
                    title = "Customization",
                    icon = Icons.Default.DashboardCustomize
                )
                NavigationRowItem(
                    icon = Icons.Default.DashboardCustomize,
                    title = "Home screen cards",
                    subtitle = "Reorder cards, hide sections, or change card style",
                    onClick = { viewModel.setCustomizingHome(true) }
                )
                HorizontalDivider(color = tokens.divider)
                NavigationRowItem(
                    icon = Icons.Default.Widgets,
                    title = "Home screen widgets",
                    subtitle = "Preview and pin Android weather widgets",
                    onClick = onNavigateToWidgets,
                    testTag = "you_widgets_hub_button"
                )
            }
        }

        item(key = "ads_YOU_BANNER") {
            com.example.ads.Placement(com.example.ads.AdPlacementKey.YOU_BANNER)
        }

        // Accessibility Section
        item(key = "you_accessibility") {
            AtmosphericCard {
                CardSectionHeader(
                    title = "Accessibility",
                    icon = Icons.Default.AccessibilityNew
                )
                PreferenceToggleRow(
                    title = "Reduced motion",
                    subtitle = "Disable ambient sky particles and transitions",
                    checked = userSettings.reducedMotion,
                    onCheckedChange = { viewModel.updateSettings(userSettings.copy(reducedMotion = it)) }
                )
                HorizontalDivider(color = tokens.divider)
                PreferenceToggleRow(
                    title = "High contrast",
                    subtitle = "Increase card opacity and border definition",
                    checked = userSettings.highContrast,
                    onCheckedChange = { viewModel.updateSettings(userSettings.copy(highContrast = it)) }
                )
            }
        }

        // Notifications Section
        item(key = "you_notifications") {
            val ext = uiState.extendedPrefs
            AtmosphericCard {
                CardSectionHeader(
                    title = "Notifications",
                    icon = Icons.Default.Notifications
                )
                PreferenceToggleRow(
                    title = "Weather notifications",
                    subtitle = "Enable daily briefings and severe alert monitoring",
                    checked = userSettings.notificationsEnabled,
                    onCheckedChange = { viewModel.updateSettings(userSettings.copy(notificationsEnabled = it)) }
                )
                if (userSettings.notificationsEnabled) {
                    HorizontalDivider(color = tokens.divider)
                    PreferenceToggleRow(
                        title = "Evening briefing",
                        subtitle = "Overnight conditions and next-day outlook at ${ext.eveningBriefingHour}:00",
                        checked = ext.eveningBriefingEnabled,
                        onCheckedChange = { viewModel.updateExtendedPrefs(ext.copy(eveningBriefingEnabled = it)) }
                    )
                    HorizontalDivider(color = tokens.divider)
                    PreferenceToggleRow(
                        title = "Air quality alerts",
                        subtitle = "Notify when US AQI reaches ${ext.aqiAlertThreshold}+",
                        checked = ext.aqiAlertsEnabled,
                        onCheckedChange = { viewModel.updateExtendedPrefs(ext.copy(aqiAlertsEnabled = it)) }
                    )
                    HorizontalDivider(color = tokens.divider)
                    PreferenceToggleRow(
                        title = "Quiet hours (${ext.quietStartHour}:00–0${ext.quietEndHour}:00)",
                        subtitle = "Silence non-emergency briefings overnight",
                        checked = ext.quietHoursEnabled,
                        onCheckedChange = { viewModel.updateExtendedPrefs(ext.copy(quietHoursEnabled = it)) }
                    )
                }
            }
        }

        // Data, Sources & Privacy
        item(key = "ads_choices") { com.example.ads.AdChoicesRow() }
        item(key = "you_sources_privacy") {
            AtmosphericCard {
                CardSectionHeader(
                    title = "Weather data & privacy",
                    icon = Icons.Default.VerifiedUser,
                    iconTint = SuccessGreen
                )
                NavigationRowItem(
                    icon = Icons.Default.VerifiedUser,
                    title = "Data & trust center",
                    subtitle = "Providers, cache status and licenses",
                    onClick = onNavigateToTrustCenter
                )
                HorizontalDivider(color = tokens.divider)
                NavigationRowItem(
                    icon = Icons.Default.Info,
                    title = "Privacy & about WeatherFlow",
                    subtitle = "Version 1.0.2 • On-device location privacy",
                    onClick = { isPrivacyDialogOpen = true }
                )
            }
        }
    }

    if (isPrivacyDialogOpen) {
        AlertDialog(
            onDismissRequest = {
                isPrivacyDialogOpen = false
                versionTapCount = 0
            },
            title = { Text("Privacy & About WeatherFlow") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "WeatherFlow (v1.0.2)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clickable {
                            if (AdConfig.ENABLE_DIAGNOSTIC_TOOLS && ads != null) {
                                versionTapCount++
                                if (versionTapCount >= 7) {
                                    versionTapCount = 0
                                    isPrivacyDialogOpen = false
                                    isDiagnosticsOpen = true
                                }
                            }
                        }
                    )
                    Text(
                        "Weather forecasts are provided by MET Norway (CC BY 4.0) and air quality observations by Open-Meteo. " +
                            "Location coordinates are rounded to 4 decimal places before querying weather services. Saved places and preferences are stored locally. Google AdMob may process identifiers, IP address and ad interactions to deliver and measure ads."
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    isPrivacyDialogOpen = false
                    versionTapCount = 0
                }) {
                    Text("Close")
                }
            }
        )
    }

    if (AdConfig.ENABLE_DIAGNOSTIC_TOOLS && isDiagnosticsOpen && ads != null) {
        val clipboard = LocalClipboardManager.current
        val context = LocalContext.current
        var reportText by remember(isDiagnosticsOpen) { mutableStateOf(ads.buildDiagnosticReport()) }

        AlertDialog(
            onDismissRequest = { isDiagnosticsOpen = false },
            title = { Text("Ad Diagnostics") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = reportText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        ads.retryInitializationAndPreload()
                        reportText = ads.buildDiagnosticReport()
                    }) {
                        Text("Retry")
                    }
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(reportText))
                    }) {
                        Text("Copy")
                    }
                    TextButton(onClick = {
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_SUBJECT, "WeatherFlow Ad Diagnostics")
                            putExtra(android.content.Intent.EXTRA_TEXT, reportText)
                        }
                        context.startActivity(android.content.Intent.createChooser(intent, "Share Ad Diagnostics"))
                    }) {
                        Text("Share")
                    }
                    TextButton(onClick = { isDiagnosticsOpen = false }) {
                        Text("Close")
                    }
                }
            }
        )
    }
}

@Composable
private fun NavigationRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String? = null
) {
    val tokens = WeatherFlowThemeTokens.colors
    val mod = if (testTag != null) {
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    } else {
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
    }

    Row(
        modifier = mod.padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tokens.accent,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.Medium
                )
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textTertiary)
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = tokens.textTertiary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun PreferenceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = WeatherFlowThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.Medium
                )
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textTertiary)
            )
        }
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
