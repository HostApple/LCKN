package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppleSansFontFamily
import com.example.ui.theme.DimGray
import com.example.ui.theme.Fill3
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.channels.Channel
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
    sliderTag: String = "jelly_slider"
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val minVal = valueRange.start
    val maxVal = valueRange.endInclusive
    val rangeSpan = (maxVal - minVal).coerceAtLeast(0.01f)

    val thumbRadiusPx = with(density) { 12.dp.toPx() }
    val dropRadiusPx = with(density) { 18.dp.toPx() }
    val trackHeightPx = with(density) { 6.dp.toPx() }
    val riseOffsetPx = with(density) { -42.dp.toPx() }
    val rubberLimitPx = with(density) { 18.dp.toPx() }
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

    val xSpring = remember { SpringNode(0f, 900f, 50f) }
    val dxSpring = remember { SpringNode(0f, 260f, 18f) }
    val dySpring = remember { SpringNode(centerYPx, 420f, 22f) }
    val dsSpring = remember { SpringNode(0.45f, 420f, 22f) }
    val psSpring = remember { SpringNode(1f, 520f, 16f) }

    var renderX by remember { mutableFloatStateOf(0f) }
    var renderVx by remember { mutableFloatStateOf(0f) }
    var renderDx by remember { mutableFloatStateOf(0f) }
    var renderDy by remember { mutableFloatStateOf(centerYPx) }
    var renderDs by remember { mutableFloatStateOf(0.45f) }
    var renderPs by remember { mutableFloatStateOf(1f) }
    var initializedWidth by remember { mutableStateOf(false) }
    var lastHapticVal by remember { mutableFloatStateOf(value) }

    val wakeChannel = remember { Channel<Unit>(Channel.CONFLATED) }

    fun syncRender() {
        renderX = xSpring.x
        renderVx = xSpring.v
        renderDx = dxSpring.x
        renderDy = dySpring.x
        renderDs = dsSpring.x.coerceIn(0.2f, 1.25f)
        renderPs = psSpring.x.coerceIn(0.8f, 1.3f)
    }

    fun syncLift(active: Boolean) {
        dySpring.t = if (active) centerYPx + riseOffsetPx else centerYPx
        dsSpring.t = if (active) 1f else 0.45f
        psSpring.t = if (active) 1.16f else 1f
        wakeChannel.trySend(Unit)
    }

    // Respond to external value changes (typed text, presets) when not dragging
    LaunchedEffect(value, widthPx) {
        if (widthPx > 2f * thumbRadiusPx && !isDragging) {
            val targetX = toX(value)
            if (!initializedWidth) {
                xSpring.x = targetX
                xSpring.t = targetX
                dxSpring.x = targetX
                dxSpring.t = targetX
                xSpring.v = 0f
                dxSpring.v = 0f
                initializedWidth = true
                syncRender()
            } else {
                xSpring.tune(420f, 34f)
                xSpring.t = targetX
                wakeChannel.trySend(Unit)
            }
        }
    }

    LaunchedEffect(widthPx) {
        val nodes = listOf(xSpring, dxSpring, dySpring, dsSpring, psSpring)
        while (true) {
            wakeChannel.receive()
            var lastNs = withFrameNanos { it }
            while (true) {
                val nowNs = withFrameNanos { it }
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 1f / 30f)
                lastNs = nowNs
                val sub = 4
                val subDt = dt / sub
                repeat(sub) {
                    dxSpring.t = xSpring.x
                    for (node in nodes) {
                        node.step(subDt)
                    }
                }
                syncRender()
                if (!isDragging && nodes.all { it.isSettled() }) {
                    for (node in nodes) {
                        node.x = node.t
                        node.v = 0f
                    }
                    syncRender()
                    break
                }
            }
        }
    }

    val liveDisplayedValue = if (widthPx > 2f * thumbRadiusPx) {
        snapValue(toValue(renderX))
    } else {
        snapValue(value)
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
                        isDragging = true
                        xSpring.tune(900f, 50f)
                        val clampedStart = rubberDamp(
                            down.position.x,
                            thumbRadiusPx,
                            widthPx - thumbRadiusPx,
                            rubberLimitPx
                        )
                        xSpring.t = clampedStart
                        syncLift(true)

                        val initialSnapped = snapValue(toValue(clampedStart.coerceIn(thumbRadiusPx, widthPx - thumbRadiusPx)))
                        if (initialSnapped != lastHapticVal) {
                            lastHapticVal = initialSnapped
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onValueChange(initialSnapped)
                        }

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                isDragging = false
                                val finalX = xSpring.t.coerceIn(thumbRadiusPx, widthPx - thumbRadiusPx)
                                val snapped = snapValue(toValue(finalX))
                                xSpring.tune(300f, 14f)
                                xSpring.t = toX(snapped)
                                syncLift(false)
                                if (snapped != lastHapticVal) {
                                    lastHapticVal = snapped
                                }
                                onValueChange(snapped)
                                change.consume()
                                break
                            }
                            change.consume()
                            val damped = rubberDamp(
                                change.position.x,
                                thumbRadiusPx,
                                widthPx - thumbRadiusPx,
                                rubberLimitPx
                            )
                            xSpring.t = damped
                            val liveSnapped = snapValue(toValue(damped.coerceIn(thumbRadiusPx, widthPx - thumbRadiusPx)))
                            if (liveSnapped != lastHapticVal) {
                                lastHapticVal = liveSnapped
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onValueChange(liveSnapped)
                            }
                            wakeChannel.trySend(Unit)
                        }
                    }
                }
                .testTag(sliderTag)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                if (w <= 2f * thumbRadiusPx) return@Canvas

                val trackTop = centerYPx - trackHeightPx / 2f
                val corner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

                // Background rail
                drawRoundRect(
                    color = Fill3,
                    topLeft = Offset(0f, trackTop),
                    size = Size(w, trackHeightPx),
                    cornerRadius = corner
                )

                // Active fill aligned cleanly with thumb center
                val fillEndFactor = ((renderX - thumbRadiusPx) / thumbRadiusPx).coerceIn(0f, 1f)
                val fillW = (renderX.coerceIn(0f, w)) * fillEndFactor
                if (fillW > 0.5f) {
                    drawRoundRect(
                        color = PureWhite,
                        topLeft = Offset(0f, trackTop),
                        size = Size(fillW, trackHeightPx),
                        cornerRadius = corner
                    )
                }

                // Liquid bridge neck between thumb and rising drop while separating
                val separation = centerYPx - renderDy
                if (separation > 4f && separation < abs(riseOffsetPx) * 0.92f) {
                    val neckAlpha = (1f - (separation / (abs(riseOffsetPx) * 0.92f))).coerceIn(0f, 1f)
                    val neckHalfBottom = thumbRadiusPx * (0.45f + 0.35f * neckAlpha)
                    val neckHalfTop = dropRadiusPx * renderDs * (0.42f + 0.32f * neckAlpha)
                    val pinchHalf = min(neckHalfBottom, neckHalfTop) * (0.35f + 0.45f * neckAlpha)
                    val midY = (centerYPx + renderDy) / 2f

                    val bridge = Path().apply {
                        moveTo(renderX - neckHalfBottom, centerYPx)
                        quadraticTo(
                            renderX * 0.5f + renderDx * 0.5f - pinchHalf,
                            midY,
                            renderDx - neckHalfTop,
                            renderDy
                        )
                        lineTo(renderDx + neckHalfTop, renderDy)
                        quadraticTo(
                            renderX * 0.5f + renderDx * 0.5f + pinchHalf,
                            midY,
                            renderX + neckHalfBottom,
                            centerYPx
                        )
                        close()
                    }
                    drawPath(path = bridge, color = PureWhite, style = Fill)
                }

                // Rising & leaning floating drop bubble
                if (renderDs > 0.48f) {
                    val tilt = ((renderDx - renderX) * 0.9f).coerceIn(-28f, 28f)
                    rotate(degrees = tilt, pivot = Offset(renderDx, renderDy)) {
                        drawCircle(
                            color = PureWhite,
                            radius = dropRadiusPx * renderDs,
                            center = Offset(renderDx, renderDy)
                        )
                    }
                }

                // Velocity-stretched area-preserving thumb
                val stretch = 1f + min(abs(renderVx) / 2400f, 0.42f)
                scale(
                    scaleX = stretch * renderPs,
                    scaleY = renderPs / stretch,
                    pivot = Offset(renderX, centerYPx)
                ) {
                    drawCircle(
                        color = PureWhite,
                        radius = thumbRadiusPx,
                        center = Offset(renderX, centerYPx)
                    )
                }
            }

            // Crisp tabular drop label centered inside the leaning bubble
            val dropLabelAlpha = ((renderDs - 0.65f) / 0.25f).coerceIn(0f, 1f)
            if (dropLabelAlpha > 0.01f && widthPx > 2f * thumbRadiusPx) {
                val dropSizeDp = 36.dp
                val dropSizePx = dropRadiusPx * 2f
                val tilt = ((renderDx - renderX) * 0.9f).coerceIn(-28f, 28f)
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (renderDx - dropSizePx / 2f).roundToInt(),
                                (renderDy - dropSizePx / 2f).roundToInt()
                            )
                        }
                        .width(dropSizeDp)
                        .height(dropSizeDp)
                        .graphicsLayer {
                            alpha = dropLabelAlpha
                            rotationZ = tilt
                            scaleX = renderDs
                            scaleY = renderDs
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formatBubble(liveDisplayedValue),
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
        }

        // Progressive lit tick marks and labels aligned to thumb travel span
        val activeRatio = ((liveDisplayedValue - minVal) / rangeSpan).coerceIn(0f, 1f)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val totalWidth = maxWidth
            val padThumbDp = 12.dp
            val usableSpan = (totalWidth - padThumbDp * 2).coerceAtLeast(1.dp)
            val tickCount = 24

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                ) {
                    for (i in 0..tickCount) {
                        val p = i / tickCount.toFloat()
                        val isMajor = i % 6 == 0
                        val isLit = p <= activeRatio + 0.001f && activeRatio > 0.001f
                        val h by animateDpAsState(
                            targetValue = if (isMajor) 8.dp else if (isLit) 5.dp else 4.dp,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
                            label = "tick_h"
                        )
                        val tickColor = when {
                            isMajor && isLit -> PureWhite
                            isMajor -> DimGray
                            isLit -> SoftWhite
                            else -> Fill3
                        }
                        val xDp = padThumbDp + usableSpan * p - 0.75.dp
                        Box(
                            modifier = Modifier
                                .offset(x = xDp)
                                .width(1.5.dp)
                                .height(h)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRoundRect(
                                    color = tickColor,
                                    cornerRadius = CornerRadius(2f, 2f)
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                ) {
                    tickLabels.forEach { tick ->
                        val p = ((tick.value - minVal) / rangeSpan).coerceIn(0f, 1f)
                        val isLit = p <= activeRatio + 0.001f && activeRatio > 0.001f
                        val labelW = 34.dp
                        val centerXDp = padThumbDp + usableSpan * p - (labelW / 2)
                        Text(
                            text = tick.label,
                            style = TextStyle(
                                fontFamily = AppleSansFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isLit) SoftWhite else DimGray,
                                fontFeatureSettings = "tnum"
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .offset(x = centerXDp)
                                .width(labelW)
                        )
                    }
                }
            }
        }
    }
}
