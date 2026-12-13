package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppleSansFontFamily
import com.example.ui.theme.DimGray
import com.example.ui.theme.Fill3
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

@Immutable
data class JellyTickLabel(
    val value: Float,
    val label: String
)

@Composable
fun JellySlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    stepSize: Float,
    tickLabels: List<JellyTickLabel>,
    formatBubble: (Float) -> String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: ((Float) -> Unit)? = null,
    sliderTag: String = "jelly_slider"
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val minVal = valueRange.start
    val maxVal = valueRange.endInclusive
    val rangeSpan = (maxVal - minVal).coerceAtLeast(0.01f)

    val thumbRadiusPx = with(density) { 12.dp.toPx() }
    val dropRadiusPx = with(density) { 17.dp.toPx() }
    val trackHeightPx = with(density) { 6.dp.toPx() }
    val riseOffsetPx = with(density) { -38.dp.toPx() }
    val centerYPx = with(density) { 24.dp.toPx() }

    var widthPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    fun spanPx(): Float = (widthPx - 2f * thumbRadiusPx).coerceAtLeast(1f)
    fun toX(v: Float): Float {
        val ratio = ((v - minVal) / rangeSpan).coerceIn(0f, 1f)
        return thumbRadiusPx + ratio * spanPx()
    }

    fun toValue(x: Float): Float {
        val ratio = ((x - thumbRadiusPx) / spanPx()).coerceIn(0f, 1f)
        return minVal + ratio * rangeSpan
    }

    fun snapValue(raw: Float): Float {
        if (stepSize <= 0f) return raw.coerceIn(minVal, maxVal)
        val steps = ((raw - minVal) / stepSize).roundToInt()
        return (minVal + steps * stepSize).coerceIn(minVal, maxVal)
    }

    val thumbX = remember { Animatable(0f) }
    var dragThumbX by remember { mutableFloatStateOf(0f) }
    var dragVelocityPx by remember { mutableFloatStateOf(0f) }
    var initializedWidth by remember { mutableStateOf(false) }
    var steppedDisplayValue by remember { mutableFloatStateOf(snapValue(value)) }

    val dropLift by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "drop_lift"
    )

    LaunchedEffect(value, widthPx) {
        if (!isDragging) {
            steppedDisplayValue = snapValue(value)
        }
        if (widthPx > 2f * thumbRadiusPx && !isDragging) {
            val targetX = toX(value)
            if (!initializedWidth) {
                thumbX.snapTo(targetX)
                initializedWidth = true
            } else {
                thumbX.animateTo(targetX, spring(dampingRatio = 0.85f, stiffness = 420f))
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .onSizeChanged { widthPx = it.width.toFloat() }
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = value.coerceIn(minVal, maxVal),
                        range = valueRange
                    )
                }
                .pointerInput(minVal, maxVal, stepSize, thumbRadiusPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val maxX = (widthPx - thumbRadiusPx).coerceAtLeast(thumbRadiusPx)
                        val clampedStart = down.position.x.coerceIn(thumbRadiusPx, maxX)
                        dragThumbX = clampedStart
                        isDragging = true
                        dragVelocityPx = 0f

                        val initialSnapped = snapValue(toValue(clampedStart))
                        if (initialSnapped != steppedDisplayValue) {
                            steppedDisplayValue = initialSnapped
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onValueChange(initialSnapped)
                        }

                        var prevX = clampedStart
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                val finalDragX = dragThumbX
                                isDragging = false
                                dragVelocityPx = 0f
                                val snapped = snapValue(toValue(finalDragX))
                                val targetX = toX(snapped)
                                scope.launch {
                                    thumbX.snapTo(finalDragX)
                                    thumbX.animateTo(
                                        targetX,
                                        spring(dampingRatio = 0.72f, stiffness = 360f)
                                    )
                                }
                                steppedDisplayValue = snapped
                                onValueChange(snapped)
                                onValueChangeFinished?.invoke(snapped)
                                change.consume()
                                break
                            }
                            change.consume()
                            val nextX = change.position.x.coerceIn(thumbRadiusPx, maxX)
                            dragVelocityPx = (nextX - prevX)
                            prevX = nextX
                            dragThumbX = nextX

                            val liveSnapped = snapValue(toValue(nextX))
                            if (liveSnapped != steppedDisplayValue) {
                                steppedDisplayValue = liveSnapped
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onValueChange(liveSnapped)
                            }
                        }
                    }
                }
                .testTag(sliderTag)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                if (w <= 2f * thumbRadiusPx) return@Canvas

                val currentX = if (isDragging) dragThumbX else thumbX.value
                val rx = currentX.coerceIn(thumbRadiusPx, w - thumbRadiusPx)
                val trackTop = centerYPx - trackHeightPx / 2f
                val corner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

                drawRoundRect(
                    color = Fill3,
                    topLeft = Offset(0f, trackTop),
                    size = Size(w, trackHeightPx),
                    cornerRadius = corner
                )

                val fillEndFactor = ((rx - thumbRadiusPx) / thumbRadiusPx).coerceIn(0f, 1f)
                val fillW = rx * fillEndFactor
                if (fillW > 0.5f) {
                    drawRoundRect(
                        color = PureWhite,
                        topLeft = Offset(0f, trackTop),
                        size = Size(fillW, trackHeightPx),
                        cornerRadius = corner
                    )
                }

                // Rising drop bubble (simple fast circle, zero Path/Matrix overhead)
                if (dropLift > 0.04f) {
                    val dropY = centerYPx + riseOffsetPx * dropLift
                    val r = dropRadiusPx * (0.5f + 0.5f * dropLift)
                    drawCircle(
                        color = PureWhite,
                        radius = r,
                        center = Offset(rx, dropY)
                    )
                }

                // Velocity-stretched thumb via direct oval bounds (zero matrix push/pop)
                val stretch = 1f + min(abs(dragVelocityPx) / 36f, 0.30f) + (0.08f * dropLift)
                val thumbW = thumbRadiusPx * 2f * stretch
                val thumbH = (thumbRadiusPx * 2f) / stretch
                drawOval(
                    color = PureWhite,
                    topLeft = Offset(rx - thumbW / 2f, centerYPx - thumbH / 2f),
                    size = Size(thumbW, thumbH)
                )
            }

            // Drop label rendered cleanly in RenderNode without dynamic matrix rotation
            JellyDropLabel(
                text = formatBubble(steppedDisplayValue),
                modifier = Modifier
                    .size(34.dp)
                    .graphicsLayer {
                        val currentX = if (isDragging) dragThumbX else thumbX.value
                        alpha = dropLift
                        translationX = currentX - dropRadiusPx
                        translationY = (centerYPx + riseOffsetPx * dropLift) - dropRadiusPx
                    }
            )
        }

        JellyScaleMarks(
            activeRatio = ((steppedDisplayValue - minVal) / rangeSpan).coerceIn(0f, 1f),
            minVal = minVal,
            rangeSpan = rangeSpan,
            tickLabels = tickLabels
        )
    }
}

@Composable
private fun JellyDropLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = AppleSansFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = VoidBlack,
                fontFeatureSettings = "tnum"
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun JellyScaleMarks(
    activeRatio: Float,
    minVal: Float,
    rangeSpan: Float,
    tickLabels: List<JellyTickLabel>
) {
    val labelStyleActive = remember {
        TextStyle(
            fontFamily = AppleSansFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = SoftWhite,
            fontFeatureSettings = "tnum"
        )
    }
    val labelStyleInactive = remember {
        TextStyle(
            fontFamily = AppleSansFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = DimGray,
            fontFeatureSettings = "tnum"
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
        ) {
            val padThumbPx = 12.dp.toPx()
            val usableSpan = (size.width - padThumbPx * 2f).coerceAtLeast(1f)
            val tickW = 1.5.dp.toPx()
            val majorH = 8.dp.toPx()
            val litMinorH = 5.dp.toPx()
            val dimMinorH = 4.dp.toPx()
            val radius = CornerRadius(tickW / 2f, tickW / 2f)
            val tickCount = 24

            for (i in 0..tickCount) {
                val p = i / tickCount.toFloat()
                val isMajor = i % 6 == 0
                val isLit = p <= activeRatio + 0.001f && activeRatio > 0.001f
                val h = when {
                    isMajor -> majorH
                    isLit -> litMinorH
                    else -> dimMinorH
                }
                val color = when {
                    isMajor && isLit -> PureWhite
                    isMajor -> DimGray
                    isLit -> SoftWhite
                    else -> Fill3
                }
                val x = padThumbPx + usableSpan * p - tickW / 2f
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, 0f),
                    size = Size(tickW, h),
                    cornerRadius = radius
                )
            }
        }

        // Single-pass custom Layout eliminates SubcomposeLayout overhead during slider drags
        Layout(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp),
            content = {
                tickLabels.forEach { tick ->
                    val p = ((tick.value - minVal) / rangeSpan).coerceIn(0f, 1f)
                    val isLit = p <= activeRatio + 0.001f && activeRatio > 0.001f
                    Text(
                        text = tick.label,
                        style = if (isLit) labelStyleActive else labelStyleInactive,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(34.dp)
                    )
                }
            }
        ) { measurables, constraints ->
            val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
            val placeables = Array(measurables.size) { i -> measurables[i].measure(childConstraints) }
            val padThumbPx = 12.dp.roundToPx()
            val usableSpan = (constraints.maxWidth - padThumbPx * 2).coerceAtLeast(1)
            val layoutH = constraints.maxHeight
            layout(constraints.maxWidth, layoutH) {
                for (i in placeables.indices) {
                    val p = ((tickLabels[i].value - minVal) / rangeSpan).coerceIn(0f, 1f)
                    val pObj = placeables[i]
                    val x = (padThumbPx + (usableSpan * p).roundToInt() - pObj.width / 2)
                        .coerceIn(0, (constraints.maxWidth - pObj.width).coerceAtLeast(0))
                    pObj.placeRelative(x = x, y = 0)
                }
            }
        }
    }
}
