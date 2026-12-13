package com.example.ui

import com.example.data.model.ChallengeOutcome
import com.example.data.model.DayBoxData
import com.example.data.model.LockInAnalytics
import com.example.data.model.LockInChallenge
import com.example.data.model.StudyLog
import com.example.data.model.SubjectTotal
import com.example.data.model.WeeklySummaryData
import com.example.util.DateEpochUtils
import com.google.firebase.Timestamp

object AnalyticsCalculator {

    fun compute(
        challenge: LockInChallenge,
        logs: List<StudyLog>,
        todayEpochDay: Long = DateEpochUtils.todayEpochDay()
    ): LockInAnalytics {
        val duration = challenge.durationDays.coerceIn(1L, 365L).toInt()
        val goal = challenge.dailyGoalHours.coerceIn(0.5, 24.0)
        val startDay = challenge.startEpochDay
        val endExclusive = startDay + duration

        // Group all logs by epochDay for streak & weekly summaries
        val allHoursByDay = mutableMapOf<Long, Double>()
        val challengeLogsByDay = mutableMapOf<Long, MutableList<StudyLog>>()
        val subjectHoursMap = mutableMapOf<Pair<String, String>, Double>()

        for (log in logs) {
            allHoursByDay[log.epochDay] = (allHoursByDay[log.epochDay] ?: 0.0) + log.hours
            if (log.epochDay in startDay until endExclusive) {
                challengeLogsByDay.getOrPut(log.epochDay) { mutableListOf() }.add(log)
                val key = log.subjectId to log.subjectName
                subjectHoursMap[key] = (subjectHoursMap[key] ?: 0.0) + log.hours
            }
        }

        val dayBoxes = (0 until duration).map { offset ->
            val epoch = startDay + offset
            val dayLogs = challengeLogsByDay[epoch].orEmpty()
            val total = dayLogs.sumOf { it.hours }
            val breakdown = mutableMapOf<String, Double>()
            for (l in dayLogs) {
                breakdown[l.subjectName] = (breakdown[l.subjectName] ?: 0.0) + l.hours
            }
            DayBoxData(
                dayNumber = offset + 1,
                epochDay = epoch,
                dateLabel = DateEpochUtils.formatShortDate(epoch),
                shortDayLabel = DateEpochUtils.formatShortDayOfWeek(epoch),
                totalHours = total,
                goalHours = goal,
                intensityLevel = computeIntensity(total, goal),
                subjectBreakdown = breakdown,
                isToday = epoch == todayEpochDay,
                isFuture = epoch > todayEpochDay,
                goalMet = total >= goal
            )
        }

        val daysCompletedCount = dayBoxes.count { it.goalMet }
        val elapsedDaysCount = when {
            todayEpochDay < startDay -> 0
            todayEpochDay >= endExclusive -> duration
            else -> (todayEpochDay - startDay + 1).toInt()
        }
        val currentDayIndex = when {
            todayEpochDay < startDay -> 1
            todayEpochDay >= endExclusive -> duration
            else -> (todayEpochDay - startDay + 1).toInt()
        }

        val totalHoursLogged = dayBoxes.sumOf { it.totalHours }
        val targetTotalHours = duration * goal
        val hardestDay = dayBoxes.filter { it.totalHours > 0.0 }.maxByOrNull { it.totalHours }

        // Streak calculation across logged days up to today
        val currentStreak = computeCurrentStreak(allHoursByDay, goal, todayEpochDay)
        val longestStreak = computeLongestStreak(dayBoxes, allHoursByDay, goal)

        // Weekly progress summary (rolling last 7 days ending today) - O(1) lookup via allHoursByDay
        val weekStart = todayEpochDay - 6L
        val weekDays = (0..6).map { idx ->
            val epoch = weekStart + idx
            val total = allHoursByDay[epoch] ?: 0.0
            DayBoxData(
                dayNumber = idx + 1,
                epochDay = epoch,
                dateLabel = DateEpochUtils.formatShortDate(epoch),
                shortDayLabel = DateEpochUtils.formatShortDayOfWeek(epoch),
                totalHours = total,
                goalHours = goal,
                intensityLevel = computeIntensity(total, goal),
                subjectBreakdown = emptyMap(),
                isToday = epoch == todayEpochDay,
                isFuture = false,
                goalMet = total >= goal
            )
        }
        val weekTotal = weekDays.sumOf { it.totalHours }
        val weeklySummary = WeeklySummaryData(
            days = weekDays,
            totalHours = weekTotal,
            averageHours = weekTotal / 7.0,
            goalHitDays = weekDays.count { it.goalMet },
            bestDay = weekDays.filter { it.totalHours > 0.0 }.maxByOrNull { it.totalHours }
        )

        val allTimeTotalHours = allHoursByDay.values.sum()
        val allRecentDays = if (allHoursByDay.isEmpty()) {
            weekDays
        } else {
            val minLoggedEpoch = allHoursByDay.keys.minOrNull() ?: todayEpochDay
            val minDay = maxOf(minLoggedEpoch, todayEpochDay - 29L).coerceAtMost(todayEpochDay)
            val spanCount = (todayEpochDay - minDay + 1L).toInt().coerceIn(1, 30)
            (0 until spanCount).map { idx ->
                val epoch = minDay + idx
                val total = allHoursByDay[epoch] ?: 0.0
                DayBoxData(
                    dayNumber = idx + 1,
                    epochDay = epoch,
                    dateLabel = DateEpochUtils.formatShortDate(epoch),
                    shortDayLabel = DateEpochUtils.formatShortDayOfWeek(epoch),
                    totalHours = total,
                    goalHours = goal,
                    intensityLevel = computeIntensity(total, goal),
                    subjectBreakdown = emptyMap(),
                    isToday = epoch == todayEpochDay,
                    isFuture = false,
                    goalMet = total >= goal
                )
            }
        }

        val subjectTotals = if (totalHoursLogged > 0.0) {
            subjectHoursMap.entries
                .map { (key, hrs) ->
                    SubjectTotal(
                        subjectId = key.first,
                        subjectName = key.second,
                        totalHours = hrs,
                        percentage = (hrs / totalHoursLogged).toFloat().coerceIn(0f, 1f)
                    )
                }
                .sortedByDescending { it.totalHours }
        } else {
            emptyList()
        }

        val challengeOutcome = when {
            todayEpochDay >= endExclusive -> {
                if (daysCompletedCount == duration) ChallengeOutcome.COMPLETED
                else ChallengeOutcome.FAILED
            }
            todayEpochDay == endExclusive - 1 && daysCompletedCount == duration -> {
                ChallengeOutcome.COMPLETED
            }
            else -> ChallengeOutcome.IN_PROGRESS
        }

        // Keep only the top 15 recent logs in UI state (GraphScreen renders up to 12)
        val sortedRecentLogs = logs.sortedWith(
            compareByDescending<StudyLog> { it.epochDay }
                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
        ).take(15)

        return LockInAnalytics(
            challenge = challenge,
            dayBoxes = dayBoxes,
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            hardestDay = hardestDay,
            totalHoursLogged = totalHoursLogged,
            targetTotalHours = targetTotalHours,
            daysCompletedCount = daysCompletedCount,
            elapsedDaysCount = elapsedDaysCount,
            currentDayIndex = currentDayIndex,
            weeklySummary = weeklySummary,
            allRecentDays = allRecentDays,
            allTimeTotalHours = allTimeTotalHours,
            subjectTotals = subjectTotals,
            challengeOutcome = challengeOutcome,
            recentLogs = sortedRecentLogs
        )
    }

    private fun computeIntensity(hours: Double, goal: Double): Int {
        if (hours <= 0.0) return 0
        val ratio = hours / goal
        return when {
            ratio < 0.35 -> 1
            ratio < 0.70 -> 2
            ratio < 1.0 -> 3
            else -> 4
        }
    }

    private fun computeCurrentStreak(
        hoursByDay: Map<Long, Double>,
        goal: Double,
        todayEpochDay: Long
    ): Int {
        var cursor = if ((hoursByDay[todayEpochDay] ?: 0.0) >= goal) {
            todayEpochDay
        } else {
            todayEpochDay - 1L
        }
        var streak = 0
        while ((hoursByDay[cursor] ?: 0.0) >= goal) {
            streak++
            cursor--
        }
        return streak
    }

    private fun computeLongestStreak(
        dayBoxes: List<DayBoxData>,
        hoursByDay: Map<Long, Double>,
        goal: Double
    ): Int {
        var best = 0
        var run = 0
        for (box in dayBoxes) {
            if (box.goalMet) {
                run++
                if (run > best) best = run
            } else {
                run = 0
            }
        }
        val sortedEpochs = hoursByDay.keys.sorted()
        var globalRun = 0
        var prevEpoch: Long? = null
        for (epoch in sortedEpochs) {
            if ((hoursByDay[epoch] ?: 0.0) >= goal) {
                globalRun = if (prevEpoch != null && epoch == prevEpoch + 1L) globalRun + 1 else 1
                if (globalRun > best) best = globalRun
                prevEpoch = epoch
            } else {
                globalRun = 0
                prevEpoch = null
            }
        }
        return best
    }
}
