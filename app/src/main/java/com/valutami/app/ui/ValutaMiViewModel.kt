package com.valutami.app.ui

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.valutami.app.data.ValutaMiRepository
import com.valutami.app.data.export.CsvImportRowPreview
import com.valutami.app.data.local.UserPreferences
import com.valutami.app.data.local.entities.AcademicPeriodEntity
import com.valutami.app.data.local.entities.AgendaBoardEntity
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.CategoryAverageMode
import com.valutami.app.data.local.entities.ExamStatus
import com.valutami.app.data.local.entities.FontPreset
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.data.local.entities.GradientPreset
import com.valutami.app.data.local.entities.PartialExamEntity
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.SchoolYearTier
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.local.entities.StudySessionEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.ThemeMode
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.UniversityExamEntity
import com.valutami.app.data.sync.CloudSyncState
import com.valutami.app.data.sync.FirebaseSyncManager
import com.valutami.app.domain.calculator.SchoolPerformanceCalculator
import com.valutami.app.ui.components.CelebrationEvent
import com.valutami.app.ui.components.CelebrationKind
import com.valutami.app.ui.theme.SubjectColorPalette
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

data class ValutaMiUiState(
    val isPrefsLoaded: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val careers: List<CareerEntity> = emptyList(),
    val activeCareer: CareerEntity? = null,
    val agendas: List<AgendaBoardEntity> = emptyList(),
    val periods: List<AcademicPeriodEntity> = emptyList(),
    val subjects: List<SubjectEntity> = emptyList(),
    val schoolGrades: List<SchoolGradeEntity> = emptyList(),
    val universityExams: List<UniversityExamEntity> = emptyList(),
    val partialExams: List<PartialExamEntity> = emptyList(),
    val timetableSlots: List<TimetableSlotEntity> = emptyList(),
    val agendaEvents: List<AgendaEventEntity> = emptyList(),
    val attendanceRecords: List<AttendanceRecordEntity> = emptyList(),
    val studySessions: List<StudySessionEntity> = emptyList(),
    val todos: List<StudentTodoEntity> = emptyList(),
    val syncState: CloudSyncState = CloudSyncState()
)

@OptIn(ExperimentalCoroutinesApi::class)
class ValutaMiViewModel(
    private val repository: ValutaMiRepository,
    val syncManager: FirebaseSyncManager
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _celebrationEvent = MutableStateFlow<CelebrationEvent?>(null)
    val celebrationEvent: StateFlow<CelebrationEvent?> = _celebrationEvent.asStateFlow()

    private val activeCareerFlow = combine(
        repository.observeCareers(),
        repository.prefs.preferences
    ) { careers, prefs ->
        val active = careers.firstOrNull { it.id == prefs.activeCareerId } ?: careers.firstOrNull()
        Triple(careers, prefs, active)
    }

    private data class CareerBundle(
        val agendas: List<AgendaBoardEntity>,
        val periods: List<AcademicPeriodEntity>,
        val subjects: List<SubjectEntity>,
        val grades: List<SchoolGradeEntity>,
        val exams: List<UniversityExamEntity>,
        val partials: List<PartialExamEntity>,
        val timetable: List<TimetableSlotEntity>,
        val events: List<AgendaEventEntity>,
        val attendance: List<AttendanceRecordEntity>,
        val studySessions: List<StudySessionEntity>,
        val todos: List<StudentTodoEntity>
    )

    private val bundleFlow = activeCareerFlow.flatMapLatest { (_, _, active) ->
        if (active == null) {
            flowOf(CareerBundle(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()))
        } else {
            val partA = combine(
                repository.observePeriods(active.id),
                repository.observeSubjects(active.id),
                repository.observeSchoolGrades(active.id),
                repository.observeUniversityExams(active.id),
                repository.observePartialExams(active.id)
            ) { p, s, g, e, pe -> arrayOf(p, s, g, e, pe) }

            val partB = combine(
                repository.observeTimetableSlots(active.id),
                repository.observeAgendaEvents(active.id),
                repository.observeAttendanceRecords(active.id),
                repository.observeStudySessions(active.id),
                repository.observeAgendas(active.id)
            ) { tt, ev, att, ss, ag -> arrayOf(tt, ev, att, ss, ag) }

            val partC = repository.observeTodos(active.id)

            combine(partA, partB, partC) { a, b, td ->
                @Suppress("UNCHECKED_CAST")
                CareerBundle(
                    agendas = b[4] as List<AgendaBoardEntity>,
                    periods = a[0] as List<AcademicPeriodEntity>,
                    subjects = a[1] as List<SubjectEntity>,
                    grades = a[2] as List<SchoolGradeEntity>,
                    exams = a[3] as List<UniversityExamEntity>,
                    partials = a[4] as List<PartialExamEntity>,
                    timetable = b[0] as List<TimetableSlotEntity>,
                    events = b[1] as List<AgendaEventEntity>,
                    attendance = b[2] as List<AttendanceRecordEntity>,
                    studySessions = b[3] as List<StudySessionEntity>,
                    todos = td
                )
            }
        }
    }

    val uiState: StateFlow<ValutaMiUiState> = combine(
        activeCareerFlow,
        bundleFlow,
        syncManager.state
    ) { (careers, prefs, active), bundle, sync ->
        ValutaMiUiState(
            isPrefsLoaded = true,
            preferences = prefs,
            careers = careers,
            activeCareer = active,
            agendas = bundle.agendas,
            periods = bundle.periods,
            subjects = bundle.subjects,
            schoolGrades = bundle.grades,
            universityExams = bundle.exams,
            partialExams = bundle.partials,
            timetableSlots = bundle.timetable,
            agendaEvents = bundle.events,
            attendanceRecords = bundle.attendance,
            studySessions = bundle.studySessions,
            todos = bundle.todos,
            syncState = sync
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ValutaMiUiState()
    )

    fun showMessage(msg: String) {
        _toastMessage.value = msg
    }

    fun consumeMessage() {
        _toastMessage.value = null
    }

    fun consumeCelebration() {
        _celebrationEvent.value = null
    }

    private fun triggerCelebration(title: String, subtitle: String, badgeText: String, kind: CelebrationKind) {
        if (!uiState.value.preferences.celebrationsEnabled) return
        _celebrationEvent.value = CelebrationEvent(
            title = title,
            subtitle = subtitle,
            badgeText = badgeText,
            kind = kind
        )
    }

    fun selectCareer(careerId: String) = viewModelScope.launch {
        repository.prefs.setActiveCareerId(careerId)
    }

    fun loadDemoData() = viewModelScope.launch {
        repository.seedDemoData()
        showMessage("Dati demo caricati! Puoi passare tra Scuola e Università dal selettore in alto.")
    }

    fun createCareerFromOnboarding(
        name: String,
        type: CareerType,
        yearLabel: String,
        periodNames: List<String>,
        subjectTemplates: List<String>
    ) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val careerId = UUID.randomUUID().toString()
        val career = CareerEntity(
            id = careerId,
            name = name.trim().ifBlank { if (type == CareerType.SCUOLA) "Scuola Superiore" else "Corso di Laurea" },
            type = type,
            academicYearLabel = yearLabel,
            isActive = true,
            targetAverage = if (type == CareerType.SCUOLA) 7.5 else 27.0,
            updatedAt = now
        )
        repository.saveCareer(career, setActive = true)
        repository.saveAgenda(
            AgendaBoardEntity(
                id = UUID.randomUUID().toString(),
                careerId = careerId,
                name = if (type == CareerType.SCUOLA) "Verifiche & Interrogazioni" else "Appelli & Esami",
                colorHex = "#3949AB",
                description = "Prove principali",
                updatedAt = now
            )
        )
        repository.saveAgenda(
            AgendaBoardEntity(
                id = UUID.randomUUID().toString(),
                careerId = careerId,
                name = "Compiti & Progetti",
                colorHex = "#00897B",
                description = "Consegne e attività",
                updatedAt = now
            )
        )

        val today = LocalDate.now()
        val baseStart = LocalDate.of(today.year - if (today.monthValue < 9) 1 else 0, 9, 15)
        var firstPeriodId: String? = null
        periodNames.forEachIndexed { idx, pName ->
            val pid = UUID.randomUUID().toString()
            if (idx == 0) firstPeriodId = pid
            val months = (9 / periodNames.size.coerceAtLeast(1)).coerceAtLeast(2)
            repository.savePeriod(
                AcademicPeriodEntity(
                    id = pid,
                    careerId = careerId,
                    name = pName,
                    startDateEpochDay = baseStart.plusMonths((idx * months).toLong()).toEpochDay(),
                    endDateEpochDay = baseStart.plusMonths(((idx + 1) * months).toLong()).toEpochDay(),
                    sortOrder = idx,
                    updatedAt = now
                )
            )
        }

        subjectTemplates.forEachIndexed { idx, sName ->
            repository.saveSubject(
                SubjectEntity(
                    id = UUID.randomUUID().toString(),
                    careerId = careerId,
                    periodId = firstPeriodId.takeIf { type == CareerType.UNIVERSITA },
                    name = sName,
                    shortCode = sName.take(3).uppercase(),
                    colorHex = SubjectColorPalette[idx % SubjectColorPalette.size],
                    targetGrade = if (type == CareerType.SCUOLA) 7.5 else 27.0,
                    cfu = 6,
                    updatedAt = now
                )
            )
        }

        repository.prefs.setOnboardingCompleted(true)
        showMessage("Carriera creata! Buono studio con ValutaMi.")
    }

    fun saveCareer(career: CareerEntity, setActive: Boolean = false) = viewModelScope.launch {
        repository.saveCareer(career, setActive)
        showMessage("Carriera salvata.")
    }

    fun deleteCareer(careerId: String) = viewModelScope.launch {
        repository.deleteCareer(careerId)
        val remaining = uiState.value.careers.filter { it.id != careerId }
        remaining.firstOrNull()?.let { repository.prefs.setActiveCareerId(it.id) }
        showMessage("Carriera eliminata.")
    }

    fun updateCareerFormulas(
        career: CareerEntity,
        plusMod: Double,
        minusMod: Double,
        halfMod: Double,
        passingGrade: Double,
        categoryMode: CategoryAverageMode,
        schoolTier: SchoolYearTier,
        lodeValue: Double,
        targetCfu: Int,
        degreeMultiplier: Double,
        degreeOffset: Double,
        thesisPts: Double,
        bonusPts: Double
    ) = viewModelScope.launch {
        repository.saveCareer(
            career.copy(
                plusModifier = plusMod,
                minusModifier = minusMod,
                halfModifier = halfMod,
                passingGrade = passingGrade,
                categoryAverageMode = categoryMode,
                schoolYearTier = schoolTier,
                lodeValue = lodeValue,
                totalTargetCfu = targetCfu,
                degreeBaseMultiplier = degreeMultiplier,
                degreeBaseOffset = degreeOffset,
                estimatedThesisPoints = thesisPts,
                estimatedBonusPoints = bonusPts
            )
        )
        showMessage("Formule di calcolo aggiornate.")
    }

    fun saveAgenda(agenda: AgendaBoardEntity) = viewModelScope.launch {
        repository.saveAgenda(agenda)
        showMessage("Agenda salvata.")
    }

    fun deleteAgenda(agendaId: String) = viewModelScope.launch {
        repository.deleteAgenda(agendaId)
        showMessage("Agenda eliminata.")
    }

    fun savePeriod(period: AcademicPeriodEntity) = viewModelScope.launch {
        repository.savePeriod(period)
    }

    fun deletePeriod(periodId: String) = viewModelScope.launch {
        repository.deletePeriod(periodId)
    }

    fun saveSubject(subject: SubjectEntity) = viewModelScope.launch {
        repository.saveSubject(subject)
        showMessage("Materia salvata.")
    }

    fun deleteSubject(subjectId: String) = viewModelScope.launch {
        repository.deleteSubject(subjectId)
        showMessage("Materia rimossa.")
    }

    private fun checkSchoolCelebration(grade: SchoolGradeEntity, isEdit: Boolean) {
        val state = uiState.value
        val career = state.activeCareer ?: return
        val subject = state.subjects.firstOrNull { it.id == grade.subjectId } ?: return
        val oldList = state.schoolGrades.filterNot { it.id == grade.id }
        val newList = oldList + grade
        val oldStats = SchoolPerformanceCalculator.computeSubjectStats(career, subject, oldList)
        val newStats = SchoolPerformanceCalculator.computeSubjectStats(career, subject, newList)

        when {
            !oldStats.isTargetReached && newStats.isTargetReached && newStats.overallAverage != null -> {
                triggerCelebration(
                    title = "Obiettivo raggiunto!",
                    subtitle = "${subject.name}: media ${String.format(Locale.ITALY, "%.2f", newStats.overallAverage)} (obiettivo ${String.format(Locale.ITALY, "%.1f", subject.targetGrade)})",
                    badgeText = grade.displayLabel,
                    kind = CelebrationKind.GOAL_REACHED
                )
            }
            !isEdit && grade.numericValue >= 9.0 -> {
                triggerCelebration(
                    title = "Risultato eccellente!",
                    subtitle = "Super voto in ${subject.name}. Continua così!",
                    badgeText = grade.displayLabel,
                    kind = CelebrationKind.HONORS
                )
            }
            !isEdit && grade.numericValue >= 8.0 -> {
                triggerCelebration(
                    title = "Ottimo voto!",
                    subtitle = "Bel passo avanti in ${subject.name}!",
                    badgeText = grade.displayLabel,
                    kind = CelebrationKind.GREAT_GRADE
                )
            }
        }
    }

    private fun checkUniCelebration(exam: UniversityExamEntity, subjectName: String, targetGrade: Double, isEdit: Boolean) {
        if (exam.status != ExamStatus.SUPERATO || exam.isIdoneita) return
        val g = exam.grade ?: return
        when {
            exam.isLode -> {
                triggerCelebration(
                    title = "30 e Lode! Spettacolare!",
                    subtitle = "Massimo risultato in $subjectName!",
                    badgeText = "30L",
                    kind = CelebrationKind.HONORS
                )
            }
            !isEdit && g >= targetGrade -> {
                triggerCelebration(
                    title = "Obiettivo superato!",
                    subtitle = "Esame di $subjectName oltre il target (${targetGrade.toInt()}/30).",
                    badgeText = "$g",
                    kind = CelebrationKind.GOAL_REACHED
                )
            }
            !isEdit && g >= 28 -> {
                triggerCelebration(
                    title = "Esame superato alla grande!",
                    subtitle = "Ottimo voto verbalizzato in $subjectName.",
                    badgeText = "$g",
                    kind = CelebrationKind.GREAT_GRADE
                )
            }
        }
    }

    fun saveSchoolGrade(grade: SchoolGradeEntity, isEdit: Boolean = false) = viewModelScope.launch {
        repository.saveSchoolGrade(grade)
        checkSchoolCelebration(grade, isEdit)
        showMessage(if (isEdit) "Voto aggiornato." else "Voto salvato.")
    }

    fun deleteSchoolGrade(gradeId: String) = viewModelScope.launch {
        repository.deleteSchoolGrade(gradeId)
        showMessage("Voto eliminato.")
    }

    fun saveUniversityExam(exam: UniversityExamEntity, isEdit: Boolean = false) = viewModelScope.launch {
        repository.saveUniversityExam(exam)
        val sub = uiState.value.subjects.firstOrNull { it.id == exam.subjectId }
        if (sub != null) {
            checkUniCelebration(exam, sub.name, sub.targetGrade, isEdit)
        }
        showMessage(if (isEdit) "Esame aggiornato." else "Esame salvato.")
    }

    fun deleteUniversityExam(examId: String) = viewModelScope.launch {
        repository.deleteUniversityExam(examId)
    }

    fun savePartialExam(partial: PartialExamEntity, isEdit: Boolean = false) = viewModelScope.launch {
        repository.savePartialExam(partial)
        showMessage(if (isEdit) "Prova parziale aggiornata." else "Prova parziale salvata.")
    }

    fun deletePartialExam(partialId: String) = viewModelScope.launch {
        repository.deletePartialExam(partialId)
        showMessage("Prova parziale eliminata.")
    }

    fun saveTimetableSlot(slot: TimetableSlotEntity, isEdit: Boolean = false) = viewModelScope.launch {
        repository.saveTimetableSlot(slot)
        showMessage(if (isEdit) "Lezione aggiornata." else "Lezione aggiunta all'orario.")
    }

    fun deleteTimetableSlot(slotId: String) = viewModelScope.launch {
        repository.deleteTimetableSlot(slotId)
        showMessage("Lezione rimossa dall'orario.")
    }

    fun saveAgendaEvent(event: AgendaEventEntity, isEdit: Boolean = false) = viewModelScope.launch {
        repository.saveAgendaEvent(event)
        showMessage(if (isEdit) "Impegno aggiornato." else "Evento salvato in agenda.")
    }

    fun toggleEventCompleted(event: AgendaEventEntity) = viewModelScope.launch {
        repository.saveAgendaEvent(event.copy(isCompleted = !event.isCompleted))
    }

    fun deleteAgendaEvent(eventId: String) = viewModelScope.launch {
        repository.deleteAgendaEvent(eventId)
        showMessage("Evento eliminato.")
    }

    fun saveTodo(todo: StudentTodoEntity, isEdit: Boolean = false) = viewModelScope.launch {
        repository.saveTodo(todo)
        showMessage(if (isEdit) "Appunto aggiornato." else "Aggiunto alle cose da fare.")
    }

    fun toggleTodoCompleted(todo: StudentTodoEntity) = viewModelScope.launch {
        repository.saveTodo(todo.copy(isCompleted = !todo.isCompleted))
    }

    fun toggleTodoPinned(todo: StudentTodoEntity) = viewModelScope.launch {
        repository.saveTodo(todo.copy(isPinned = !todo.isPinned))
    }

    fun deleteTodo(todoId: String) = viewModelScope.launch {
        repository.deleteTodo(todoId)
        showMessage("Attività rimossa.")
    }

    fun convertEventToSchoolGrade(
        event: AgendaEventEntity,
        subjectId: String,
        periodId: String,
        numericValue: Double,
        displayLabel: String,
        category: GradeCategory,
        weightPercent: Double,
        countsInAverage: Boolean,
        notes: String
    ) = viewModelScope.launch {
        repository.convertEventToSchoolGrade(
            event, subjectId, periodId, numericValue, displayLabel, category, weightPercent, countsInAverage, notes
        )
        checkSchoolCelebration(
            SchoolGradeEntity(
                id = "temp-${System.nanoTime()}",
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
                notes = notes
            ),
            isEdit = false
        )
        showMessage("Evento convertito in voto!")
    }

    fun convertEventToUniversityExam(
        event: AgendaEventEntity,
        subject: SubjectEntity,
        periodId: String?,
        grade: Int?,
        isLode: Boolean,
        isIdoneita: Boolean,
        countsInAverage: Boolean,
        notes: String
    ) = viewModelScope.launch {
        repository.convertEventToUniversityExam(
            event, subject, periodId, grade, isLode, isIdoneita, countsInAverage, notes
        )
        checkUniCelebration(
            UniversityExamEntity(
                id = "temp-${System.nanoTime()}",
                careerId = event.careerId,
                subjectId = subject.id,
                periodId = periodId,
                status = ExamStatus.SUPERATO,
                grade = grade,
                isLode = isLode,
                isIdoneita = isIdoneita,
                cfu = subject.cfu,
                countsInAverage = countsInAverage,
                dateEpochDay = event.dateEpochDay
            ),
            subjectName = subject.name,
            targetGrade = subject.targetGrade,
            isEdit = false
        )
        showMessage("Esame verbalizzato dall'agenda!")
    }

    fun saveAttendance(record: AttendanceRecordEntity) = viewModelScope.launch {
        repository.saveAttendance(record)
        showMessage("Registro presenze aggiornato.")
    }

    fun toggleAttendanceJustified(record: AttendanceRecordEntity) = viewModelScope.launch {
        repository.saveAttendance(record.copy(isJustified = !record.isJustified))
    }

    fun deleteAttendance(recordId: String) = viewModelScope.launch {
        repository.deleteAttendance(recordId)
    }

    fun saveStudySession(session: StudySessionEntity) = viewModelScope.launch {
        repository.saveStudySession(session)
        showMessage("Sessione Pomodoro salvata (+${session.durationMinutes} min)!")
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        repository.prefs.setThemeMode(mode)
    }

    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch {
        repository.prefs.setDynamicColorEnabled(enabled)
    }

    fun setGradientPreset(preset: GradientPreset) = viewModelScope.launch {
        repository.prefs.setGradientPreset(preset)
    }

    fun setFontPreset(preset: FontPreset) = viewModelScope.launch {
        repository.prefs.setFontPreset(preset)
    }

    fun setCelebrationsEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.prefs.setCelebrationsEnabled(enabled)
    }

    fun setBiometricLock(enabled: Boolean) = viewModelScope.launch {
        repository.prefs.setBiometricLockEnabled(enabled)
    }

    fun setWeekAMonday(epochDay: Long) = viewModelScope.launch {
        repository.prefs.setWeekAReferenceMonday(epochDay)
    }

    fun updateNotificationSettings(enabled: Boolean, daysCsv: String, eveningMin: Int, postPrompt: Boolean) =
        viewModelScope.launch {
            repository.prefs.updateNotificationSettings(enabled, daysCsv, eveningMin, postPrompt)
        }

    fun setPomodoroDurations(focusMin: Int, breakMin: Int) = viewModelScope.launch {
        repository.prefs.setPomodoroDurations(focusMin, breakMin)
    }

    fun importCsvRows(
        previews: List<CsvImportRowPreview>,
        career: CareerEntity,
        defaultPeriodId: String
    ) = viewModelScope.launch {
        val count = repository.applyCsvImport(previews, career, defaultPeriodId, uiState.value.subjects)
        showMessage("Importati $count elementi dal CSV.")
    }

    suspend fun buildBackupJson(): String = repository.buildBackupJson()

    fun restoreBackupJson(rawJson: String) = viewModelScope.launch {
        repository.restoreBackupJson(rawJson)
            .onSuccess { n -> showMessage("Backup ripristinato ($n carriere).") }
            .onFailure { err -> showMessage("Errore ripristino JSON: ${err.localizedMessage}") }
    }

    fun signInGoogle(activity: Activity) = viewModelScope.launch {
        syncManager.signInWithGoogle(activity)
            .onSuccess {
                showMessage("Accesso eseguito! Avvio sincronizzazione…")
                syncManager.syncNow()
            }
            .onFailure { err -> showMessage(err.localizedMessage ?: "Accesso non riuscito") }
    }

    fun signOutGoogle() {
        syncManager.signOut()
        showMessage("Disconnesso dall'account Cloud.")
    }

    fun triggerSyncNow() = viewModelScope.launch {
        val res = syncManager.syncNow()
        showMessage(res.message)
    }

    class Factory(
        private val repository: ValutaMiRepository,
        private val syncManager: FirebaseSyncManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ValutaMiViewModel(repository, syncManager) as T
        }
    }
}
