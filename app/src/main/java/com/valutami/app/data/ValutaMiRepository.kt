package com.valutami.app.data

import android.content.Context
import androidx.room.withTransaction
import com.valutami.app.data.backup.AutoBackup
import com.valutami.app.data.export.CsvImportExportManager
import com.valutami.app.data.export.CsvImportRowPreview
import com.valutami.app.data.export.JsonBackupManager
import com.valutami.app.data.local.DemoDataSeeder
import com.valutami.app.data.local.UserPreferencesRepository
import com.valutami.app.data.local.ValutaMiDao
import com.valutami.app.data.local.ValutaMiDatabase
import com.valutami.app.data.local.entities.AcademicPeriodEntity
import com.valutami.app.data.local.entities.ActivityHistoryEntity
import com.valutami.app.data.local.entities.AgendaBoardEntity
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.data.local.entities.PartialExamEntity
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.SchoolYearTier
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.local.entities.StudySessionEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.UniversityExamEntity
import com.valutami.app.data.local.entities.ValutaMiBackupPayload
import com.valutami.app.data.sync.CloudSyncWorker
import com.valutami.app.system.ExactAlarmScheduler
import com.valutami.app.system.FileShareHelper
import com.valutami.app.system.PhoneCalendarSync
import com.valutami.app.widget.ValutaMiWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.UUID

class ValutaMiRepository(
    private val context: Context,
    private val dao: ValutaMiDao,
    val prefs: UserPreferencesRepository,
    private val database: ValutaMiDatabase? = null
) {
    private var historyWrites = 0

    private suspend fun runInTransaction(block: suspend () -> Unit) {
        if (database != null) {
            database.withTransaction { block() }
        } else {
            block()
        }
    }

    fun observeCareers(): Flow<List<CareerEntity>> = dao.observeCareers()
    fun observeAgendas(careerId: String): Flow<List<AgendaBoardEntity>> = dao.observeAgendas(careerId)
    fun observePeriods(careerId: String): Flow<List<AcademicPeriodEntity>> = dao.observePeriods(careerId)
    fun observeSubjects(careerId: String): Flow<List<SubjectEntity>> = dao.observeSubjects(careerId)
    fun observeSchoolGrades(careerId: String): Flow<List<SchoolGradeEntity>> = dao.observeSchoolGrades(careerId)
    fun observeUniversityExams(careerId: String): Flow<List<UniversityExamEntity>> = dao.observeUniversityExams(careerId)
    fun observePartialExams(careerId: String): Flow<List<PartialExamEntity>> = dao.observePartialExams(careerId)
    fun observeTimetableSlots(careerId: String): Flow<List<TimetableSlotEntity>> = dao.observeTimetableSlots(careerId)
    fun observeAgendaEvents(careerId: String): Flow<List<AgendaEventEntity>> = dao.observeAgendaEvents(careerId)
    fun observeAttendanceRecords(careerId: String): Flow<List<AttendanceRecordEntity>> = dao.observeAttendanceRecords(careerId)
    fun observeStudySessions(careerId: String): Flow<List<StudySessionEntity>> = dao.observeStudySessions(careerId)
    fun observeTodos(careerId: String): Flow<List<StudentTodoEntity>> = dao.observeTodos(careerId)
    fun observeActivityHistory(careerId: String): Flow<List<ActivityHistoryEntity>> = dao.observeActivityHistory(careerId)

    suspend fun logHistory(
        careerId: String,
        category: String,
        actionTitle: String,
        details: String = "",
        entityId: String? = null
    ) {
        dao.insertActivityHistory(
            ActivityHistoryEntity(
                id = UUID.randomUUID().toString(),
                careerId = careerId,
                timestampMillis = System.currentTimeMillis(),
                category = category,
                actionTitle = actionTitle,
                details = details,
                entityId = entityId
            )
        )
        if (++historyWrites % 100 == 0) dao.pruneActivityHistory(careerId)
    }

    suspend fun clearActivityHistory(careerId: String? = null) {
        if (careerId.isNullOrBlank()) {
            dao.clearAllActivityHistory()
        } else {
            dao.clearActivityHistoryForCareer(careerId)
        }
    }

    suspend fun resetAllLocalData() {
        runCatching { ExactAlarmScheduler.cancelAll(context) }
        runInTransaction {
            wipeAllTables()
        }
        AutoBackup.cancel(context)
        AutoBackup.deleteSnapshots(context)
        prefs.clearPersonalAndAccountData()
        PhoneCalendarSync.remove(context)
        FileShareHelper.deleteExports(context, olderThanMillis = 0L)
        notifyChanged()
    }

    private suspend fun wipeAllTables() {
        dao.wipeCareers()
        dao.wipeAgendas()
        dao.wipePeriods()
        dao.wipeSubjects()
        dao.wipeSchoolGrades()
        dao.wipeUniversityExams()
        dao.wipePartialExams()
        dao.wipeTimetableSlots()
        dao.wipeAgendaEvents()
        dao.wipeAttendanceRecords()
        dao.wipeStudySessions()
        dao.wipeTodos()
        dao.clearAllActivityHistory()
    }

    private fun notifyChanged() {
        ValutaMiWidgetUpdater.enqueueRefresh(context)
        CloudSyncWorker.enqueueOneShot(context)
        PhoneCalendarSync.enqueue(context, prefs)
    }

    suspend fun saveCareer(career: CareerEntity, setActive: Boolean = false) {
        val existed = dao.getCareerById(career.id) != null
        dao.upsertCareer(career.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        if (setActive) {
            prefs.setActiveCareerId(career.id)
        }
        logHistory(
            careerId = career.id,
            category = "CARRIERA",
            actionTitle = if (existed) "Carriera aggiornata: ${career.name}" else "Nuova carriera: ${career.name}",
            details = "${career.type.labelIt} • ${career.academicYearLabel}",
            entityId = career.id
        )
        notifyChanged()
    }

    /** Saves a new career whole: closing the app half way must never leave one without subjects. */
    suspend fun createCareer(
        career: CareerEntity,
        agendas: List<AgendaBoardEntity>,
        periods: List<AcademicPeriodEntity>,
        subjects: List<SubjectEntity>
    ) {
        runInTransaction {
            dao.upsertAgendas(agendas)
            dao.upsertPeriods(periods)
            dao.upsertSubjects(subjects)
            dao.upsertCareer(career)
        }
        prefs.setActiveCareerId(career.id)
        logHistory(career.id, "CARRIERA", "Nuova carriera: ${career.name}", "${subjects.size} materie", career.id)
        notifyChanged()
    }

    suspend fun deleteCareer(careerId: String) {
        runInTransaction {
            val existing = dao.getCareerById(careerId)
            val ts = System.currentTimeMillis()
            dao.softDeleteCareer(careerId, ts)
            dao.softDeleteAgendasByCareer(careerId, ts)
            dao.softDeletePeriodsByCareer(careerId, ts)
            dao.softDeleteSubjectsByCareer(careerId, ts)
            dao.softDeleteSchoolGradesByCareer(careerId, ts)
            dao.softDeleteUniversityExamsByCareer(careerId, ts)
            dao.softDeletePartialsByCareer(careerId, ts)
            dao.softDeleteTimetableByCareer(careerId, ts)
            dao.softDeleteAgendaByCareer(careerId, ts)
            dao.softDeleteAttendanceByCareer(careerId, ts)
            dao.softDeleteStudySessionsByCareer(careerId, ts)
            dao.softDeleteTodosByCareer(careerId, ts)
            dao.clearActivityHistoryForCareer(careerId)
            val survivingCareerId = dao.getActiveCareers().firstOrNull { it.id != careerId }?.id
            if (survivingCareerId != null) {
                logHistory(
                    careerId = survivingCareerId,
                    category = "SICUREZZA",
                    actionTitle = "Carriera eliminata: ${existing?.name ?: careerId}",
                    details = "Eliminazione verificata dal proprietario",
                    entityId = careerId
                )
            }
        }
        runCatching { ExactAlarmScheduler.rescheduleAll(context, dao, prefs.preferences.first()) }
        notifyChanged()
    }

    suspend fun saveAgenda(agenda: AgendaBoardEntity) {
        val existed = dao.getAgendaById(agenda.id) != null
        dao.upsertAgenda(agenda.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        logHistory(
            careerId = agenda.careerId,
            category = "AGENDA",
            actionTitle = if (existed) "Agenda aggiornata: ${agenda.name}" else "Agenda creata: ${agenda.name}",
            details = agenda.description,
            entityId = agenda.id
        )
        notifyChanged()
    }

    suspend fun deleteAgenda(agendaId: String) {
        val existing = dao.getAgendaById(agendaId)
        dao.softDeleteAgenda(agendaId, System.currentTimeMillis())
        existing?.let {
            logHistory(
                careerId = it.careerId,
                category = "AGENDA",
                actionTitle = "Agenda eliminata: ${it.name}",
                details = it.description,
                entityId = agendaId
            )
        }
        notifyChanged()
    }

    suspend fun savePeriod(period: AcademicPeriodEntity) {
        val existed = dao.getPeriodById(period.id) != null
        dao.upsertPeriod(period.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        logHistory(
            careerId = period.careerId,
            category = "CARRIERA",
            actionTitle = if (existed) "Periodo aggiornato: ${period.name}" else "Periodo aggiunto: ${period.name}",
            details = "",
            entityId = period.id
        )
        notifyChanged()
    }

    suspend fun deletePeriod(periodId: String) {
        val existing = dao.getPeriodById(periodId)
        dao.softDeletePeriod(periodId, System.currentTimeMillis())
        existing?.let {
            logHistory(
                careerId = it.careerId,
                category = "CARRIERA",
                actionTitle = "Periodo eliminato: ${it.name}",
                details = "",
                entityId = periodId
            )
        }
        notifyChanged()
    }

    suspend fun saveSubject(subject: SubjectEntity) {
        val existed = dao.getSubjectById(subject.id) != null
        dao.upsertSubject(subject.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        logHistory(
            careerId = subject.careerId,
            category = "MATERIA",
            actionTitle = if (existed) "Materia aggiornata: ${subject.name}" else "Materia aggiunta: ${subject.name}",
            details = "Obiettivo ${subject.targetGrade}",
            entityId = subject.id
        )
        notifyChanged()
    }

    suspend fun deleteSubject(subjectId: String) {
        runInTransaction {
            val existing = dao.getSubjectById(subjectId)
            val ts = System.currentTimeMillis()
            dao.softDeleteSubject(subjectId, ts)
            dao.softDeleteSchoolGradesBySubject(subjectId, ts)
            dao.softDeleteUniversityExamsBySubject(subjectId, ts)
            dao.softDeleteTimetableBySubject(subjectId, ts)
            existing?.let {
                logHistory(
                    careerId = it.careerId,
                    category = "MATERIA",
                    actionTitle = "Materia eliminata: ${it.name}",
                    details = "Rimossi voti/esami e slot collegati",
                    entityId = subjectId
                )
            }
        }
        notifyChanged()
    }

    suspend fun saveSchoolGrade(grade: SchoolGradeEntity) {
        val existed = dao.getSchoolGradeById(grade.id) != null
        dao.upsertSchoolGrade(grade.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        val subName = dao.getSubjectById(grade.subjectId)?.name ?: "Materia"
        logHistory(
            careerId = grade.careerId,
            category = "VOTO",
            actionTitle = if (existed) "Voto modificato: $subName ${grade.displayLabel}" else "Voto aggiunto: $subName ${grade.displayLabel}",
            details = grade.topic.ifBlank { grade.category.labelIt },
            entityId = grade.id
        )
        notifyChanged()
    }

    suspend fun deleteSchoolGrade(gradeId: String) {
        val existing = dao.getSchoolGradeById(gradeId)
        dao.softDeleteSchoolGrade(gradeId, System.currentTimeMillis())
        existing?.let {
            val subName = dao.getSubjectById(it.subjectId)?.name ?: "Materia"
            logHistory(
                careerId = it.careerId,
                category = "VOTO",
                actionTitle = "Voto eliminato: $subName ${it.displayLabel}",
                details = it.topic.ifBlank { it.category.labelIt },
                entityId = gradeId
            )
        }
        notifyChanged()
    }

    suspend fun saveUniversityExam(exam: UniversityExamEntity) {
        val existed = dao.getUniversityExamById(exam.id) != null
        dao.upsertUniversityExam(exam.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        val subName = dao.getSubjectById(exam.subjectId)?.name ?: "Esame"
        val gradeText = when {
            exam.isIdoneita -> "Idoneo"
            exam.grade != null && exam.isLode -> "${exam.grade}L"
            exam.grade != null -> "${exam.grade}"
            else -> exam.status.labelIt
        }
        logHistory(
            careerId = exam.careerId,
            category = "ESAME",
            actionTitle = if (existed) "Esame modificato: $subName ($gradeText)" else "Esame registrato: $subName ($gradeText)",
            details = "${exam.cfu} CFU",
            entityId = exam.id
        )
        notifyChanged()
    }

    suspend fun deleteUniversityExam(examId: String) {
        runInTransaction {
            val existing = dao.getUniversityExamById(examId)
            val ts = System.currentTimeMillis()
            dao.softDeleteUniversityExam(examId, ts)
            dao.softDeletePartialsByExam(examId, ts)
            existing?.let {
                val subName = dao.getSubjectById(it.subjectId)?.name ?: "Esame"
                logHistory(
                    careerId = it.careerId,
                    category = "ESAME",
                    actionTitle = "Esame eliminato: $subName",
                    details = "${it.cfu} CFU",
                    entityId = examId
                )
            }
        }
        notifyChanged()
    }

    suspend fun savePartialExam(partial: PartialExamEntity) {
        val existed = dao.getPartialExamById(partial.id) != null
        dao.upsertPartialExam(partial.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        logHistory(
            careerId = partial.careerId,
            category = "ESAME",
            actionTitle = if (existed) "Parziale aggiornato: ${partial.title}" else "Parziale aggiunto: ${partial.title}",
            details = "Voto ${partial.score} • Peso ${partial.weightPercent}%",
            entityId = partial.id
        )
        notifyChanged()
    }

    suspend fun deletePartialExam(partialId: String) {
        val existing = dao.getPartialExamById(partialId)
        dao.softDeletePartialExam(partialId, System.currentTimeMillis())
        existing?.let {
            logHistory(
                careerId = it.careerId,
                category = "ESAME",
                actionTitle = "Parziale eliminato: ${it.title}",
                details = "Voto ${it.score} • Peso ${it.weightPercent}%",
                entityId = partialId
            )
        }
        notifyChanged()
    }

    suspend fun saveTimetableSlot(slot: TimetableSlotEntity) {
        val existed = dao.getTimetableSlotById(slot.id) != null
        dao.upsertTimetableSlot(slot.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        val subName = dao.getSubjectById(slot.subjectId)?.name ?: "Lezione"
        logHistory(
            careerId = slot.careerId,
            category = "ORARIO",
            actionTitle = if (existed) "Orario aggiornato: $subName" else "Lezione aggiunta: $subName",
            details = slot.weekPattern.labelIt,
            entityId = slot.id
        )
        notifyChanged()
    }

    /** Saves an imported timetable at once. Returns the lessons it replaced, so it can be undone. */
    suspend fun importTimetable(
        careerId: String,
        newSubjects: List<SubjectEntity>,
        slots: List<TimetableSlotEntity>,
        replaceExisting: Boolean
    ): List<TimetableSlotEntity> {
        val now = System.currentTimeMillis()
        var replaced = emptyList<TimetableSlotEntity>()
        runInTransaction {
            if (replaceExisting) {
                replaced = dao.getTimetableForCareer(careerId)
                dao.softDeleteTimetableByCareer(careerId, now)
            }
            newSubjects.forEach { dao.upsertSubject(it.copy(updatedAt = now, isDeleted = false, needsSync = true)) }
            dao.upsertTimetableSlots(slots.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) })
        }
        logHistory(
            careerId = careerId,
            category = "ORARIO",
            actionTitle = "Orario importato (${slots.size} lezioni)",
            details = if (replaceExisting) "Orario precedente sostituito" else "Aggiunto a quello esistente"
        )
        notifyChanged()
        return replaced
    }

    suspend fun undoTimetableImport(
        careerId: String,
        importedSubjectIds: List<String>,
        importedSlotIds: List<String>,
        replaced: List<TimetableSlotEntity>
    ) {
        val now = System.currentTimeMillis()
        runInTransaction {
            importedSlotIds.forEach { dao.softDeleteTimetableSlot(it, now) }
            importedSubjectIds.forEach { dao.softDeleteSubject(it, now) }
            dao.upsertTimetableSlots(replaced.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) })
        }
        logHistory(careerId = careerId, category = "ORARIO", actionTitle = "Importazione orario annullata")
        notifyChanged()
    }

    suspend fun deleteTimetableSlot(slotId: String) {
        val existing = dao.getTimetableSlotById(slotId)
        dao.softDeleteTimetableSlot(slotId, System.currentTimeMillis())
        existing?.let {
            val subName = dao.getSubjectById(it.subjectId)?.name ?: "Lezione"
            logHistory(
                careerId = it.careerId,
                category = "ORARIO",
                actionTitle = "Lezione eliminata: $subName",
                details = it.weekPattern.labelIt,
                entityId = slotId
            )
        }
        notifyChanged()
    }

    suspend fun saveAgendaEvent(event: AgendaEventEntity) {
        val existed = dao.getAgendaEventById(event.id) != null
        val saved = event.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true)
        dao.upsertAgendaEvent(saved)
        logHistory(
            careerId = saved.careerId,
            category = "AGENDA",
            actionTitle = when {
                !existed -> "Evento aggiunto: ${saved.title}"
                saved.isCompleted -> "Evento completato: ${saved.title}"
                else -> "Evento aggiornato: ${saved.title}"
            },
            details = saved.type.labelIt,
            entityId = saved.id
        )
        runCatching { ExactAlarmScheduler.rescheduleEvent(context, saved, prefs.preferences.first()) }
        notifyChanged()
    }

    suspend fun deleteAgendaEvent(eventId: String) {
        val existing = dao.getAgendaEventById(eventId)
        dao.softDeleteAgendaEvent(eventId, System.currentTimeMillis())
        existing?.let {
            logHistory(
                careerId = it.careerId,
                category = "AGENDA",
                actionTitle = "Evento eliminato: ${it.title}",
                details = it.type.labelIt,
                entityId = eventId
            )
        }
        runCatching { ExactAlarmScheduler.cancelEntity(context, eventId) }
        notifyChanged()
    }

    /** Adds and removes several events as one action: one history line, one undo. */
    suspend fun replaceAgendaEvents(
        careerId: String,
        remove: List<AgendaEventEntity>,
        add: List<AgendaEventEntity>,
        historyTitle: String,
        historyDetails: String = ""
    ) {
        val now = System.currentTimeMillis()
        val saved = add.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) }
        runInTransaction {
            remove.forEach { dao.softDeleteAgendaEvent(it.id, now) }
            dao.upsertAgendaEvents(saved)
        }
        logHistory(careerId, "AGENDA", historyTitle, historyDetails)
        val currentPrefs = prefs.preferences.first()
        val savedIds = saved.map { it.id }.toSet()
        remove.filter { it.id !in savedIds }.forEach { runCatching { ExactAlarmScheduler.cancelEntity(context, it.id) } }
        saved.forEach { runCatching { ExactAlarmScheduler.rescheduleEvent(context, it, currentPrefs) } }
        notifyChanged()
    }

    suspend fun saveAttendance(record: AttendanceRecordEntity) {
        val existed = dao.getAttendanceRecordById(record.id) != null
        dao.upsertAttendanceRecord(record.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        val subName = record.subjectId?.let { dao.getSubjectById(it)?.name }
        val details = listOfNotNull(subName, "${record.hoursOrSlots} ore", if (record.isJustified) "Giustificata" else null)
            .joinToString(" • ")
        logHistory(
            careerId = record.careerId,
            category = "PRESENZA",
            actionTitle = if (existed) "Presenza aggiornata: ${record.type.labelIt}" else "Registrata: ${record.type.labelIt}",
            details = details,
            entityId = record.id
        )
        notifyChanged()
    }

    suspend fun deleteAttendance(recordId: String) {
        val existing = dao.getAttendanceRecordById(recordId)
        dao.softDeleteAttendanceRecord(recordId, System.currentTimeMillis())
        existing?.let {
            logHistory(
                careerId = it.careerId,
                category = "PRESENZA",
                actionTitle = "Rimossa: ${it.type.labelIt}",
                details = "${it.hoursOrSlots} ore",
                entityId = recordId
            )
        }
        notifyChanged()
    }

    suspend fun saveStudySession(session: StudySessionEntity) {
        dao.upsertStudySession(session.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        logHistory(
            careerId = session.careerId,
            category = "STUDIO",
            actionTitle = "Sessione Focus salvata (+${session.durationMinutes} min)",
            details = session.notes.ifBlank { "Studio" },
            entityId = session.id
        )
        notifyChanged()
    }

    /** Removes study sessions, and the minutes they had added to the event they belonged to. */
    suspend fun deleteStudySessions(sessions: List<StudySessionEntity>) = changeStudySessions(sessions, removed = true)

    suspend fun restoreStudySessions(sessions: List<StudySessionEntity>) = changeStudySessions(sessions, removed = false)

    private suspend fun changeStudySessions(sessions: List<StudySessionEntity>, removed: Boolean) {
        val careerId = sessions.firstOrNull()?.careerId ?: return
        val now = System.currentTimeMillis()
        runInTransaction {
            dao.upsertStudySessions(sessions.map { it.copy(isDeleted = removed, updatedAt = now, needsSync = true) })
            sessions.filter { it.linkedEventId != null }.groupBy { it.linkedEventId!! }.forEach { (eventId, own) ->
                dao.getAgendaEventById(eventId)?.let { event ->
                    val minutes = own.sumOf { it.durationMinutes } * if (removed) -1 else 1
                    dao.upsertAgendaEvent(event.copy(actualMinutes = (event.actualMinutes + minutes).coerceAtLeast(0), updatedAt = now, needsSync = true))
                }
            }
        }
        val what = if (sessions.size == 1) "Sessione di studio" else "${sessions.size} sessioni di studio"
        logHistory(careerId, "STUDIO", "$what: ${if (removed) "eliminazione" else "eliminazione annullata"}", "${sessions.sumOf { it.durationMinutes }} min")
        notifyChanged()
    }

    suspend fun saveTodo(todo: StudentTodoEntity) {
        val existed = dao.getTodoById(todo.id) != null
        val saved = todo.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true)
        dao.upsertTodo(saved)
        logHistory(
            careerId = saved.careerId,
            category = "AGENDA",
            actionTitle = when {
                !existed -> "Impegno aggiunto: ${saved.title}"
                saved.isCompleted -> "Impegno completato: ${saved.title}"
                else -> "Impegno aggiornato: ${saved.title}"
            },
            details = "${saved.estimatedMinutes} min stimati",
            entityId = saved.id
        )
        runCatching { ExactAlarmScheduler.rescheduleTodo(context, saved, prefs.preferences.first()) }
        notifyChanged()
    }

    suspend fun deleteTodo(todoId: String) {
        val existing = dao.getTodoById(todoId)
        dao.softDeleteTodo(todoId, System.currentTimeMillis())
        existing?.let {
            logHistory(
                careerId = it.careerId,
                category = "AGENDA",
                actionTitle = "Impegno eliminato: ${it.title}",
                details = "",
                entityId = todoId
            )
        }
        runCatching { ExactAlarmScheduler.cancelEntity(context, todoId) }
        notifyChanged()
    }

    /** One estimate per test, kept out of the average and replaced by the real grade. */
    suspend fun saveEstimatedGrade(
        event: AgendaEventEntity,
        subjectId: String,
        periodId: String,
        numericValue: Double,
        displayLabel: String,
        category: GradeCategory
    ) {
        dao.upsertSchoolGrade(
            SchoolGradeEntity(
                id = estimateIdFor(event.id),
                careerId = event.careerId,
                subjectId = subjectId,
                periodId = periodId,
                numericValue = numericValue,
                displayLabel = displayLabel,
                category = category,
                countsInAverage = false,
                dateEpochDay = event.dateEpochDay,
                topic = event.title,
                notes = "Stima: non conta nella media",
                sourceEventId = event.id,
                needsSync = true
            )
        )
        logHistory(event.careerId, "VOTO", "Voto stimato: ${event.title} ($displayLabel)", "In attesa del voto vero", event.id)
        notifyChanged()
    }

    private fun estimateIdFor(eventId: String) = "stima-$eventId"

    suspend fun convertEventToSchoolGrade(
        event: AgendaEventEntity,
        subjectId: String,
        periodId: String,
        numericValue: Double,
        displayLabel: String,
        category: GradeCategory,
        weightPercent: Double,
        countsInAverage: Boolean,
        notes: String
    ) {
        runInTransaction {
            val now = System.currentTimeMillis()
            val gradeId = UUID.randomUUID().toString()
            dao.softDeleteSchoolGrade(estimateIdFor(event.id), now)
            dao.upsertSchoolGrade(
                SchoolGradeEntity(
                    id = gradeId,
                    careerId = event.careerId,
                    subjectId = subjectId,
                    periodId = periodId,
                    numericValue = numericValue,
                    displayLabel = displayLabel,
                    category = category,
                    weightPercent = weightPercent,
                    countsInAverage = countsInAverage,
                    dateEpochDay = event.dateEpochDay,
                    topic = event.title,
                    notes = notes,
                    sourceEventId = event.id,
                    updatedAt = now,
                    needsSync = true
                )
            )
            dao.upsertAgendaEvent(
                event.copy(
                    isCompleted = true,
                    convertedGradeOrExamId = gradeId,
                    updatedAt = now,
                    needsSync = true
                )
            )
            logHistory(
                careerId = event.careerId,
                category = "VOTO",
                actionTitle = "Evento convertito in voto: ${event.title} ($displayLabel)",
                details = category.labelIt,
                entityId = gradeId
            )
        }
        runCatching { ExactAlarmScheduler.cancelEntity(context, event.id) }
        notifyChanged()
    }

    suspend fun convertEventToUniversityExam(
        event: AgendaEventEntity,
        subject: SubjectEntity,
        periodId: String?,
        grade: Int?,
        isLode: Boolean,
        isIdoneita: Boolean,
        countsInAverage: Boolean,
        notes: String
    ) {
        runInTransaction {
            val now = System.currentTimeMillis()
            val examId = UUID.randomUUID().toString()
            dao.upsertUniversityExam(
                UniversityExamEntity(
                    id = examId,
                    careerId = event.careerId,
                    subjectId = subject.id,
                    periodId = periodId,
                    status = com.valutami.app.data.local.entities.ExamStatus.SUPERATO,
                    grade = if (isIdoneita) null else grade,
                    isLode = isLode,
                    isIdoneita = isIdoneita,
                    cfu = subject.cfu,
                    countsInAverage = if (isIdoneita) false else countsInAverage,
                    dateEpochDay = event.dateEpochDay,
                    notes = notes.ifBlank { event.title },
                    sourceEventId = event.id,
                    updatedAt = now,
                    needsSync = true
                )
            )
            dao.upsertAgendaEvent(
                event.copy(
                    isCompleted = true,
                    convertedGradeOrExamId = examId,
                    updatedAt = now,
                    needsSync = true
                )
            )
            val gradeText = if (isIdoneita) "Idoneo" else "${grade ?: "—"}${if (isLode) "L" else ""}"
            logHistory(
                careerId = event.careerId,
                category = "ESAME",
                actionTitle = "Esame verbalizzato: ${subject.name} ($gradeText)",
                details = event.title,
                entityId = examId
            )
        }
        runCatching { ExactAlarmScheduler.cancelEntity(context, event.id) }
        notifyChanged()
    }

    suspend fun seedDemoData(): String {
        val payload = DemoDataSeeder.buildDemoPayload()
        applyBackupPayload(payload)
        val firstCareerId = payload.careers.first().id
        prefs.setActiveCareerId(firstCareerId)
        prefs.setOnboardingCompleted(true)
        logHistory(
            careerId = firstCareerId,
            category = "BACKUP",
            actionTitle = "Dati demo caricati",
            details = "${payload.careers.size} carriere di esempio"
        )
        runCatching { ExactAlarmScheduler.rescheduleAll(context, dao, prefs.preferences.first()) }
        notifyChanged()
        return firstCareerId
    }

    suspend fun hasData(): Boolean = dao.getActiveCareers().isNotEmpty()

    /** Reminders and widgets after records arrived from another device. */
    suspend fun updatePhoneCalendar(): Result<Unit> = PhoneCalendarSync.run(context, dao, prefs)

    suspend fun onRemoteChanges() {
        val careers = dao.getActiveCareers()
        val current = prefs.preferences.first()
        if (careers.isNotEmpty() && careers.none { it.id == current.activeCareerId }) {
            prefs.setActiveCareerId(careers.first().id)
            prefs.setOnboardingCompleted(true)
        }
        runCatching { ExactAlarmScheduler.rescheduleAll(context, dao, prefs.preferences.first()) }
        ValutaMiWidgetUpdater.enqueueRefresh(context)
        PhoneCalendarSync.enqueue(context, prefs)
    }

    suspend fun buildBackupJson(): String {
        val payload = ValutaMiBackupPayload(
            schemaVersion = 5,
            careers = dao.getActiveCareers(),
            agendas = dao.getAllActiveAgendas(),
            periods = dao.getAllActivePeriods(),
            subjects = dao.getAllActiveSubjects(),
            schoolGrades = dao.getAllActiveSchoolGrades(),
            universityExams = dao.getAllActiveUniversityExams(),
            partialExams = dao.getAllActivePartialExams(),
            timetableSlots = dao.getAllActiveTimetableSlots(),
            agendaEvents = dao.getAllActiveAgendaEvents(),
            attendanceRecords = dao.getAllActiveAttendanceRecords(),
            studySessions = dao.getAllActiveStudySessions(),
            todos = dao.getAllActiveTodos(),
            activityHistory = dao.getAllActivityHistory(),
            weekAReferenceMondayEpochDay = prefs.preferences.first().weekAReferenceMondayEpochDay
        )
        return JsonBackupManager.serialize(payload)
    }

    /**
     * Adds the content of a backup; items present in both take the version of the backup. Returns
     * the previous content, to undo, or null when the app was empty.
     */
    suspend fun restoreBackup(payload: ValutaMiBackupPayload): String? {
        val previous = if (hasData()) buildBackupJson() else null
        previous?.let { json -> withContext(Dispatchers.IO) { AutoBackup.saveSnapshot(context, "prima-del-ripristino", json) } }
        applyBackupPayload(payload)
        afterRestore(payload, "Backup ripristinato", "${payload.careers.size} carriere, ${payload.schoolGrades.size + payload.universityExams.size} voti")
        return previous
    }

    /** Puts back exactly what was there before a restore. */
    suspend fun undoRestore(previousJson: String) {
        val payload = JsonBackupManager.deserialize(previousJson).getOrThrow()
        runInTransaction {
            wipeAllTables()
            applyBackupPayload(payload)
        }
        afterRestore(payload, "Ripristino annullato", "")
    }

    private suspend fun afterRestore(payload: ValutaMiBackupPayload, title: String, details: String) {
        val current = prefs.preferences.first().activeCareerId
        val active = payload.careers.firstOrNull { it.id == current } ?: payload.careers.first()
        prefs.setActiveCareerId(active.id)
        prefs.setOnboardingCompleted(true)
        payload.weekAReferenceMondayEpochDay?.let { prefs.setWeekAReferenceMonday(it) }
        logHistory(active.id, "BACKUP", title, details)
        runCatching { ExactAlarmScheduler.rescheduleAll(context, dao, prefs.preferences.first()) }
        notifyChanged()
    }

    suspend fun applyCsvImport(
        previews: List<CsvImportRowPreview>,
        career: CareerEntity,
        defaultPeriodId: String,
        existingSubjects: List<SubjectEntity>
    ): Int {
        val result = CsvImportExportManager.buildImportEntities(previews, career, defaultPeriodId, existingSubjects)
        runInTransaction {
            if (result.addedSubjects.isNotEmpty()) dao.upsertSubjects(result.addedSubjects)
            if (result.schoolGrades.isNotEmpty()) dao.upsertSchoolGrades(result.schoolGrades)
            if (result.universityExams.isNotEmpty()) dao.upsertUniversityExams(result.universityExams)
        }
        val count = result.schoolGrades.size + result.universityExams.size
        logHistory(
            careerId = career.id,
            category = "BACKUP",
            actionTitle = "Import CSV completato",
            details = "$count elementi importati"
        )
        notifyChanged()
        return count
    }

    private suspend fun applyBackupPayload(payload: ValutaMiBackupPayload) {
        val now = System.currentTimeMillis()
        runInTransaction {
            val normalizedCareers = payload.careers.map { career ->
                val normalizedTier = if (career.type == CareerType.SCUOLA_MEDIA) {
                    SchoolYearTier.SCUOLA_MEDIA
                } else {
                    career.schoolYearTier
                }
                career.copy(schoolYearTier = normalizedTier, updatedAt = now, isDeleted = false, needsSync = true)
            }
            dao.upsertCareers(normalizedCareers)
            dao.upsertAgendas(payload.agendas.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) })
            dao.upsertPeriods(payload.periods.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) })
            dao.upsertSubjects(payload.subjects.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) })
            dao.upsertSchoolGrades(payload.schoolGrades.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) })
            dao.upsertUniversityExams(payload.universityExams.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) })
            dao.upsertPartialExams(payload.partialExams.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) })
            dao.upsertTimetableSlots(payload.timetableSlots.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) })
            dao.upsertAgendaEvents(payload.agendaEvents.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) })
            dao.upsertAttendanceRecords(payload.attendanceRecords.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) })
            dao.upsertStudySessions(payload.studySessions.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) })
            dao.upsertTodos(payload.todos.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) })
            if (payload.activityHistory.isNotEmpty()) {
                dao.insertActivityHistoryList(payload.activityHistory)
            }
        }
    }
}

