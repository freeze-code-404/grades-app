package com.valutami.app.data

import android.content.Context
import com.valutami.app.data.export.CsvImportExportManager
import com.valutami.app.data.export.CsvImportRowPreview
import com.valutami.app.data.export.JsonBackupManager
import com.valutami.app.data.local.DemoDataSeeder
import com.valutami.app.data.local.UserPreferencesRepository
import com.valutami.app.data.local.ValutaMiDao
import com.valutami.app.data.local.entities.AcademicPeriodEntity
import com.valutami.app.data.local.entities.AgendaBoardEntity
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.data.local.entities.PartialExamEntity
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.local.entities.StudySessionEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.UniversityExamEntity
import com.valutami.app.data.local.entities.ValutaMiBackupPayload
import com.valutami.app.data.sync.CloudSyncWorker
import com.valutami.app.widget.ValutaMiWidgetUpdater
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ValutaMiRepository(
    private val context: Context,
    private val dao: ValutaMiDao,
    val prefs: UserPreferencesRepository
) {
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

    private fun notifyChanged() {
        ValutaMiWidgetUpdater.enqueueRefresh(context)
        CloudSyncWorker.enqueueOneShot(context)
    }

    suspend fun saveCareer(career: CareerEntity, setActive: Boolean = false) {
        dao.upsertCareer(career.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        if (setActive) {
            prefs.setActiveCareerId(career.id)
        }
        notifyChanged()
    }

    suspend fun deleteCareer(careerId: String) {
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
        notifyChanged()
    }

    suspend fun saveAgenda(agenda: AgendaBoardEntity) {
        dao.upsertAgenda(agenda.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        notifyChanged()
    }

    suspend fun deleteAgenda(agendaId: String) {
        dao.softDeleteAgenda(agendaId, System.currentTimeMillis())
        notifyChanged()
    }

    suspend fun savePeriod(period: AcademicPeriodEntity) {
        dao.upsertPeriod(period.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        notifyChanged()
    }

    suspend fun deletePeriod(periodId: String) {
        dao.softDeletePeriod(periodId, System.currentTimeMillis())
        notifyChanged()
    }

    suspend fun saveSubject(subject: SubjectEntity) {
        dao.upsertSubject(subject.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        notifyChanged()
    }

    suspend fun deleteSubject(subjectId: String) {
        val ts = System.currentTimeMillis()
        dao.softDeleteSubject(subjectId, ts)
        dao.softDeleteSchoolGradesBySubject(subjectId, ts)
        dao.softDeleteUniversityExamsBySubject(subjectId, ts)
        dao.softDeleteTimetableBySubject(subjectId, ts)
        notifyChanged()
    }

    suspend fun saveSchoolGrade(grade: SchoolGradeEntity) {
        dao.upsertSchoolGrade(grade.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        notifyChanged()
    }

    suspend fun deleteSchoolGrade(gradeId: String) {
        dao.softDeleteSchoolGrade(gradeId, System.currentTimeMillis())
        notifyChanged()
    }

    suspend fun saveUniversityExam(exam: UniversityExamEntity) {
        dao.upsertUniversityExam(exam.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        notifyChanged()
    }

    suspend fun deleteUniversityExam(examId: String) {
        val ts = System.currentTimeMillis()
        dao.softDeleteUniversityExam(examId, ts)
        dao.softDeletePartialsByExam(examId, ts)
        notifyChanged()
    }

    suspend fun savePartialExam(partial: PartialExamEntity) {
        dao.upsertPartialExam(partial.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        notifyChanged()
    }

    suspend fun deletePartialExam(partialId: String) {
        dao.softDeletePartialExam(partialId, System.currentTimeMillis())
        notifyChanged()
    }

    suspend fun saveTimetableSlot(slot: TimetableSlotEntity) {
        dao.upsertTimetableSlot(slot.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        notifyChanged()
    }

    suspend fun deleteTimetableSlot(slotId: String) {
        dao.softDeleteTimetableSlot(slotId, System.currentTimeMillis())
        notifyChanged()
    }

    suspend fun saveAgendaEvent(event: AgendaEventEntity) {
        dao.upsertAgendaEvent(event.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        notifyChanged()
    }

    suspend fun deleteAgendaEvent(eventId: String) {
        dao.softDeleteAgendaEvent(eventId, System.currentTimeMillis())
        notifyChanged()
    }

    suspend fun saveAttendance(record: AttendanceRecordEntity) {
        dao.upsertAttendanceRecord(record.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        notifyChanged()
    }

    suspend fun deleteAttendance(recordId: String) {
        dao.softDeleteAttendanceRecord(recordId, System.currentTimeMillis())
        notifyChanged()
    }

    suspend fun saveStudySession(session: StudySessionEntity) {
        dao.upsertStudySession(session.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        notifyChanged()
    }

    suspend fun saveTodo(todo: StudentTodoEntity) {
        dao.upsertTodo(todo.copy(updatedAt = System.currentTimeMillis(), isDeleted = false, needsSync = true))
        notifyChanged()
    }

    suspend fun deleteTodo(todoId: String) {
        dao.softDeleteTodo(todoId, System.currentTimeMillis())
        notifyChanged()
    }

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
        val now = System.currentTimeMillis()
        val gradeId = UUID.randomUUID().toString()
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
        notifyChanged()
    }

    suspend fun seedDemoData(): String {
        val payload = DemoDataSeeder.buildDemoPayload()
        applyBackupPayload(payload)
        val firstCareerId = payload.careers.first().id
        prefs.setActiveCareerId(firstCareerId)
        prefs.setOnboardingCompleted(true)
        notifyChanged()
        return firstCareerId
    }

    suspend fun buildBackupJson(): String {
        val payload = ValutaMiBackupPayload(
            schemaVersion = 3,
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
            todos = dao.getAllActiveTodos()
        )
        return JsonBackupManager.serialize(payload)
    }

    suspend fun restoreBackupJson(rawJson: String): Result<Int> {
        val parsed = JsonBackupManager.deserialize(rawJson)
        return parsed.map { payload ->
            applyBackupPayload(payload)
            payload.careers.firstOrNull()?.let {
                prefs.setActiveCareerId(it.id)
                prefs.setOnboardingCompleted(true)
            }
            notifyChanged()
            payload.careers.size
        }
    }

    suspend fun applyCsvImport(
        previews: List<CsvImportRowPreview>,
        career: CareerEntity,
        defaultPeriodId: String,
        existingSubjects: List<SubjectEntity>
    ): Int {
        val result = CsvImportExportManager.buildImportEntities(previews, career, defaultPeriodId, existingSubjects)
        if (result.addedSubjects.isNotEmpty()) dao.upsertSubjects(result.addedSubjects)
        if (result.schoolGrades.isNotEmpty()) dao.upsertSchoolGrades(result.schoolGrades)
        if (result.universityExams.isNotEmpty()) dao.upsertUniversityExams(result.universityExams)
        notifyChanged()
        return result.schoolGrades.size + result.universityExams.size
    }

    private suspend fun applyBackupPayload(payload: ValutaMiBackupPayload) {
        val now = System.currentTimeMillis()
        dao.upsertCareers(payload.careers.map { it.copy(updatedAt = now, isDeleted = false, needsSync = true) })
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
    }
}
