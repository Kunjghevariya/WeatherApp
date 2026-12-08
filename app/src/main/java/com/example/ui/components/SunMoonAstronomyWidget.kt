package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AstronomyData
import com.example.ui.theme.AmberSunDark
import com.example.ui.theme.StormPurple
import com.example.ui.theme.WeatherFlowThemeTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SunMoonAstronomyWidget(
    astronomy: AstronomyData,
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors
    val animatedSunProgress by animateFloatAsState(
        targetValue = astronomy.sunProgressFraction.coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "SunArcProgress"
    )

    AtmosphericCard(modifier = modifier.testTag("sun_moon_astronomy_widget")) {
        CardSectionHeader(
            title = "Sun & Moon",
            icon = Icons.Default.WbSunny,
            iconTint = AmberSunDark,
            trailing = {
                StatusPill(
                    text = "${astronomy.dayLengthHours}h ${astronomy.dayLengthMinutes}m daylight",
                    color = AmberSunDark
                )
            }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("sun_arc_canvas")
            ) {
                val width = size.width
                val height = size.height
                val horizonY = height - 20f

                drawLine(
                    color = tokens.textTertiary.copy(alpha = 0.35f),
                    start = Offset(20f, horizonY),
                    end = Offset(width - 20f, horizonY),
                    strokeWidth = 1.5.dp.toPx()
                )

                val arcWidth = width - 72f
                val arcHeight = height - 38f
                val arcPath = Path()
                val steps = 48
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val angle = PI - (t * PI)
                    val x = (width / 2f) + (arcWidth / 2f) * cos(angle).toFloat()
                    val y = horizonY - (arcHeight * sin(angle).toFloat())
                    if (i == 0) arcPath.moveTo(x, y) else arcPath.lineTo(x, y)
                }

                drawPath(
                    path = arcPath,
                    color = tokens.textTertiary.copy(alpha = 0.35f),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                    )
                )

                if (astronomy.isSunUp) {
                    val angle = PI - (animatedSunProgress * PI)
                    val sunX = (width / 2f) + (arcWidth / 2f) * cos(angle).toFloat()
                    val sunY = horizonY - (arcHeight * sin(angle).toFloat())

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(AmberSunDark.copy(alpha = 0.45f), Color.Transparent),
                            center = Offset(sunX, sunY),
                            radius = 22.dp.toPx()
                        ),
                        radius = 22.dp.toPx(),
                        center = Offset(sunX, sunY)
                    )
                    drawCircle(
                        color = AmberSunDark,
                        radius = 7.dp.toPx(),
                        center = Offset(sunX, sunY)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AstroStat("Sunrise", astronomy.sunriseTime)
            AstroStat("Solar Noon", astronomy.solarNoonTime)
            AstroStat("Sunset", astronomy.sunsetTime)
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = tokens.cardSubtleSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${astronomy.moonPhaseEmoji} ${astronomy.moonPhaseName}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "${astronomy.moonIlluminationPercent}% illuminated • Next full moon in ${astronomy.nextFullMoonDays}d",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
                    )
                }
                StatusPill(text = "Golden ${astronomy.goldenHourEvening}", color = StormPurple)
            }
        }
    }
}

@Composable
private fun AstroStat(label: String, value: String) {
    val tokens = WeatherFlowThemeTokens.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = tokens.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}
