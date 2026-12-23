package com.example.ads

import android.graphics.drawable.GradientDrawable
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.WeatherFlowThemeTokens
import com.google.android.gms.ads.nativead.AdChoicesView
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

/**
 * Renders a consent-gated, theme-aware inline ad placement.
 * - Adaptive Banners attach preloaded placement-scoped AdViews immediately with zero delay.
 * - Native placements bind to per-placement NativeAd instances with AdChoices & MediaView.
 */
@Composable
fun Placement(
    placement: AdPlacementKey,
    modifier: Modifier = Modifier
) {
    val ads = LocalAds.current ?: return
    if (!ads.canShowInlineAds) return

    when (placement.format) {
        AdFormat.ADAPTIVE_BANNER -> AdaptiveBannerPlacement(placement = placement, ads = ads, modifier = modifier)
        AdFormat.NATIVE_ADVANCED, AdFormat.NATIVE_VIDEO -> NativeAdPlacement(placement = placement, ads = ads, modifier = modifier)
        else -> Unit
    }
}

@Composable
private fun AdaptiveBannerPlacement(
    placement: AdPlacementKey,
    ads: WeatherAds,
    modifier: Modifier = Modifier
) {
    // Observe placement state so recomposition happens immediately when preloaded banner transitions to READY
    val state = ads.placementState(placement)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .then(if (state == AdLifecycleState.READY) Modifier.padding(vertical = 6.dp) else Modifier.height(0.dp)),
        contentAlignment = Alignment.Center
    ) {
        val widthDp = maxWidth.value.toInt().coerceAtLeast(300)
        val adView = ads.bannerFor(placement, widthDp)

        if (adView != null && state == AdLifecycleState.READY) {
            DisposableEffect(adView) {
                onDispose {
                    // Detach from parent without destroying preloaded inventory owned by WeatherAds
                    (adView.parent as? ViewGroup)?.removeView(adView)
                }
            }
            AndroidView(
                factory = {
                    (adView.parent as? ViewGroup)?.removeView(adView)
                    adView
                },
                update = {}
            )
        }
    }
}

@Composable
private fun NativeAdPlacement(
    placement: AdPlacementKey,
    ads: WeatherAds,
    modifier: Modifier = Modifier
) {
    // Observe placement state so native card appears immediately upon proactive preload completion
    val state = ads.placementState(placement)
    val ad: NativeAd = ads.nativeFor(placement) ?: return
    if (state != AdLifecycleState.READY) return

    val tokens = WeatherFlowThemeTokens.colors
    val cardColor = tokens.cardSurface.copy(alpha = 0.96f).toArgb()
    val borderColor = tokens.cardBorder.toArgb()
    val textPrimary = tokens.textPrimary.toArgb()
    val textSecondary = tokens.textSecondary.toArgb()
    val accentColor = tokens.accent.toArgb()
    val onAccentColor = tokens.onAccent.toArgb()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (maxWidth >= 220.dp) {
            androidx.compose.runtime.key(ad) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = { context ->
                        fun dp(n: Int) = (n * context.resources.displayMetrics.density).toInt()
                        val root = NativeAdView(context)
                        val container = LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            background = GradientDrawable().apply {
                                setColor(cardColor)
                                cornerRadius = dp(16).toFloat()
                                setStroke(dp(1), borderColor)
                            }
                            setPadding(dp(14), dp(12), dp(14), dp(14))
                        }
                        root.addView(container, FrameLayout.LayoutParams(-1, -2))

                        val headerRow = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = android.view.Gravity.CENTER_VERTICAL
                        }
                        val adBadge = TextView(context).apply {
                            setText(com.example.R.string.ad_badge)
                            textSize = 11f
                            setTextColor(accentColor)
                            setPadding(dp(6), dp(2), dp(6), dp(2))
                            background = GradientDrawable().apply {
                                setColor(
                                    android.graphics.Color.argb(
                                        28,
                                        android.graphics.Color.red(accentColor),
                                        android.graphics.Color.green(accentColor),
                                        android.graphics.Color.blue(accentColor)
                                    )
                                )
                                cornerRadius = dp(4).toFloat()
                            }
                        }
                        headerRow.addView(adBadge)

                        ad.advertiser?.let { adv ->
                            val advView = TextView(context).apply {
                                text = adv
                                textSize = 12f
                                setTextColor(textSecondary)
                                setPadding(dp(8), 0, 0, 0)
                            }
                            headerRow.addView(advView, LinearLayout.LayoutParams(0, -2, 1f))
                            root.advertiserView = advView
                        } ?: run {
                            headerRow.addView(android.view.View(context), LinearLayout.LayoutParams(0, 0, 1f))
                        }

                        val adChoices = AdChoicesView(context)
                        headerRow.addView(adChoices)
                        root.adChoicesView = adChoices
                        container.addView(headerRow)

                        val titleRow = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = android.view.Gravity.CENTER_VERTICAL
                            setPadding(0, dp(8), 0, dp(8))
                        }
                        ad.icon?.drawable?.let { drawable ->
                            val iconView = ImageView(context).apply {
                                setImageDrawable(drawable)
                            }
                            val lp = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                                marginEnd = dp(10)
                            }
                            titleRow.addView(iconView, lp)
                            root.iconView = iconView
                        }
                        val headline = TextView(context).apply {
                            text = ad.headline
                            textSize = 16f
                            setTypeface(null, android.graphics.Typeface.BOLD)
                            setTextColor(textPrimary)
                        }
                        titleRow.addView(headline, LinearLayout.LayoutParams(0, -2, 1f))
                        root.headlineView = headline
                        container.addView(titleRow)

                        val mediaView = MediaView(context)
                        val mediaLp = LinearLayout.LayoutParams(-1, dp(168)).apply {
                            bottomMargin = dp(8)
                        }
                        container.addView(mediaView, mediaLp)
                        root.mediaView = mediaView

                        ad.body?.let { bodyText ->
                            val bodyView = TextView(context).apply {
                                text = bodyText
                                textSize = 13f
                                setTextColor(textSecondary)
                                setPadding(0, 0, 0, dp(10))
                            }
                            container.addView(bodyView)
                            root.bodyView = bodyView
                        }

                        ad.callToAction?.let { ctaText ->
                            val ctaButton = Button(context).apply {
                                text = ctaText
                                textSize = 13f
                                isAllCaps = false
                                setTextColor(onAccentColor)
                                background = GradientDrawable().apply {
                                    setColor(accentColor)
                                    cornerRadius = dp(10).toFloat()
                                }
                            }
                            container.addView(ctaButton, LinearLayout.LayoutParams(-1, dp(42)))
                            root.callToActionView = ctaButton
                        }

                        root.setNativeAd(ad)
                        root
                    },
                    onRelease = { nativeAdView ->
                        nativeAdView.mediaView = null
                        nativeAdView.iconView = null
                        nativeAdView.headlineView = null
                        nativeAdView.bodyView = null
                        nativeAdView.callToActionView = null
                        nativeAdView.advertiserView = null
                        nativeAdView.adChoicesView = null
                    },
                    update = {}
                )
            }
        }
    }
}

@Composable
fun AdChoicesRow() {
    val ads = LocalAds.current ?: return
    if (ads.privacy) {
        Column {
            TextButton(onClick = ads::options) {
                Text("Ad privacy options")
            }
        }
    }
}

@Composable
fun BonusDialog(ads: WeatherAds) {
    if (ads.offer && ads.canShowAutomaticFullscreen) {
        AlertDialog(
            onDismissRequest = ads::dismissBonusOffer,
            title = { Text("Take a 30-minute ad break?") },
            text = {
                Text("Watch one short ad to enjoy WeatherFlow without ads for 30 minutes. Your dashboard customization is already saved.")
            },
            confirmButton = {
                TextButton(onClick = ads::watchBonusOffer) { Text("Watch ad") }
            },
            dismissButton = {
                TextButton(onClick = ads::dismissBonusOffer) { Text("No thanks") }
            }
        )
    }
}
