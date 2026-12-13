package com.example.ui.components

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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.channels.Channel
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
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

    val tabDp = 56.dp
    val gapDp = 4.dp
    val padDp = 6.dp
    val count = items.size
    val tabsWidthDp = tabDp * count + gapDp * (count - 1)
    val collapsedWidthDp = tabsWidthDp + padDp * 2
    val dockHeightDp = tabDp + padDp * 2

    val tabPx = with(density) { tabDp.toPx() }
    val gapPx = with(density) { gapDp.toPx() }
    val padPx = with(density) { padDp.toPx() }
    val collapsedWidthPx = with(density) { collapsedWidthDp.toPx() }
    val rubberLimitPx = with(density) { 28.dp.toPx() }

    fun centerFor(index: Int): Float = tabPx / 2f + index * (tabPx + gapPx)

    val selectedIndex = items.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)

    val leftEdge = remember(count, tabPx, gapPx) {
        SpringNode(centerFor(selectedIndex) - tabPx / 2f, 640f, 38f)
    }
    val rightEdge = remember(count, tabPx, gapPx) {
        SpringNode(centerFor(selectedIndex) + tabPx / 2f, 640f, 38f)
    }
    val introScaleSpring = remember {
        SpringNode(0.86f, 260f, 16f, t = 1f)
    }
    val nudgeSpring = remember { SpringNode(0f, 300f, 18f) }
    val popSprings = remember(count) { List(count) { SpringNode(1f, 520f, 16f) } }

    var pillLeft by remember { mutableFloatStateOf(leftEdge.x) }
    var pillWidth by remember { mutableFloatStateOf(tabPx) }
    var pillHeight by remember { mutableFloatStateOf(tabPx) }
    var pillTop by remember { mutableFloatStateOf(0f) }
    var nudgeX by remember { mutableFloatStateOf(0f) }
    var introScale by remember { mutableFloatStateOf(introScaleSpring.x) }
    val popScales = remember(count) { mutableStateListOf<Float>().apply { repeat(count) { add(1f) } } }
    var isDragging by remember { mutableStateOf(false) }

    val wakeChannel = remember { Channel<Unit>(Channel.CONFLATED) }

    fun syncRenderState() {
        var l = leftEdge.x
        var r = rightEdge.x
        if (r < l) {
            val tmp = l
            l = r
            r = tmp
        }
        val iw = (r - l).coerceAtLeast(tabPx * 0.45f)
        val ih = tabPx * (1f / sqrt((iw / tabPx).coerceAtLeast(0.1f))).coerceIn(0.66f, 1.08f)
        val top = (tabPx - ih) / 2f
        pillLeft = l
        pillWidth = iw
        pillHeight = ih
        pillTop = top
        nudgeX = nudgeSpring.x
        introScale = introScaleSpring.x.coerceIn(0.75f, 1.1f)
        for (i in 0 until count) {
            popScales[i] = popSprings[i].x.coerceIn(0.65f, 1.35f)
        }
    }

    fun moveTo(center: Float, dir: Float, dragging: Boolean) {
        val leadK = if (dragging) 1100f else 640f
        val leadC = if (dragging) 56f else 38f
        val trailK = if (dragging) 320f else 150f
        val trailC = if (dragging) 26f else 16f

        when {
            dir > 0f -> {
                leftEdge.tune(trailK, trailC)
                rightEdge.tune(leadK, leadC)
            }
            dir < 0f -> {
                leftEdge.tune(leadK, leadC)
                rightEdge.tune(trailK, trailC)
            }
            else -> {
                leftEdge.tune(600f, 44f)
                rightEdge.tune(600f, 44f)
            }
        }
        leftEdge.t = center - tabPx / 2f
        rightEdge.t = center + tabPx / 2f
        wakeChannel.trySend(Unit)
    }

    fun selectIndex(index: Int, dirHint: Float? = null, fromUser: Boolean) {
        val target = index.coerceIn(0, count - 1)
        val targetCenter = centerFor(target)
        val currentCenter = (leftEdge.x + rightEdge.x) / 2f
        val dir = dirHint ?: sign(targetCenter - currentCenter)
        moveTo(targetCenter, dir, dragging = false)
        popSprings[target].v -= 3.2f
        wakeChannel.trySend(Unit)
        if (fromUser && items[target].key != selectedKey) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSelect(items[target].key)
        }
    }

    // Intro pop & respond to external selectedKey changes
    LaunchedEffect(Unit) {
        introScaleSpring.t = 1f
        wakeChannel.trySend(Unit)
    }

    LaunchedEffect(selectedIndex) {
        if (!isDragging) {
            selectIndex(selectedIndex, dirHint = null, fromUser = false)
        }
    }

    LaunchedEffect(count, tabPx, gapPx, collapsedWidthPx) {
        val allNodes = buildList {
            add(leftEdge)
            add(rightEdge)
            add(introScaleSpring)
            add(nudgeSpring)
            addAll(popSprings)
        }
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
                    for (node in allNodes) {
                        node.step(subDt)
                    }
                }
                syncRenderState()
                if (!isDragging && allNodes.all { it.isSettled() }) {
                    for (node in allNodes) {
                        node.x = node.t
                        node.v = 0f
                    }
                    syncRenderState()
                    break
                }
            }
        }
    }

    val pillClipShape = remember {
        object : Shape {
            override fun createOutline(
                size: Size,
                layoutDirection: LayoutDirection,
                density: Density
            ): Outline {
                val r = pillHeight / 2f
                return Outline.Rounded(
                    RoundRect(
                        left = pillLeft,
                        top = pillTop,
                        right = pillLeft + pillWidth,
                        bottom = pillTop + pillHeight,
                        cornerRadius = CornerRadius(r, r)
                    )
                )
            }
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                translationX = nudgeX
                scaleX = introScale
                scaleY = introScale
            }
            .width(collapsedWidthDp)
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
                    val minCenter = centerFor(0)
                    val maxCenter = centerFor(count - 1)
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val startX = down.position.x
                        var lastX = startX
                        var dragStarted = false
                        var dragDir = 0f

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (dragStarted) {
                                    isDragging = false
                                    nudgeSpring.t = 0f
                                    val c = (leftEdge.t + rightEdge.t) / 2f
                                    val snapped = (((c - minCenter) / (tabPx + gapPx)) + dragDir * 0.18f)
                                        .roundToInt()
                                        .coerceIn(0, count - 1)
                                    selectIndex(snapped, dirHint = dragDir, fromUser = true)
                                    change.consume()
                                }
                                break
                            }

                            val deltaTotal = change.position.x - startX
                            if (!dragStarted && abs(deltaTotal) > slop) {
                                dragStarted = true
                                isDragging = true
                                wakeChannel.trySend(Unit)
                            }
                            if (dragStarted) {
                                change.consume()
                                val raw = change.position.x
                                val d = raw - lastX
                                lastX = raw
                                if (abs(d) > 0.5f) {
                                    dragDir = sign(d)
                                }
                                val damped = rubberDamp(raw, minCenter, maxCenter, rubberLimitPx)
                                moveTo(damped, dragDir, dragging = true)
                                nudgeSpring.t = (damped - damped.coerceIn(minCenter, maxCenter)) * 0.35f
                                wakeChannel.trySend(Unit)
                            }
                        }
                    }
                }
        ) {
            // Base muted icons
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(gapDp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val interactionSource = remember { MutableInteractionSource() }
                    val isSelected = index == selectedIndex
                    Box(
                        modifier = Modifier
                            .size(tabDp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                selectIndex(index, fromUser = true)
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
                            tint = MutedGray,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    val s = popScales[index]
                                    scaleX = s
                                    scaleY = s
                                }
                        )
                    }
                }
            }

            // Stretchy white rubber indicator pill
            Box(
                modifier = Modifier
                    .offset { IntOffset(pillLeft.roundToInt(), pillTop.roundToInt()) }
                    .size(
                        width = with(density) { pillWidth.toDp() },
                        height = with(density) { pillHeight.toDp() }
                    )
                    .clip(CircleShape)
                    .background(PureWhite)
            )

            // Inverted dark icons clipped exactly to the stretched rubber pill
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        clip = true
                        shape = pillClipShape
                    },
                horizontalArrangement = Arrangement.spacedBy(gapDp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    Box(
                        modifier = Modifier.size(tabDp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = VoidBlack,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    val s = popScales[index]
                                    scaleX = s
                                    scaleY = s
                                }
                        )
                    }
                }
            }
        }
    }
}
