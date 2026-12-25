package com.example.ui

import com.example.data.model.ChallengeOutcome
import com.example.data.model.DayBoxData
import com.example.data.model.LockInAnalytics
import com.example.data.model.LockInChallenge
import com.example.data.model.NoGnLog
import com.example.data.model.NoGnStatus
import com.example.data.model.NoGnSummaryData
import com.example.data.model.StudyLog
import com.example.data.model.SubjectTotal
import com.example.data.model.WeeklySummaryData
import com.example.util.DateEpochUtils

object AnalyticsCalculator {

    private const val NOGN_GRID_WEEKS = 20

    fun compute(
        challenge: LockInChallenge,
        logs: List<StudyLog>,
        nognLogs: List<NoGnLog> = emptyList(),
        todayEpochDay: Long = DateEpochUtils.todayEpochDay()
    ): LockInAnalytics {
        val duration = challenge.durationDays.coerceIn(1L, 365L).toInt()
        val goal = challenge.dailyGoalHours.coerceIn(0.5, 24.0)
        val startDay = challenge.startEpochDay
        val endExclusive = startDay + duration

        val allHoursByDay = HashMap<Long, Double>()
        val challengeLogsByDay = HashMap<Long, MutableList<StudyLog>>()
        val subjectHoursMap = HashMap<Pair<String, String>, Double>()

        for (i in logs.indices) {
            val log = logs[i]
            allHoursByDay[log.epochDay] = (allHoursByDay[log.epochDay] ?: 0.0) + log.hours
            if (log.epochDay in startDay until endExclusive) {
                challengeLogsByDay.getOrPut(log.epochDay) { mutableListOf() }.add(log)
                val key = log.subjectId to log.subjectName
                subjectHoursMap[key] = (subjectHoursMap[key] ?: 0.0) + log.hours
            }
        }

        val dayBoxes = (0 until duration).map { offset ->
            val epoch = startDay + offset
            val dayLogs = challengeLogsByDay[epoch]
            var total = 0.0
            val breakdown = if (dayLogs.isNullOrEmpty()) {
                emptyMap()
            } else {
                HashMap<String, Double>(dayLogs.size).also { map ->
                    for (j in dayLogs.indices) {
                        val l = dayLogs[j]
                        total += l.hours
                        map[l.subjectName] = (map[l.subjectName] ?: 0.0) + l.hours
                    }
                }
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

        // Study time streaks are strictly independent of NoGn
        val currentStreak = computeCurrentStreak(allHoursByDay, goal, todayEpochDay)
        val longestStreak = computeLongestStreak(dayBoxes, allHoursByDay, goal)

        val nognSummary = computeNoGnSummary(nognLogs, todayEpochDay)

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
            nognSummary = nognSummary,
            challengeOutcome = challengeOutcome
        )
    }

    private fun computeNoGnSummary(
        nognLogs: List<NoGnLog>,
        todayEpochDay: Long
    ): NoGnSummaryData {
        val nognByDay = HashMap<Long, NoGnStatus>(nognLogs.size)
        var yeayCount = 0
        var resistedCount = 0
        var gndCount = 0

        for (i in nognLogs.indices) {
            val entry = nognLogs[i]
            val parsed = NoGnStatus.fromWire(entry.status) ?: continue
            nognByDay[entry.epochDay] = parsed
        }
        for (status in nognByDay.values) {
            when (status) {
                NoGnStatus.YEAY -> yeayCount++
                NoGnStatus.RESISTED -> resistedCount++
                NoGnStatus.GND -> gndCount++
            }
        }

        val todayDow = DateEpochUtils.dayOfWeekSundayZero(todayEpochDay)
        val currentWeekSunday = todayEpochDay - todayDow.toLong()
        val gridStartEpochDay = currentWeekSunday - (NOGN_GRID_WEEKS - 1L) * 7L
        val totalCells = NOGN_GRID_WEEKS * 7
        val gridDays = ArrayList<NoGnStatus?>(totalCells).apply {
            for (i in 0 until totalCells) {
                val epoch = gridStartEpochDay + i
                add(if (epoch <= todayEpochDay) nognByDay[epoch] else null)
            }
        }

        return NoGnSummaryData(
            todayStatus = nognByDay[todayEpochDay],
            currentStreak = computeNoGnStreak(nognByDay, todayEpochDay),
            longestStreak = computeLongestNoGnStreak(nognByDay),
            gridStartEpochDay = gridStartEpochDay,
            totalWeeks = NOGN_GRID_WEEKS,
            todayEpochDay = todayEpochDay,
            days = gridDays,
            yeayCount = yeayCount,
            resistedCount = resistedCount,
            gndCount = gndCount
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

    private fun computeNoGnStreak(
        nognByDay: Map<Long, NoGnStatus>,
        todayEpochDay: Long
    ): Int {
        if (nognByDay[todayEpochDay] == NoGnStatus.GND) return 0
        var cursor = when (nognByDay[todayEpochDay]) {
            NoGnStatus.YEAY, NoGnStatus.RESISTED -> todayEpochDay
            else -> todayEpochDay - 1L
        }
        var streak = 0
        while (true) {
            when (nognByDay[cursor]) {
                NoGnStatus.YEAY, NoGnStatus.RESISTED -> {
                    streak++
                    cursor--
                }
                else -> break
            }
        }
        return streak
    }

    private fun computeLongestNoGnStreak(
        nognByDay: Map<Long, NoGnStatus>
    ): Int {
        if (nognByDay.isEmpty()) return 0
        val sortedEpochs = nognByDay.keys.sorted()
        var best = 0
        var run = 0
        var prevEpoch: Long? = null
        for (epoch in sortedEpochs) {
            val status = nognByDay[epoch]
            if (status == NoGnStatus.YEAY || status == NoGnStatus.RESISTED) {
                run = if (prevEpoch != null && epoch == prevEpoch + 1L) run + 1 else 1
                if (run > best) best = run
                prevEpoch = epoch
            } else {
                run = 0
                prevEpoch = null
            }
        }
        return best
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
        for (i in dayBoxes.indices) {
            if (dayBoxes[i].goalMet) {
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
