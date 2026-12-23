package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WeatherFlowThemeTokens
import java.util.Locale

@Immutable
data class ChartBarItem(
    val label: String,
    val dateLabel: String? = null,
    val value: Float,
    val color: Color,
    val isRecommended: Boolean = false
)

@Immutable
data class ChartLinePoint(
    val label: String,
    val dateLabel: String? = null,
    val value: Float,
    val secondaryValue: Float? = null
)

@Composable
fun ChartLegendItem(
    color: Color,
    label: String,
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = tokens.textSecondary)
        )
    }
}

/**
 * Shared interactive bar chart with explicit Y-axis ticks, shared zero baseline,
 * rounded bar tops, subtle grid lines, and time labels positioned strictly below the plot.
 */
@Composable
fun AtmosphericBarChart(
    items: List<ChartBarItem>,
    yMax: Float,
    yTicks: List<Float>,
    unitSuffix: String,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    chartDescription: String,
    modifier: Modifier = Modifier
) {
    val tokens = WeatherFlowThemeTokens.colors
    if (items.isEmpty()) return

    val safeMax = yMax.coerceAtLeast(1f)
    val clampedSelected = selectedIndex.coerceIn(0, items.lastIndex)
    val gridColor = tokens.divider
    val baselineColor = tokens.textTertiary.copy(alpha = 0.45f)
    val highlightColor = tokens.textPrimary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = chartDescription }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            // Left Y-Axis Scale Column
            Column(
                modifier = Modifier
                    .width(38.dp)
                    .fillMaxHeight()
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                yTicks.sortedDescending().forEach { tick ->
                    val tickText = if (tick % 1f == 0f) {
                        "${tick.toInt()}$unitSuffix"
                    } else {
                        String.format(Locale.US, "%.1f%s", tick, unitSuffix)
                    }
                    Text(
                        text = tickText,
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary),
                        maxLines = 1
                    )
                }
            }

            // Plot Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(top = 6.dp, bottom = 2.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(items.size) {
                            detectTapGestures { offset ->
                                val idx = ((offset.x / size.width) * items.size)
                                    .toInt()
                                    .coerceIn(0, items.lastIndex)
                                onSelectIndex(idx)
                            }
                        }
                        .pointerInput(items.size) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val idx = ((change.position.x / size.width) * items.size)
                                    .toInt()
                                    .coerceIn(0, items.lastIndex)
                                onSelectIndex(idx)
                            }
                        }
                ) {
                    val plotW = size.width
                    val plotH = size.height

                    // Horizontal Grid Lines
                    yTicks.forEach { tick ->
                        val frac = (tick / safeMax).coerceIn(0f, 1f)
                        val y = plotH - (frac * plotH)
                        drawLine(
                            color = if (tick == 0f) baselineColor else gridColor,
                            start = Offset(0f, y),
                            end = Offset(plotW, y),
                            strokeWidth = if (tick == 0f) 1.2.dp.toPx() else 0.8.dp.toPx()
                        )
                    }

                    // Bars sharing zero baseline
                    val slotW = plotW / items.size
                    val barW = (slotW * 0.62f).coerceIn(6.dp.toPx(), 24.dp.toPx())
                    val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())

                    items.forEachIndexed { idx, item ->
                        val norm = (item.value / safeMax).coerceIn(0f, 1f)
                        val barH = if (item.value > 0f) (norm * plotH).coerceAtLeast(3.dp.toPx()) else 0f
                        val left = idx * slotW + (slotW - barW) / 2f
                        val isSel = idx == clampedSelected

                        if (item.isRecommended) {
                            drawRoundRect(
                                color = item.color.copy(alpha = 0.14f),
                                topLeft = Offset(left - 2.dp.toPx(), 0f),
                                size = Size(barW + 4.dp.toPx(), plotH),
                                cornerRadius = corner
                            )
                        }

                        if (barH > 0f) {
                            drawRoundRect(
                                color = if (isSel) item.color else item.color.copy(alpha = 0.72f),
                                topLeft = Offset(left, plotH - barH),
                                size = Size(barW, barH),
                                cornerRadius = corner
                            )
                        }

                        if (isSel) {
                            drawLine(
                                color = highlightColor.copy(alpha = 0.75f),
                                start = Offset(left + barW / 2f, 0f),
                                end = Offset(left + barW / 2f, plotH),
                                strokeWidth = 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                            )
                        }
                    }
                }
            }
        }

        // X-Axis Time Labels Strictly Below the Plot
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 38.dp, top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val step = when {
                items.size <= 6 -> 1
                items.size <= 12 -> 3
                else -> 4
            }
            items.forEachIndexed { idx, item ->
                val showLabel = idx == 0 || idx == items.lastIndex || idx % step == 0
                Text(
                    text = if (showLabel) item.label else "",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (idx == clampedSelected) tokens.accent else tokens.textTertiary,
                        fontWeight = if (idx == clampedSelected) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Shared interactive line chart for Wind, Gusts, Temperature, and Humidity.
 */
@Composable
fun AtmosphericLineChart(
    points: List<ChartLinePoint>,
    yMin: Float,
    yMax: Float,
    yTicks: List<Float>,
    unitSuffix: String,
    lineColor: Color,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    chartDescription: String,
    modifier: Modifier = Modifier,
    secondaryLineColor: Color? = null,
) {
    val tokens = WeatherFlowThemeTokens.colors
    if (points.size < 2) return

    val safeMin = yMin
    val safeRange = (yMax - yMin).coerceAtLeast(1f)
    val clampedSelected = selectedIndex.coerceIn(0, points.lastIndex)
    val gridColor = tokens.divider
    val linePath = remember { Path() }
    val fillPath = remember { Path() }
    val secPath = remember { Path() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = chartDescription }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            // Left Y-Axis Scale Column
            Column(
                modifier = Modifier
                    .width(42.dp)
                    .fillMaxHeight()
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                yTicks.sortedDescending().forEach { tick ->
                    Text(
                        text = "${tick.toInt()}$unitSuffix",
                        style = MaterialTheme.typography.labelSmall.copy(color = tokens.textTertiary),
                        maxLines = 1
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(top = 8.dp, bottom = 4.dp, end = 6.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(points.size) {
                            detectTapGestures { offset ->
                                val frac = (offset.x / size.width).coerceIn(0f, 1f)
                                val idx = (frac * points.lastIndex).toInt().coerceIn(0, points.lastIndex)
                                onSelectIndex(idx)
                            }
                        }
                        .pointerInput(points.size) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val frac = (change.position.x / size.width).coerceIn(0f, 1f)
                                val idx = (frac * points.lastIndex).toInt().coerceIn(0, points.lastIndex)
                                onSelectIndex(idx)
                            }
                        }
                ) {
                    val plotW = size.width
                    val plotH = size.height
                    val stepX = plotW / points.lastIndex

                    // Grid lines
                    yTicks.forEach { tick ->
                        val frac = ((tick - safeMin) / safeRange).coerceIn(0f, 1f)
                        val y = plotH - (frac * plotH)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(plotW, y),
                            strokeWidth = 0.8.dp.toPx()
                        )
                    }

                    linePath.reset()
                    fillPath.reset()
                    secPath.reset()
                    var hasSec = false

                    points.forEachIndexed { idx, pt ->
                        val x = idx * stepX
                        val norm = ((pt.value - safeMin) / safeRange).coerceIn(0f, 1f)
                        val y = plotH - (norm * plotH)
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, plotH)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }

                        if (pt.secondaryValue != null && secondaryLineColor != null) {
                            val secNorm = ((pt.secondaryValue - safeMin) / safeRange).coerceIn(0f, 1f)
                            val secY = plotH - (secNorm * plotH)
                            if (!hasSec) {
                                secPath.moveTo(x, secY)
                                hasSec = true
                            } else {
                                secPath.lineTo(x, secY)
                            }
                        }
                    }
                    fillPath.lineTo(plotW, plotH)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            listOf(lineColor.copy(alpha = 0.22f), Color.Transparent)
                        )
                    )
                    if (hasSec && secondaryLineColor != null) {
                        drawPath(
                            path = secPath,
                            color = secondaryLineColor.copy(alpha = 0.75f),
                            style = Stroke(
                                width = 1.6.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                                cap = StrokeCap.Round
                            )
                        )
                    }
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(
                            width = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // Selected point indicator
                    val selX = clampedSelected * stepX
                    val selNorm = ((points[clampedSelected].value - safeMin) / safeRange).coerceIn(0f, 1f)
                    val selY = plotH - (selNorm * plotH)
                    drawLine(
                        color = lineColor.copy(alpha = 0.45f),
                        start = Offset(selX, 0f),
                        end = Offset(selX, plotH),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 5.dp.toPx(),
                        center = Offset(selX, selY)
                    )
                    drawCircle(
                        color = lineColor,
                        radius = 3.dp.toPx(),
                        center = Offset(selX, selY)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 42.dp, top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val step = when {
                points.size <= 6 -> 1
                points.size <= 12 -> 3
                else -> 4
            }
            points.forEachIndexed { idx, pt ->
                val showLabel = idx == 0 || idx == points.lastIndex || idx % step == 0
                Text(
                    text = if (showLabel) pt.label else "",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (idx == clampedSelected) lineColor else tokens.textTertiary,
                        fontWeight = if (idx == clampedSelected) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
            }
        }
    }
}
