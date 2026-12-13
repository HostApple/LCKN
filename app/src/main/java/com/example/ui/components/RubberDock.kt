package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Immutable
data class RubberDockItem<T>(
    val key: T,
    val icon: ImageVector,
    val label: String,
    val testTag: String
)

@Composable
fun <T> RubberDock(
    items: List<RubberDockItem<T>>,
    selectedKey: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val viewConfig = LocalViewConfiguration.current
    val scope = rememberCoroutineScope()

    val tabDp = 56.dp
    val gapDp = 4.dp
    val padDp = 6.dp
    val count = items.size
    val tabsWidthDp = tabDp * count + gapDp * (count - 1)
    val dockWidthDp = tabsWidthDp + padDp * 2
    val dockHeightDp = tabDp + padDp * 2

    val tabPx = with(density) { tabDp.toPx() }
    val gapPx = with(density) { gapDp.toPx() }

    fun leftFor(index: Int): Float = index * (tabPx + gapPx)
    fun rightFor(index: Int): Float = leftFor(index) + tabPx

    val selectedIndex = items.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)

    val leftEdge = remember(count, tabPx, gapPx) { Animatable(leftFor(selectedIndex)) }
    val rightEdge = remember(count, tabPx, gapPx) { Animatable(rightFor(selectedIndex)) }
    var isDragging by remember { mutableStateOf(false) }
    var dragCenterX by remember { mutableFloatStateOf(leftFor(selectedIndex) + tabPx / 2f) }

    val leadSpec = remember {
        spring<Float>(dampingRatio = 0.85f, stiffness = 540f)
    }
    val trailSpec = remember {
        spring<Float>(dampingRatio = 0.74f, stiffness = 190f)
    }
    val neutralSpec = remember {
        spring<Float>(stiffness = Spring.StiffnessMedium)
    }

    LaunchedEffect(selectedIndex) {
        if (!isDragging) {
            val targetL = leftFor(selectedIndex)
            val targetR = rightFor(selectedIndex)
            val movingRight = targetL > leftEdge.value
            val movingLeft = targetL < leftEdge.value
            launch {
                leftEdge.animateTo(
                    targetL,
                    animationSpec = if (movingLeft) leadSpec else if (movingRight) trailSpec else neutralSpec
                )
            }
            launch {
                rightEdge.animateTo(
                    targetR,
                    animationSpec = if (movingRight) leadSpec else if (movingLeft) trailSpec else neutralSpec
                )
            }
        }
    }

    Box(
        modifier = modifier
            .width(dockWidthDp)
            .height(dockHeightDp)
            .clip(CircleShape)
            .background(SurfaceDark)
            .padding(padDp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(tabsWidthDp)
                .height(tabDp)
                .pointerInput(count, tabPx, gapPx) {
                    val slop = viewConfig.touchSlop
                    val maxLeft = leftFor(count - 1)
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val startX = down.position.x
                        var dragStarted = false

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val changes = event.changes
                            var change: androidx.compose.ui.input.pointer.PointerInputChange? = null
                            for (i in changes.indices) {
                                val candidate = changes[i]
                                if (candidate.id == down.id) {
                                    change = candidate
                                    break
                                }
                            }
                            if (change == null) break
                            if (!change.pressed) {
                                if (dragStarted) {
                                    val center = dragCenterX
                                    isDragging = false
                                    val snapped = ((center - tabPx / 2f) / (tabPx + gapPx))
                                        .roundToInt()
                                        .coerceIn(0, count - 1)
                                    val startL = center - tabPx / 2f
                                    val startR = center + tabPx / 2f
                                    val targetL = leftFor(snapped)
                                    val targetR = rightFor(snapped)
                                    scope.launch {
                                        leftEdge.snapTo(startL)
                                        leftEdge.animateTo(targetL, leadSpec)
                                    }
                                    scope.launch {
                                        rightEdge.snapTo(startR)
                                        rightEdge.animateTo(targetR, trailSpec)
                                    }
                                    if (items[snapped].key != selectedKey) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelect(items[snapped].key)
                                    }
                                    change.consume()
                                }
                                break
                            }

                            val dx = change.position.x - startX
                            if (!dragStarted && abs(dx) > slop) {
                                dragStarted = true
                                dragCenterX = change.position.x.coerceIn(tabPx / 2f, maxLeft + tabPx / 2f)
                                isDragging = true
                            }
                            if (dragStarted) {
                                change.consume()
                                dragCenterX = change.position.x.coerceIn(tabPx / 2f, maxLeft + tabPx / 2f)
                            }
                        }
                    }
                }
        ) {
            // Single-pass Canvas pill with rubber stretch (zero offscreen clip layers or layout passes)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val l = if (isDragging) dragCenterX - tabPx / 2f else minOf(leftEdge.value, rightEdge.value)
                val r = if (isDragging) dragCenterX + tabPx / 2f else maxOf(leftEdge.value, rightEdge.value)
                val w = (r - l).coerceAtLeast(tabPx * 0.5f)
                val h = tabPx * (1f / sqrt((w / tabPx).coerceAtLeast(0.1f))).coerceIn(0.72f, 1.04f)
                val top = (tabPx - h) / 2f
                val corner = h / 2f
                drawRoundRect(
                    color = PureWhite,
                    topLeft = Offset(l, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(corner, corner)
                )
            }

            // Single Row of icons (eliminates duplicate icon row & GPU clipPath mask)
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(gapDp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == selectedIndex
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) VoidBlack else MutedGray,
                        animationSpec = tween(durationMillis = 130),
                        label = "dock_icon_tint"
                    )
                    Box(
                        modifier = Modifier
                            .size(tabDp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(item.key)
                                }
                            }
                            .semantics {
                                role = Role.Tab
                                selected = isSelected
                                contentDescription = item.label
                            }
                            .testTag(item.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}
