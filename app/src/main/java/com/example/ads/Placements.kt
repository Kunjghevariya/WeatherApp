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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.WeatherFlowThemeTokens
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.AdChoicesView
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

/**
 * Renders a consent-gated, theme-aware ad placement.
 * - Adaptive Banners own an independent AdView per mounted placement (no reparenting bugs).
 * - Native placements bind to per-placement NativeAd instances with AdChoices & MediaView.
 */
@Composable
fun Placement(
    placement: AdPlacementKey,
    modifier: Modifier = Modifier
) {
    val ads = LocalAds.current ?: return
    if (!ads.isSafeForAds || !ads.canRequestAds) return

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
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLoaded by remember(placement) { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isLoaded) Modifier.padding(vertical = 6.dp) else Modifier.height(0.dp)),
        contentAlignment = Alignment.Center
    ) {
        val widthDp = maxWidth.value.toInt().coerceAtLeast(300)
        val adSize = remember(widthDp) {
            AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)
        }

        val adView = remember(placement, adSize) {
            AdView(context).apply {
                adUnitId = placement.format.unitId
                setAdSize(adSize)
                setOnPaidEventListener { adValue ->
                    AdDiagnostics.logPaidEvent(context, placement.name, placement.format, adValue)
                }
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        isLoaded = true
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isLoaded = false
                        AdDiagnostics.logLoadFailure(placement.format, placement.name, error.code, error.message)
                    }

                    override fun onAdImpression() {
                        AdDiagnostics.logImpression(context, placement.name, placement.format)
                    }

                    override fun onAdClicked() {
                        ads.suppressNextWarmOpen()
                    }
                }
                loadAd(AdRequest.Builder().build())
            }
        }

        DisposableEffect(lifecycleOwner, adView) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> adView.resume()
                    Lifecycle.Event.ON_PAUSE -> adView.pause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                (adView.parent as? ViewGroup)?.removeView(adView)
                adView.destroy()
            }
        }

        AndroidView(
            factory = { adView },
            update = {}
        )
    }
}

@Composable
private fun NativeAdPlacement(
    placement: AdPlacementKey,
    ads: WeatherAds,
    modifier: Modifier = Modifier
) {
    val ad: NativeAd = ads.nativeFor(placement) ?: return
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
                            text = "Ad"
                            textSize = 11f
                            setTextColor(accentColor)
                            setPadding(dp(6), dp(2), dp(6), dp(2))
                            background = GradientDrawable().apply {
                                setColor(android.graphics.Color.argb(28, android.graphics.Color.red(accentColor), android.graphics.Color.green(accentColor), android.graphics.Color.blue(accentColor)))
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
                        // Unbind view without destroying the cached NativeAd (owned by WeatherAds)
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
    val tokens = WeatherFlowThemeTokens.colors
    Column {
        if (ads.privacy) {
            TextButton(onClick = ads::options) {
                Text("Ad privacy options")
            }
        }
        if (ads.isRewardActive) {
            Text(
                text = "Ad-free reward active: ${ads.rewardRemainingMinutes} min remaining",
                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        } else if (ads.canReward) {
            TextButton(onClick = ads::watch) {
                Text("Watch an ad for 30 minutes without ads")
            }
        }
    }
}

@Composable
fun BonusDialog(ads: WeatherAds) {
    if (ads.offer && ads.safe) {
        AlertDialog(
            onDismissRequest = ads::dismiss,
            title = { Text("Take a 30-minute ad break?") },
            text = {
                Text("Watch one short ad to hide ads across WeatherFlow for 30 minutes. Your widget settings are saved either way.")
            },
            confirmButton = {
                TextButton(onClick = ads::watch) { Text("Watch ad") }
            },
            dismissButton = {
                TextButton(onClick = ads::dismiss) { Text("Skip") }
            }
        )
    }
}
