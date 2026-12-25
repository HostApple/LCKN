package com.example

import com.example.data.model.ChallengeOutcome
import com.example.data.model.LockInChallenge
import com.example.data.model.NoGnLog
import com.example.data.model.NoGnStatus
import com.example.data.model.StudyLog
import com.example.ui.AnalyticsCalculator
import com.example.util.DateEpochUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class AnalyticsCalculatorTest {

    @Test
    fun `16 day challenge tracks hardest day streak and completed outcome`() {
        val start = 20800L
        val challenge = LockInChallenge(
            id = "active",
            userId = "u1",
            durationDays = 16L,
            dailyGoalHours = 7.0,
            startEpochDay = start
        )
        val logs = (0 until 16).map { day ->
            StudyLog(
                id = "log_$day",
                userId = "u1",
                challengeId = "active",
                subjectId = "dsa",
                subjectName = "DSA",
                epochDay = start + day,
                hours = if (day == 5) 11.5 else 7.0
            )
        }

        val result = AnalyticsCalculator.compute(
            challenge = challenge,
            logs = logs,
            todayEpochDay = start + 16L
        )

        assertEquals(ChallengeOutcome.COMPLETED, result.challengeOutcome)
        assertEquals(16, result.daysCompletedCount)
        assertEquals(16, result.currentStreak)
        assertNotNull(result.hardestDay)
        assertEquals(6, result.hardestDay?.dayNumber)
        assertEquals(11.5, result.hardestDay?.totalHours ?: 0.0, 0.001)
        assertTrue(result.allRecentDays.size <= 30)
    }

    @Test
    fun `incomplete 16 day challenge triggers failed outcome after days end`() {
        val start = 20800L
        val challenge = LockInChallenge(
            id = "active",
            userId = "u1",
            durationDays = 16L,
            dailyGoalHours = 7.0,
            startEpochDay = start
        )
        val logs = (0 until 10).map { day ->
            StudyLog(
                id = "log_$day",
                userId = "u1",
                challengeId = "active",
                subjectId = "general",
                subjectName = "GENERAL",
                epochDay = start + day,
                hours = 7.0
            )
        }

        val result = AnalyticsCalculator.compute(
            challenge = challenge,
            logs = logs,
            todayEpochDay = start + 16L
        )

        assertEquals(ChallengeOutcome.FAILED, result.challengeOutcome)
        assertEquals(10, result.daysCompletedCount)
        assertEquals(0, result.currentStreak)
        assertEquals(10, result.longestStreak)
    }

    @Test
    fun `nogn tracks independent streak counts and github grid without affecting study streak`() {
        val start = 20800L // 2026-12-13 (Sunday)
        val challenge = LockInChallenge(
            id = "active",
            userId = "u1",
            durationDays = 4L,
            dailyGoalHours = 7.0,
            startEpochDay = start
        )
        val studyLogs = (0 until 4).map { day ->
            StudyLog(
                id = "log_$day",
                userId = "u1",
                challengeId = "active",
                subjectId = "general",
                subjectName = "GENERAL",
                epochDay = start + day,
                hours = 8.0
            )
        }
        val cleanNogn = listOf(
            NoGnLog(id = "$start", userId = "u1", epochDay = start, status = "yeay"),
            NoGnLog(id = "${start + 1}", userId = "u1", epochDay = start + 1, status = "resisted"),
            NoGnLog(id = "${start + 2}", userId = "u1", epochDay = start + 2, status = "yeay"),
            NoGnLog(id = "${start + 3}", userId = "u1", epochDay = start + 3, status = "resisted")
        )

        val cleanResult = AnalyticsCalculator.compute(
            challenge = challenge,
            logs = studyLogs,
            nognLogs = cleanNogn,
            todayEpochDay = start + 3
        )
        assertEquals(4, cleanResult.nognSummary.currentStreak)
        assertEquals(4, cleanResult.nognSummary.longestStreak)
        assertEquals(2, cleanResult.nognSummary.yeayCount)
        assertEquals(2, cleanResult.nognSummary.resistedCount)
        assertEquals(0, cleanResult.nognSummary.gndCount)
        assertEquals(4, cleanResult.currentStreak)
        assertEquals(NoGnStatus.RESISTED, cleanResult.nognSummary.todayStatus)
        assertEquals(cleanResult.nognSummary.totalWeeks * 7, cleanResult.nognSummary.days.size)
        assertEquals(0, DateEpochUtils.dayOfWeekSundayZero(cleanResult.nognSummary.gridStartEpochDay))
        val todayGridIdx = (cleanResult.nognSummary.todayEpochDay - cleanResult.nognSummary.gridStartEpochDay).toInt()
        assertEquals(NoGnStatus.RESISTED, cleanResult.nognSummary.days[todayGridIdx])

        val brokenNogn = cleanNogn.dropLast(1) + NoGnLog(
            id = "${start + 3}",
            userId = "u1",
            epochDay = start + 3,
            status = "gnd"
        )
        val brokenResult = AnalyticsCalculator.compute(
            challenge = challenge,
            logs = studyLogs,
            nognLogs = brokenNogn,
            todayEpochDay = start + 3
        )
        // gnd resets NoGn streak only — study streak and longest NoGn streak stay intact
        assertEquals(0, brokenResult.nognSummary.currentStreak)
        assertEquals(3, brokenResult.nognSummary.longestStreak)
        assertEquals(2, brokenResult.nognSummary.yeayCount)
        assertEquals(1, brokenResult.nognSummary.resistedCount)
        assertEquals(1, brokenResult.nognSummary.gndCount)
        assertEquals(4, brokenResult.currentStreak)
        assertEquals(4, brokenResult.longestStreak)
        assertEquals(NoGnStatus.GND, brokenResult.nognSummary.todayStatus)
        assertEquals(NoGnStatus.GND, brokenResult.nognSummary.days[todayGridIdx])
    }

    @Test
    fun `zero allocation DateEpochUtils matches UTC calendar formatting`() {
        val tz = TimeZone.getTimeZone("UTC")
        val shortFmt = SimpleDateFormat("MM/dd", Locale.US).apply { timeZone = tz }
        val fullFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
        val dayFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = tz }
        val monthFmt = SimpleDateFormat("MMM", Locale.US).apply { timeZone = tz }

        val cal = Calendar.getInstance(tz)
        val sampleDates = listOf(
            Triple(2024, Calendar.FEBRUARY, 29),
            Triple(2025, Calendar.MARCH, 1),
            Triple(2026, Calendar.DECEMBER, 13),
            Triple(2027, Calendar.JANUARY, 1),
            Triple(1970, Calendar.JANUARY, 1)
        )
        for ((y, m, d) in sampleDates) {
            cal.clear()
            cal.set(y, m, d, 0, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val expectedEpoch = cal.timeInMillis / 86_400_000L
            val actualEpoch = DateEpochUtils.toEpochDay(y, m, d)
            assertEquals(expectedEpoch, actualEpoch)
            assertEquals(shortFmt.format(cal.time), DateEpochUtils.formatShortDate(actualEpoch))
            assertEquals(fullFmt.format(cal.time), DateEpochUtils.formatFullDate(actualEpoch))
            assertEquals(dayFmt.format(cal.time).uppercase(Locale.US), DateEpochUtils.formatShortDayOfWeek(actualEpoch))
            assertEquals(cal.get(Calendar.DAY_OF_WEEK) - 1, DateEpochUtils.dayOfWeekSundayZero(actualEpoch))
            assertEquals(monthFmt.format(cal.time), DateEpochUtils.formatShortMonth(actualEpoch))
        }
    }
}
