package com.valutami.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.valutami.app.data.local.entities.AcademicPeriodEntity
import com.valutami.app.data.local.entities.ActivityHistoryEntity
import com.valutami.app.data.local.entities.AgendaBoardEntity
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.PartialExamEntity
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.local.entities.StudySessionEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.UniversityExamEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ValutaMiDao {
    // --- Reactive UI flows ---
    @Query("SELECT * FROM careers WHERE isDeleted = 0 ORDER BY isActive DESC, updatedAt DESC")
    fun observeCareers(): Flow<List<CareerEntity>>

    @Query("SELECT * FROM agendas WHERE careerId = :careerId AND isDeleted = 0 ORDER BY name ASC")
    fun observeAgendas(careerId: String): Flow<List<AgendaBoardEntity>>

    @Query("SELECT * FROM academic_periods WHERE careerId = :careerId AND isDeleted = 0 ORDER BY sortOrder ASC, startDateEpochDay ASC")
    fun observePeriods(careerId: String): Flow<List<AcademicPeriodEntity>>

    @Query("SELECT * FROM subjects WHERE careerId = :careerId AND isDeleted = 0 ORDER BY name ASC")
    fun observeSubjects(careerId: String): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM school_grades WHERE careerId = :careerId AND isDeleted = 0 ORDER BY dateEpochDay DESC, updatedAt DESC")
    fun observeSchoolGrades(careerId: String): Flow<List<SchoolGradeEntity>>

    @Query("SELECT * FROM university_exams WHERE careerId = :careerId AND isDeleted = 0 ORDER BY dateEpochDay DESC, updatedAt DESC")
    fun observeUniversityExams(careerId: String): Flow<List<UniversityExamEntity>>

    @Query("SELECT * FROM partial_exams WHERE careerId = :careerId AND isDeleted = 0 ORDER BY dateEpochDay ASC")
    fun observePartialExams(careerId: String): Flow<List<PartialExamEntity>>

    @Query("SELECT * FROM timetable_slots WHERE careerId = :careerId AND isDeleted = 0 ORDER BY dayOfWeek ASC, startMinuteOfDay ASC")
    fun observeTimetableSlots(careerId: String): Flow<List<TimetableSlotEntity>>

    @Query("SELECT * FROM agenda_events WHERE careerId = :careerId AND isDeleted = 0 ORDER BY dateEpochDay ASC, startMinuteOfDay ASC")
    fun observeAgendaEvents(careerId: String): Flow<List<AgendaEventEntity>>

    @Query("SELECT * FROM attendance_records WHERE careerId = :careerId AND isDeleted = 0 ORDER BY dateEpochDay DESC, updatedAt DESC")
    fun observeAttendanceRecords(careerId: String): Flow<List<AttendanceRecordEntity>>

    @Query("SELECT * FROM study_sessions WHERE careerId = :careerId AND isDeleted = 0 ORDER BY dateEpochDay DESC, updatedAt DESC")
    fun observeStudySessions(careerId: String): Flow<List<StudySessionEntity>>

    // --- Single-shot lookups (backup, widget, notifications, sync) ---
    @Query("SELECT * FROM careers WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    suspend fun getActiveCareers(): List<CareerEntity>

    @Query("SELECT * FROM academic_periods WHERE isDeleted = 0")
    suspend fun getAllActivePeriods(): List<AcademicPeriodEntity>

    @Query("SELECT * FROM subjects WHERE isDeleted = 0")
    suspend fun getAllActiveSubjects(): List<SubjectEntity>

    @Query("SELECT * FROM subjects WHERE careerId = :careerId AND isDeleted = 0")
    suspend fun getSubjectsForCareer(careerId: String): List<SubjectEntity>

    @Query("SELECT * FROM school_grades WHERE isDeleted = 0")
    suspend fun getAllActiveSchoolGrades(): List<SchoolGradeEntity>

    @Query("SELECT * FROM school_grades WHERE careerId = :careerId AND isDeleted = 0")
    suspend fun getSchoolGradesForCareer(careerId: String): List<SchoolGradeEntity>

    @Query("SELECT * FROM university_exams WHERE isDeleted = 0")
    suspend fun getAllActiveUniversityExams(): List<UniversityExamEntity>

    @Query("SELECT * FROM university_exams WHERE careerId = :careerId AND isDeleted = 0")
    suspend fun getUniversityExamsForCareer(careerId: String): List<UniversityExamEntity>

    @Query("SELECT * FROM partial_exams WHERE isDeleted = 0")
    suspend fun getAllActivePartialExams(): List<PartialExamEntity>

    @Query("SELECT * FROM timetable_slots WHERE isDeleted = 0")
    suspend fun getAllActiveTimetableSlots(): List<TimetableSlotEntity>

    @Query("SELECT * FROM timetable_slots WHERE careerId = :careerId AND isDeleted = 0 ORDER BY dayOfWeek ASC, startMinuteOfDay ASC")
    suspend fun getTimetableForCareer(careerId: String): List<TimetableSlotEntity>

    @Query("SELECT * FROM agenda_events WHERE isDeleted = 0")
    suspend fun getAllActiveAgendaEvents(): List<AgendaEventEntity>

    @Query("SELECT * FROM agenda_events WHERE careerId = :careerId AND isDeleted = 0 ORDER BY dateEpochDay ASC, startMinuteOfDay ASC")
    suspend fun getAgendaEventsForCareer(careerId: String): List<AgendaEventEntity>

    @Query("SELECT * FROM attendance_records WHERE isDeleted = 0")
    suspend fun getAllActiveAttendanceRecords(): List<AttendanceRecordEntity>

    @Query("SELECT * FROM study_sessions WHERE isDeleted = 0")
    suspend fun getAllActiveStudySessions(): List<StudySessionEntity>

    @Query("SELECT * FROM careers WHERE id = :id LIMIT 1")
    suspend fun getCareerById(id: String): CareerEntity?

    @Query("SELECT * FROM academic_periods WHERE id = :id LIMIT 1")
    suspend fun getPeriodById(id: String): AcademicPeriodEntity?

    @Query("SELECT * FROM subjects WHERE id = :id LIMIT 1")
    suspend fun getSubjectById(id: String): SubjectEntity?

    @Query("SELECT * FROM school_grades WHERE id = :id LIMIT 1")
    suspend fun getSchoolGradeById(id: String): SchoolGradeEntity?

    @Query("SELECT * FROM university_exams WHERE id = :id LIMIT 1")
    suspend fun getUniversityExamById(id: String): UniversityExamEntity?

    @Query("SELECT * FROM partial_exams WHERE id = :id LIMIT 1")
    suspend fun getPartialExamById(id: String): PartialExamEntity?

    @Query("SELECT * FROM timetable_slots WHERE id = :id LIMIT 1")
    suspend fun getTimetableSlotById(id: String): TimetableSlotEntity?

    @Query("SELECT * FROM agenda_events WHERE id = :id LIMIT 1")
    suspend fun getAgendaEventById(id: String): AgendaEventEntity?

    @Query("SELECT * FROM attendance_records WHERE id = :id LIMIT 1")
    suspend fun getAttendanceRecordById(id: String): AttendanceRecordEntity?

    @Query("SELECT * FROM study_sessions WHERE id = :id LIMIT 1")
    suspend fun getStudySessionById(id: String): StudySessionEntity?

    // --- Pending Sync Queries ---
    @Query("SELECT * FROM careers WHERE needsSync = 1")
    suspend fun getUnsyncedCareers(): List<CareerEntity>

    @Query("SELECT * FROM academic_periods WHERE needsSync = 1")
    suspend fun getUnsyncedPeriods(): List<AcademicPeriodEntity>

    @Query("SELECT * FROM subjects WHERE needsSync = 1")
    suspend fun getUnsyncedSubjects(): List<SubjectEntity>

    @Query("SELECT * FROM school_grades WHERE needsSync = 1")
    suspend fun getUnsyncedSchoolGrades(): List<SchoolGradeEntity>

    @Query("SELECT * FROM university_exams WHERE needsSync = 1")
    suspend fun getUnsyncedUniversityExams(): List<UniversityExamEntity>

    @Query("SELECT * FROM partial_exams WHERE needsSync = 1")
    suspend fun getUnsyncedPartialExams(): List<PartialExamEntity>

    @Query("SELECT * FROM timetable_slots WHERE needsSync = 1")
    suspend fun getUnsyncedTimetableSlots(): List<TimetableSlotEntity>

    @Query("SELECT * FROM agenda_events WHERE needsSync = 1")
    suspend fun getUnsyncedAgendaEvents(): List<AgendaEventEntity>

    @Query("SELECT * FROM attendance_records WHERE needsSync = 1")
    suspend fun getUnsyncedAttendanceRecords(): List<AttendanceRecordEntity>

    @Query("SELECT * FROM study_sessions WHERE needsSync = 1")
    suspend fun getUnsyncedStudySessions(): List<StudySessionEntity>

    // --- Upserts ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCareer(item: CareerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCareers(items: List<CareerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeriod(item: AcademicPeriodEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeriods(items: List<AcademicPeriodEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubject(item: SubjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubjects(items: List<SubjectEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchoolGrade(item: SchoolGradeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchoolGrades(items: List<SchoolGradeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUniversityExam(item: UniversityExamEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUniversityExams(items: List<UniversityExamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPartialExam(item: PartialExamEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPartialExams(items: List<PartialExamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimetableSlot(item: TimetableSlotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimetableSlots(items: List<TimetableSlotEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgendaEvent(item: AgendaEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgendaEvents(items: List<AgendaEventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendanceRecord(item: AttendanceRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendanceRecords(items: List<AttendanceRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudySession(item: StudySessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudySessions(items: List<StudySessionEntity>)

    // --- Soft deletes (Tombstones for sync safety) ---
    @Query("UPDATE careers SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE id = :id")
    suspend fun softDeleteCareer(id: String, ts: Long)

    @Query("UPDATE academic_periods SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE id = :id")
    suspend fun softDeletePeriod(id: String, ts: Long)

    @Query("UPDATE subjects SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE id = :id")
    suspend fun softDeleteSubject(id: String, ts: Long)

    @Query("UPDATE school_grades SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE id = :id")
    suspend fun softDeleteSchoolGrade(id: String, ts: Long)

    @Query("UPDATE university_exams SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE id = :id")
    suspend fun softDeleteUniversityExam(id: String, ts: Long)

    @Query("UPDATE partial_exams SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE id = :id")
    suspend fun softDeletePartialExam(id: String, ts: Long)

    @Query("UPDATE timetable_slots SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE id = :id")
    suspend fun softDeleteTimetableSlot(id: String, ts: Long)

    @Query("UPDATE agenda_events SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE id = :id")
    suspend fun softDeleteAgendaEvent(id: String, ts: Long)

    @Query("UPDATE attendance_records SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE id = :id")
    suspend fun softDeleteAttendanceRecord(id: String, ts: Long)

    @Query("UPDATE study_sessions SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE id = :id")
    suspend fun softDeleteStudySession(id: String, ts: Long)

    @Query("UPDATE academic_periods SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE careerId = :careerId")
    suspend fun softDeletePeriodsByCareer(careerId: String, ts: Long)

    @Query("UPDATE subjects SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE careerId = :careerId")
    suspend fun softDeleteSubjectsByCareer(careerId: String, ts: Long)

    @Query("UPDATE school_grades SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE careerId = :careerId OR subjectId = :subjectId")
    suspend fun softDeleteSchoolGradesByCareerOrSubject(careerId: String, subjectId: String, ts: Long)

    @Query("UPDATE school_grades SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE subjectId = :subjectId")
    suspend fun softDeleteSchoolGradesBySubject(subjectId: String, ts: Long)

    @Query("UPDATE university_exams SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE subjectId = :subjectId")
    suspend fun softDeleteUniversityExamsBySubject(subjectId: String, ts: Long)

    @Query("UPDATE partial_exams SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE examId = :examId")
    suspend fun softDeletePartialsByExam(examId: String, ts: Long)

    @Query("UPDATE timetable_slots SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE subjectId = :subjectId")
    suspend fun softDeleteTimetableBySubject(subjectId: String, ts: Long)

    @Query("UPDATE school_grades SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE careerId = :careerId")
    suspend fun softDeleteSchoolGradesByCareer(careerId: String, ts: Long)

    @Query("UPDATE university_exams SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE careerId = :careerId")
    suspend fun softDeleteUniversityExamsByCareer(careerId: String, ts: Long)

    @Query("UPDATE partial_exams SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE careerId = :careerId")
    suspend fun softDeletePartialsByCareer(careerId: String, ts: Long)

    @Query("UPDATE timetable_slots SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE careerId = :careerId")
    suspend fun softDeleteTimetableByCareer(careerId: String, ts: Long)

    @Query("UPDATE agenda_events SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE careerId = :careerId")
    suspend fun softDeleteAgendaByCareer(careerId: String, ts: Long)

    @Query("UPDATE attendance_records SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE careerId = :careerId")
    suspend fun softDeleteAttendanceByCareer(careerId: String, ts: Long)

    @Query("UPDATE study_sessions SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE careerId = :careerId")
    suspend fun softDeleteStudySessionsByCareer(careerId: String, ts: Long)

    // --- Mark synced ---
    @Query("UPDATE careers SET needsSync = 0 WHERE id = :id AND updatedAt = :updatedAt") suspend fun markCareerSynced(id: String, updatedAt: Long)
    @Query("UPDATE academic_periods SET needsSync = 0 WHERE id = :id AND updatedAt = :updatedAt") suspend fun markPeriodSynced(id: String, updatedAt: Long)
    @Query("UPDATE subjects SET needsSync = 0 WHERE id = :id AND updatedAt = :updatedAt") suspend fun markSubjectSynced(id: String, updatedAt: Long)
    @Query("UPDATE school_grades SET needsSync = 0 WHERE id = :id AND updatedAt = :updatedAt") suspend fun markSchoolGradeSynced(id: String, updatedAt: Long)
    @Query("UPDATE university_exams SET needsSync = 0 WHERE id = :id AND updatedAt = :updatedAt") suspend fun markUniversityExamSynced(id: String, updatedAt: Long)
    @Query("UPDATE partial_exams SET needsSync = 0 WHERE id = :id AND updatedAt = :updatedAt") suspend fun markPartialExamSynced(id: String, updatedAt: Long)
    @Query("UPDATE timetable_slots SET needsSync = 0 WHERE id = :id AND updatedAt = :updatedAt") suspend fun markTimetableSlotSynced(id: String, updatedAt: Long)
    @Query("UPDATE agenda_events SET needsSync = 0 WHERE id = :id AND updatedAt = :updatedAt") suspend fun markAgendaEventSynced(id: String, updatedAt: Long)
    @Query("UPDATE attendance_records SET needsSync = 0 WHERE id = :id AND updatedAt = :updatedAt") suspend fun markAttendanceSynced(id: String, updatedAt: Long)
    @Query("UPDATE study_sessions SET needsSync = 0 WHERE id = :id AND updatedAt = :updatedAt") suspend fun markStudySessionSynced(id: String, updatedAt: Long)

    // --- Agenda Boards CRUD & sync ---
    @Query("SELECT * FROM agendas WHERE isDeleted = 0")
    suspend fun getAllActiveAgendas(): List<AgendaBoardEntity>

    @Query("SELECT * FROM agendas WHERE id = :id LIMIT 1")
    suspend fun getAgendaById(id: String): AgendaBoardEntity?

    @Query("SELECT * FROM agendas WHERE needsSync = 1")
    suspend fun getUnsyncedAgendas(): List<AgendaBoardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgenda(item: AgendaBoardEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgendas(items: List<AgendaBoardEntity>)

    @Query("UPDATE agendas SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE id = :id")
    suspend fun softDeleteAgenda(id: String, ts: Long)

    @Query("UPDATE agendas SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE careerId = :careerId")
    suspend fun softDeleteAgendasByCareer(careerId: String, ts: Long)

    @Query("UPDATE agendas SET needsSync = 0 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markAgendaSynced(id: String, updatedAt: Long)

    // --- Student Todos & Quick Notes CRUD & sync ---
    @Query("SELECT * FROM student_todos WHERE careerId = :careerId AND isDeleted = 0 ORDER BY isCompleted ASC, isPinned DESC, priority DESC, updatedAt DESC")
    fun observeTodos(careerId: String): Flow<List<StudentTodoEntity>>

    @Query("SELECT * FROM student_todos WHERE isDeleted = 0")
    suspend fun getAllActiveTodos(): List<StudentTodoEntity>

    @Query("SELECT * FROM student_todos WHERE id = :id LIMIT 1")
    suspend fun getTodoById(id: String): StudentTodoEntity?

    @Query("SELECT * FROM student_todos WHERE needsSync = 1")
    suspend fun getUnsyncedTodos(): List<StudentTodoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTodo(item: StudentTodoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTodos(items: List<StudentTodoEntity>)

    @Query("UPDATE student_todos SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE id = :id")
    suspend fun softDeleteTodo(id: String, ts: Long)

    @Query("UPDATE student_todos SET isDeleted = 1, needsSync = 1, updatedAt = :ts WHERE careerId = :careerId")
    suspend fun softDeleteTodosByCareer(careerId: String, ts: Long)

    @Query("UPDATE student_todos SET needsSync = 0 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markTodoSynced(id: String, updatedAt: Long)

    // --- Activity History (Cronologia) ---
    @Query("SELECT * FROM activity_history WHERE careerId = :careerId ORDER BY timestampMillis DESC LIMIT 500")
    fun observeActivityHistory(careerId: String): Flow<List<ActivityHistoryEntity>>

    @Query("SELECT * FROM activity_history ORDER BY timestampMillis DESC")
    suspend fun getAllActivityHistory(): List<ActivityHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityHistory(item: ActivityHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityHistoryList(items: List<ActivityHistoryEntity>)

    /** The app shows the latest 500 entries: older ones would only grow the database and every backup. */
    @Query("DELETE FROM activity_history WHERE careerId = :careerId AND id NOT IN (SELECT id FROM activity_history WHERE careerId = :careerId ORDER BY timestampMillis DESC LIMIT 1000)")
    suspend fun pruneActivityHistory(careerId: String)

    @Query("DELETE FROM activity_history WHERE careerId = :careerId")
    suspend fun clearActivityHistoryForCareer(careerId: String)

    @Query("DELETE FROM activity_history")
    suspend fun clearAllActivityHistory()

    // --- Full Local Reset (protected by owner verification) ---
    @Query("DELETE FROM careers") suspend fun wipeCareers()
    @Query("DELETE FROM agendas") suspend fun wipeAgendas()
    @Query("DELETE FROM academic_periods") suspend fun wipePeriods()
    @Query("DELETE FROM subjects") suspend fun wipeSubjects()
    @Query("DELETE FROM school_grades") suspend fun wipeSchoolGrades()
    @Query("DELETE FROM university_exams") suspend fun wipeUniversityExams()
    @Query("DELETE FROM partial_exams") suspend fun wipePartialExams()
    @Query("DELETE FROM timetable_slots") suspend fun wipeTimetableSlots()
    @Query("DELETE FROM agenda_events") suspend fun wipeAgendaEvents()
    @Query("DELETE FROM attendance_records") suspend fun wipeAttendanceRecords()
    @Query("DELETE FROM study_sessions") suspend fun wipeStudySessions()
    @Query("DELETE FROM student_todos") suspend fun wipeTodos()

    // --- New cloud account: everything has to be sent again ---
    @Query("UPDATE careers SET needsSync = 1") suspend fun requeueCareers()
    @Query("UPDATE agendas SET needsSync = 1") suspend fun requeueAgendas()
    @Query("UPDATE academic_periods SET needsSync = 1") suspend fun requeueAcademicPeriods()
    @Query("UPDATE subjects SET needsSync = 1") suspend fun requeueSubjects()
    @Query("UPDATE school_grades SET needsSync = 1") suspend fun requeueSchoolGrades()
    @Query("UPDATE university_exams SET needsSync = 1") suspend fun requeueUniversityExams()
    @Query("UPDATE partial_exams SET needsSync = 1") suspend fun requeuePartialExams()
    @Query("UPDATE timetable_slots SET needsSync = 1") suspend fun requeueTimetableSlots()
    @Query("UPDATE agenda_events SET needsSync = 1") suspend fun requeueAgendaEvents()
    @Query("UPDATE attendance_records SET needsSync = 1") suspend fun requeueAttendanceRecords()
    @Query("UPDATE study_sessions SET needsSync = 1") suspend fun requeueStudySessions()
    @Query("UPDATE student_todos SET needsSync = 1") suspend fun requeueStudentTodos()

    @Transaction
    suspend fun requeueEverything() {
        requeueCareers()
        requeueAgendas()
        requeueAcademicPeriods()
        requeueSubjects()
        requeueSchoolGrades()
        requeueUniversityExams()
        requeuePartialExams()
        requeueTimetableSlots()
        requeueAgendaEvents()
        requeueAttendanceRecords()
        requeueStudySessions()
        requeueStudentTodos()
    }
}
