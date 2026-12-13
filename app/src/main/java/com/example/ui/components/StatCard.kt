package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.util.DateEpochUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    val goalMet: Boolean,
    val isCurrent: Boolean
)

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
                ChartPointData(
                    label = it.dateLabel,
                    hours = it.totalHours,
                    goalMet = it.goalMet,
                    isCurrent = it.isToday
                )
            }

            StatRange.LOCK_IN -> analytics.dayBoxes.map {
                ChartPointData(
                    label = "D${it.dayNumber}",
                    hours = it.totalHours,
                    goalMet = it.goalMet,
                    isCurrent = it.isToday
                )
            }

            StatRange.ALL -> {
                val today = DateEpochUtils.todayEpochDay()
                val grouped = analytics.recentLogs.groupBy { it.epochDay }
                if (grouped.isEmpty()) {
                    analytics.weeklySummary.days.map {
                        ChartPointData(it.dateLabel, it.totalHours, it.goalMet, it.isToday)
                    }
                } else {
                    val minDay = maxOf(
                        grouped.keys.minOrNull() ?: today,
                        today - 29L
                    )
                    (minDay..today).map { epoch ->
                        val hrs = grouped[epoch]?.sumOf { it.hours } ?: 0.0
                        ChartPointData(
                            label = DateEpochUtils.formatShortDate(epoch),
                            hours = hrs,
                            goalMet = hrs >= goal,
                            isCurrent = epoch == today
                        )
                    }
                }
            }
        }
    }

    val totalHours = remember(analytics, selectedRange) {
        when (selectedRange) {
            StatRange.WEEK -> analytics.weeklySummary.totalHours
            StatRange.LOCK_IN -> analytics.totalHoursLogged
            StatRange.ALL -> analytics.recentLogs.sumOf { it.hours }
        }
    }

    val goalCompletionPct = remember(seriesPoints, totalHours, goal, analytics, selectedRange) {
        val targetTotal = when (selectedRange) {
            StatRange.WEEK -> goal * 7.0
            StatRange.LOCK_IN -> analytics.targetTotalHours
            StatRange.ALL -> goal * seriesPoints.size.coerceAtLeast(1)
        }.coerceAtLeast(0.5)
        ((totalHours / targetTotal) * 100.0).coerceIn(0.0, 999.0).toFloat()
    }

    // Rolling number springs matching Stat Card (160 / 22)
    val animatedTotal by animateFloatAsState(
        targetValue = totalHours.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.87f,
            stiffness = 160f
        ),
        label = "stat_card_total"
    )
    val animatedPct by animateFloatAsState(
        targetValue = goalCompletionPct,
        animationSpec = spring(
            dampingRatio = 0.87f,
            stiffness = 160f
        ),
        label = "stat_card_pct"
    )

    val maxY = remember(seriesPoints, goal) {
        max(goal * 1.25, seriesPoints.maxOfOrNull { it.hours } ?: goal).coerceAtLeast(1.0)
    }

    // Store normalized Animatable list and morph smoothly from previous curve heights
    var lastCurveSnapshot by remember { mutableStateOf(listOf(0f)) }
    val pointRatios: List<Animatable<Float, AnimationVector1D>> = remember(seriesPoints.size) {
        val n = seriesPoints.size.coerceAtLeast(1)
        List(n) { idx ->
            val u = if (n > 1) idx / (n - 1).toFloat() else 0f
            val prevCount = lastCurveSnapshot.size.coerceAtLeast(1)
            val sampled = if (prevCount == 1) {
                lastCurveSnapshot[0]
            } else {
                val fIdx = u * (prevCount - 1)
                val lo = fIdx.toInt().coerceIn(0, prevCount - 1)
                val hi = (lo + 1).coerceIn(0, prevCount - 1)
                val frac = fIdx - lo
                lastCurveSnapshot[lo] * (1f - frac) + lastCurveSnapshot[hi] * frac
            }
            Animatable(sampled)
        }
    }

    LaunchedEffect(selectedRange, seriesPoints) {
        val count = seriesPoints.size.coerceAtLeast(1)
        val perStepDelay = (300L / count).coerceIn(10L, 30L)
        seriesPoints.forEachIndexed { idx, pt ->
            val targetRatio = (pt.hours / maxY).toFloat().coerceIn(0f, 1f)
            launch {
                delay(idx * perStepDelay)
                pointRatios[idx].animateTo(
                    targetValue = targetRatio,
                    animationSpec = spring(
                        dampingRatio = 0.62f,
                        stiffness = 200f
                    )
                )
            }
        }
        lastCurveSnapshot = seriesPoints.map { (it.hours / maxY).toFloat().coerceIn(0f, 1f) }
    }

    val activeInspect = scrubbedIndex?.let { seriesPoints.getOrNull(it) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(CardDark)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top header matching Stat Card (.top): label + big rolling number on left, rolling chip on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (activeInspect != null) activeInspect.label else "Study Time",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray
                )
                Text(
                    text = if (activeInspect != null) {
                        "${formatHours(activeInspect.hours)}h"
                    } else {
                        "${formatHours(animatedTotal.toDouble())}h"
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

            AnimatedContent(
                targetState = activeInspect != null,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(130)) },
                label = "stat_delta_chip"
            ) { inspecting ->
                val chipLabel = if (inspecting && activeInspect != null) {
                    if (activeInspect.goalMet) "Goal met" else "Goal ${formatHours(goal)}h"
                } else {
                    "${animatedPct.roundToInt()}% goal"
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Fill2)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = chipLabel,
                        style = TextStyle(
                            fontFamily = AppleSansFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (activeInspect?.goalMet == true) PureWhite else SoftWhite,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }
        }

        // Smooth Catmull-Rom Chart + Live Endpoint Dot
        if (seriesPoints.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .pointerInput(seriesPoints.size) {
                        detectTapGestures { pos ->
                            val count = seriesPoints.size
                            if (count > 0 && size.width > 0) {
                                val frac = (pos.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val idx = (frac * (count - 1)).roundToInt().coerceIn(0, count - 1)
                                scrubbedIndex = if (scrubbedIndex == idx) null else idx
                            }
                        }
                    }
                    .pointerInput(seriesPoints.size) {
                        detectHorizontalDragGestures(
                            onDragEnd = { scrubbedIndex = null },
                            onDragCancel = { scrubbedIndex = null }
                        ) { change, _ ->
                            change.consume()
                            val count = seriesPoints.size
                            if (count > 0 && size.width > 0) {
                                val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                scrubbedIndex = (frac * (count - 1)).roundToInt().coerceIn(0, count - 1)
                            }
                        }
                    }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("hours_line_graph")
                ) {
                    val topPad = 10.dp.toPx()
                    val bottomPad = 10.dp.toPx()
                    val sidePad = 4.dp.toPx()
                    val usableW = (size.width - sidePad * 2f).coerceAtLeast(1f)
                    val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                    // Subtle dashed daily goal target line
                    val goalRatio = (goal / maxY).toFloat().coerceIn(0f, 1f)
                    val goalY = topPad + usableH * (1f - goalRatio)
                    drawLine(
                        color = Fill3,
                        start = Offset(sidePad, goalY),
                        end = Offset(sidePad + usableW, goalY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )

                    val count = seriesPoints.size
                    val stepX = if (count > 1) usableW / (count - 1).toFloat() else usableW / 2f
                    val pts = seriesPoints.indices.map { i ->
                        val x = if (count > 1) sidePad + i * stepX else sidePad + usableW / 2f
                        val r = pointRatios[i].value.coerceIn(-0.05f, 1.05f)
                        val y = topPad + usableH * (1f - r)
                        Offset(x, y)
                    }

                    val curvePath = Path()
                    val fillPath = Path()

                    buildCatmullRomPaths(
                        points = pts,
                        minY = topPad * 0.35f,
                        maxY = size.height,
                        curvePath = curvePath,
                        fillPath = fillPath
                    )

                    if (pts.size >= 2) {
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    PureWhite.copy(alpha = 0.24f),
                                    Color.Transparent
                                ),
                                startY = topPad,
                                endY = size.height
                            )
                        )
                        drawPath(
                            path = curvePath,
                            color = PureWhite,
                            style = Stroke(
                                width = 2.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    val dotIdx = scrubbedIndex ?: pts.lastIndex
                    if (dotIdx in pts.indices) {
                        val dotPt = pts[dotIdx]
                        if (scrubbedIndex != null) {
                            drawLine(
                                color = Fill3,
                                start = Offset(dotPt.x, topPad),
                                end = Offset(dotPt.x, size.height - bottomPad),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                        drawCircle(
                            color = PureWhite.copy(alpha = 0.24f),
                            radius = 8.5.dp.toPx(),
                            center = dotPt
                        )
                        drawCircle(
                            color = PureWhite,
                            radius = 4.5.dp.toPx(),
                            center = dotPt
                        )
                    }
                }
            }
        }

        // Bottom full-width segmented switcher matching Stat Card (.seg + sliding .pill)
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
private fun StatSegmentedControl(
    selected: StatRange,
    onSelect: (StatRange) -> Unit
) {
    val ranges = StatRange.entries
    val selectedIdx = ranges.indexOf(selected).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(CircleShape)
            .background(Fill1)
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / ranges.size
        val pillOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIdx,
            animationSpec = spring(
                dampingRatio = 0.85f,
                stiffness = 380f
            ),
            label = "stat_seg_offset"
        )

        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(Fill3)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            ranges.forEach { range ->
                val isSelected = range == selected
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) PureWhite else MutedGray,
                    animationSpec = tween(durationMillis = 180),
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

private fun buildCatmullRomPaths(
    points: List<Offset>,
    minY: Float,
    maxY: Float,
    curvePath: Path,
    fillPath: Path
) {
    if (points.isEmpty()) return
    if (points.size == 1) {
        curvePath.moveTo(points[0].x, points[0].y)
        return
    }

    curvePath.moveTo(points[0].x, points[0].y)
    fillPath.moveTo(points[0].x, maxY)
    fillPath.lineTo(points[0].x, points[0].y)

    for (i in 0 until points.lastIndex) {
        val p0 = points[(i - 1).coerceAtLeast(0)]
        val p1 = points[i]
        val p2 = points[i + 1]
        val p3 = points[(i + 2).coerceAtMost(points.lastIndex)]

        val c1x = p1.x + (p2.x - p0.x) / 6f
        val c1y = (p1.y + (p2.y - p0.y) / 6f).coerceIn(minY, maxY)
        val c2x = p2.x - (p3.x - p1.x) / 6f
        val c2y = (p2.y - (p3.y - p1.y) / 6f).coerceIn(minY, maxY)

        curvePath.cubicTo(c1x, c1y, c2x, c2y, p2.x, p2.y)
        fillPath.cubicTo(c1x, c1y, c2x, c2y, p2.x, p2.y)
    }

    fillPath.lineTo(points.last().x, maxY)
    fillPath.close()
}
