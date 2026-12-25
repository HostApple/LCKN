package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.data.model.AppUpdateInfo
import com.example.data.model.LockInChallenge
import com.example.data.model.NoGnLog
import com.example.data.model.NoGnStatus
import com.example.data.model.StudyLog
import com.example.data.model.StudySubject
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        lowMemoryFirestore(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val ACTIVE_CHALLENGE_ID = "active"
        const val GENERAL_SUBJECT_ID = "general"
        const val GENERAL_SUBJECT_NAME = "General"
        private const val LOW_RAM_CACHE_BYTES = 4L * 1024L * 1024L

        fun lowMemoryFirestore(databaseId: String): FirebaseFirestore {
            val instance = FirebaseFirestore.getInstance(databaseId)
            try {
                instance.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(LOW_RAM_CACHE_BYTES)
                            .build()
                    )
                }
            } catch (_: IllegalStateException) {
                // Firestore settings already applied for this instance
            }
            return instance
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeChallenges(userId: String): Flow<List<LockInChallenge>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/challenges"
        emitAll(
            db.collection("users").document(uid).collection("challenges")
                .snapshots()
                .map { snapshot ->
                    val docs = snapshot.documents
                    ArrayList<LockInChallenge>(docs.size).apply {
                        for (i in docs.indices) {
                            add(docs[i].toLockInChallenge())
                        }
                    }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeSubjects(userId: String): Flow<List<StudySubject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/subjects"
        emitAll(
            db.collection("users").document(uid).collection("subjects")
                .snapshots()
                .map { snapshot ->
                    val docs = snapshot.documents
                    ArrayList<StudySubject>(docs.size).apply {
                        for (i in docs.indices) {
                            add(docs[i].toStudySubject())
                        }
                        sortBy { it.name.uppercase() }
                    }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeStudyLogs(userId: String): Flow<List<StudyLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/studyLogs"
        emitAll(
            db.collection("users").document(uid).collection("studyLogs")
                .snapshots()
                .map { snapshot ->
                    val docs = snapshot.documents
                    ArrayList<StudyLog>(docs.size).apply {
                        for (i in docs.indices) {
                            add(docs[i].toStudyLog())
                        }
                    }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    private fun DocumentSnapshot.toLockInChallenge() = LockInChallenge(
        id = id,
        userId = getString("userId").orEmpty(),
        durationDays = getLong("durationDays") ?: 16L,
        dailyGoalHours = getDouble("dailyGoalHours") ?: 7.0,
        startEpochDay = getLong("startEpochDay") ?: 0L,
        verdictDismissed = getBoolean("verdictDismissed") ?: false,
        reminderEnabled = getBoolean("reminderEnabled") ?: false,
        reminderHour = getLong("reminderHour") ?: 20L,
        reminderMinute = getLong("reminderMinute") ?: 0L,
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )

    private fun DocumentSnapshot.toStudySubject() = StudySubject(
        id = id,
        userId = getString("userId").orEmpty(),
        name = getString("name").orEmpty(),
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )

    fun observeNoGnLogs(userId: String): Flow<List<NoGnLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/nognLogs"
        emitAll(
            db.collection("users").document(uid).collection("nognLogs")
                .snapshots()
                .map { snapshot ->
                    val docs = snapshot.documents
                    ArrayList<NoGnLog>(docs.size).apply {
                        for (i in docs.indices) {
                            add(docs[i].toNoGnLog())
                        }
                    }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    private fun DocumentSnapshot.toNoGnLog() = NoGnLog(
        id = id,
        userId = getString("userId").orEmpty(),
        epochDay = getLong("epochDay") ?: 0L,
        status = getString("status") ?: NoGnStatus.YEAY.wireValue,
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )

    private fun DocumentSnapshot.toStudyLog() = StudyLog(
        id = id,
        userId = getString("userId").orEmpty(),
        challengeId = getString("challengeId").orEmpty(),
        subjectId = getString("subjectId").orEmpty(),
        subjectName = getString("subjectName").orEmpty(),
        epochDay = getLong("epochDay") ?: 0L,
        hours = getDouble("hours") ?: 0.0,
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    suspend fun ensureActiveChallenge(
        userId: String,
        todayEpochDay: Long
    ): Result<Unit> {
        val path = "users/$userId/challenges/$ACTIVE_CHALLENGE_ID"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val docRef = db.collection("users").document(uid)
                .collection("challenges").document(ACTIVE_CHALLENGE_ID)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "durationDays" to 16L,
                    "dailyGoalHours" to 7.0,
                    "startEpochDay" to todayEpochDay.coerceIn(0L, 100000L),
                    "verdictDismissed" to false,
                    "reminderEnabled" to false,
                    "reminderHour" to 20L,
                    "reminderMinute" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveChallengeConfig(
        userId: String,
        durationDays: Long,
        dailyGoalHours: Double,
        startEpochDay: Long,
        verdictDismissed: Boolean = false
    ): Result<Unit> {
        val path = "users/$userId/challenges/$ACTIVE_CHALLENGE_ID"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(durationDays in 1L..365L) { "Duration must be between 1 and 365 days." }
            require(dailyGoalHours in 0.5..24.0) { "Daily goal must be between 0.5 and 24.0 hours." }
            require(startEpochDay in 0L..100000L) { "Invalid start epoch day." }

            val docRef = db.collection("users").document(uid)
                .collection("challenges").document(ACTIVE_CHALLENGE_ID)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "durationDays" to durationDays,
                        "dailyGoalHours" to dailyGoalHours,
                        "startEpochDay" to startEpochDay,
                        "verdictDismissed" to verdictDismissed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "durationDays" to durationDays,
                        "dailyGoalHours" to dailyGoalHours,
                        "startEpochDay" to startEpochDay,
                        "verdictDismissed" to verdictDismissed,
                        "reminderEnabled" to false,
                        "reminderHour" to 20L,
                        "reminderMinute" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun dismissChallengeVerdict(userId: String): Result<Unit> {
        val path = "users/$userId/challenges/$ACTIVE_CHALLENGE_ID"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            db.collection("users").document(uid)
                .collection("challenges").document(ACTIVE_CHALLENGE_ID)
                .update(
                    mapOf(
                        "verdictDismissed" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReminderSettings(
        userId: String,
        enabled: Boolean,
        hour: Long,
        minute: Long,
        todayEpochDay: Long
    ): Result<Unit> {
        val path = "users/$userId/challenges/$ACTIVE_CHALLENGE_ID"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(hour in 0L..23L) { "Hour must be 0-23." }
            require(minute in 0L..59L) { "Minute must be 0-59." }

            val docRef = db.collection("users").document(uid)
                .collection("challenges").document(ACTIVE_CHALLENGE_ID)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "reminderEnabled" to enabled,
                        "reminderHour" to hour,
                        "reminderMinute" to minute,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "durationDays" to 16L,
                        "dailyGoalHours" to 7.0,
                        "startEpochDay" to todayEpochDay.coerceIn(0L, 100000L),
                        "verdictDismissed" to false,
                        "reminderEnabled" to enabled,
                        "reminderHour" to hour,
                        "reminderMinute" to minute,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addSubject(userId: String, rawName: String): Result<StudySubject> {
        val cleanName = rawName.trim().take(40)
        val path = "users/$userId/subjects"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(cleanName.isNotEmpty()) { "Subject name cannot be empty." }

            val docRef = db.collection("users").document(uid)
                .collection("subjects").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(StudySubject(id = docRef.id, userId = uid, name = cleanName))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubject(userId: String, subjectId: String): Result<Unit> {
        val path = "users/$userId/subjects/$subjectId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(subjectId.isNotBlank()) { "Subject ID cannot be blank." }
            db.collection("users").document(uid)
                .collection("subjects").document(subjectId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addStudyLog(
        userId: String,
        challengeId: String,
        subjectId: String,
        subjectName: String,
        epochDay: Long,
        hours: Double
    ): Result<Unit> {
        val path = "users/$userId/studyLogs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val safeChallengeId = challengeId.ifBlank { ACTIVE_CHALLENGE_ID }
            val safeSubjectId = subjectId.ifBlank { GENERAL_SUBJECT_ID }
            val safeSubjectName = subjectName.trim().ifBlank { GENERAL_SUBJECT_NAME }.take(40)
            require(hours > 0.0 && hours <= 24.0) { "Hours must be > 0 and <= 24.0." }
            require(epochDay in 0L..100000L) { "Invalid day." }

            // Ensure parent challenge exists so Firestore exists() relational check passes
            ensureActiveChallenge(uid, epochDay).getOrThrow()

            val docRef = db.collection("users").document(uid)
                .collection("studyLogs").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "challengeId" to safeChallengeId,
                    "subjectId" to safeSubjectId,
                    "subjectName" to safeSubjectName,
                    "epochDay" to epochDay,
                    "hours" to hours,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveNoGnStatus(
        userId: String,
        epochDay: Long,
        status: NoGnStatus
    ): Result<Unit> {
        val docId = epochDay.toString()
        val path = "users/$userId/nognLogs/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(epochDay in 0L..100000L) { "Invalid day." }

            val docRef = db.collection("users").document(uid)
                .collection("nognLogs").document(docId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "status" to status.wireValue,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "epochDay" to epochDay,
                        "status" to status.wireValue,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchLatestUpdate(): AppUpdateInfo? {
        return try {
            requireUserId()
            val ref = db.collection("appUpdates").document("latest")
            val snap = try {
                ref.get(com.google.firebase.firestore.Source.SERVER).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ref.get(com.google.firebase.firestore.Source.CACHE).await()
            }
            if (!snap.exists()) return null
            val versionCode = (snap.getLong("versionCode") ?: 0L).toInt()
            val versionName = snap.getString("versionName").orEmpty().trim()
            val downloadUrl = snap.getString("downloadUrl").orEmpty().trim()
            if (versionCode <= 0 || downloadUrl.isEmpty() || !downloadUrl.startsWith("https://")) {
                return null
            }
            AppUpdateInfo(
                versionCode = versionCode,
                versionName = versionName.ifEmpty { versionCode.toString() },
                downloadUrl = downloadUrl,
                notes = snap.getString("notes").orEmpty().trim().take(240),
                forceUpdate = snap.getBoolean("forceUpdate") ?: true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Update metadata may not exist yet or device is offline without cache
            null
        }
    }
}
