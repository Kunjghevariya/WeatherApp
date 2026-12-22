package com.example.ui.screens

import android.content.Context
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.WeatherIconService
import com.example.ui.WeatherUiState
import com.example.ui.WeatherViewModel
import com.example.ui.components.AtmosphericCard
import com.example.ui.components.CardSectionHeader
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WeatherFlowThemeTokens
import com.example.widget.WeatherAppWidgetProvider
import com.example.widget.WidgetManager

enum class WidgetTheme(val displayName: String, val gradient: List<Color>, val borderColor: Color) {
    FROSTED("Frosted", listOf(Color(0xFF1E293B), Color(0xFF0F172A)), Color(0xFF38BDF8).copy(alpha = 0.35f)),
    OLED("OLED", listOf(Color(0xFF000000), Color(0xFF07090F)), Color(0xFF334155)),
    AURORA("Aurora", listOf(Color(0xFF1E1B4B), Color(0xFF0F172A)), Color(0xFFA855F7).copy(alpha = 0.45f)),
    CYBER("Cyber", listOf(Color(0xFF082F49), Color(0xFF0C1929)), Color(0xFF06B6D4).copy(alpha = 0.45f))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetsHubScreen(
    uiState: WeatherUiState,
    viewModel: WeatherViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = WeatherFlowThemeTokens.colors
    val spacing = WeatherFlowThemeTokens.spacing
    // Always use LIVE weather for widget previews (never Time Travel preview values)
    val current = uiState.weatherData?.current
    val tempUnit = uiState.userSettings.tempUnit

    val prefs = remember { context.getSharedPreferences("weather_widget_cache", Context.MODE_PRIVATE) }
    val initialTheme = when (prefs.getString("widget_theme", "frosted")) {
        "oled", "obsidian" -> WidgetTheme.OLED
        "aurora", "cosmic" -> WidgetTheme.AURORA
        "cyber" -> WidgetTheme.CYBER
        else -> WidgetTheme.FROSTED
    }
    val initialForm = prefs.getInt("widget_form_factor", 2).coerceIn(0, 2)

    var selectedWidgetIndex by remember { mutableIntStateOf(initialForm) } // 0: 1x1, 1: 4x1, 2: 4x2
    var selectedTheme by remember { mutableStateOf(initialTheme) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val displayTemp = current?.let {
        if (tempUnit == "F") "${((it.temperatureC * 9 / 5) + 32).toInt()}°" else "${it.temperatureC.toInt()}°"
    } ?: "--°"

    val displayHigh = current?.let {
        if (tempUnit == "F") "${((it.maxTempTodayC * 9 / 5) + 32).toInt()}°" else "${it.maxTempTodayC.toInt()}°"
    } ?: "--°"

    val displayLow = current?.let {
        if (tempUnit == "F") "${((it.minTempTodayC * 9 / 5) + 32).toInt()}°" else "${it.minTempTodayC.toInt()}°"
    } ?: "--°"

    val condLabel = current?.conditionLabel ?: "WeatherFlow"
    val symbolCode = current?.symbolCode ?: "clearsky_day"
    val rainChance = uiState.weatherData?.hourly?.firstOrNull()?.precipProbability ?: 0

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Home Screen Widgets",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = tokens.heroTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("widgets_hub_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = tokens.heroTextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = Color.Transparent,
        modifier = modifier.fillMaxSize()
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("widgets_hub_scroll"),
            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.lg)
        ) {
            item(key = "widget_selector") {
                AtmosphericCard {
                    CardSectionHeader(
                        title = "Supported widget layouts",
                        icon = Icons.Default.Widgets,
                        subtitle = "Widgets always display live weather for your active city"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val sizes = listOf("1x1 Quick", "4x1 Pill", "4x2 Detailed")
                        sizes.forEachIndexed { index, label ->
                            val isSelected = selectedWidgetIndex == index
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) tokens.selectedChipBg else tokens.unselectedChipBg,
                                border = BorderStroke(1.dp, if (isSelected) tokens.selectedChipBg else tokens.cardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedWidgetIndex = index
                                        WidgetManager.saveCustomization(
                                            context,
                                            selectedTheme.name.lowercase(),
                                            0.85f,
                                            index
                                        )
                                    }
                                    .testTag("widget_size_tab_$index")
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
                    }
                }
            }

            // Realistic Preview
            item(key = "widget_preview") {
                AtmosphericCard {
                    Text(
                        text = "Preview",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFF0E213D), Color(0xFF091124))))
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val bgBrush = Brush.linearGradient(selectedTheme.gradient)
                        when (selectedWidgetIndex) {
                            0 -> {
                                // 1x1 Quick Capsule
                                Box(
                                    modifier = Modifier
                                        .size(width = 132.dp, height = 132.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(bgBrush)
                                        .border(1.dp, selectedTheme.borderColor, RoundedCornerShape(24.dp))
                                        .padding(14.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = uiState.currentCity.name,
                                            style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                                            maxLines = 1
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = displayTemp,
                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                            Icon(
                                                imageVector = WeatherIconService.getStandardizedIcon(symbolCode),
                                                contentDescription = null,
                                                tint = WeatherIconService.getIconTint(symbolCode),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = "H:$displayHigh L:$displayLow",
                                            style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFCBD5E1))
                                        )
                                    }
                                }
                            }
                            1 -> {
                                // 4x1 Pill
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(bgBrush)
                                        .border(1.dp, selectedTheme.borderColor, RoundedCornerShape(24.dp))
                                        .padding(horizontal = 18.dp, vertical = 14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = uiState.currentCity.name,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    color = Color.White,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            )
                                            Text(
                                                text = "$condLabel • Rain $rainChance%",
                                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFCBD5E1))
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = WeatherIconService.getStandardizedIcon(symbolCode),
                                                contentDescription = null,
                                                tint = WeatherIconService.getIconTint(symbolCode),
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Text(
                                                text = displayTemp,
                                                style = MaterialTheme.typography.headlineSmall.copy(
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            else -> {
                                // 4x2 Detailed Matrix
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(bgBrush)
                                        .border(1.dp, selectedTheme.borderColor, RoundedCornerShape(24.dp))
                                        .padding(18.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Column {
                                                Text(
                                                    text = uiState.currentCity.name,
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        color = Color.White,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                )
                                                Text(
                                                    text = condLabel,
                                                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFCBD5E1))
                                                )
                                            }
                                            Text(
                                                text = displayTemp,
                                                style = MaterialTheme.typography.displaySmall.copy(
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "H: $displayHigh  L: $displayLow",
                                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFCBD5E1))
                                            )
                                            Text(
                                                text = "Rain: $rainChance% • Wind: ${current?.windSpeedKmh?.toInt() ?: 0} km/h",
                                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF7DD3FC))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Theme Picker
            item(key = "widget_theme") {
                AtmosphericCard {
                    Text(
                        text = "Widget style",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetTheme.values().forEach { theme ->
                            val isSelected = selectedTheme == theme
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) tokens.selectedChipBg else tokens.unselectedChipBg,
                                border = BorderStroke(1.dp, if (isSelected) tokens.selectedChipBg else tokens.cardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedTheme = theme
                                        WidgetManager.saveCustomization(
                                            context,
                                            theme.name.lowercase(),
                                            0.85f,
                                            selectedWidgetIndex
                                        )
                                    }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                ) {
                                    Text(
                                        text = theme.displayName,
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

            // Add to Home Screen Action
            item(key = "widget_pin_action") {
                Button(
                    onClick = {
                        WidgetManager.saveCustomization(
                            context,
                            selectedTheme.name.lowercase(),
                            0.85f,
                            selectedWidgetIndex
                        )
                        val pinned = WeatherAppWidgetProvider.requestPinWidget(context, selectedWidgetIndex)
                        statusBanner = if (pinned) {
                            "Widget pin request sent to your launcher."
                        } else {
                            "Style saved. Add the WeatherFlow widget from your home screen widget picker."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AddToHomeScreen, contentDescription = null, tint = tokens.onAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Add to Home Screen",
                        color = tokens.onAccent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }

                if (statusBanner != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 10.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                        Text(
                            text = statusBanner!!,
                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                        )
                    }
                }
            }

            item(key = "ads_WIDGETS_NATIVE") {
                com.example.ads.Placement(com.example.ads.AdPlacementKey.WIDGETS_NATIVE)
            }
        }
    }
}
