package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.DayBoxData
import com.example.data.model.LockInAnalytics
import com.example.data.model.StudyLog
import com.example.ui.components.StatCard
import com.example.ui.theme.CardDark
import com.example.ui.theme.DimGray
import com.example.ui.theme.Fill1
import com.example.ui.theme.Fill2
import com.example.ui.theme.HeatmapLevel0
import com.example.ui.theme.HeatmapLevel1
import com.example.ui.theme.HeatmapLevel2
import com.example.ui.theme.HeatmapLevel3
import com.example.ui.theme.HeatmapLevel4
import com.example.ui.theme.LockInIcons
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VoidBlack
import com.example.util.DateEpochUtils
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private val TodayBoxBorderColor = Color(0x66FFFFFF)
private val BoxDayNumLight = Color(0xB8FFFFFF)
private val BoxDayNumDark = Color(0xB8000000)
private val CardTopShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
private val CardBottomShape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
private val HeatmapBoxShape = RoundedCornerShape(12.dp)

@Composable
fun GraphScreen(
    analytics: LockInAnalytics,
    onDeleteLog: (String) -> Unit,
    onBackToLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToLog)

    var selectedDayIndex by remember(analytics.dayBoxes.size) {
        mutableIntStateOf(
            analytics.dayBoxes.indexOfFirst { it.isToday }.takeIf { it >= 0 }
                ?: (analytics.hardestDay?.dayNumber?.minus(1))
                ?: 0
        )
    }

    val density = LocalDensity.current
    val wideThresholdPx = remember(density) { with(density) { 480.dp.roundToPx() } }
    var isWideGrid by remember { mutableStateOf(false) }

    val boxes = analytics.dayBoxes
    val columns = when {
        boxes.size <= 7 -> boxes.size.coerceAtLeast(1)
        isWideGrid -> 8
        else -> 4
    }
    val boxRows = remember(boxes, columns) { boxes.chunked(columns) }
    val hardestEpoch = analytics.hardestDay?.epochDay

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
            .onSizeChanged {
                val wide = it.width > wideThresholdPx
                if (isWideGrid != wide) isWideGrid = wide
            },
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 112.dp)
        ) {
            item(key = "stats_row") {
                CompactStatsRow(
                    analytics = analytics,
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }

            item(key = "stat_card") {
                StatCard(
                    analytics = analytics,
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }

            item(key = "lockin_boxes_header") {
                LockInBoxesHeader(analytics = analytics)
            }

            items(boxRows, key = { row -> "box_row_${row.first().dayNumber}" }) { rowItems ->
                LockInBoxesRow(
                    rowItems = rowItems,
                    columns = columns,
                    selectedIndex = selectedDayIndex,
                    hardestEpoch = hardestEpoch,
                    onSelectDay = { selectedDayIndex = it }
                )
            }

            item(key = "lockin_boxes_footer") {
                LockInBoxesFooter(
                    inspected = boxes.getOrNull(selectedDayIndex),
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }

            item(key = "weekly_summary") {
                WeeklySummaryCard(
                    analytics = analytics,
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }

            if (analytics.subjectTotals.isNotEmpty()) {
                item(key = "subject_breakdown") {
                    SubjectBreakdownCard(
                        analytics = analytics,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                }
            }

            if (analytics.recentLogs.isNotEmpty()) {
                item(key = "recent_header") {
                    Text(
                        text = "Recent",
                        style = MaterialTheme.typography.titleMedium,
                        color = MutedGray,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp, bottom = 10.dp)
                    )
                }
                items(analytics.recentLogs.take(12), key = { it.id }) { log ->
                    LogEntryRow(
                        log = log,
                        onDelete = { onDeleteLog(log.id) },
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun CompactStatsRow(
    analytics: LockInAnalytics,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatPill(
            icon = LockInIcons.LocalFireDepartment,
            value = "${analytics.currentStreak}d",
            label = "Streak",
            modifier = Modifier.weight(1f)
        )
        StatPill(
            icon = LockInIcons.Flag,
            value = "${analytics.currentDayIndex}/${analytics.challenge.durationDays}",
            label = "Day",
            modifier = Modifier.weight(1f)
        )
        StatPill(
            icon = LockInIcons.Schedule,
            value = "${formatHours(analytics.totalHoursLogged)}h",
            label = "Total",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatPill(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(CardDark)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MutedGray,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MutedGray
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = PureWhite
        )
    }
}

@Composable
private fun LockInBoxesHeader(analytics: LockInAnalytics) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardTopShape)
            .background(CardDark)
            .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Lock-In",
            style = MaterialTheme.typography.titleLarge,
            color = PureWhite
        )
        val hardest = analytics.hardestDay
        if (hardest != null) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Fill2)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = LockInIcons.Bolt,
                    contentDescription = "Peak day",
                    tint = PureWhite,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "D${hardest.dayNumber} · ${formatHours(hardest.totalHours)}h",
                    style = MaterialTheme.typography.labelSmall,
                    color = PureWhite
                )
            }
        }
    }
}

@Composable
private fun LockInBoxesRow(
    rowItems: List<DayBoxData>,
    columns: Int,
    selectedIndex: Int,
    hardestEpoch: Long?,
    onSelectDay: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardDark)
            .padding(start = 18.dp, end = 18.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rowItems.forEach { day ->
            val idx = day.dayNumber - 1
            val isSelected = idx == selectedIndex
            val isHardest = hardestEpoch != null && day.epochDay == hardestEpoch
            val fillColor = when (day.intensityLevel) {
                0 -> HeatmapLevel0
                1 -> HeatmapLevel1
                2 -> HeatmapLevel2
                3 -> HeatmapLevel3
                else -> HeatmapLevel4
            }
            val textColor = if (day.intensityLevel >= 3) VoidBlack else PureWhite
            val dayNumColor = if (day.intensityLevel >= 3) BoxDayNumDark else BoxDayNumLight

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(HeatmapBoxShape)
                    .then(
                        when {
                            isSelected -> Modifier.border(1.5.dp, PureWhite, HeatmapBoxShape)
                            day.isToday -> Modifier.border(1.dp, TodayBoxBorderColor, HeatmapBoxShape)
                            else -> Modifier
                        }
                    )
                    .background(fillColor)
                    .clickable { onSelectDay(idx) }
                    .padding(7.dp)
                    .testTag("lockin_box_${day.dayNumber}")
            ) {
                Text(
                    text = "${day.dayNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = dayNumColor,
                    modifier = Modifier.align(Alignment.TopStart)
                )
                if (isHardest) {
                    Icon(
                        imageVector = LockInIcons.Bolt,
                        contentDescription = "Hardest day",
                        tint = textColor,
                        modifier = Modifier
                            .size(12.dp)
                            .align(Alignment.TopEnd)
                    )
                }
                Text(
                    text = if (day.totalHours > 0.0) "${formatHours(day.totalHours)}h" else "–",
                    style = MaterialTheme.typography.labelMedium,
                    color = textColor,
                    modifier = Modifier.align(Alignment.BottomEnd)
                )
            }
        }
        repeat(columns - rowItems.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun LockInBoxesFooter(
    inspected: DayBoxData?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardBottomShape)
            .background(CardDark)
            .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 18.dp)
    ) {
        if (inspected != null) {
            val subjText = if (inspected.subjectBreakdown.isEmpty()) {
                "No logs"
            } else {
                inspected.subjectBreakdown.entries.joinToString(" · ") { (name, hrs) ->
                    "$name ${formatHours(hrs)}h"
                }
            }
            Text(
                text = "Day ${inspected.dayNumber} (${inspected.dateLabel}) · ${formatHours(inspected.totalHours)}h · $subjText",
                style = MaterialTheme.typography.bodySmall,
                color = MutedGray
            )
        }
    }
}

@Composable
private fun WeeklySummaryCard(
    analytics: LockInAnalytics,
    modifier: Modifier = Modifier
) {
    val weekly = analytics.weeklySummary
    val goal = analytics.challenge.dailyGoalHours
    val maxBar = max(goal, weekly.days.maxOfOrNull { it.totalHours } ?: goal).coerceAtLeast(1.0)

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
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "This Week",
                style = MaterialTheme.typography.titleLarge,
                color = PureWhite
            )
            Text(
                text = "${formatHours(weekly.totalHours)}h · ${weekly.goalHitDays}/7",
                style = MaterialTheme.typography.labelMedium,
                color = MutedGray
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Fill1)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            weekly.days.forEach { day ->
                val targetFraction = (day.totalHours / maxBar).toFloat().coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (day.totalHours > 0.0) formatHours(day.totalHours) else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (day.goalMet) PureWhite else MutedGray
                    )
                    Canvas(
                        modifier = Modifier
                            .width(16.dp)
                            .weight(1f)
                    ) {
                        val w = size.width
                        val h = size.height
                        val corner = CornerRadius(w / 2f, w / 2f)
                        drawRoundRect(
                            color = HeatmapLevel0,
                            topLeft = Offset.Zero,
                            size = Size(w, h),
                            cornerRadius = corner
                        )
                        if (day.totalHours > 0.0) {
                            val fillH = (h * targetFraction.coerceAtLeast(0.08f)).coerceAtMost(h)
                            drawRoundRect(
                                color = if (day.goalMet) PureWhite else MutedGray,
                                topLeft = Offset(0f, h - fillH),
                                size = Size(w, fillH),
                                cornerRadius = corner
                            )
                        }
                    }
                    Text(
                        text = day.shortDayLabel.take(1),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (day.isToday) PureWhite else DimGray
                    )
                }
            }
        }
    }
}

@Composable
private fun SubjectBreakdownCard(
    analytics: LockInAnalytics,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(CardDark)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Subjects",
            style = MaterialTheme.typography.titleLarge,
            color = PureWhite
        )

        analytics.subjectTotals.forEach { item ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.subjectName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureWhite
                    )
                    Text(
                        text = "${formatHours(item.totalHours)}h",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedGray
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                ) {
                    val corner = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(
                        color = Fill2,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = corner
                    )
                    val fillW = (size.width * item.percentage.coerceAtLeast(0.02f))
                        .coerceAtMost(size.width)
                    drawRoundRect(
                        color = PureWhite,
                        topLeft = Offset.Zero,
                        size = Size(fillW, size.height),
                        cornerRadius = corner
                    )
                }
            }
        }
    }
}

@Composable
private fun LogEntryRow(
    log: StudyLog,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(CardDark)
            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${formatHours(log.hours)}h · ${log.subjectName}",
                style = MaterialTheme.typography.bodyMedium,
                color = PureWhite
            )
            Text(
                text = DateEpochUtils.formatShortDate(log.epochDay),
                style = MaterialTheme.typography.labelSmall,
                color = DimGray
            )
        }
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(onClick = onDelete)
                .testTag("delete_log_${log.id}"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Delete entry",
                tint = MutedGray,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

internal fun formatHours(hours: Double): String {
    val rounded = (hours * 10.0).roundToInt() / 10.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", rounded)
    }
}
