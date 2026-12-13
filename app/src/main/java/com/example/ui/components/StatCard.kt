package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LockInAnalytics
import com.example.ui.formatHours
import com.example.ui.theme.AppleSansFontFamily
import com.example.ui.theme.CardDark
import com.example.ui.theme.DimGray
import com.example.ui.theme.Fill1
import com.example.ui.theme.Fill2
import com.example.ui.theme.Fill3
import com.example.ui.theme.GraphGreen
import com.example.ui.theme.GraphGreenSoft
import com.example.ui.theme.GraphGreenText
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import kotlin.math.max
import kotlin.math.roundToInt

private enum class StatRange(val label: String) {
    WEEK("Week"),
    LOCK_IN("Lock-In"),
    ALL("All")
}

private data class ChartPointData(
    val label: String,
    val hours: Double,
    val goalMet: Boolean
)

private val GraphFillColors = listOf(Color(0x3D34D17A), Color.Transparent)
private val SegTweenSpec = tween<Float>(durationMillis = 160, easing = FastOutSlowInEasing)
private val SegColorTweenSpec = tween<Color>(durationMillis = 120)
private val CurveRevealTweenSpec = tween<Float>(durationMillis = 220, easing = FastOutSlowInEasing)

@Composable
fun StatCard(
    analytics: LockInAnalytics,
    modifier: Modifier = Modifier
) {
    var selectedRange by remember { mutableStateOf(StatRange.LOCK_IN) }
    var scrubbedIndex by remember(selectedRange) { mutableStateOf<Int?>(null) }

    val goal = analytics.challenge.dailyGoalHours

    val seriesPoints = remember(analytics, selectedRange) {
        when (selectedRange) {
            StatRange.WEEK -> analytics.weeklySummary.days.map {
                ChartPointData(label = it.dateLabel, hours = it.totalHours, goalMet = it.goalMet)
            }

            StatRange.LOCK_IN -> analytics.dayBoxes.map {
                ChartPointData(label = "D${it.dayNumber}", hours = it.totalHours, goalMet = it.goalMet)
            }

            StatRange.ALL -> analytics.allRecentDays.map {
                ChartPointData(label = it.dateLabel, hours = it.totalHours, goalMet = it.goalMet)
            }
        }
    }

    val totalHours = remember(analytics, selectedRange) {
        when (selectedRange) {
            StatRange.WEEK -> analytics.weeklySummary.totalHours
            StatRange.LOCK_IN -> analytics.totalHoursLogged
            StatRange.ALL -> analytics.allTimeTotalHours
        }
    }

    val goalCompletionPct = remember(seriesPoints, totalHours, goal, analytics, selectedRange) {
        val targetTotal = when (selectedRange) {
            StatRange.WEEK -> goal * 7.0
            StatRange.LOCK_IN -> analytics.targetTotalHours
            StatRange.ALL -> goal * seriesPoints.size.coerceAtLeast(1)
        }.coerceAtLeast(0.5)
        ((totalHours / targetTotal) * 100.0).coerceIn(0.0, 999.0).roundToInt()
    }

    val maxY = remember(seriesPoints, goal) {
        max(goal * 1.25, seriesPoints.maxOfOrNull { it.hours } ?: goal).coerceAtLeast(1.0)
    }

    val count = seriesPoints.size.coerceAtLeast(1)
    val startRatios = remember(count) { FloatArray(count) { 0f } }
    val targetRatios = remember(count) { FloatArray(count) { 0f } }
    var lastCurveSnapshot by remember { mutableStateOf(floatArrayOf(0f)) }

    val revealAnim = remember { Animatable(0f) }

    LaunchedEffect(selectedRange, seriesPoints) {
        val prev = lastCurveSnapshot
        val prevCount = prev.size.coerceAtLeast(1)
        for (i in 0 until count) {
            val u = if (count > 1) i / (count - 1).toFloat() else 0f
            val sampled = if (prevCount == 1) {
                prev[0]
            } else {
                val fIdx = u * (prevCount - 1)
                val lo = fIdx.toInt().coerceIn(0, prevCount - 1)
                val hi = (lo + 1).coerceIn(0, prevCount - 1)
                val frac = fIdx - lo
                prev[lo] * (1f - frac) + prev[hi] * frac
            }
            startRatios[i] = sampled
            targetRatios[i] = (seriesPoints.getOrNull(i)?.hours?.div(maxY) ?: 0.0)
                .toFloat()
                .coerceIn(0f, 1f)
        }
        revealAnim.snapTo(0f)
        revealAnim.animateTo(
            targetValue = 1f,
            animationSpec = CurveRevealTweenSpec
        )
        lastCurveSnapshot = targetRatios.copyOf()
    }

    val activeInspect = scrubbedIndex?.let { seriesPoints.getOrNull(it) }
    val isGoalBadgePositive = if (activeInspect != null) activeInspect.goalMet else goalCompletionPct >= 100

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(CardDark)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = activeInspect?.label ?: "Study Time",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray
                )
                Text(
                    text = if (activeInspect != null) {
                        "${formatHours(activeInspect.hours)}h"
                    } else {
                        "${formatHours(totalHours)}h"
                    },
                    style = TextStyle(
                        fontFamily = AppleSansFontFamily,
                        fontSize = 34.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PureWhite,
                        letterSpacing = (-0.8).sp,
                        fontFeatureSettings = "tnum"
                    )
                )
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isGoalBadgePositive) GraphGreenSoft else Fill2)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (activeInspect != null) {
                        if (activeInspect.goalMet) "Goal met" else "Goal ${formatHours(goal)}h"
                    } else {
                        "${goalCompletionPct}% goal"
                    },
                    style = TextStyle(
                        fontFamily = AppleSansFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isGoalBadgePositive) GraphGreenText else SoftWhite,
                        fontFeatureSettings = "tnum"
                    )
                )
            }
        }

        if (seriesPoints.isNotEmpty()) {
            StatSplineCanvas(
                count = count,
                startRatios = startRatios,
                targetRatios = targetRatios,
                progressProvider = { revealAnim.value },
                goalRatio = (goal / maxY).toFloat().coerceIn(0f, 1f),
                scrubbedIndex = scrubbedIndex,
                onTapIndex = { idx ->
                    scrubbedIndex = if (scrubbedIndex == idx) null else idx
                }
            )
        }

        StatSegmentedControl(
            selected = selectedRange,
            onSelect = { selectedRange = it }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (seriesPoints.isNotEmpty()) {
                    "${seriesPoints.first().label} – ${seriesPoints.last().label}"
                } else "",
                style = MaterialTheme.typography.labelSmall,
                color = DimGray
            )
            Text(
                text = "Goal ${formatHours(goal)}h/d",
                style = MaterialTheme.typography.labelSmall,
                color = DimGray
            )
        }
    }
}

@Composable
private fun StatSplineCanvas(
    count: Int,
    startRatios: FloatArray,
    targetRatios: FloatArray,
    progressProvider: () -> Float,
    goalRatio: Float,
    scrubbedIndex: Int?,
    onTapIndex: (Int) -> Unit
) {
    val curvePath = remember { Path() }
    val fillPath = remember { Path() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f) }
    val xs = remember(count) { FloatArray(count) }
    val ys = remember(count) { FloatArray(count) }
    var cachedFillHeight by remember { mutableFloatStateOf(-1f) }
    var cachedBrush by remember { mutableStateOf<Brush?>(null) }
    var cachedStrokeWidth by remember { mutableFloatStateOf(-1f) }
    var cachedStroke by remember { mutableStateOf<Stroke?>(null) }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp)
            .pointerInput(count) {
                detectTapGestures { pos ->
                    if (count > 0 && size.width > 0) {
                        val frac = (pos.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onTapIndex((frac * (count - 1)).roundToInt().coerceIn(0, count - 1))
                    }
                }
            }
            .testTag("hours_line_graph")
    ) {
        val topPad = 10.dp.toPx()
        val bottomPad = 10.dp.toPx()
        val sidePad = 4.dp.toPx()
        val usableW = (size.width - sidePad * 2f).coerceAtLeast(1f)
        val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

        if (cachedFillHeight != size.height || cachedBrush == null) {
            cachedFillHeight = size.height
            cachedBrush = Brush.verticalGradient(
                colors = GraphFillColors,
                startY = topPad,
                endY = size.height
            )
        }

        val strokePx = 2.dp.toPx()
        if (cachedStrokeWidth != strokePx || cachedStroke == null) {
            cachedStrokeWidth = strokePx
            cachedStroke = Stroke(
                width = strokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        }

        val goalY = topPad + usableH * (1f - goalRatio)
        drawLine(
            color = Fill3,
            start = Offset(sidePad, goalY),
            end = Offset(sidePad + usableW, goalY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dashEffect
        )

        val p = progressProvider()
        val stepX = if (count > 1) usableW / (count - 1).toFloat() else usableW / 2f

        for (i in 0 until count) {
            val r = (startRatios[i] + (targetRatios[i] - startRatios[i]) * p)
                .coerceIn(0f, 1f)
            xs[i] = if (count > 1) sidePad + i * stepX else sidePad + usableW / 2f
            ys[i] = topPad + usableH * (1f - r)
        }

        curvePath.reset()
        fillPath.reset()
        if (count >= 2) {
            curvePath.moveTo(xs[0], ys[0])
            fillPath.moveTo(xs[0], size.height)
            fillPath.lineTo(xs[0], ys[0])

            for (i in 0 until count - 1) {
                val midX = (xs[i] + xs[i + 1]) * 0.5f
                val midY = (ys[i] + ys[i + 1]) * 0.5f
                curvePath.quadraticTo(xs[i], ys[i], midX, midY)
                fillPath.quadraticTo(xs[i], ys[i], midX, midY)
            }
            val lastIdx = count - 1
            curvePath.lineTo(xs[lastIdx], ys[lastIdx])
            fillPath.lineTo(xs[lastIdx], ys[lastIdx])
            fillPath.lineTo(xs[lastIdx], size.height)
            fillPath.close()

            cachedBrush?.let { drawPath(path = fillPath, brush = it) }
            cachedStroke?.let {
                drawPath(
                    path = curvePath,
                    color = GraphGreen,
                    style = it
                )
            }
        }

        val dotIdx = scrubbedIndex ?: (count - 1)
        if (dotIdx in 0 until count) {
            val dotCenter = Offset(xs[dotIdx], ys[dotIdx])
            if (scrubbedIndex != null) {
                drawLine(
                    color = Fill3,
                    start = Offset(dotCenter.x, topPad),
                    end = Offset(dotCenter.x, size.height - bottomPad),
                    strokeWidth = 1.dp.toPx()
                )
            }
            drawCircle(
                color = GraphGreen,
                radius = 4.dp.toPx(),
                center = dotCenter
            )
        }
    }
}

@Composable
private fun StatSegmentedControl(
    selected: StatRange,
    onSelect: (StatRange) -> Unit
) {
    val ranges = StatRange.entries
    val selectedIdx = ranges.indexOf(selected).coerceAtLeast(0)
    var innerWidthPx by remember { mutableFloatStateOf(0f) }
    val segmentWidthPx = if (innerWidthPx > 0f) innerWidthPx / ranges.size else 0f

    val pillOffsetPx = animateFloatAsState(
        targetValue = segmentWidthPx * selectedIdx,
        animationSpec = SegTweenSpec,
        label = "stat_seg_offset"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(CircleShape)
            .background(Fill1)
            .padding(3.dp)
            .onSizeChanged { innerWidthPx = it.width.toFloat() }
    ) {
        // Draw sliding pill cleanly in Canvas Draw phase (zero SubcomposeLayout or relayout)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val segW = size.width / ranges.size
            val corner = size.height / 2f
            drawRoundRect(
                color = Fill3,
                topLeft = Offset(pillOffsetPx.value, 0f),
                size = Size(segW, size.height),
                cornerRadius = CornerRadius(corner, corner)
            )
        }

        Row(modifier = Modifier.fillMaxSize()) {
            ranges.forEach { range ->
                val isSelected = range == selected
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) PureWhite else MutedGray,
                    animationSpec = SegColorTweenSpec,
                    label = "seg_txt"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(range) }
                        .testTag("stat_range_${range.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = range.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = textColor
                    )
                }
            }
        }
    }
}
