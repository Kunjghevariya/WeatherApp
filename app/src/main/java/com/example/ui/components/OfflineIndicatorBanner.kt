package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WeatherFlowThemeTokens

@Composable
fun OfflineIndicatorBanner(
    ageLabel: String,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors
    AtmosphericCard(
        modifier = modifier
            .testTag("offline_indicator")
            .testTag("offline_banner"),
        accentBorderColor = WarningAmber
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudOff,
                    contentDescription = "Offline",
                    tint = WarningAmber,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Offline • Saved weather",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "Updated $ageLabel",
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary),
                        modifier = Modifier.testTag("offline_age_label")
                    )
                }
            }

            FilledTonalButton(
                onClick = onRetryClick,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = tokens.selectedChipBg,
                    contentColor = tokens.selectedChipContent
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("offline_retry_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Retry", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
