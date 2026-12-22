package com.example.ads

import android.graphics.Color
import android.view.ViewGroup
import android.widget.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.nativead.*

@Composable
internal fun Placement(format: Format) {
    val ads = LocalAds.current ?: return
    val ad = ads.inline(format) ?: return
    key(ad) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 12.dp),
            contentAlignment = androidx.compose.ui.Alignment.Center) {
            if (ad is AdView && maxWidth.value >= (ad.adSize?.width ?: 0)) {
                AndroidView(factory = {
                    (ad.parent as? ViewGroup)?.removeView(ad)
                    ad
                })
            } else if (ad is NativeAd && maxWidth >= 200.dp) {
                AndroidView(modifier = Modifier.fillMaxWidth(), factory = { context ->
                    fun dp(n: Int) = (n * context.resources.displayMetrics.density).toInt()
                    val root = NativeAdView(context)
                    val stack = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        setBackgroundColor(Color.WHITE)
                        setPadding(dp(12), dp(12), dp(12), dp(12))
                    }
                    root.addView(stack, FrameLayout.LayoutParams(-1, -2))
                    fun label(value: String?, size: Float) = TextView(context).apply {
                        text = value
                        textSize = size
                        setTextColor(Color.rgb(24, 44, 58))
                        stack.addView(this)
                    }
                    label("Ad", 13f)
                    root.headlineView = label(ad.headline, 18f)
                    ad.advertiser?.let { root.advertiserView = label(it, 13f) }
                    ad.icon?.drawable?.let { image ->
                        val icon = ImageView(context)
                        icon.setImageDrawable(image)
                        stack.addView(icon, dp(40), dp(40))
                        root.iconView = icon
                    }
                    val media = MediaView(context)
                    stack.addView(media, -1, dp(180))
                    root.mediaView = media
                    ad.body?.let { root.bodyView = label(it, 14f) }
                    ad.callToAction?.let {
                        val button = Button(context)
                        button.text = it
                        stack.addView(button)
                        root.callToActionView = button
                    }
                    root.setNativeAd(ad)
                    root
                }, onRelease = { it.destroy() }, update = {})
            }
        }
    }
}

@Composable
fun AdChoicesRow() {
    val ads = LocalAds.current ?: return
    Column {
        if (ads.privacy) TextButton(onClick = ads::options) { Text("Ad privacy options") }
        if (ads.canReward) TextButton(onClick = ads::watch) {
            Text("Watch an ad for 30 minutes without ads")
        }
    }
}

@Composable
fun BonusDialog(ads: WeatherAds) {
    if (ads.offer && ads.safe) AlertDialog(
        onDismissRequest = ads::dismiss,
        title = { Text("Take a 30-minute ad break?") },
        text = { Text("Finish one ad to hide ads for 30 minutes. Your widget settings stay the same either way.") },
        confirmButton = { TextButton(onClick = ads::watch) { Text("Watch ad") } },
        dismissButton = { TextButton(onClick = ads::dismiss) { Text("Skip") } }
    )
}
