package com.example.ui

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.firestore.StudyRepository
import com.example.data.model.AppUpdateInfo
import com.example.data.model.LockInAnalytics
import com.example.data.model.LockInChallenge
import com.example.data.model.NoGnStatus
import com.example.data.model.StudySubject
import com.example.data.model.UiState
import com.example.util.DateEpochUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

@Immutable
data class DashboardPayload(
    val analytics: LockInAnalytics,
    val subjects: List<StudySubject>
)

class StudyViewModel(
    private val repository: StudyRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedSubjectId = MutableStateFlow(StudyRepository.GENERAL_SUBJECT_ID)
    val selectedSubjectId: StateFlow<String> = _selectedSubjectId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    val dashboardState: StateFlow<UiState<DashboardPayload>> = combine(
        repository.observeChallenges(currentUserId),
        repository.observeSubjects(currentUserId),
        repository.observeStudyLogs(currentUserId),
        repository.observeNoGnLogs(currentUserId)
    ) { challenges, subjects, logs, nognLogs ->
        val activeChallenge = challenges.firstOrNull { it.id == StudyRepository.ACTIVE_CHALLENGE_ID }
            ?: challenges.firstOrNull()
            ?: LockInChallenge(
                id = StudyRepository.ACTIVE_CHALLENGE_ID,
                userId = currentUserId,
                durationDays = 16L,
                dailyGoalHours = 7.0,
                startEpochDay = DateEpochUtils.todayEpochDay()
            )
        val analytics = AnalyticsCalculator.compute(
            challenge = activeChallenge,
            logs = logs,
            nognLogs = nognLogs,
            todayEpochDay = DateEpochUtils.todayEpochDay()
        )
        UiState.Success(DashboardPayload(analytics = analytics, subjects = subjects)) as UiState<DashboardPayload>
    }
        .flowOn(Dispatchers.Default)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing study data", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync data"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureActiveChallenge(currentUserId, DateEpochUtils.todayEpochDay())
        }
        checkForUpdates()
    }

    fun checkForUpdates() {
        if (_isCheckingUpdate.value) return
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            try {
                val latest = repository.fetchLatestUpdate()
                _availableUpdate.value = if (latest != null && latest.versionCode > BuildConfig.VERSION_CODE) {
                    latest
                } else {
                    null
                }
            } finally {
                _isCheckingUpdate.value = false
            }
        }
    }

    fun dismissUpdateDialog() {
        val current = _availableUpdate.value
        if (current != null && !current.forceUpdate) {
            _availableUpdate.value = null
        }
    }

    fun selectSubject(subjectId: String) {
        _selectedSubjectId.value = subjectId
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun reportStatus(message: String) {
        _statusBanner.value = message
    }

    fun submitStudyHours(
        rawHours: String,
        subjects: List<StudySubject>,
        onSuccess: () -> Unit = {}
    ) {
        val parsed = rawHours.trim().replace(',', '.').toDoubleOrNull()
        if (parsed == null || parsed <= 0.0 || parsed > 24.0) {
            _statusBanner.value = "Enter 0.1–24 hours"
            return
        }

        val currentSubjId = _selectedSubjectId.value
        val subjectObj = subjects.firstOrNull { it.id == currentSubjId }
        val resolvedSubjId = subjectObj?.id ?: StudyRepository.GENERAL_SUBJECT_ID
        val resolvedSubjName = subjectObj?.name ?: "General"

        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.addStudyLog(
                userId = currentUserId,
                challengeId = StudyRepository.ACTIVE_CHALLENGE_ID,
                subjectId = resolvedSubjId,
                subjectName = resolvedSubjName,
                epochDay = DateEpochUtils.todayEpochDay(),
                hours = parsed
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    val formatted = String.format(Locale.US, "%.2f", parsed).trimEnd('0').trimEnd('.')
                    _statusBanner.value = "+${formatted}h · $resolvedSubjName"
                    onSuccess()
                },
                onFailure = { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to save"
                }
            )
        }
    }

    fun logNoGnStatus(status: NoGnStatus) {
        viewModelScope.launch {
            repository.saveNoGnStatus(
                userId = currentUserId,
                epochDay = DateEpochUtils.todayEpochDay(),
                status = status
            ).onSuccess {
                _statusBanner.value = when (status) {
                    NoGnStatus.YEAY -> "yeay logged"
                    NoGnStatus.RESISTED -> "resisted logged"
                    NoGnStatus.GND -> "gnd · streak reset"
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to save"
            }
        }
    }

    fun addSubject(rawName: String, selectAfterAdd: Boolean = true, onDone: () -> Unit = {}) {
        val clean = rawName.trim().take(40)
        if (clean.isEmpty()) {
            _statusBanner.value = "Subject name required"
            return
        }
        viewModelScope.launch {
            val result = repository.addSubject(currentUserId, clean)
            result.fold(
                onSuccess = { created ->
                    if (selectAfterAdd) {
                        _selectedSubjectId.value = created.id
                    }
                    _statusBanner.value = "Added ${created.name}"
                    onDone()
                },
                onFailure = { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to add"
                }
            )
        }
    }

    fun deleteSubject(subjectId: String) {
        viewModelScope.launch {
            val result = repository.deleteSubject(currentUserId, subjectId)
            result.onSuccess {
                if (_selectedSubjectId.value == subjectId) {
                    _selectedSubjectId.value = StudyRepository.GENERAL_SUBJECT_ID
                }
                _statusBanner.value = "Subject removed"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to delete"
            }
        }
    }

    fun saveChallengeConfig(
        rawDays: String,
        rawDailyGoal: String,
        resetStartToToday: Boolean,
        existingStartEpochDay: Long
    ) {
        val days = rawDays.trim().toLongOrNull()
        val goal = rawDailyGoal.trim().replace(',', '.').toDoubleOrNull()
        if (days == null || days !in 1L..365L) {
            _statusBanner.value = "Days must be 1–365"
            return
        }
        if (goal == null || goal < 0.5 || goal > 24.0) {
            _statusBanner.value = "Goal must be 0.5–24h"
            return
        }

        val startDay = if (resetStartToToday) DateEpochUtils.todayEpochDay() else existingStartEpochDay
        viewModelScope.launch {
            val result = repository.saveChallengeConfig(
                userId = currentUserId,
                durationDays = days,
                dailyGoalHours = goal,
                startEpochDay = startDay,
                verdictDismissed = false
            )
            result.onSuccess {
                _statusBanner.value = if (resetStartToToday) {
                    "Restarted · ${days}d"
                } else {
                    "Saved · ${days}d · ${formatHours(goal)}h/d"
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to save"
            }
        }
    }

    fun startFreshChallenge(durationDays: Long, dailyGoalHours: Double) {
        viewModelScope.launch {
            repository.saveChallengeConfig(
                userId = currentUserId,
                durationDays = durationDays.coerceIn(1L, 365L),
                dailyGoalHours = dailyGoalHours.coerceIn(0.5, 24.0),
                startEpochDay = DateEpochUtils.todayEpochDay(),
                verdictDismissed = false
            ).onSuccess {
                _statusBanner.value = "Started · ${durationDays}d"
            }
        }
    }

    fun dismissVerdict() {
        viewModelScope.launch {
            repository.dismissChallengeVerdict(currentUserId)
        }
    }

    fun updateReminderSettings(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.updateReminderSettings(
                userId = currentUserId,
                enabled = enabled,
                hour = hour.toLong().coerceIn(0L, 23L),
                minute = minute.toLong().coerceIn(0L, 59L),
                todayEpochDay = DateEpochUtils.todayEpochDay()
            ).onSuccess {
                _statusBanner.value = if (enabled) {
                    String.format(Locale.US, "Reminder %02d:%02d", hour, minute)
                } else {
                    "Reminder off"
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to update"
            }
        }
    }

    private companion object {
        const val TAG = "StudyVM"
        const val STOP_TIMEOUT_MILLIS = 3000L
    }
}
