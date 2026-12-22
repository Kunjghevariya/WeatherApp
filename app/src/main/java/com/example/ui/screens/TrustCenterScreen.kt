package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.WeatherUiState
import com.example.ui.WeatherViewModel
import com.example.ui.components.AtmosphericCard
import com.example.ui.components.CardSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WeatherFlowThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrustCenterScreen(
    uiState: WeatherUiState,
    viewModel: WeatherViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors
    val spacing = WeatherFlowThemeTokens.spacing
    val freshness = uiState.weatherData?.freshness
    val uriHandler = LocalUriHandler.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Weather Data & Sources",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = tokens.heroTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("trust_back_button")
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
                .testTag("trust_center_list"),
            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.lg)
        ) {
            item(key = "trust_sources") {
                AtmosphericCard(modifier = Modifier.testTag("freshness_audit_card")) {
                    CardSectionHeader(
                        title = "Weather data & freshness",
                        icon = Icons.Default.VerifiedUser,
                        iconTint = SuccessGreen
                    )

                    TrustInfoRow("Weather provider", "MET Norway (Meteorologisk Institutt)")
                    HorizontalDivider(color = tokens.divider)
                    TrustInfoRow("Forecast product", "Locationforecast 2.0 (Compact)")
                    HorizontalDivider(color = tokens.divider)
                    TrustInfoRow("Air quality source", "Open-Meteo Air Quality (CAMS / NOAA)")
                    HorizontalDivider(color = tokens.divider)
                    TrustInfoRow("Last model update", freshness?.providerUpdatedAtIso?.ifBlank { "Recent" } ?: "Unavailable")
                    HorizontalDivider(color = tokens.divider)
                    TrustInfoRow("Cache status", freshness?.latencyOrAgeText ?: "No cached snapshot")
                    HorizontalDivider(color = tokens.divider)
                    TrustInfoRow("License", "Creative Commons BY 4.0")
                }
            }

            item(key = "trust_uncertainty") {
                AtmosphericCard {
                    CardSectionHeader(
                        title = "Forecast uncertainty & alerts",
                        icon = Icons.Default.Psychology
                    )
                    Text(
                        text = "Short-range forecasts (0–6 hours) generally carry higher confidence than multi-day projections. Rain windows reflect hourly model steps rather than exact minute-level radar.",
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                    )
                    Text(
                        text = "Regional alert coverage: Official severe weather alerts are currently fetched from the US National Weather Service (NWS) for US coordinates. Outside the US, always monitor local civil protection agencies.",
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                    )

                    if (com.example.BuildConfig.DEBUG) OutlinedButton(
                        onClick = { viewModel.toggleDemoAlert() },
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_demo_alert_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (uiState.isSimulatedDemoAlertActive) {
                                "Disable Test Alert Simulation"
                            } else {
                                "Simulate Test Alert Banner"
                            },
                            color = tokens.textPrimary
                        )
                    }
                    if (uiState.isSimulatedDemoAlertActive) {
                        StatusPill(text = "Test simulation active (not an official alert)", color = WarningAmber)
                    }
                }
            }

            item(key = "trust_privacy_legal") {
                AtmosphericCard {
                    CardSectionHeader(
                        title = "Privacy & attribution",
                        icon = Icons.Default.PrivacyTip
                    )
                    TrustInfoRow("Location handling", "Coordinates rounded to 4 decimals (~11 m)")
                    HorizontalDivider(color = tokens.divider)
                    TrustInfoRow("App version", "${com.example.BuildConfig.VERSION_NAME} (O Square Apps)")
                    HorizontalDivider(color = tokens.divider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { uriHandler.openUri("https://api.met.no/doc/TermsOfService") }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "MET Norway Terms of Service",
                            style = MaterialTheme.typography.bodyMedium.copy(color = tokens.accent)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open link",
                            tint = tokens.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrustInfoRow(label: String, value: String) {
    val tokens = WeatherFlowThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = tokens.textPrimary,
                fontWeight = FontWeight.Medium
            )
        )
    }
}
