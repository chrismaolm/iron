package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DayMetricPoint
import com.example.ui.theme.AppShapes
import kotlin.math.max

/**
 * Dual-ring calorie progress indicator (Red = Burned, Orange = Intake).
 */
@Composable
fun CalorieProgressRing(
    burnedProgress: Float,
    intakeProgress: Float,
    centerLabel: String,
    centerCaption: String,
    modifier: Modifier = Modifier,
    size: Dp = 116.dp,
) {
    val animBurn by animateFloatAsState(burnedProgress.coerceIn(0f, 1f), tween(500), label = "burn")
    val animIntake by animateFloatAsState(intakeProgress.coerceIn(0f, 1f), tween(500), label = "intake")
    val trackColor = MaterialTheme.colorScheme.surfaceContainer
    val red = MaterialTheme.colorScheme.primary
    val orange = MaterialTheme.colorScheme.secondary

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeOuter = 11.dp.toPx()
            val strokeInner = 9.dp.toPx()
            val insetOuter = strokeOuter / 2f
            val insetInner = strokeOuter + 8.dp.toPx()

            // Outer Burn track + arc
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(insetOuter, insetOuter),
                size = Size(this.size.width - strokeOuter, this.size.height - strokeOuter),
                style = Stroke(width = strokeOuter, cap = StrokeCap.Round),
            )
            drawArc(
                color = red,
                startAngle = -90f,
                sweepAngle = 360f * animBurn,
                useCenter = false,
                topLeft = Offset(insetOuter, insetOuter),
                size = Size(this.size.width - strokeOuter, this.size.height - strokeOuter),
                style = Stroke(width = strokeOuter, cap = StrokeCap.Round),
            )

            // Inner Intake track + arc
            val innerDiameter = this.size.width - insetInner * 2f
            if (innerDiameter > 20f) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(insetInner, insetInner),
                    size = Size(innerDiameter, innerDiameter),
                    style = Stroke(width = strokeInner, cap = StrokeCap.Round),
                )
                drawArc(
                    color = orange,
                    startAngle = -90f,
                    sweepAngle = 360f * animIntake,
                    useCenter = false,
                    topLeft = Offset(insetInner, insetInner),
                    size = Size(innerDiameter, innerDiameter),
                    style = Stroke(width = strokeInner, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = centerCaption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Grouped bar chart comparing daily Calorie Burn (crimson) and Calorie Intake (ember orange).
 */
@Composable
fun BurnVsIntakeBarChart(
    points: List<DayMetricPoint>,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val red = MaterialTheme.colorScheme.primary
    val orange = MaterialTheme.colorScheme.secondary
    val maxVal = max(1, points.maxOf { max(it.burnedKcal, it.intakeKcal) }).toFloat()
    val stride = if (points.size > 10) (points.size / 6).coerceAtLeast(1) else 1

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp),
        ) {
            val count = points.size
            val groupWidth = size.width / count
            val barWidth = (groupWidth * 0.28f).coerceIn(3.dp.toPx(), 14.dp.toPx())
            val gap = (groupWidth * 0.08f).coerceAtLeast(2.dp.toPx())
            val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

            points.forEachIndexed { idx, p ->
                val cx = groupWidth * idx + groupWidth / 2f
                val burnH = ((p.burnedKcal / maxVal) * (size.height - 6.dp.toPx())).coerceAtLeast(4.dp.toPx())
                val intakeH = ((p.intakeKcal / maxVal) * (size.height - 6.dp.toPx())).coerceAtLeast(4.dp.toPx())

                drawRoundRect(
                    color = orange.copy(alpha = 0.88f),
                    topLeft = Offset(cx - barWidth - gap / 2f, size.height - intakeH),
                    size = Size(barWidth, intakeH),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = red,
                    topLeft = Offset(cx + gap / 2f, size.height - burnH),
                    size = Size(barWidth, burnH),
                    cornerRadius = corner,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            points.forEachIndexed { idx, p ->
                if (idx % stride == 0 || idx == points.lastIndex) {
                    Text(
                        text = p.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Single-series activity duration rounded bar chart.
 */
@Composable
fun DurationTrendChart(
    points: List<DayMetricPoint>,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val red = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.surfaceContainerHigh
    val maxVal = max(30, points.maxOf { it.durationMinutes }).toFloat()
    val stride = if (points.size > 10) (points.size / 6).coerceAtLeast(1) else 1

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp),
        ) {
            val count = points.size
            val slot = size.width / count
            val barW = (slot * 0.52f).coerceIn(4.dp.toPx(), 20.dp.toPx())
            val corner = CornerRadius(barW / 2f, barW / 2f)

            points.forEachIndexed { idx, p ->
                val cx = slot * idx + slot / 2f
                val h = ((p.durationMinutes / maxVal) * (size.height - 6.dp.toPx())).coerceAtLeast(4.dp.toPx())
                val color = if (idx == points.lastIndex) red else if (p.durationMinutes > 0) red.copy(alpha = 0.45f) else muted
                drawRoundRect(
                    color = color,
                    topLeft = Offset(cx - barW / 2f, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = corner,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            points.forEachIndexed { idx, p ->
                if (idx % stride == 0 || idx == points.lastIndex) {
                    Text(
                        text = p.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Smooth cubic bezier weight trend curve with subtle gradient area fill and dashed goal reference line.
 */
@Composable
fun WeightTrendLineChart(
    points: List<DayMetricPoint>,
    targetWeightKg: Double,
    modifier: Modifier = Modifier,
) {
    val valid = points.mapIndexedNotNull { index, p -> p.weightKg?.let { index to it } }
    if (valid.isEmpty()) return

    val lineColor = MaterialTheme.colorScheme.secondary
    val dotColor = MaterialTheme.colorScheme.primary
    val goalColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    val minW = minOf(valid.minOf { it.second }, targetWeightKg) - 0.8
    val maxW = maxOf(valid.maxOf { it.second }, targetWeightKg) + 0.8
    val span = (maxW - minW).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
        ) {
            val topPad = 14.dp.toPx()
            val bottomPad = 14.dp.toPx()
            val h = size.height - topPad - bottomPad

            // Dashed target weight line
            val targetY = topPad + ((maxW - targetWeightKg) / span * h).toFloat()
            drawLine(
                color = goalColor,
                start = Offset(0f, targetY),
                end = Offset(size.width, targetY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
            )

            val coords = valid.mapIndexed { idx, (_, w) ->
                val x = if (valid.size == 1) size.width / 2f else (idx.toFloat() / (valid.size - 1)) * (size.width - 16.dp.toPx()) + 8.dp.toPx()
                val y = topPad + ((maxW - w) / span * h).toFloat()
                Offset(x, y)
            }

            if (coords.size >= 2) {
                val path = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 0 until coords.lastIndex) {
                        val p0 = coords[i]
                        val p1 = coords[i + 1]
                        val midX = (p0.x + p1.x) / 2f
                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(path)
                    lineTo(coords.last().x, size.height)
                    lineTo(coords.first().x, size.height)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.24f), Color.Transparent),
                    ),
                )
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            coords.forEachIndexed { idx, pt ->
                val isLast = idx == coords.lastIndex
                drawCircle(
                    color = if (isLast) dotColor else lineColor,
                    radius = if (isLast) 5.5.dp.toPx() else 3.8.dp.toPx(),
                    center = pt,
                )
                drawCircle(
                    color = surfaceColor,
                    radius = if (isLast) 2.2.dp.toPx() else 1.5.dp.toPx(),
                    center = pt,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = points[valid.first().first].shortLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = String.format("%.1f kg", valid.last().second),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = points[valid.last().first].shortLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Compact 7-day self-rating score mini bars for the Weekly Report sheet.
 */
@Composable
fun SelfRatingMiniBars(
    dailyScores: List<Pair<String, Int>>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        dailyScores.forEach { (label, score) ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val frac = (score / 10f).coerceIn(0.08f, 1f)
                val barColor = when {
                    score >= 8 -> MaterialTheme.colorScheme.primary
                    score >= 5 -> MaterialTheme.colorScheme.secondary
                    score > 0 -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                }
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 56.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 14.dp, height = (56.dp * frac))
                            .clip(AppShapes.Pill)
                            .background(barColor, AppShapes.Pill),
                    )
                }
                Text(
                    text = if (score > 0) score.toString() else "-",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = label.takeLast(2),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
