package com.example.ads.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ads.AdLifecycleState
import com.example.ui.components.AtmosphericCard
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WeatherFlowThemeTokens

/**
 * Permanent, reusable rewarded advertisement card.
 * Always visible in layout and reactively reflects observable ad state.
 */
@Composable
fun RewardedAdCard(
    adState: AdLifecycleState,
    remainingMinutes: Int,
    onWatchAdClick: () -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors

    AtmosphericCard(
        cornerRadius = 16.dp,
        modifier = modifier.testTag("rewarded_ad_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(2.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (adState == AdLifecycleState.REWARD_ACTIVE) {
                        Icons.Outlined.CheckCircle
                    } else {
                        Icons.Outlined.PlayCircle
                    },
                    contentDescription = null,
                    tint = if (adState == AdLifecycleState.REWARD_ACTIVE) SuccessGreen else tokens.accent,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = if (adState == AdLifecycleState.REWARD_ACTIVE) {
                        "Ad-free experience active"
                    } else {
                        "Enjoy WeatherFlow without ads"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }

            Text(
                text = when (adState) {
                    AdLifecycleState.REWARD_ACTIVE -> {
                        val mins = remainingMinutes.coerceAtLeast(1)
                        "Uninterrupted weather active • $mins min remaining"
                    }
                    AdLifecycleState.OFFLINE -> "Internet required to prepare your ad-free reward."
                    else -> "Watch a short ad to enjoy 30 minutes of uninterrupted weather."
                },
                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
            )

            when (adState) {
                AdLifecycleState.REWARD_ACTIVE -> Unit

                AdLifecycleState.READY -> {
                    Button(
                        onClick = onWatchAdClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.accent,
                            contentColor = tokens.onAccent
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("rewarded_watch_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PlayCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Watch Ad",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }

                AdLifecycleState.IDLE,
                AdLifecycleState.WAITING_FOR_CONSENT,
                AdLifecycleState.INITIALIZING,
                AdLifecycleState.LOADING,
                AdLifecycleState.SHOWING,
                AdLifecycleState.EXPIRED -> {
                    Button(
                        onClick = {},
                        enabled = false,
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = tokens.cardSubtleSurface,
                            disabledContentColor = tokens.textSecondary
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("rewarded_loading_button")
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = tokens.accent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Preparing ad…",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium)
                        )
                    }
                }

                AdLifecycleState.FAILED,
                AdLifecycleState.COOLDOWN -> {
                    OutlinedButton(
                        onClick = onRetryClick,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("rewarded_retry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Retry",
                            color = tokens.accent,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }

                AdLifecycleState.OFFLINE -> {
                    OutlinedButton(
                        onClick = onRetryClick,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("rewarded_offline_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WifiOff,
                            contentDescription = null,
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Internet required",
                            color = tokens.textSecondary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}
