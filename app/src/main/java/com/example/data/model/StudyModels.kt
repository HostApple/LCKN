package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class LockInChallenge(
    @DocumentId val id: String = "",
    val userId: String = "",
    val durationDays: Long = 16L,
    val dailyGoalHours: Double = 7.0,
    val startEpochDay: Long = 0L,
    val verdictDismissed: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderHour: Long = 20L,
    val reminderMinute: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudySubject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val challengeId: String = "",
    val subjectId: String = "",
    val subjectName: String = "",
    val epochDay: Long = 0L,
    val hours: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ChallengeOutcome {
    IN_PROGRESS,
    COMPLETED,
    FAILED
}

data class DayBoxData(
    val dayNumber: Int,
    val epochDay: Long,
    val dateLabel: String,
    val shortDayLabel: String,
    val totalHours: Double,
    val goalHours: Double,
    val intensityLevel: Int,
    val subjectBreakdown: Map<String, Double>,
    val isToday: Boolean,
    val isFuture: Boolean,
    val goalMet: Boolean
)

data class SubjectTotal(
    val subjectId: String,
    val subjectName: String,
    val totalHours: Double,
    val percentage: Float
)

data class WeeklySummaryData(
    val days: List<DayBoxData>,
    val totalHours: Double,
    val averageHours: Double,
    val goalHitDays: Int,
    val bestDay: DayBoxData?
)

data class LockInAnalytics(
    val challenge: LockInChallenge,
    val dayBoxes: List<DayBoxData>,
    val currentStreak: Int,
    val longestStreak: Int,
    val hardestDay: DayBoxData?,
    val totalHoursLogged: Double,
    val targetTotalHours: Double,
    val daysCompletedCount: Int,
    val elapsedDaysCount: Int,
    val currentDayIndex: Int,
    val weeklySummary: WeeklySummaryData,
    val subjectTotals: List<SubjectTotal>,
    val challengeOutcome: ChallengeOutcome,
    val recentLogs: List<StudyLog>
)
