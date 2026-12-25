package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.NoGnStatus
import com.example.data.model.NoGnSummaryData
import com.example.ui.theme.AppleSansFontFamily
import com.example.ui.theme.CardDark
import com.example.ui.theme.DimGray
import com.example.ui.theme.Fill1
import com.example.ui.theme.Fill2
import com.example.ui.theme.GraphGreen
import com.example.ui.theme.GraphGreenSoft
import com.example.ui.theme.HeatmapLevel0
import com.example.ui.theme.LockInIcons
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedSoft
import com.example.ui.theme.StatusYellow
import com.example.ui.theme.StatusYellowSoft
import com.example.ui.theme.VoidBlack
import com.example.util.DateEpochUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.floor

private val FutureTileColor = Color(0x08FFFFFF)
private val TodayTileBorderColor = Color(0x88FFFFFF)
private val CountPillShape = RoundedCornerShape(18.dp)
private val WeekdayLabels = arrayOf("", "M", "", "W", "", "F", "")
private val TileGapDp = 3.dp
private val TileRows = 7

@Composable
fun NoGnScreen(
    summary: NoGnSummaryData,
    statusBanner: String?,
    onLogNoGn: (NoGnStatus) -> Unit,
    onClearStatusBanner: () -> Unit,
    onBackToLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToLog)

    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    val viewportHeightDp: Dp = if (viewportHeightPx > 0) {
        with(density) { viewportHeightPx.toDp() }
    } else {
        640.dp
    }

    val defaultSelectedIndex = remember(summary.gridStartEpochDay, summary.todayEpochDay, summary.days.size) {
        (summary.todayEpochDay - summary.gridStartEpochDay).toInt()
            .coerceIn(0, (summary.days.size - 1).coerceAtLeast(0))
    }
    var selectedCellIndex by remember(summary.gridStartEpochDay, summary.todayEpochDay) {
        mutableIntStateOf(defaultSelectedIndex)
    }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(2600L)
            onClearStatusBanner()
        }
    }

    val activeAccent = nognStatusColor(summary.todayStatus) ?: PureWhite
    val activeSoft = nognStatusSoft(summary.todayStatus) ?: Fill2
    val totalLoggedDays = summary.yeayCount + summary.resistedCount + summary.gndCount

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
            .onSizeChanged {
                if (it.height != viewportHeightPx) viewportHeightPx = it.height
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Hero logging section matching Tab 1 (LogScreen)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = viewportHeightDp)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .padding(bottom = 84.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(activeSoft)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(activeAccent)
                        )
                        Text(
                            text = stringResource(R.string.nogn_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (summary.todayStatus != null) activeAccent else PureWhite
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${summary.currentStreak}",
                            style = TextStyle(
                                fontFamily = AppleSansFontFamily,
                                fontSize = 56.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (summary.todayStatus == NoGnStatus.GND) StatusRed else PureWhite
                        )
                        Text(
                            text = "d",
                            style = TextStyle(
                                fontFamily = AppleSansFontFamily,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MutedGray,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    Text(
                        text = summary.todayStatus?.label ?: stringResource(R.string.nogn_prompt),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (summary.todayStatus != null) activeAccent else MutedGray,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    NoGnActionButton(
                        label = stringResource(R.string.nogn_yeay),
                        selected = summary.todayStatus == NoGnStatus.YEAY,
                        accent = GraphGreen,
                        softBg = GraphGreenSoft,
                        onClick = { onLogNoGn(NoGnStatus.YEAY) },
                        testTag = "nogn_yeay_button"
                    )
                    NoGnActionButton(
                        label = stringResource(R.string.nogn_resisted),
                        selected = summary.todayStatus == NoGnStatus.RESISTED,
                        accent = StatusYellow,
                        softBg = StatusYellowSoft,
                        onClick = { onLogNoGn(NoGnStatus.RESISTED) },
                        testTag = "nogn_resisted_button"
                    )
                    NoGnActionButton(
                        label = stringResource(R.string.nogn_gnd),
                        selected = summary.todayStatus == NoGnStatus.GND,
                        accent = StatusRed,
                        softBg = StatusRedSoft,
                        onClick = { onLogNoGn(NoGnStatus.GND) },
                        testTag = "nogn_gnd_button"
                    )

                    AnimatedVisibility(
                        visible = statusBanner != null,
                        enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.92f),
                        exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.94f)
                    ) {
                        Text(
                            text = statusBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedGray,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                // Subtle scroll hint above the floating dock
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 92.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable {
                            val target = (viewportHeightPx - with(density) { 48.dp.roundToPx() }).coerceAtLeast(0)
                            scope.launch { scrollState.animateScrollTo(target) }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("nogn_scroll_hint"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = stringResource(R.string.nogn_scroll_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = DimGray
                    )
                    Icon(
                        imageVector = LockInIcons.ArrowDownward,
                        contentDescription = stringResource(R.string.nogn_scroll_hint),
                        tint = DimGray,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            // Below-the-fold independent GitHub-style tile graph section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NoGnMiniStat(
                        label = stringResource(R.string.nogn_streak_label),
                        value = "${summary.currentStreak}d",
                        accent = if (summary.todayStatus != null) activeAccent else null,
                        modifier = Modifier.weight(1f)
                    )
                    NoGnMiniStat(
                        label = stringResource(R.string.nogn_best_label),
                        value = "${summary.longestStreak}d",
                        accent = null,
                        modifier = Modifier.weight(1f)
                    )
                    NoGnMiniStat(
                        label = stringResource(R.string.nogn_logged_label),
                        value = "$totalLoggedDays",
                        accent = null,
                        modifier = Modifier.weight(1f)
                    )
                }

                NoGnTileGraphCard(
                    summary = summary,
                    selectedCellIndex = selectedCellIndex,
                    onSelectCell = { selectedCellIndex = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NoGnCountTile(
                        label = stringResource(R.string.nogn_yeay),
                        count = summary.yeayCount,
                        accent = GraphGreen,
                        modifier = Modifier.weight(1f)
                    )
                    NoGnCountTile(
                        label = stringResource(R.string.nogn_resisted),
                        count = summary.resistedCount,
                        accent = StatusYellow,
                        modifier = Modifier.weight(1f)
                    )
                    NoGnCountTile(
                        label = stringResource(R.string.nogn_gnd),
                        count = summary.gndCount,
                        accent = StatusRed,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .height(104.dp)
                )
            }
        }
    }
}

@Composable
private fun NoGnActionButton(
    label: String,
    selected: Boolean,
    accent: Color,
    softBg: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 520f
        ),
        label = "nogn_btn_scale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (selected) softBg else CardDark)
            .then(
                if (selected) Modifier.border(1.2.dp, accent, CircleShape) else Modifier
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 22.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) accent else PureWhite
            )
        }
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(if (selected) accent else Fill2)
        )
    }
}

@Composable
private fun NoGnMiniStat(
    label: String,
    value: String,
    accent: Color?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(CardDark)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MutedGray
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = accent ?: PureWhite
        )
    }
}

@Composable
private fun NoGnTileGraphCard(
    summary: NoGnSummaryData,
    selectedCellIndex: Int,
    onSelectCell: (Int) -> Unit
) {
    val weeks = summary.totalWeeks.coerceAtLeast(1)
    val density = LocalDensity.current
    val gapPx = remember(density) { with(density) { TileGapDp.toPx() } }
    var gridWidthPx by remember { mutableIntStateOf(0) }

    val gridHeightDp: Dp = remember(gridWidthPx, weeks, density) {
        if (gridWidthPx <= 0) {
            108.dp
        } else {
            val cellPx = ((gridWidthPx - gapPx * (weeks - 1)) / weeks).coerceAtLeast(4f)
            val totalHeightPx = cellPx * TileRows + gapPx * (TileRows - 1)
            with(density) { totalHeightPx.toDp() }
        }
    }

    val monthMarkers = remember(summary.gridStartEpochDay, weeks) {
        ArrayList<String>(weeks).apply {
            var prevMonth = -1
            for (col in 0 until weeks) {
                val epoch = summary.gridStartEpochDay + col * 7L
                val month = DateEpochUtils.monthOfYear(epoch)
                if (month != prevMonth) {
                    add(DateEpochUtils.formatShortMonth(epoch))
                    prevMonth = month
                } else {
                    add("")
                }
            }
        }
    }

    val selectedEpoch = summary.gridStartEpochDay + selectedCellIndex.toLong()
    val selectedStatus = summary.days.getOrNull(selectedCellIndex)
    val selectedIsFuture = selectedEpoch > summary.todayEpochDay
    val selectedStatusText = when {
        selectedIsFuture -> stringResource(R.string.nogn_future)
        selectedStatus != null -> selectedStatus.label
        else -> stringResource(R.string.nogn_no_entry)
    }
    val selectedStatusColor = if (selectedIsFuture) DimGray else (nognStatusColor(selectedStatus) ?: MutedGray)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(CardDark)
            .padding(18.dp)
            .testTag("nogn_tile_graph_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.nogn_activity_title),
                style = MaterialTheme.typography.titleLarge,
                color = PureWhite
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendSwatch(color = HeatmapLevel0)
                LegendSwatch(color = GraphGreen)
                LegendSwatch(color = StatusYellow)
                LegendSwatch(color = StatusRed)
            }
        }

        // Month labels row aligned with the 20 week columns
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp)
        ) {
            var col = 0
            while (col < weeks) {
                val label = monthMarkers[col]
                if (label.isNotEmpty()) {
                    var span = 1
                    while (col + span < weeks && monthMarkers[col + span].isEmpty()) {
                        span++
                    }
                    // Hide narrow 1-column trailing/leading sliver so labels never clip
                    val displayLabel = if (span >= 2) label else ""
                    Text(
                        text = displayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = DimGray,
                        maxLines = 1,
                        modifier = Modifier.weight(span.toFloat())
                    )
                    col += span
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                    col++
                }
            }
        }

        // Single-Canvas GitHub-style 7x20 contribution grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .width(18.dp)
                    .height(gridHeightDp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                for (row in 0 until TileRows) {
                    Text(
                        text = WeekdayLabels[row],
                        style = TextStyle(
                            fontFamily = AppleSansFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = DimGray
                    )
                }
            }

            val selectionStroke = remember(density) { Stroke(width = with(density) { 1.5.dp.toPx() }) }
            val todayStroke = remember(density) { Stroke(width = with(density) { 1.dp.toPx() }) }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .onSizeChanged {
                        if (it.width != gridWidthPx) gridWidthPx = it.width
                    }
                    .height(gridHeightDp)
                    .pointerInput(weeks, summary.gridStartEpochDay, summary.todayEpochDay, gapPx) {
                        detectTapGestures { offset ->
                            val cellPx = ((size.width - gapPx * (weeks - 1)) / weeks).coerceAtLeast(1f)
                            val stride = cellPx + gapPx
                            val col = floor(offset.x / stride).toInt().coerceIn(0, weeks - 1)
                            val row = floor(offset.y / stride).toInt().coerceIn(0, TileRows - 1)
                            val idx = col * TileRows + row
                            val epoch = summary.gridStartEpochDay + idx.toLong()
                            if (epoch <= summary.todayEpochDay && idx in summary.days.indices) {
                                onSelectCell(idx)
                            }
                        }
                    }
                    .testTag("nogn_github_canvas")
            ) {
                val cellPx = ((size.width - gapPx * (weeks - 1)) / weeks).coerceAtLeast(2f)
                val stride = cellPx + gapPx
                val corner = CornerRadius(cellPx * 0.24f, cellPx * 0.24f)
                val tileSize = Size(cellPx, cellPx)
                val days = summary.days
                val gridStart = summary.gridStartEpochDay
                val todayEpoch = summary.todayEpochDay

                for (col in 0 until weeks) {
                    val x = col * stride
                    for (row in 0 until TileRows) {
                        val idx = col * TileRows + row
                        val y = row * stride
                        val epoch = gridStart + idx.toLong()
                        val isFuture = epoch > todayEpoch
                        val status = if (isFuture) null else days.getOrNull(idx)
                        val fill = when {
                            isFuture -> FutureTileColor
                            else -> nognStatusColor(status) ?: HeatmapLevel0
                        }
                        val topLeft = Offset(x, y)
                        drawRoundRect(
                            color = fill,
                            topLeft = topLeft,
                            size = tileSize,
                            cornerRadius = corner
                        )
                        if (idx == selectedCellIndex && !isFuture) {
                            drawRoundRect(
                                color = PureWhite,
                                topLeft = topLeft,
                                size = tileSize,
                                cornerRadius = corner,
                                style = selectionStroke
                            )
                        } else if (epoch == todayEpoch) {
                            drawRoundRect(
                                color = TodayTileBorderColor,
                                topLeft = topLeft,
                                size = tileSize,
                                cornerRadius = corner,
                                style = todayStroke
                            )
                        }
                    }
                }
            }
        }

        // Selected tile inspector footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Fill1)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${DateEpochUtils.formatShortDayOfWeek(selectedEpoch)} · ${DateEpochUtils.formatShortDate(selectedEpoch)}",
                style = MaterialTheme.typography.bodySmall,
                color = MutedGray
            )
            Text(
                text = selectedStatusText,
                style = MaterialTheme.typography.labelMedium,
                color = selectedStatusColor
            )
        }
    }
}

@Composable
private fun NoGnCountTile(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(CountPillShape)
            .background(CardDark)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MutedGray,
                maxLines = 1
            )
        }
        Text(
            text = "$count",
            style = MaterialTheme.typography.headlineMedium,
            color = PureWhite
        )
    }
}

@Composable
private fun LegendSwatch(color: Color) {
    Box(
        modifier = Modifier
            .size(9.dp)
            .clip(RoundedCornerShape(2.5.dp))
            .background(color)
    )
}

private fun nognStatusColor(status: NoGnStatus?): Color? = when (status) {
    NoGnStatus.YEAY -> GraphGreen
    NoGnStatus.RESISTED -> StatusYellow
    NoGnStatus.GND -> StatusRed
    null -> null
}

private fun nognStatusSoft(status: NoGnStatus?): Color? = when (status) {
    NoGnStatus.YEAY -> GraphGreenSoft
    NoGnStatus.RESISTED -> StatusYellowSoft
    NoGnStatus.GND -> StatusRedSoft
    null -> null
}
