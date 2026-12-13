package com.example

import com.example.data.model.ChallengeOutcome
import com.example.data.model.LockInChallenge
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
        assertTrue(result.recentLogs.size <= 15)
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
    fun `zero allocation DateEpochUtils matches UTC calendar formatting`() {
        val tz = TimeZone.getTimeZone("UTC")
        val shortFmt = SimpleDateFormat("MM/dd", Locale.US).apply { timeZone = tz }
        val fullFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
        val dayFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = tz }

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
        }
    }
}
