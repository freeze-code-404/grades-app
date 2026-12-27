package com.valutami.app.data.sync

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
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/** One entity as it travels to the cloud. [updatedAt] is when the student edited it. */
data class RemoteRecord(
    val entityType: String,
    val entityId: String,
    val payloadJson: String,
    val updatedAt: Long,
    val isDeleted: Boolean
)

/** [nextCursor] is given by the server, so a phone with the wrong clock cannot skip records. */
data class RemotePage(val records: List<RemoteRecord>, val nextCursor: Long, val hasMore: Boolean)

interface RemoteRecordStore {
    suspend fun changesAfter(cursor: Long): RemotePage

    /** Writes [record] unless the cloud holds a newer edit; in that case returns the newer one. Must be atomic. */
    suspend fun writeIfNewer(record: RemoteRecord): RemoteRecord?
}

data class SyncOutcome(
    val pushed: Int = 0,
    val pulled: Int = 0,
    /** Records this version of the app cannot read: kept in the cloud and tried again next time. */
    val unreadable: Int = 0,
    /** Local records too long to be sent. */
    val tooLarge: Int = 0,
    val cursor: Long = 0L
)

/**
 * Two-way sync where, for each item, the most recent edit wins. It reads before writing, so an old
 * phone coming back online never overwrites newer work done elsewhere.
 */
class SyncEngine(private val dao: ValutaMiDao, private val remote: RemoteRecordStore) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private inner class Table<T : Any>(
        val type: SyncEntityType,
        val serializer: KSerializer<T>,
        val id: (T) -> String,
        val updatedAt: (T) -> Long,
        val isDeleted: (T) -> Boolean,
        val unsynced: suspend () -> List<T>,
        val find: suspend (String) -> T?,
        val save: suspend (item: T, local: T?) -> Unit,
        val markSynced: suspend (id: String, updatedAt: Long) -> Unit
    ) {
        suspend fun outgoing(): List<RemoteRecord> = unsynced().map {
            RemoteRecord(type.name, id(it), json.encodeToString(serializer, it), updatedAt(it), isDeleted(it))
        }

        /** True when the local copy changed. */
        suspend fun merge(record: RemoteRecord): Boolean {
            val item = json.decodeFromString(serializer, record.payloadJson)
            val local = find(id(item))
            if (local != null && updatedAt(local) >= record.updatedAt) return false
            save(item, local)
            return true
        }
    }

    // Parents first, so that a subject never arrives before its career.
    private val tables: List<Table<*>> = listOf(
        Table(SyncEntityType.CAREER, CareerEntity.serializer(), { it.id }, { it.updatedAt }, { it.isDeleted },
            dao::getUnsyncedCareers, dao::getCareerById, { x, _ -> dao.upsertCareer(x.copy(needsSync = false)) }, dao::markCareerSynced),
        Table(SyncEntityType.AGENDA_BOARD, AgendaBoardEntity.serializer(), { it.id }, { it.updatedAt }, { it.isDeleted },
            dao::getUnsyncedAgendas, dao::getAgendaById, { x, _ -> dao.upsertAgenda(x.copy(needsSync = false)) }, dao::markAgendaSynced),
        Table(SyncEntityType.PERIOD, AcademicPeriodEntity.serializer(), { it.id }, { it.updatedAt }, { it.isDeleted },
            dao::getUnsyncedPeriods, dao::getPeriodById, { x, _ -> dao.upsertPeriod(x.copy(needsSync = false)) }, dao::markPeriodSynced),
        Table(SyncEntityType.SUBJECT, SubjectEntity.serializer(), { it.id }, { it.updatedAt }, { it.isDeleted },
            dao::getUnsyncedSubjects, dao::getSubjectById, { x, _ -> dao.upsertSubject(x.copy(needsSync = false)) }, dao::markSubjectSynced),
        Table(SyncEntityType.UNIVERSITY_EXAM, UniversityExamEntity.serializer(), { it.id }, { it.updatedAt }, { it.isDeleted },
            dao::getUnsyncedUniversityExams, dao::getUniversityExamById, { x, _ -> dao.upsertUniversityExam(x.copy(needsSync = false)) }, dao::markUniversityExamSynced),
        Table(SyncEntityType.PARTIAL_EXAM, PartialExamEntity.serializer(), { it.id }, { it.updatedAt }, { it.isDeleted },
            dao::getUnsyncedPartialExams, dao::getPartialExamById, { x, _ -> dao.upsertPartialExam(x.copy(needsSync = false)) }, dao::markPartialExamSynced),
        Table(SyncEntityType.SCHOOL_GRADE, SchoolGradeEntity.serializer(), { it.id }, { it.updatedAt }, { it.isDeleted },
            dao::getUnsyncedSchoolGrades, dao::getSchoolGradeById, { x, _ -> dao.upsertSchoolGrade(x.copy(needsSync = false)) }, dao::markSchoolGradeSynced),
        Table(SyncEntityType.TIMETABLE_SLOT, TimetableSlotEntity.serializer(), { it.id }, { it.updatedAt }, { it.isDeleted },
            dao::getUnsyncedTimetableSlots, dao::getTimetableSlotById, { x, _ -> dao.upsertTimetableSlot(x.copy(needsSync = false)) }, dao::markTimetableSlotSynced),
        // The calendar id belongs to one phone only: each device keeps its own.
        Table(SyncEntityType.AGENDA_EVENT, AgendaEventEntity.serializer(), { it.id }, { it.updatedAt }, { it.isDeleted },
            dao::getUnsyncedAgendaEvents, dao::getAgendaEventById,
            { x, local -> dao.upsertAgendaEvent(x.copy(needsSync = false, androidCalendarEventId = local?.androidCalendarEventId)) },
            dao::markAgendaEventSynced),
        Table(SyncEntityType.ATTENDANCE, AttendanceRecordEntity.serializer(), { it.id }, { it.updatedAt }, { it.isDeleted },
            dao::getUnsyncedAttendanceRecords, dao::getAttendanceRecordById, { x, _ -> dao.upsertAttendanceRecord(x.copy(needsSync = false)) }, dao::markAttendanceSynced),
        Table(SyncEntityType.STUDY_SESSION, StudySessionEntity.serializer(), { it.id }, { it.updatedAt }, { it.isDeleted },
            dao::getUnsyncedStudySessions, dao::getStudySessionById, { x, _ -> dao.upsertStudySession(x.copy(needsSync = false)) }, dao::markStudySessionSynced),
        Table(SyncEntityType.STUDENT_TODO, StudentTodoEntity.serializer(), { it.id }, { it.updatedAt }, { it.isDeleted },
            dao::getUnsyncedTodos, dao::getTodoById, { x, _ -> dao.upsertTodo(x.copy(needsSync = false)) }, dao::markTodoSynced)
    )
    private val byName = tables.associateBy { it.type.name }
    private val rank = tables.withIndex().associate { (index, table) -> table.type.name to index }

    suspend fun sync(startCursor: Long): SyncOutcome {
        val incoming = LinkedHashMap<String, RemoteRecord>()
        var cursor = startCursor
        do {
            val page = remote.changesAfter(cursor)
            page.records.forEach { incoming["${it.entityType}/${it.entityId}"] = it }
            cursor = page.nextCursor
        } while (page.hasMore)

        var pulled = 0
        var unreadable = 0
        incoming.values.sortedBy { rank[it.entityType] ?: Int.MAX_VALUE }.forEach { record ->
            when (mergeOrNull(record)) {
                true -> pulled++
                false -> Unit
                null -> unreadable++
            }
        }

        var pushed = 0
        var tooLarge = 0
        for (table in tables) for (record in table.outgoing()) {
            if (record.payloadJson.length > MAX_PAYLOAD_CHARS) {
                tooLarge++
                continue
            }
            val newer = remote.writeIfNewer(record)
            if (newer == null) {
                // Only if untouched meanwhile: an edit made during the upload still has to be sent.
                table.markSynced(record.entityId, record.updatedAt)
                pushed++
            } else {
                when (mergeOrNull(newer)) {
                    true -> pulled++
                    false -> Unit
                    null -> unreadable++
                }
            }
        }
        // Unreadable records are asked for again, for instance after an app update.
        return SyncOutcome(pushed, pulled, unreadable, tooLarge, if (unreadable > 0) startCursor else cursor)
    }

    private suspend fun mergeOrNull(record: RemoteRecord): Boolean? {
        val table = byName[record.entityType] ?: return null
        return try {
            table.merge(record)
        } catch (e: IllegalArgumentException) { // SerializationException included
            null
        }
    }

    companion object {
        /** The rules accept 32768 characters. */
        const val MAX_PAYLOAD_CHARS = 32_000
    }
}
