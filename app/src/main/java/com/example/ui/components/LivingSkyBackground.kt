package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.SolarCalculator
import com.example.domain.SolarPhase
import com.example.domain.SolarState
import com.example.domain.WeatherConditionType
import com.example.ui.theme.RefCloudyHorizon
import com.example.ui.theme.RefCloudyLower
import com.example.ui.theme.RefCloudyMid
import com.example.ui.theme.RefCloudyTop
import com.example.ui.theme.RefDaySkyLower
import com.example.ui.theme.RefDaySkyMiddle
import com.example.ui.theme.RefDaySkyUpper
import com.example.ui.theme.RefNightHorizon
import com.example.ui.theme.RefNightLower
import com.example.ui.theme.RefNightMid
import com.example.ui.theme.RefNightTop
import com.example.ui.theme.RefSunriseHorizon
import com.example.ui.theme.RefSunriseLower
import com.example.ui.theme.RefSunriseMid
import com.example.ui.theme.RefSunriseTop
import com.example.ui.theme.RefSunsetHorizon
import com.example.ui.theme.RefSunsetLower
import com.example.ui.theme.RefSunsetMid
import com.example.ui.theme.RefSunsetTop
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class SkyIntensity {
    IMMERSIVE, // Today & Forecast
    SUBDUED,   // Plan & Places
    CALM       // You, Settings, Trust Center, Widgets
}

@Immutable
private data class StarSeed(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val phaseOffset: Float,
    val baseAlpha: Float
)

@Immutable
private data class SkyPalette(
    val top: Color,
    val mid: Color,
    val lower: Color,
    val horizon: Color,
    val waveColor: Color
)

private val STAR_SEEDS: List<StarSeed> = List(60) { idx ->
    val a = ((idx * 73 + 19) % 100) / 100f
    val b = ((idx * 41 + 7) % 100) / 100f
    val c = ((idx * 29 + 11) % 100) / 100f
    StarSeed(
        xFraction = 0.03f + a * 0.94f,
        yFraction = 0.03f + (b * 0.50f),
        radiusDp = 0.75f + (idx % 3) * 0.55f,
        phaseOffset = c * (2f * PI.toFloat()),
        baseAlpha = 0.42f + (idx % 4) * 0.15f
    )
}

@Composable
fun LivingSkyBackground(
    condition: WeatherConditionType,
    isDaytime: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    symbolCode: String? = null,
    latitude: Double = 0.0,
    longitude: Double = 0.0,
    timezoneId: String = "UTC",
    targetTimeMillis: Long = System.currentTimeMillis(),
    cloudCoverPercent: Int = 20,
    windSpeedKmh: Double = 10.0,
    themeOverride: String = "auto",
    intensity: SkyIntensity = SkyIntensity.IMMERSIVE,
    content: @Composable () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isAppForeground by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isAppForeground = when (event) {
                Lifecycle.Event.ON_RESUME, Lifecycle.Event.ON_START -> true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> false
                else -> isAppForeground
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val solarState: SolarState = remember(
        latitude,
        longitude,
        timezoneId,
        targetTimeMillis / 60_000L,
        cloudCoverPercent
    ) {
        SolarCalculator.calculate(
            latitude = latitude,
            longitude = longitude,
            timezoneId = timezoneId,
            targetTimeMillis = targetTimeMillis,
            cloudCoverPercent = cloudCoverPercent
        )
    }

    val effectiveIsDay = when (themeOverride) {
        "day" -> true
        "night" -> false
        else -> if (latitude == 0.0 && longitude == 0.0) isDaytime else solarState.isDaylight
    }

    val effectivePhase = when {
        themeOverride == "night" && solarState.isDaylight -> SolarPhase.NIGHT
        themeOverride == "day" && !solarState.isDaylight -> SolarPhase.MORNING
        latitude == 0.0 && longitude == 0.0 -> if (isDaytime) SolarPhase.MIDDAY else SolarPhase.NIGHT
        else -> solarState.phase
    }

    val targetPalette = remember(effectivePhase, condition, cloudCoverPercent) {
        computeReferenceSkyPalette(effectivePhase, condition, cloudCoverPercent)
    }

    val colorAnimSpec = if (reducedMotion) tween<Color>(durationMillis = 0) else tween<Color>(durationMillis = 650)
    val topColor by animateColorAsState(targetPalette.top, colorAnimSpec, label = "SkyTop")
    val midColor by animateColorAsState(targetPalette.mid, colorAnimSpec, label = "SkyMid")
    val lowerColor by animateColorAsState(targetPalette.lower, colorAnimSpec, label = "SkyLower")
    val horizonColor by animateColorAsState(targetPalette.horizon, colorAnimSpec, label = "SkyHorizon")
    val waveColor by animateColorAsState(targetPalette.waveColor, colorAnimSpec, label = "WaveColor")

    val shouldAnimate = !reducedMotion && isAppForeground && intensity != SkyIntensity.CALM

    // Long, gentle 34s cycle for atmospheric waves and cloud drift
    val waveProgressState = if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "LivingWaveCycle")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 34000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "WaveDrift"
        )
    } else {
        remember { mutableFloatStateOf(0.18f) }
    }

    val particleProgressState = if (
        shouldAnimate && (
            condition == WeatherConditionType.LIGHT_RAIN ||
                condition == WeatherConditionType.HEAVY_RAIN ||
                condition == WeatherConditionType.THUNDERSTORM ||
                condition == WeatherConditionType.SNOW ||
                condition == WeatherConditionType.SLEET ||
                solarState.starVisibility > 0.05f
            )
    ) {
        val transition = rememberInfiniteTransition(label = "LivingParticles")
        val duration = when (condition) {
            WeatherConditionType.HEAVY_RAIN, WeatherConditionType.THUNDERSTORM -> 950
            WeatherConditionType.LIGHT_RAIN, WeatherConditionType.SLEET -> 1300
            WeatherConditionType.SNOW -> 4400
            else -> 6200
        }
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = duration, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ParticlePhase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    // Reusable Path & Paint objects for zero per-frame allocations
    val wavePath1 = remember { Path() }
    val wavePath2 = remember { Path() }
    val wavePath3 = remember { Path() }
    val moonPaint = remember { Paint() }

    val scrimAlpha = when (intensity) {
        SkyIntensity.IMMERSIVE -> 0f
        SkyIntensity.SUBDUED -> if (effectiveIsDay) 0.14f else 0.24f
        SkyIntensity.CALM -> if (effectiveIsDay) 0.24f else 0.38f
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val waveProgress = waveProgressState.value
            val pPhase = particleProgressState.value

            // 1. Multi-stop Reference Atmospheric Sky Gradient
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to topColor,
                    0.38f to midColor,
                    0.74f to lowerColor,
                    1.0f to horizonColor
                )
            )

            // 2. Deterministic Twinkling Stars (night/twilight, attenuated by clouds)
            val starAlphaFactor = if (!effectiveIsDay && themeOverride != "day") {
                val baseVis = if (latitude == 0.0 && longitude == 0.0) {
                    (1f - cloudCoverPercent / 115f).coerceIn(0.12f, 0.90f)
                } else {
                    solarState.starVisibility
                }
                baseVis * if (intensity == SkyIntensity.CALM) 0.35f else 1f
            } else 0f

            if (starAlphaFactor > 0.03f) {
                for (star in STAR_SEEDS) {
                    val twinkle = if (shouldAnimate) {
                        0.68f + 0.32f * sin((pPhase * 2f * PI.toFloat()) + star.phaseOffset)
                    } else 0.85f
                    val alpha = (star.baseAlpha * starAlphaFactor * twinkle).coerceIn(0f, 1f)
                    if (alpha > 0.02f) {
                        drawCircle(
                            color = Color(0xFFF4F8FF).copy(alpha = alpha),
                            radius = star.radiusDp.dp.toPx(),
                            center = Offset(star.xFraction * w, star.yFraction * h)
                        )
                    }
                }
            }

            // 3. Weather Occlusion Factor
            val conditionOcclusion = when (condition) {
                WeatherConditionType.HEAVY_RAIN, WeatherConditionType.THUNDERSTORM -> 0.22f
                WeatherConditionType.CLOUDY, WeatherConditionType.FOG -> 0.35f
                WeatherConditionType.LIGHT_RAIN, WeatherConditionType.SNOW, WeatherConditionType.SLEET -> 0.42f
                WeatherConditionType.PARTLY_CLOUDY_DAY, WeatherConditionType.PARTLY_CLOUDY_NIGHT -> 0.72f
                else -> 1f
            }
            val cloudObscure = ((1f - (cloudCoverPercent.coerceIn(0, 100) / 135f)) * conditionOcclusion)
                .coerceIn(0.15f, 1f)

            // 4. 5-Layer Luminous Sun Rendering
            val showSun = effectiveIsDay && !solarState.isPolarNight && (
                solarState.solarElevationDeg > -1.5 || themeOverride == "day" || (latitude == 0.0 && longitude == 0.0)
                )

            if (showSun && intensity != SkyIntensity.CALM) {
                val sunX = solarState.sunScreenXFraction * w
                val sunY = (solarState.sunScreenYFraction * h).coerceIn(h * 0.10f, h * 0.44f)
                val elevFactor = ((solarState.solarElevationDeg + 2.0) / 55.0).coerceIn(0.0, 1.0).toFloat()
                val sunVisibility = cloudObscure * if (intensity == SkyIntensity.SUBDUED) 0.55f else 1f
                drawLuminousSun(
                    center = Offset(sunX, sunY),
                    discRadius = 32.dp.toPx(),
                    elevFactor = elevFactor,
                    visibility = sunVisibility
                )
            }

            // 5. Realistic Phase-Aware Moon Rendering
            val showMoon = (!effectiveIsDay || solarState.solarElevationDeg < 10.0) &&
                solarState.isMoonVisible &&
                themeOverride != "day" &&
                intensity != SkyIntensity.CALM

            if (showMoon) {
                val twilightFade = if (solarState.solarElevationDeg > 0.0) {
                    (1.0 - (solarState.solarElevationDeg / 10.0)).toFloat().coerceIn(0.15f, 1f)
                } else 1f
                val moonVisibility = (cloudObscure * twilightFade * if (intensity == SkyIntensity.SUBDUED) 0.55f else 0.95f)
                    .coerceIn(0f, 1f)

                if (moonVisibility > 0.04f) {
                    val moonX = solarState.moonScreenXFraction * w
                    val moonY = (solarState.moonScreenYFraction * h).coerceIn(h * 0.10f, h * 0.40f)
                    drawRealisticMoon(
                        center = Offset(moonX, moonY),
                        radius = 20.dp.toPx(),
                        phaseFraction = solarState.moonPhaseFraction.toFloat(),
                        visibility = moonVisibility,
                        skyTint = topColor,
                        paint = moonPaint
                    )
                }
            }

            // 6. Smooth Layered Atmospheric Waves (behind hero/cards, matching reference)
            drawAtmosphericWaves(
                w = w,
                h = h,
                waveProgress = waveProgress,
                waveColor = waveColor,
                intensity = intensity,
                path1 = wavePath1,
                path2 = wavePath2,
                path3 = wavePath3
            )

            // 7. Drifting Soft Clouds (when partly cloudy / cloudy / rain)
            val cloudLayerAlpha = when (condition) {
                WeatherConditionType.CLOUDY, WeatherConditionType.FOG -> 0.16f
                WeatherConditionType.HEAVY_RAIN, WeatherConditionType.THUNDERSTORM -> 0.15f
                WeatherConditionType.LIGHT_RAIN, WeatherConditionType.SNOW, WeatherConditionType.SLEET -> 0.13f
                WeatherConditionType.PARTLY_CLOUDY_DAY, WeatherConditionType.PARTLY_CLOUDY_NIGHT -> 0.10f
                else -> (cloudCoverPercent / 100f) * 0.06f
            } * if (intensity == SkyIntensity.CALM) 0.45f else 1f

            if (cloudLayerAlpha > 0.015f) {
                val windFactor = (1f + (windSpeedKmh.toFloat() / 48f)).coerceIn(1f, 2.0f)
                val cloudTint = if (effectiveIsDay) Color.White else Color(0xFFA7BCD4)
                for (i in 0..2) {
                    val baseY = h * (0.14f + i * 0.10f)
                    val spanW = w * (0.90f + (i % 2) * 0.30f)
                    val offsetX = ((waveProgress * windFactor + i * 0.31f) % 1.35f) * w - w * 0.32f
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(cloudTint.copy(alpha = cloudLayerAlpha), Color.Transparent),
                            center = Offset(offsetX + spanW * 0.5f, baseY),
                            radius = spanW * 0.52f
                        ),
                        topLeft = Offset(offsetX, baseY - 44.dp.toPx()),
                        size = Size(spanW, 88.dp.toPx())
                    )
                }
            }

            // 8. Lightweight Weather Particles
            when (condition) {
                WeatherConditionType.LIGHT_RAIN,
                WeatherConditionType.HEAVY_RAIN,
                WeatherConditionType.THUNDERSTORM -> {
                    val count = if (condition == WeatherConditionType.LIGHT_RAIN) 20 else 34
                    val dropColor = Color(0xFFE8F4FA).copy(alpha = if (intensity == SkyIntensity.CALM) 0.16f else 0.34f)
                    val slant = (windSpeedKmh.toFloat() * 0.32f).coerceIn(4f, 16f)
                    for (i in 0 until count) {
                        val x = ((i * 67 + 13) % 100) / 100f * w
                        val y = (((pPhase + (i.toFloat() / count)) % 1f) * (h + 60f)) - 30f
                        drawLine(
                            color = dropColor,
                            start = Offset(x, y),
                            end = Offset(x - slant, y + 20.dp.toPx()),
                            strokeWidth = 1.3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    if (condition == WeatherConditionType.THUNDERSTORM && shouldAnimate && pPhase in 0.90f..0.94f) {
                        drawRect(color = Color(0xFFD6E0FF).copy(alpha = 0.06f))
                    }
                }
                WeatherConditionType.SNOW, WeatherConditionType.SLEET -> {
                    val count = 26
                    val flakeColor = Color.White.copy(alpha = if (intensity == SkyIntensity.CALM) 0.22f else 0.62f)
                    for (i in 0 until count) {
                        val baseX = ((i * 53 + 17) % 100) / 100f * w
                        val sway = sin((pPhase * 2f * PI.toFloat()) + i) * 10.dp.toPx()
                        val y = (((pPhase + (i.toFloat() / count)) % 1f) * (h + 40f)) - 20f
                        drawCircle(
                            color = flakeColor,
                            radius = (1.6f + (i % 3) * 0.85f).dp.toPx(),
                            center = Offset(baseX + sway, y)
                        )
                    }
                }
                WeatherConditionType.FOG -> {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.45f to Color(0xFFE2ECF2).copy(alpha = 0.18f),
                            1.0f to Color(0xFFB8CAD6).copy(alpha = 0.30f)
                        )
                    )
                }
                else -> Unit
            }

            if (scrimAlpha > 0f) {
                drawRect(color = Color(0xFF0A1426).copy(alpha = scrimAlpha))
            }
        }

        content()
    }
}

private fun DrawScope.drawLuminousSun(
    center: Offset,
    discRadius: Float,
    elevFactor: Float,
    visibility: Float
) {
    val warmCore = lerp(Color(0xFFFFE5B8), Color(0xFFFFF7D0), elevFactor)
    val warmEdge = lerp(Color(0xFFF6B07A), Color(0xFFFFF1B8), elevFactor)
    val innerGlowColor = lerp(Color(0xFFF6B97A), Color(0xFFFFF1B8), elevFactor)
    val outerGlowColor = lerp(Color(0xFFE89D6B), Color(0xFFFFF1B8), elevFactor)

    // Layer 4: Atmospheric Light Scattering
    val scatterRadius = discRadius * 5.2f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                outerGlowColor.copy(alpha = 0.18f * visibility),
                outerGlowColor.copy(alpha = 0.05f * visibility),
                Color.Transparent
            ),
            center = center,
            radius = scatterRadius
        ),
        radius = scatterRadius,
        center = center
    )

    // Layer 3: Outer Atmospheric Glow (2.7x disc)
    val outerRadius = discRadius * 2.7f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                outerGlowColor.copy(alpha = 0.32f * visibility),
                outerGlowColor.copy(alpha = 0.10f * visibility),
                Color.Transparent
            ),
            center = center,
            radius = outerRadius
        ),
        radius = outerRadius,
        center = center
    )

    // Layer 2: Inner Glow (1.6x disc)
    val innerRadius = discRadius * 1.6f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                innerGlowColor.copy(alpha = 0.62f * visibility),
                innerGlowColor.copy(alpha = 0.18f * visibility),
                Color.Transparent
            ),
            center = center,
            radius = innerRadius
        ),
        radius = innerRadius,
        center = center
    )

    // Layer 1: Solar Disc with soft radial brightness variation
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                warmCore.copy(alpha = 0.98f * visibility),
                warmEdge.copy(alpha = 0.90f * visibility),
                warmEdge.copy(alpha = 0.35f * visibility)
            ),
            center = center,
            radius = discRadius
        ),
        radius = discRadius,
        center = center
    )
}

private fun DrawScope.drawRealisticMoon(
    center: Offset,
    radius: Float,
    phaseFraction: Float,
    visibility: Float,
    skyTint: Color,
    paint: Paint
) {
    // Soft moonlight halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFDCE8FA).copy(alpha = 0.24f * visibility),
                Color(0xFFBACCE8).copy(alpha = 0.06f * visibility),
                Color.Transparent
            ),
            center = center,
            radius = radius * 3.4f
        ),
        radius = radius * 3.4f,
        center = center
    )

    // Offscreen layer for crisp phase terminator masking
    val layerBounds = Rect(
        left = center.x - radius - 4f,
        top = center.y - radius - 4f,
        right = center.x + radius + 4f,
        bottom = center.y + radius + 4f
    )

    drawIntoCanvas { canvas ->
        canvas.saveLayer(layerBounds, paint)

        // Cool ivory/silver-blue lunar disc
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFF6F9FF).copy(alpha = visibility),
                    Color(0xFFDEE7F5).copy(alpha = 0.95f * visibility),
                    Color(0xFFC0CFE6).copy(alpha = 0.88f * visibility)
                ),
                center = Offset(center.x - radius * 0.2f, center.y - radius * 0.2f),
                radius = radius * 1.15f
            ),
            radius = radius,
            center = center
        )

        // Subtle lunar mare / crater shading
        drawCircle(
            color = Color(0xFF93A7C7).copy(alpha = 0.14f * visibility),
            radius = radius * 0.24f,
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.15f)
        )
        drawCircle(
            color = Color(0xFF93A7C7).copy(alpha = 0.11f * visibility),
            radius = radius * 0.18f,
            center = Offset(center.x + radius * 0.22f, center.y + radius * 0.20f)
        )
        drawCircle(
            color = Color(0xFF93A7C7).copy(alpha = 0.09f * visibility),
            radius = radius * 0.12f,
            center = Offset(center.x + radius * 0.10f, center.y - radius * 0.32f)
        )

        // Phase shadow mask using DstOut (0 = New, 0.5 = Full, 1 = New)
        val distFromFull = abs(phaseFraction - 0.5f) * 2f // 0 at full, 1 at new
        if (distFromFull > 0.04f) {
            val shiftSign = if (phaseFraction < 0.5f) -1f else 1f
            val maskOffset = shiftSign * radius * (1.85f * (1f - distFromFull))
            drawCircle(
                color = skyTint,
                radius = radius * 1.04f,
                center = Offset(center.x + maskOffset, center.y),
                blendMode = BlendMode.DstOut
            )
        }

        canvas.restore()
    }
}

private fun DrawScope.drawAtmosphericWaves(
    w: Float,
    h: Float,
    waveProgress: Float,
    waveColor: Color,
    intensity: SkyIntensity,
    path1: Path,
    path2: Path,
    path3: Path
) {
    val alphaScale = when (intensity) {
        SkyIntensity.IMMERSIVE -> 1f
        SkyIntensity.SUBDUED -> 0.65f
        SkyIntensity.CALM -> 0.45f
    }

    val p1 = waveProgress * 2f * PI.toFloat()
    val p2 = (waveProgress * 2f * PI.toFloat()) + 1.8f
    val p3 = (waveProgress * 2f * PI.toFloat()) + 3.6f

    // Wave 1 (Upper soft haze band behind hero)
    buildWaveBand(
        path = path1,
        w = w,
        h = h,
        baseY = h * 0.34f,
        amp1 = 18.dp.toPx(),
        amp2 = 14.dp.toPx(),
        phase = p1
    )
    drawPath(path = path1, color = waveColor.copy(alpha = 0.14f * alphaScale))

    // Wave 2 (Middle broad contour)
    buildWaveBand(
        path = path2,
        w = w,
        h = h,
        baseY = h * 0.41f,
        amp1 = 22.dp.toPx(),
        amp2 = 16.dp.toPx(),
        phase = p2
    )
    drawPath(path = path2, color = waveColor.copy(alpha = 0.20f * alphaScale))

    // Wave 3 (Lower soft horizon layer)
    buildWaveBand(
        path = path3,
        w = w,
        h = h,
        baseY = h * 0.48f,
        amp1 = 16.dp.toPx(),
        amp2 = 20.dp.toPx(),
        phase = p3
    )
    drawPath(path = path3, color = waveColor.copy(alpha = 0.24f * alphaScale))
}

private fun buildWaveBand(
    path: Path,
    w: Float,
    h: Float,
    baseY: Float,
    amp1: Float,
    amp2: Float,
    phase: Float
) {
    path.reset()
    val y0 = baseY + sin(phase) * amp1
    val yMid = baseY - cos(phase * 0.7f) * amp2
    val yEnd = baseY + sin(phase + 1.2f) * amp1

    path.moveTo(0f, y0)
    path.cubicTo(
        w * 0.30f, y0 - amp1 * 1.15f,
        w * 0.45f, yMid + amp2 * 1.05f,
        w * 0.65f, yMid
    )
    path.cubicTo(
        w * 0.82f, yMid - amp2 * 0.9f,
        w * 0.92f, yEnd + amp1 * 0.7f,
        w, yEnd
    )
    path.lineTo(w, h)
    path.lineTo(0f, h)
    path.close()
}

private fun computeReferenceSkyPalette(
    phase: SolarPhase,
    condition: WeatherConditionType,
    cloudCoverPercent: Int
): SkyPalette {
    val base = when (phase) {
        SolarPhase.DEEP_NIGHT, SolarPhase.NIGHT -> SkyPalette(
            top = RefNightTop,
            mid = RefNightMid,
            lower = RefNightLower,
            horizon = RefNightHorizon,
            waveColor = Color(0xFF7B98BF)
        )
        SolarPhase.PRE_DAWN, SolarPhase.DAWN -> SkyPalette(
            top = RefSunriseTop,
            mid = RefSunriseMid,
            lower = RefSunriseLower,
            horizon = RefSunriseHorizon,
            waveColor = Color(0xFFFFF0D9)
        )
        SolarPhase.SUNRISE -> SkyPalette(
            top = RefSunriseTop,
            mid = RefSunriseMid,
            lower = RefSunriseLower,
            horizon = RefSunriseHorizon,
            waveColor = Color(0xFFFFF4E3)
        )
        SolarPhase.MORNING, SolarPhase.MIDDAY, SolarPhase.AFTERNOON -> SkyPalette(
            top = RefDaySkyUpper,
            mid = RefDaySkyMiddle,
            lower = RefDaySkyLower,
            horizon = Color(0xFFD7ECF3),
            waveColor = Color(0xFFEFF7FA)
        )
        SolarPhase.GOLDEN_HOUR, SolarPhase.SUNSET -> SkyPalette(
            top = RefSunsetTop,
            mid = RefSunsetMid,
            lower = RefSunsetLower,
            horizon = RefSunsetHorizon,
            waveColor = Color(0xFFFFF5EC)
        )
        SolarPhase.TWILIGHT -> SkyPalette(
            top = Color(0xFF28375E),
            mid = Color(0xFF47577D),
            lower = Color(0xFF756F8C),
            horizon = Color(0xFFA98C9B),
            waveColor = Color(0xFF9EB0CF)
        )
    }

    val isNightPhase = phase in setOf(SolarPhase.DEEP_NIGHT, SolarPhase.NIGHT, SolarPhase.PRE_DAWN, SolarPhase.TWILIGHT)

    return when (condition) {
        WeatherConditionType.CLOUDY, WeatherConditionType.FOG -> {
            val cloudy = if (isNightPhase) {
                SkyPalette(Color(0xFF141E33), Color(0xFF26354D), Color(0xFF3E526B), Color(0xFF536982), Color(0xFF7B90A8))
            } else {
                SkyPalette(RefCloudyTop, RefCloudyMid, RefCloudyLower, RefCloudyHorizon, Color(0xFFE8F0F4))
            }
            lerpPalette(base, cloudy, 0.78f)
        }
        WeatherConditionType.LIGHT_RAIN, WeatherConditionType.HEAVY_RAIN -> {
            val rainy = if (isNightPhase) {
                SkyPalette(Color(0xFF10192D), Color(0xFF1E2D45), Color(0xFF344761), Color(0xFF475C78), Color(0xFF6C819C))
            } else {
                SkyPalette(Color(0xFF476078), Color(0xFF738DA0), Color(0xFFA6BCCB), Color(0xFFD9E5EC), Color(0xFFE0ECF2))
            }
            lerpPalette(base, rainy, 0.82f)
        }
        WeatherConditionType.THUNDERSTORM -> {
            val storm = SkyPalette(Color(0xFF1C233B), Color(0xFF303A59), Color(0xFF4A5373), Color(0xFF656E8A), Color(0xFF838CA8))
            lerpPalette(base, storm, 0.85f)
        }
        WeatherConditionType.SNOW, WeatherConditionType.SLEET -> {
            val snow = if (isNightPhase) {
                SkyPalette(Color(0xFF162238), Color(0xFF283B57), Color(0xFF425978), Color(0xFF5A7291), Color(0xFF9BB0C9))
            } else {
                SkyPalette(Color(0xFF5F778D), Color(0xFF8DA4B5), Color(0xFFC2D3DF), Color(0xFFEDF4F8), Color(0xFFF3F8FA))
            }
            lerpPalette(base, snow, 0.75f)
        }
        WeatherConditionType.PARTLY_CLOUDY_DAY, WeatherConditionType.PARTLY_CLOUDY_NIGHT -> {
            val mix = (cloudCoverPercent / 100f * 0.35f).coerceIn(0.08f, 0.35f)
            val cloudy = if (isNightPhase) {
                SkyPalette(RefNightTop, Color(0xFF283B59), Color(0xFF465E80), Color(0xFF5C7496), Color(0xFF859EBD))
            } else {
                SkyPalette(RefCloudyTop, RefCloudyMid, RefCloudyLower, RefCloudyHorizon, Color(0xFFEAF3F7))
            }
            lerpPalette(base, cloudy, mix)
        }
        else -> base
    }
}

private fun lerpPalette(a: SkyPalette, b: SkyPalette, t: Float): SkyPalette {
    val clamped = t.coerceIn(0f, 1f)
    return SkyPalette(
        top = lerp(a.top, b.top, clamped),
        mid = lerp(a.mid, b.mid, clamped),
        lower = lerp(a.lower, b.lower, clamped),
        horizon = lerp(a.horizon, b.horizon, clamped),
        waveColor = lerp(a.waveColor, b.waveColor, clamped)
    )
}
