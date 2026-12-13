package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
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
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack
import com.example.util.DateEpochUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StaggeredEntrance(index = 0) {
                    CompactStatsRow(analytics = analytics)
                }
            }

            item {
                StaggeredEntrance(index = 1) {
                    StatCard(analytics = analytics)
                }
            }

            item {
                StaggeredEntrance(index = 2) {
                    LockInBoxesCard(
                        analytics = analytics,
                        selectedIndex = selectedDayIndex,
                        onSelectDay = { selectedDayIndex = it }
                    )
                }
            }

            item {
                StaggeredEntrance(index = 3) {
                    WeeklySummaryCard(analytics = analytics)
                }
            }

            if (analytics.subjectTotals.isNotEmpty()) {
                item {
                    StaggeredEntrance(index = 4) {
                        SubjectBreakdownCard(analytics = analytics)
                    }
                }
            }

            if (analytics.recentLogs.isNotEmpty()) {
                item {
                    Text(
                        text = "Recent",
                        style = MaterialTheme.typography.titleMedium,
                        color = MutedGray,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                    )
                }
                items(analytics.recentLogs.take(12), key = { it.id }) { log ->
                    LogEntryRow(
                        log = log,
                        onDelete = { onDeleteLog(log.id) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun StaggeredEntrance(
    index: Int,
    content: @Composable () -> Unit
) {
    val alpha = remember { Animatable(0f) }
    val offsetY = remember { Animatable(18f) }

    LaunchedEffect(Unit) {
        delay(index * 45L)
        launch {
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            )
        }
        launch {
            offsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = 320f
                )
            )
        }
    }

    Box(
        modifier = Modifier.graphicsLayer {
            this.alpha = alpha.value
            this.translationY = offsetY.value
        }
    ) {
        content()
    }
}

@Composable
private fun CompactStatsRow(analytics: LockInAnalytics) {
    val animatedStreak by animateFloatAsState(
        targetValue = analytics.currentStreak.toFloat(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 240f),
        label = "streak_num"
    )
    val animatedTotal by animateFloatAsState(
        targetValue = analytics.totalHoursLogged.toFloat(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 240f),
        label = "total_num"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatPill(
            icon = Icons.Rounded.LocalFireDepartment,
            value = "${animatedStreak.roundToInt()}d",
            label = "Streak",
            modifier = Modifier.weight(1f)
        )
        StatPill(
            icon = Icons.Rounded.Flag,
            value = "${analytics.currentDayIndex}/${analytics.challenge.durationDays}",
            label = "Day",
            modifier = Modifier.weight(1f)
        )
        StatPill(
            icon = Icons.Rounded.Schedule,
            value = "${formatHours(animatedTotal.toDouble())}h",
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
private fun LockInBoxesCard(
    analytics: LockInAnalytics,
    selectedIndex: Int,
    onSelectDay: (Int) -> Unit
) {
    val boxes = analytics.dayBoxes
    val hardestEpoch = analytics.hardestDay?.epochDay

    Column(
        modifier = Modifier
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
                        imageVector = Icons.Rounded.Bolt,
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

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = when {
                boxes.size <= 7 -> boxes.size.coerceAtLeast(1)
                maxWidth > 480.dp -> 8
                else -> 4
            }
            val rows = boxes.chunked(columns)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                            val scale by animateFloatAsState(
                                targetValue = if (isSelected) 1.04f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "box_pop"
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                    }
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(
                                        when {
                                            isSelected -> Modifier.border(1.5.dp, PureWhite, RoundedCornerShape(12.dp))
                                            day.isToday -> Modifier.border(1.dp, SoftWhite.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                            else -> Modifier
                                        }
                                    )
                                    .background(fillColor)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onSelectDay(idx) }
                                    .padding(7.dp)
                                    .testTag("lockin_box_${day.dayNumber}")
                            ) {
                                Text(
                                    text = "${day.dayNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColor.copy(alpha = 0.72f),
                                    modifier = Modifier.align(Alignment.TopStart)
                                )
                                if (isHardest) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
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
            }
        }

        val inspected = boxes.getOrNull(selectedIndex)
        if (inspected != null) {
            AnimatedContent(
                targetState = inspected,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "day_inspector"
            ) { day ->
                val subjText = if (day.subjectBreakdown.isEmpty()) {
                    "No logs"
                } else {
                    day.subjectBreakdown.entries.joinToString(" · ") { (name, hrs) ->
                        "$name ${formatHours(hrs)}h"
                    }
                }
                Text(
                    text = "Day ${day.dayNumber} (${day.dateLabel}) · ${formatHours(day.totalHours)}h · $subjText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray
                )
            }
        }
    }
}

@Composable
private fun WeeklySummaryCard(
    analytics: LockInAnalytics
) {
    val weekly = analytics.weeklySummary
    val goal = analytics.challenge.dailyGoalHours
    val maxBar = max(goal, weekly.days.maxOfOrNull { it.totalHours } ?: goal).coerceAtLeast(1.0)

    val barRatios = remember(weekly.days.size) {
        List(weekly.days.size) { Animatable(0.05f) }
    }

    LaunchedEffect(weekly) {
        weekly.days.forEachIndexed { idx, day ->
            val target = (day.totalHours / maxBar).toFloat().coerceIn(0.05f, 1f)
            launch {
                delay(idx * 35L)
                barRatios[idx].animateTo(
                    targetValue = target,
                    animationSpec = spring(
                        dampingRatio = 0.68f,
                        stiffness = 280f
                    )
                )
            }
        }
    }

    Column(
        modifier = Modifier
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
            weekly.days.forEachIndexed { idx, day ->
                val fillFraction = barRatios.getOrNull(idx)?.value ?: 0.05f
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
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .weight(1f)
                            .clip(CircleShape)
                            .background(HeatmapLevel0),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fraction = fillFraction)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        day.totalHours <= 0.0 -> Color.Transparent
                                        day.goalMet -> PureWhite
                                        else -> MutedGray
                                    }
                                )
                        )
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
    analytics: LockInAnalytics
) {
    Column(
        modifier = Modifier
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

        analytics.subjectTotals.forEachIndexed { idx, item ->
            val animatedWidth = remember(item.subjectId) { Animatable(0.02f) }
            LaunchedEffect(item.percentage) {
                delay(idx * 40L)
                animatedWidth.animateTo(
                    targetValue = item.percentage.coerceAtLeast(0.02f),
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 260f)
                )
            }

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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Fill2)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedWidth.value)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(PureWhite)
                    )
                }
            }
        }
    }
}

@Composable
private fun LogEntryRow(
    log: StudyLog,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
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
