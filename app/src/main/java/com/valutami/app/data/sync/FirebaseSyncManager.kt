package com.valutami.app.data.sync

import android.app.Activity
import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.valutami.app.BuildConfig
import com.valutami.app.data.local.UserPreferencesRepository
import com.valutami.app.data.local.ValutaMiDao
import com.valutami.app.data.local.entities.AcademicPeriodEntity
import com.valutami.app.data.local.entities.AgendaBoardEntity
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.PartialExamEntity
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.local.entities.StudySessionEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.SyncEntityType
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.UniversityExamEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class CloudSyncState(
    val isFirebaseConfigured: Boolean = false,
    val isSignedIn: Boolean = false,
    val userDisplayName: String? = null,
    val userEmail: String? = null,
    val isSyncing: Boolean = false,
    val lastSyncMillis: Long = 0L,
    val statusMessage: String = "Modalità offline attiva"
)

data class SyncResult(
    val success: Boolean,
    val pushedCount: Int = 0,
    val pulledCount: Int = 0,
    val message: String
)

class FirebaseSyncManager(
    private val context: Context,
    private val dao: ValutaMiDao,
    private val prefs: UserPreferencesRepository
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _state = MutableStateFlow(computeInitialState())
    val state: StateFlow<CloudSyncState> = _state.asStateFlow()

    val isAvailable: Boolean
        get() = BuildConfig.FIREBASE_ENABLED && runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    private fun auth(): FirebaseAuth? = if (isAvailable) FirebaseAuth.getInstance() else null
    private fun firestore(): FirebaseFirestore? = if (isAvailable) {
        FirebaseFirestore.getInstance(BuildConfig.FIRESTORE_DATABASE_ID)
    } else null

    private fun computeInitialState(): CloudSyncState {
        val available = BuildConfig.FIREBASE_ENABLED &&
            runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        val user = if (available) runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull() else null
        return CloudSyncState(
            isFirebaseConfigured = available,
            isSignedIn = user != null,
            userDisplayName = user?.displayName,
            userEmail = user?.email,
            statusMessage = when {
                !available -> "Modalità solo locale (aggiungi app/google-services.json per attivare Firebase Cloud Sync)"
                user == null -> "Accedi con Google per sincronizzare i dati tra più dispositivi"
                else -> "Connesso come ${user.displayName ?: user.email ?: "Utente"}"
            }
        )
    }

    fun refreshAuthState(lastSyncMillis: Long = _state.value.lastSyncMillis) {
        val user = auth()?.currentUser
        _state.value = _state.value.copy(
            isFirebaseConfigured = isAvailable,
            isSignedIn = user != null,
            userDisplayName = user?.displayName,
            userEmail = user?.email,
            lastSyncMillis = lastSyncMillis,
            statusMessage = when {
                !isAvailable -> "Modalità solo locale (aggiungi app/google-services.json per attivare Firebase Cloud Sync)"
                user == null -> "Accedi con Google per sincronizzare i dati tra più dispositivi"
                else -> "Pronto alla sincronizzazione"
            }
        )
    }

    suspend fun signInWithGoogle(activity: Activity): Result<FirebaseUser> {
        val firebaseAuth = auth() ?: return Result.failure(
            IllegalStateException("Firebase non configurato in questa build. Aggiungi app/google-services.json.")
        )
        return runCatching {
            val provider = OAuthProvider.newBuilder("google.com")
                .addCustomParameter("prompt", "select_account")
                .build()
            val pending = firebaseAuth.pendingAuthResult
            val result = if (pending != null) {
                pending.await()
            } else {
                firebaseAuth.startActivityForSignInWithProvider(activity, provider).await()
            }
            val user = result.user ?: error("Accesso completato ma utente non disponibile.")
            refreshAuthState()
            user
        }.onFailure { err ->
            _state.value = _state.value.copy(statusMessage = "Accesso fallito: ${err.localizedMessage ?: "errore sconosciuto"}")
        }
    }

    fun signOut() {
        auth()?.signOut()
        refreshAuthState()
    }

    suspend fun syncNow(): SyncResult {
        val firebaseAuth = auth()
        val db = firestore()
        val user = firebaseAuth?.currentUser
        if (firebaseAuth == null || db == null) {
            return SyncResult(
                success = false,
                message = "Cloud Sync non ancora attivo: collega Firebase aggiungendo app/google-services.json."
            )
        }
        if (user == null) {
            return SyncResult(
                success = false,
                message = "Accedi prima con il tuo account Google per sincronizzare."
            )
        }

        _state.value = _state.value.copy(isSyncing = true, statusMessage = "Sincronizzazione in corso…")
        val uid = user.uid
        val now = System.currentTimeMillis()
        var pushed = 0
        var pulled = 0

        return try {
            val userRef = db.collection("users").document(uid)
            val recordsRef = userRef.collection("sync_records")

            // 1. Push unsynced local records (including tombstones)
            pushed += pushAll(recordsRef, uid)

            // 2. Pull remote updates newer than lastPulledRemoteUpdatedAt
            val currentPrefs = prefs.preferences.first()
            val remoteSnap = if (currentPrefs.lastPulledRemoteUpdatedAt > 0L) {
                recordsRef.whereGreaterThan("updatedAt", currentPrefs.lastPulledRemoteUpdatedAt).get().await()
            } else {
                recordsRef.get().await()
            }

            var maxRemoteTs = currentPrefs.lastPulledRemoteUpdatedAt
            val docsByType = remoteSnap.documents.groupBy { it.getString("entityType").orEmpty() }
            // Topological upsert order: careers -> periods -> subjects -> exams -> others
            val order = listOf(
                SyncEntityType.CAREER,
                SyncEntityType.AGENDA_BOARD,
                SyncEntityType.PERIOD,
                SyncEntityType.SUBJECT,
                SyncEntityType.UNIVERSITY_EXAM,
                SyncEntityType.PARTIAL_EXAM,
                SyncEntityType.SCHOOL_GRADE,
                SyncEntityType.TIMETABLE_SLOT,
                SyncEntityType.AGENDA_EVENT,
                SyncEntityType.ATTENDANCE,
                SyncEntityType.STUDY_SESSION,
                SyncEntityType.STUDENT_TODO
            )
            order.forEach { entityType ->
                docsByType[entityType.name].orEmpty().forEach { doc ->
                    val payloadJson = doc.getString("payloadJson") ?: return@forEach
                    val remoteUpdatedAt = doc.getLong("updatedAt") ?: 0L
                    if (remoteUpdatedAt > maxRemoteTs) maxRemoteTs = remoteUpdatedAt
                    if (applyRemoteEntity(entityType, payloadJson, remoteUpdatedAt)) {
                        pulled++
                    }
                }
            }

            // 3. Update owner-private PII-free profile doc
            val profileData = mapOf(
                "uid" to uid,
                "displayName" to (user.displayName ?: "Studente").take(120),
                "photoUrl" to (user.photoUrl?.toString() ?: "").take(2048),
                "lastSyncAt" to now,
                "updatedAt" to now
            )
            userRef.set(profileData).await()

            prefs.updateSyncTimestamps(now, maxRemoteTs)
            val msg = "Sincronizzato: $pushed inviati, $pulled ricevuti."
            _state.value = _state.value.copy(
                isSyncing = false,
                lastSyncMillis = now,
                statusMessage = msg
            )
            SyncResult(true, pushed, pulled, msg)
        } catch (e: FirebaseFirestoreException) {
            val detail = if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                buildJsonObject {
                    put("error", e.message ?: "Missing or insufficient permissions")
                    put("operationType", "sync")
                    put("path", "users/$uid/sync_records")
                    put("authInfo", buildJsonObject {
                        put("userId", uid)
                        put("emailVerified", user.isEmailVerified)
                    })
                }.toString()
            } else {
                e.localizedMessage ?: "Errore Firestore"
            }
            _state.value = _state.value.copy(isSyncing = false, statusMessage = "Errore sync: $detail")
            SyncResult(false, pushed, pulled, detail)
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Errore durante la sincronizzazione"
            _state.value = _state.value.copy(isSyncing = false, statusMessage = "Errore sync: $msg")
            SyncResult(false, pushed, pulled, msg)
        }
    }

    private suspend fun pushAll(
        recordsRef: com.google.firebase.firestore.CollectionReference,
        uid: String
    ): Int {
        var count = 0
        suspend fun pushItem(type: SyncEntityType, id: String, payload: String, updatedAt: Long, isDeleted: Boolean, onDone: suspend () -> Unit) {
            val recordId = "${type.name}_$id".take(128)
            val data = mapOf(
                "id" to recordId,
                "ownerId" to uid,
                "entityType" to type.name,
                "payloadJson" to payload,
                "updatedAt" to updatedAt,
                "isDeleted" to isDeleted
            )
            recordsRef.document(recordId).set(data).await()
            onDone()
            count++
        }

        dao.getUnsyncedCareers().forEach {
            pushItem(SyncEntityType.CAREER, it.id, json.encodeToString(it.copy(needsSync = false)), it.updatedAt, it.isDeleted) { dao.markCareerSynced(it.id) }
        }
        dao.getUnsyncedAgendas().forEach {
            pushItem(SyncEntityType.AGENDA_BOARD, it.id, json.encodeToString(it.copy(needsSync = false)), it.updatedAt, it.isDeleted) { dao.markAgendaSynced(it.id) }
        }
        dao.getUnsyncedPeriods().forEach {
            pushItem(SyncEntityType.PERIOD, it.id, json.encodeToString(it.copy(needsSync = false)), it.updatedAt, it.isDeleted) { dao.markPeriodSynced(it.id) }
        }
        dao.getUnsyncedSubjects().forEach {
            pushItem(SyncEntityType.SUBJECT, it.id, json.encodeToString(it.copy(needsSync = false)), it.updatedAt, it.isDeleted) { dao.markSubjectSynced(it.id) }
        }
        dao.getUnsyncedSchoolGrades().forEach {
            pushItem(SyncEntityType.SCHOOL_GRADE, it.id, json.encodeToString(it.copy(needsSync = false)), it.updatedAt, it.isDeleted) { dao.markSchoolGradeSynced(it.id) }
        }
        dao.getUnsyncedUniversityExams().forEach {
            pushItem(SyncEntityType.UNIVERSITY_EXAM, it.id, json.encodeToString(it.copy(needsSync = false)), it.updatedAt, it.isDeleted) { dao.markUniversityExamSynced(it.id) }
        }
        dao.getUnsyncedPartialExams().forEach {
            pushItem(SyncEntityType.PARTIAL_EXAM, it.id, json.encodeToString(it.copy(needsSync = false)), it.updatedAt, it.isDeleted) { dao.markPartialExamSynced(it.id) }
        }
        dao.getUnsyncedTimetableSlots().forEach {
            pushItem(SyncEntityType.TIMETABLE_SLOT, it.id, json.encodeToString(it.copy(needsSync = false)), it.updatedAt, it.isDeleted) { dao.markTimetableSlotSynced(it.id) }
        }
        dao.getUnsyncedAgendaEvents().forEach {
            pushItem(SyncEntityType.AGENDA_EVENT, it.id, json.encodeToString(it.copy(needsSync = false)), it.updatedAt, it.isDeleted) { dao.markAgendaEventSynced(it.id) }
        }
        dao.getUnsyncedAttendanceRecords().forEach {
            pushItem(SyncEntityType.ATTENDANCE, it.id, json.encodeToString(it.copy(needsSync = false)), it.updatedAt, it.isDeleted) { dao.markAttendanceSynced(it.id) }
        }
        dao.getUnsyncedStudySessions().forEach {
            pushItem(SyncEntityType.STUDY_SESSION, it.id, json.encodeToString(it.copy(needsSync = false)), it.updatedAt, it.isDeleted) { dao.markStudySessionSynced(it.id) }
        }
        dao.getUnsyncedTodos().forEach {
            pushItem(SyncEntityType.STUDENT_TODO, it.id, json.encodeToString(it.copy(needsSync = false)), it.updatedAt, it.isDeleted) { dao.markTodoSynced(it.id) }
        }
        return count
    }

    private suspend fun applyRemoteEntity(type: SyncEntityType, payloadJson: String, remoteTs: Long): Boolean {
        return runCatching {
            when (type) {
                SyncEntityType.CAREER -> {
                    val item = json.decodeFromString<CareerEntity>(payloadJson)
                    val local = dao.getCareerById(item.id)
                    if (local == null || remoteTs > local.updatedAt) {
                        dao.upsertCareer(item.copy(needsSync = false))
                        true
                    } else false
                }
                SyncEntityType.AGENDA_BOARD -> {
                    val item = json.decodeFromString<AgendaBoardEntity>(payloadJson)
                    val local = dao.getAgendaById(item.id)
                    if (local == null || remoteTs > local.updatedAt) {
                        dao.upsertAgenda(item.copy(needsSync = false))
                        true
                    } else false
                }
                SyncEntityType.PERIOD -> {
                    val item = json.decodeFromString<AcademicPeriodEntity>(payloadJson)
                    val local = dao.getPeriodById(item.id)
                    if (local == null || remoteTs > local.updatedAt) {
                        dao.upsertPeriod(item.copy(needsSync = false))
                        true
                    } else false
                }
                SyncEntityType.SUBJECT -> {
                    val item = json.decodeFromString<SubjectEntity>(payloadJson)
                    val local = dao.getSubjectById(item.id)
                    if (local == null || remoteTs > local.updatedAt) {
                        dao.upsertSubject(item.copy(needsSync = false))
                        true
                    } else false
                }
                SyncEntityType.SCHOOL_GRADE -> {
                    val item = json.decodeFromString<SchoolGradeEntity>(payloadJson)
                    val local = dao.getSchoolGradeById(item.id)
                    if (local == null || remoteTs > local.updatedAt) {
                        dao.upsertSchoolGrade(item.copy(needsSync = false))
                        true
                    } else false
                }
                SyncEntityType.UNIVERSITY_EXAM -> {
                    val item = json.decodeFromString<UniversityExamEntity>(payloadJson)
                    val local = dao.getUniversityExamById(item.id)
                    if (local == null || remoteTs > local.updatedAt) {
                        dao.upsertUniversityExam(item.copy(needsSync = false))
                        true
                    } else false
                }
                SyncEntityType.PARTIAL_EXAM -> {
                    val item = json.decodeFromString<PartialExamEntity>(payloadJson)
                    val local = dao.getPartialExamById(item.id)
                    if (local == null || remoteTs > local.updatedAt) {
                        dao.upsertPartialExam(item.copy(needsSync = false))
                        true
                    } else false
                }
                SyncEntityType.TIMETABLE_SLOT -> {
                    val item = json.decodeFromString<TimetableSlotEntity>(payloadJson)
                    val local = dao.getTimetableSlotById(item.id)
                    if (local == null || remoteTs > local.updatedAt) {
                        dao.upsertTimetableSlot(item.copy(needsSync = false))
                        true
                    } else false
                }
                SyncEntityType.AGENDA_EVENT -> {
                    val item = json.decodeFromString<AgendaEventEntity>(payloadJson)
                    val local = dao.getAgendaEventById(item.id)
                    if (local == null || remoteTs > local.updatedAt) {
                        dao.upsertAgendaEvent(item.copy(needsSync = false))
                        true
                    } else false
                }
                SyncEntityType.ATTENDANCE -> {
                    val item = json.decodeFromString<AttendanceRecordEntity>(payloadJson)
                    val local = dao.getAttendanceRecordById(item.id)
                    if (local == null || remoteTs > local.updatedAt) {
                        dao.upsertAttendanceRecord(item.copy(needsSync = false))
                        true
                    } else false
                }
                SyncEntityType.STUDY_SESSION -> {
                    val item = json.decodeFromString<StudySessionEntity>(payloadJson)
                    val local = dao.getStudySessionById(item.id)
                    if (local == null || remoteTs > local.updatedAt) {
                        dao.upsertStudySession(item.copy(needsSync = false))
                        true
                    } else false
                }
                SyncEntityType.STUDENT_TODO -> {
                    val item = json.decodeFromString<StudentTodoEntity>(payloadJson)
                    val local = dao.getTodoById(item.id)
                    if (local == null || remoteTs > local.updatedAt) {
                        dao.upsertTodo(item.copy(needsSync = false))
                        true
                    } else false
                }
            }
        }.getOrDefault(false)
    }
}
