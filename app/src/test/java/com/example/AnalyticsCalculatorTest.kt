package com.example

import com.example.data.model.ChallengeOutcome
import com.example.data.model.LockInChallenge
import com.example.data.model.StudyLog
import com.example.ui.AnalyticsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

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
}
