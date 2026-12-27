package com.valutami.app.ui

import com.valutami.app.domain.timetable.SubjectColors
import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.valutami.app.ui.components.StudyPlanChoice
import com.valutami.app.data.ValutaMiRepository
import com.valutami.app.system.PhoneCalendarSync
import com.valutami.app.data.export.CsvImportRowPreview
import com.valutami.app.data.local.UserPreferences
import com.valutami.app.data.local.entities.AcademicPeriodEntity
import com.valutami.app.data.local.entities.ActivityHistoryEntity
import com.valutami.app.data.local.entities.AgendaBoardEntity
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.AppIconVariant
import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.CategoryAverageMode
import com.valutami.app.data.local.entities.DesignStyle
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
import com.valutami.app.data.local.entities.TimerRingtonePreset
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.UniversityExamEntity
import com.valutami.app.data.backup.AutoBackup
import com.valutami.app.data.local.AutoBackupState
import com.valutami.app.data.local.entities.ValutaMiBackupPayload
import com.valutami.app.data.sync.CloudSyncState
import com.valutami.app.data.sync.FirebaseSyncManager
import com.valutami.app.domain.calculator.SchoolPerformanceCalculator
import com.valutami.app.domain.calculator.StudyAnalyticsCalculator
import com.valutami.app.domain.geofence.DndFilterValues
import com.valutami.app.domain.geofence.GeofenceStatusKind
import com.valutami.app.domain.geofence.SchoolGeofencePolicy
import com.valutami.app.domain.planner.SpreadItem
import com.valutami.app.domain.planner.StudyCalendar
import com.valutami.app.domain.planner.StudyPlanGenerator
import com.valutami.app.domain.planner.StudyPlanIds
import com.valutami.app.domain.planner.StudyPlanStep
import com.valutami.app.system.AppIconSwitcher
import com.valutami.app.system.ExactAlarmScheduler
import com.valutami.app.system.FocusTimerService
import com.valutami.app.system.FocusTimerStateHolder
import com.valutami.app.system.HapticStyle
import com.valutami.app.system.SchoolGeofenceCheckResult
import com.valutami.app.system.SchoolGeofenceManager
import com.valutami.app.system.SchoolGeofenceScheduler
import com.valutami.app.system.SmartNotificationScheduler
import com.valutami.app.ui.components.CelebrationEvent
import com.valutami.app.ui.components.CelebrationKind
import com.valutami.app.ui.theme.SubjectColorPalette
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import com.valutami.app.domain.timetable.TimetableLogic
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import java.util.UUID

enum class ReplanMode { SPREAD, NO_DATE, MARK_DONE }

data class LiveFocusState(
    val isActive: Boolean = false,
    val isRunning: Boolean = false,
    val isBreakPhase: Boolean = false,
    val isFullScreen: Boolean = false,
    val title: String = "Sessione di studio",
    val subjectId: String? = null,
    val linkedTodoId: String? = null,
    val linkedEventId: String? = null,
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val elapsedSeconds: Int = 0
)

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
    val activityHistory: List<ActivityHistoryEntity> = emptyList(),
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

    val focusState: StateFlow<LiveFocusState> = FocusTimerStateHolder.state

    private val _lastGeofenceStatus = MutableStateFlow<SchoolGeofenceCheckResult?>(null)
    val lastGeofenceStatus: StateFlow<SchoolGeofenceCheckResult?> = _lastGeofenceStatus.asStateFlow()

    private val _isCapturingLocation = MutableStateFlow(false)
    val isCapturingLocation: StateFlow<Boolean> = _isCapturingLocation.asStateFlow()

    init {
        viewModelScope.launch {
            FocusTimerStateHolder.completionEvents.collect { event ->
                when {
                    event.isManualComplete && !event.isBreakPhase -> {
                        showMessage(
                            if (event.minutesRecorded > 0) "Sessione Focus registrata (+${event.minutesRecorded} min)!"
                            else "Meno di un minuto: sessione non registrata."
                        )
                    }
                    event.isBreakPhase -> {
                        showMessage("Pausa terminata! Pronto per il prossimo blocco.")
                    }
                    else -> {
                        triggerCelebration(
                            title = "Sessione Focus completata!",
                            subtitle = "Hai completato ${event.title}. Ora goditi una pausa!",
                            badgeText = "+${event.minutesRecorded.coerceAtLeast(1)}m",
                            kind = CelebrationKind.GOAL_REACHED
                        )
                    }
                }
            }
        }
    }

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
        val todos: List<StudentTodoEntity>,
        val activityHistory: List<ActivityHistoryEntity>
    )

    private val bundleFlow = activeCareerFlow.flatMapLatest { (_, _, active) ->
        if (active == null) {
            flowOf(CareerBundle(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()))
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

            val partC = combine(
                repository.observeTodos(active.id),
                repository.observeActivityHistory(active.id)
            ) { td, hist -> td to hist }

            combine(partA, partB, partC) { a, b, (td, hist) ->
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
                    todos = td,
                    activityHistory = hist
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
            activityHistory = bundle.activityHistory,
            syncState = sync
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ValutaMiUiState()
    )

    /** Undo for the message on screen, or null when it has none. */
    var pendingUndo: (() -> Unit)? = null
        private set

    fun showMessage(msg: String, undo: (() -> Unit)? = null) {
        pendingUndo = undo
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
        subjectTemplates: List<String>,
        tier: SchoolYearTier = SchoolYearTier.BIENNIO,
        target: Double = if (type.isSchool1To10) 7.5 else 27.0
    ) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val careerId = UUID.randomUUID().toString()
        val defaultCareerName = when (type) {
            CareerType.SCUOLA_MEDIA -> "Scuola Media"
            CareerType.SCUOLA -> "Scuola Superiore"
            CareerType.UNIVERSITA -> "Corso di Laurea"
        }
        val career = CareerEntity(
            id = careerId,
            name = name.trim().ifBlank { defaultCareerName },
            type = type,
            academicYearLabel = yearLabel,
            isActive = true,
            targetAverage = target,
            schoolYearTier = if (type == CareerType.SCUOLA_MEDIA) SchoolYearTier.SCUOLA_MEDIA else tier,
            updatedAt = now
        )
        val agendas = listOf(
            AgendaBoardEntity(
                id = UUID.randomUUID().toString(),
                careerId = careerId,
                name = if (type.isSchool1To10) "Verifiche & Interrogazioni" else "Appelli & Esami",
                colorHex = "#3949AB",
                description = "Prove principali",
                updatedAt = now
            ),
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
        val periods = periodNames.mapIndexed { idx, pName ->
            val pid = UUID.randomUUID().toString()
            if (idx == 0) firstPeriodId = pid
            val months = (9 / periodNames.size.coerceAtLeast(1)).coerceAtLeast(2)
            AcademicPeriodEntity(
                id = pid,
                careerId = careerId,
                name = pName,
                startDateEpochDay = baseStart.plusMonths((idx * months).toLong()).toEpochDay(),
                endDateEpochDay = baseStart.plusMonths(((idx + 1) * months).toLong()).toEpochDay(),
                sortOrder = idx,
                updatedAt = now
            )
        }

        val colors = mutableListOf<String>()
        val subjects = subjectTemplates.map { sName ->
            colors += SubjectColors.next(colors)
            SubjectEntity(
                id = UUID.randomUUID().toString(),
                careerId = careerId,
                periodId = firstPeriodId.takeIf { type == CareerType.UNIVERSITA },
                name = sName,
                shortCode = sName.take(3).uppercase(),
                colorHex = colors.last(),
                targetGrade = target,
                cfu = 6,
                updatedAt = now
            )
        }
        repository.createCareer(career, agendas, periods, subjects)

        repository.prefs.setOnboardingCompleted(true)
    }

    fun saveCareer(career: CareerEntity, setActive: Boolean = false) = viewModelScope.launch {
        repository.saveCareer(career, setActive)
        showMessage("Percorso salvato.")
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
        val removed = uiState.value.timetableSlots.firstOrNull { it.id == slotId }
        repository.deleteTimetableSlot(slotId)
        showMessage("Lezione tolta dall'orario.", removed?.let { slot -> { viewModelScope.launch { repository.saveTimetableSlot(slot) } } })
    }

    fun importTimetable(careerId: String, newSubjects: List<SubjectEntity>, slots: List<TimetableSlotEntity>, replaceExisting: Boolean) =
        viewModelScope.launch {
            val replaced = repository.importTimetable(careerId, newSubjects, slots, replaceExisting)
            showMessage(if (slots.size == 1) "1 lezione importata." else "${slots.size} lezioni importate.") {
                viewModelScope.launch {
                    repository.undoTimetableImport(careerId, newSubjects.map { it.id }, slots.map { it.id }, replaced)
                }
            }
        }

    fun saveAgendaEvent(event: AgendaEventEntity, isEdit: Boolean = false) = viewModelScope.launch {
        repository.saveAgendaEvent(event)
        showMessage(if (isEdit) "Impegno aggiornato." else "Evento salvato in agenda.")
    }

    fun toggleEventCompleted(event: AgendaEventEntity) = viewModelScope.launch {
        repository.saveAgendaEvent(event.copy(isCompleted = !event.isCompleted))
        if (!event.isCompleted) {
            showMessage("Fatto: ${event.title}") { viewModelScope.launch { repository.saveAgendaEvent(event) } }
        }
    }

    fun moveEventTo(event: AgendaEventEntity, epochDay: Long) = viewModelScope.launch {
        repository.saveAgendaEvent(event.copy(dateEpochDay = epochDay))
        showMessage("Impegno spostato.") { viewModelScope.launch { repository.saveAgendaEvent(event) } }
    }

    fun deleteAgendaEvent(eventId: String) = viewModelScope.launch {
        val removed = uiState.value.agendaEvents.firstOrNull { it.id == eventId }
        // Without the test, the study sessions still to do have no purpose.
        val plan = uiState.value.agendaEvents.filter { StudyPlanIds.keyOf(it.id) == eventId && !it.isCompleted }
        if (removed != null && plan.isNotEmpty()) {
            repository.replaceAgendaEvents(removed.careerId, plan + removed, emptyList(), "Evento eliminato: ${removed.title}", "Con il suo piano di studio")
            showMessage("Eliminato con il suo piano di studio.") {
                viewModelScope.launch { repository.replaceAgendaEvents(removed.careerId, emptyList(), plan + removed, "Eliminazione annullata: ${removed.title}") }
            }
            return@launch
        }
        repository.deleteAgendaEvent(eventId)
        showMessage("Evento eliminato.", removed?.let { ev -> { viewModelScope.launch { repository.saveAgendaEvent(ev) } } })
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

    fun saveEstimatedGrade(event: AgendaEventEntity, subjectId: String, periodId: String, value: Double, label: String, category: GradeCategory) =
        viewModelScope.launch {
            repository.saveEstimatedGrade(event, subjectId, periodId, value, label, category)
            showMessage("Stima salvata: $label. Ti chiederemo il voto vero.")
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
        showMessage("Voto salvato!")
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

    fun deleteStudySessions(sessions: List<StudySessionEntity>) = viewModelScope.launch {
        if (sessions.isEmpty()) return@launch
        repository.deleteStudySessions(sessions)
        showMessage(if (sessions.size == 1) "Sessione eliminata." else "${sessions.size} sessioni eliminate.") {
            viewModelScope.launch { repository.restoreStudySessions(sessions) }
        }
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

    fun setTutorialCompleted() = viewModelScope.launch { repository.prefs.setTutorialCompleted(true) }

    fun setProtectSensitiveActions(enabled: Boolean) = viewModelScope.launch {
        repository.prefs.setProtectSensitiveActions(enabled)
    }

    fun clearActivityHistory(careerId: String? = uiState.value.activeCareer?.id) = viewModelScope.launch {
        repository.clearActivityHistory(careerId)
    }

    fun resetAllLocalData(context: Context? = null) = viewModelScope.launch {
        if (context != null) {
            val appContext = context.applicationContext
            val prefs = repository.prefs.preferences.first()
            SchoolGeofenceManager.restorePreviousRingerIfNeeded(
                appContext,
                prefs.isAtSchoolActive,
                prefs.schoolPreviousDndFilter
            )
            runCatching { SchoolGeofenceScheduler.sync(appContext, false, false) }
            FocusTimerService.cancelAndResetAwait(appContext)
        }
        // Signed out first: otherwise the next sync would bring everything back.
        syncManager.signOut()
        repository.resetAllLocalData()
        _lastGeofenceStatus.value = null
        showMessage("Tutti i dati locali sono stati azzerati.")
    }

    fun setWeekAMonday(epochDay: Long) = viewModelScope.launch {
        repository.prefs.setWeekAReferenceMonday(epochDay)
    }

    fun updateNotificationSettings(
        enabled: Boolean,
        daysCsv: String,
        eveningMin: Int,
        postPrompt: Boolean,
        context: Context? = null
    ) = viewModelScope.launch {
        repository.prefs.updateNotificationSettings(enabled, daysCsv, eveningMin, postPrompt)
        if (context != null) {
            val appContext = context.applicationContext
            SmartNotificationScheduler.scheduleDailyDigest(appContext, enabled, eveningMin)
            val app = appContext as? com.valutami.app.ValutaMiApplication
            if (app != null) {
                runCatching {
                    ExactAlarmScheduler.rescheduleAll(
                        appContext,
                        app.database.dao(),
                        repository.prefs.preferences.first()
                    )
                }
            }
        }
    }

    fun setDefaultEventRemindersCsv(context: Context, csv: String) = viewModelScope.launch {
        val normalized = ExactAlarmScheduler.formatReminderOffsetsCsv(
            ExactAlarmScheduler.parseReminderOffsetsMinutes(csv)
        )
        repository.prefs.setDefaultEventRemindersCsv(normalized)
        val app = context.applicationContext as? com.valutami.app.ValutaMiApplication
        if (app != null) {
            runCatching {
                ExactAlarmScheduler.rescheduleAll(
                    app,
                    app.database.dao(),
                    repository.prefs.preferences.first()
                )
            }
        }
    }

    fun setUrgentCallAlertsEnabled(context: Context, enabled: Boolean) = viewModelScope.launch {
        repository.prefs.setUrgentCallAlertsEnabled(enabled)
        val app = context.applicationContext as? com.valutami.app.ValutaMiApplication
        if (app != null) {
            runCatching {
                ExactAlarmScheduler.rescheduleAll(
                    app,
                    app.database.dao(),
                    repository.prefs.preferences.first()
                )
            }
        }
    }

    fun setTimerSoundEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.prefs.setTimerSoundEnabled(enabled)
    }

    fun setTimerRingtonePreset(preset: TimerRingtonePreset) = viewModelScope.launch {
        repository.prefs.setTimerRingtonePreset(preset)
    }

    fun setCustomTimerRingtone(uri: String?, name: String) = viewModelScope.launch {
        repository.prefs.setCustomTimerRingtoneUri(uri)
        repository.prefs.setCustomTimerRingtoneName(name)
    }

    fun setFocusAppLockEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.prefs.setFocusAppLockEnabled(enabled)
    }

    fun setPomodoroDurations(focusMin: Int, breakMin: Int) = viewModelScope.launch {
        repository.prefs.setPomodoroDurations(focusMin, breakMin)
    }

    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.prefs.setHapticsEnabled(enabled)
    }

    fun setHapticIntensity(intensity: Int) = viewModelScope.launch {
        repository.prefs.setHapticIntensity(intensity)
    }

    fun setTimerVibrationEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.prefs.setTimerVibrationEnabled(enabled)
    }

    fun setDesignStyle(style: DesignStyle) = viewModelScope.launch {
        repository.prefs.setDesignStyle(style)
        showMessage("Stile attivo: ${style.labelIt}")
    }

    fun setPremiumUnlocked(unlocked: Boolean) = viewModelScope.launch {
        repository.prefs.setPremiumUnlocked(unlocked)
        if (unlocked) {
            triggerCelebration(
                title = "ValutaMi Pro Attivo!",
                subtitle = "Tutte le icone esclusive dell'app sono ora sbloccate.",
                badgeText = "PRO",
                kind = CelebrationKind.GOAL_REACHED
            )
        } else {
            showMessage("Modalità Free ripristinata.")
        }
    }

    fun selectAppIcon(context: Context, variant: AppIconVariant) = viewModelScope.launch {
        val isPro = uiState.value.preferences.isPremiumUnlocked
        if (variant.isPro && !isPro) {
            showMessage("Sblocca ValutaMi Pro (Beta Gratuita) per attivare l'icona ${variant.labelIt}.")
            return@launch
        }
        runCatching {
            AppIconSwitcher.applyIcon(context.applicationContext, variant)
            repository.prefs.setSelectedAppIcon(variant)
            showMessage("Icona aggiornata: ${variant.labelIt}. Il launcher potrebbe impiegare qualche secondo.")
        }.onFailure { err ->
            showMessage("Impossibile cambiare icona: ${err.localizedMessage}")
        }
    }

    fun updateOfficialReportCardGrade(subject: SubjectEntity, termIndex: Int, grade: Int?) = viewModelScope.launch {
        val updated = if (termIndex == 2) {
            subject.copy(officialReportCardTerm2 = grade, updatedAt = System.currentTimeMillis())
        } else {
            subject.copy(officialReportCardTerm1 = grade, updatedAt = System.currentTimeMillis())
        }
        repository.saveSubject(updated)
        showMessage(if (grade != null) "Pagella ${subject.shortCode} salvata: $grade" else "Pagella ${subject.shortCode} ripristinata su Auto.")
    }

    fun updateCareerAbsenceBudget(career: CareerEntity, annualHours: Double, maxPercent: Double) = viewModelScope.launch {
        repository.saveCareer(
            career.copy(
                annualSchoolHours = annualHours.coerceIn(100.0, 2500.0),
                maxAbsencePercent = maxPercent.coerceIn(5.0, 60.0),
                updatedAt = System.currentTimeMillis()
            )
        )
        showMessage("Monte ore annuo (${annualHours.toInt()}h • max ${maxPercent.toInt()}%) aggiornato.")
    }

    /** Free time as the planner sees it; the sessions of [replacingPlanKey] do not count, they will be replaced. */
    fun studyCalendar(replacingPlanKey: String? = null, ignoring: Set<String> = emptySet()): StudyCalendar = uiState.value.let { s ->
        StudyCalendar(
            now = LocalDateTime.now(),
            lessons = s.timetableSlots,
            weekAReferenceMondayEpochDay = s.preferences.weekAReferenceMondayEpochDay,
            events = s.agendaEvents.filter {
                it.id !in ignoring && (replacingPlanKey == null || StudyPlanIds.keyOf(it.id) != replacingPlanKey)
            },
            todos = s.todos.filter { it.id !in ignoring }
        )
    }

    /** Saves the plan as study sessions in the agenda. A new plan for the same test replaces the old one. */
    fun applyStudyPlan(career: CareerEntity, choice: StudyPlanChoice) =
        viewModelScope.launch {
            val careerId = career.id
            val examTitle = choice.testTitle
            val state = uiState.value
            val key = choice.testId ?: UUID.randomUUID().toString()
            val old = state.agendaEvents.filter { StudyPlanIds.keyOf(it.id) == key && !it.isCompleted }
            val agendaId = choice.testId?.let { id -> state.agendaEvents.firstOrNull { it.id == id }?.agendaId }
            // A test met here for the first time goes in the agenda too, with its usual reminders.
            val testType = when {
                choice.isOral && career.type.isSchool1To10 -> AgendaEventType.INTERROGAZIONE
                career.type.isSchool1To10 -> AgendaEventType.VERIFICA
                else -> AgendaEventType.ESAME
            }
            val isSubjectName = state.subjects.any { it.id == choice.subjectId && it.name == examTitle }
            val newTest = if (choice.testId != null) null else AgendaEventEntity(
                id = key,
                careerId = careerId,
                subjectId = choice.subjectId,
                type = testType,
                title = if (isSubjectName) "${testType.labelIt} di $examTitle" else examTitle,
                dateEpochDay = choice.testEpochDay,
                reminderOffsetsCsv = state.preferences.defaultEventRemindersCsv
            )
            val sessions = choice.steps.map { step ->
                AgendaEventEntity(
                    id = StudyPlanIds.newId(key, UUID.randomUUID().toString().take(8)),
                    careerId = careerId,
                    agendaId = agendaId,
                    subjectId = choice.subjectId,
                    type = AgendaEventType.STUDIO,
                    title = step.title,
                    description = "${step.phase.labelIt} per $examTitle. ${step.phase.reasonIt}.",
                    dateEpochDay = step.dateEpochDay,
                    startMinuteOfDay = step.startMinuteOfDay,
                    endMinuteOfDay = step.startMinuteOfDay?.let { it + step.durationMinutes },
                    energyLevel = step.phase.energyLevel,
                    estimatedMinutes = step.durationMinutes,
                    reminderOffsetsCsv = "15"
                )
            }
            val count = if (sessions.size == 1) "1 sessione" else "${sessions.size} sessioni"
            repository.replaceAgendaEvents(careerId, old, sessions + listOfNotNull(newTest), "Piano di studio: $examTitle", count)
            showMessage(if (old.isEmpty()) "Piano pronto: $count in agenda." else "Piano aggiornato: $count in agenda.") {
                viewModelScope.launch { repository.replaceAgendaEvents(careerId, sessions + listOfNotNull(newTest), old, "Piano annullato: $examTitle") }
            }
        }

    fun moveTodoToToday(todo: StudentTodoEntity, startMinute: Int? = null) = viewModelScope.launch {
        repository.saveTodo(
            todo.copy(
                isBrainDump = false,
                dueDateEpochDay = LocalDate.now().toEpochDay(),
                scheduledStartMinute = startMinute ?: todo.scheduledStartMinute ?: (15 * 60),
                updatedAt = System.currentTimeMillis()
            )
        )
        showMessage("Spostato a oggi!")
    }

    fun moveTodoToBrainDump(todo: StudentTodoEntity) = viewModelScope.launch {
        repository.saveTodo(
            todo.copy(
                isBrainDump = true,
                dueDateEpochDay = null,
                scheduledStartMinute = null,
                updatedAt = System.currentTimeMillis()
            )
        )
        showMessage("Messo tra le idee senza data.")
    }

    fun replanOverdueItems(mode: ReplanMode) = viewModelScope.launch {
        val today = LocalDate.now()
        val todayEpoch = today.toEpochDay()
        val state = uiState.value
        val careerId = state.activeCareer?.id ?: return@launch
        val overdueTodos = state.todos.filter {
            !it.isCompleted && !it.isBrainDump && it.dueDateEpochDay != null && it.dueDateEpochDay < todayEpoch
        }
        val overdueEvents = state.agendaEvents.filter {
            !it.isCompleted && !it.type.isGradable && it.dateEpochDay < todayEpoch
        }
        val total = overdueTodos.size + overdueEvents.size
        if (total == 0) return@launch

        // A delay moves the rest of the same plan too, so that its steps stay in order.
        val delayedPlans = overdueEvents.mapNotNull { StudyPlanIds.keyOf(it.id) }.toSet()
        val movedEvents = if (mode != ReplanMode.SPREAD) overdueEvents else {
            overdueEvents + state.agendaEvents.filter { !it.isCompleted && it.dateEpochDay >= todayEpoch && StudyPlanIds.keyOf(it.id) in delayedPlans }
        }.sortedWith(compareBy({ it.dateEpochDay }, { it.startMinuteOfDay ?: 0 }))
        val newTodos: List<StudentTodoEntity>
        val newEvents: List<AgendaEventEntity>
        var ideas = emptyList<StudentTodoEntity>()
        when (mode) {
            ReplanMode.SPREAD -> {
                val examDays = state.agendaEvents.filter { it.type.isGradable }.associate { it.id to LocalDate.ofEpochDay(it.dateEpochDay) }
                val calendar = studyCalendar(ignoring = (overdueTodos.map { it.id } + movedEvents.map { it.id }).toSet())
                val items = movedEvents.map { ev ->
                    // A plan session is useful only before its own test.
                    val plan = StudyPlanIds.keyOf(ev.id)
                    SpreadItem(
                        id = ev.id,
                        minutes = ev.estimatedMinutes,
                        lastDay = plan?.let { examDays[it] }?.minusDays(1),
                        firstDay = LocalDate.ofEpochDay(ev.dateEpochDay),
                        sequence = plan
                    )
                } + overdueTodos.map { SpreadItem(it.id, it.estimatedMinutes) }
                val placements = StudyPlanGenerator.spread(items, calendar).associateBy { it.id }
                newTodos = overdueTodos.map { td ->
                    val p = placements.getValue(td.id)
                    td.copy(dueDateEpochDay = p.day.toEpochDay(), scheduledStartMinute = p.startMinuteOfDay)
                }
                newEvents = movedEvents.map { ev ->
                    val p = placements.getValue(ev.id)
                    ev.copy(
                        dateEpochDay = p.day.toEpochDay(),
                        startMinuteOfDay = p.startMinuteOfDay,
                        endMinuteOfDay = p.startMinuteOfDay?.let { it + ev.estimatedMinutes.coerceIn(5, 180) }
                    )
                }
            }
            ReplanMode.NO_DATE -> {
                newTodos = overdueTodos.map { it.copy(isBrainDump = true, dueDateEpochDay = null, scheduledStartMinute = null) }
                newEvents = emptyList()
                // An event always has a day: without one it becomes an idea, not a finished task.
                ideas = overdueEvents.map { ev ->
                    StudentTodoEntity(
                        id = UUID.randomUUID().toString(), careerId = careerId, subjectId = ev.subjectId, title = ev.title,
                        notes = ev.description, isBrainDump = true, estimatedMinutes = ev.estimatedMinutes, energyLevel = ev.energyLevel
                    )
                }
            }
            ReplanMode.MARK_DONE -> {
                newTodos = overdueTodos.map { it.copy(isCompleted = true) }
                newEvents = overdueEvents.map { it.copy(isCompleted = true) }
            }
        }
        (newTodos + ideas).forEach { repository.saveTodo(it) }
        if (overdueEvents.isNotEmpty()) {
            repository.replaceAgendaEvents(careerId, if (newEvents.isEmpty()) overdueEvents else emptyList(), newEvents, "Impegni arretrati riorganizzati")
        }
        val what = if (total == 1) "1 attività" else "$total attività"
        val result = when (mode) {
            ReplanMode.SPREAD -> "$what nei prossimi momenti liberi."
            ReplanMode.NO_DATE -> "$what tra le idee senza data."
            ReplanMode.MARK_DONE -> if (total == 1) "1 attività segnata come fatta." else "$total attività segnate come fatte."
        }
        showMessage(result) {
            viewModelScope.launch {
                ideas.forEach { repository.deleteTodo(it.id) }
                overdueTodos.forEach { repository.saveTodo(it) }
                if (overdueEvents.isNotEmpty()) repository.replaceAgendaEvents(careerId, emptyList(), movedEvents, "Riorganizzazione annullata")
            }
        }
    }

    fun toggleTodoSubtask(todo: StudentTodoEntity, lineIndex: Int) = viewModelScope.launch {
        val parsed = StudyAnalyticsCalculator.parseSubtasks(todo.subtasksText).toMutableList()
        if (lineIndex in parsed.indices) {
            val (done, text) = parsed[lineIndex]
            parsed[lineIndex] = (!done) to text
            repository.saveTodo(
                todo.copy(
                    subtasksText = StudyAnalyticsCalculator.serializeSubtasks(parsed),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun updateSchoolGeofence(
        context: Context,
        enabled: Boolean,
        schoolName: String,
        lat: Double?,
        lng: Double?,
        radiusMeters: Int,
        autoSilent: Boolean
    ) = viewModelScope.launch {
        val appContext = context.applicationContext
        val prev = repository.prefs.preferences.first()
        repository.prefs.updateSchoolGeofenceConfig(enabled, schoolName, lat, lng, radiusMeters, autoSilent)
        val hasValidCoords = SchoolGeofencePolicy.isValidCoordinate(lat, lng)

        when {
            !enabled && (prev.isAtSchoolActive || prev.schoolPreviousDndFilter in DndFilterValues.VALID_FILTERS) -> {
                val res = SchoolGeofenceManager.evaluateAndApply(
                    context = appContext,
                    schoolName = schoolName.ifBlank { prev.schoolName },
                    schoolLat = lat,
                    schoolLng = lng,
                    radiusMeters = radiusMeters,
                    autoSilent = autoSilent,
                    wasAtSchool = prev.isAtSchoolActive,
                    savedPreviousDndFilter = prev.schoolPreviousDndFilter,
                    todayScheduleSummary = "",
                    forceExit = true,
                    persistState = { inside, prevDnd ->
                        repository.prefs.updateSchoolGeofenceState(inside, prevDnd)
                    }
                )
                _lastGeofenceStatus.value = res
                showMessage(res.message)
            }
            prev.autoSilentAtSchool && !autoSilent && prev.schoolPreviousDndFilter in DndFilterValues.VALID_FILTERS -> {
                val res = SchoolGeofenceManager.evaluateAndApply(
                    context = appContext,
                    schoolName = schoolName.ifBlank { prev.schoolName },
                    schoolLat = lat,
                    schoolLng = lng,
                    radiusMeters = radiusMeters,
                    autoSilent = false,
                    wasAtSchool = prev.isAtSchoolActive,
                    savedPreviousDndFilter = prev.schoolPreviousDndFilter,
                    todayScheduleSummary = "",
                    disableAutoSilentOnly = true,
                    persistState = { inside, prevDnd ->
                        repository.prefs.updateSchoolGeofenceState(inside, prevDnd)
                    }
                )
                _lastGeofenceStatus.value = res
                showMessage(res.message)
            }
            enabled && !prev.autoSilentAtSchool && autoSilent && prev.isAtSchoolActive -> {
                val summary = buildTodayScheduleSummaryForUi()
                val res = SchoolGeofenceManager.evaluateAndApply(
                    context = appContext,
                    schoolName = schoolName.ifBlank { prev.schoolName },
                    schoolLat = lat,
                    schoolLng = lng,
                    radiusMeters = radiusMeters,
                    autoSilent = true,
                    wasAtSchool = true,
                    savedPreviousDndFilter = prev.schoolPreviousDndFilter,
                    todayScheduleSummary = summary,
                    forceSimulateArrival = true,
                    persistState = { inside, prevDnd ->
                        repository.prefs.updateSchoolGeofenceState(inside, prevDnd)
                    }
                )
                _lastGeofenceStatus.value = res
                if (res.dndApplied) showMessage(res.message)
            }
        }

        runCatching { SchoolGeofenceScheduler.sync(appContext, enabled, hasValidCoords) }
    }

    fun captureAndSaveSchoolLocation(context: Context, schoolName: String) = viewModelScope.launch {
        val appContext = context.applicationContext
        if (_isCapturingLocation.value) return@launch
        _isCapturingLocation.value = true
        try {
            val coords = withContext(Dispatchers.IO) {
                SchoolGeofenceManager.requestFreshLocation(appContext)
            }
            if (coords != null && SchoolGeofencePolicy.isValidCoordinate(coords.first, coords.second)) {
                val prefs = repository.prefs.preferences.first()
                val sanitizedName = schoolName.trim().ifBlank { prefs.schoolName }
                repository.prefs.updateSchoolGeofenceConfig(
                    enabled = true,
                    schoolName = sanitizedName,
                    lat = coords.first,
                    lng = coords.second,
                    radiusMeters = prefs.schoolRadiusMeters,
                    autoSilent = prefs.autoSilentAtSchool
                )
                runCatching { SchoolGeofenceScheduler.sync(appContext, true, true) }
                showMessage(
                    String.format(
                        Locale.ITALY,
                        "Posizione GPS salvata (%.4f, %.4f)!",
                        coords.first,
                        coords.second
                    )
                )
            } else {
                showMessage("Segnale GPS non disponibile. Verifica il GPS o inserisci le coordinate manualmente.")
            }
        } finally {
            _isCapturingLocation.value = false
        }
    }

    private fun buildTodayScheduleSummaryForUi(): String {
        val subjectMap = uiState.value.subjects.associateBy { it.id }
        return TimetableLogic
            .lessonsOn(LocalDate.now(), uiState.value.timetableSlots, uiState.value.preferences.weekAReferenceMondayEpochDay)
            .take(4)
            .joinToString(" • ") { slot ->
                val hh = slot.startMinuteOfDay / 60
                val mm = slot.startMinuteOfDay % 60
                val name = subjectMap[slot.subjectId]?.shortCode ?: "Lez"
                String.format(Locale.ITALY, "%02d:%02d %s", hh, mm, name)
            }
    }

    fun evaluateOrSimulateSchoolArrival(
        context: Context,
        simulateArrival: Boolean,
        notifyOnlyOnTransition: Boolean = false
    ) = viewModelScope.launch {
        val appContext = context.applicationContext
        val prefs = repository.prefs.preferences.first()
        val scheduleSummary = buildTodayScheduleSummaryForUi()
        val res = SchoolGeofenceManager.evaluateAndApply(
            context = appContext,
            schoolName = prefs.schoolName,
            schoolLat = prefs.schoolLat,
            schoolLng = prefs.schoolLng,
            radiusMeters = prefs.schoolRadiusMeters,
            autoSilent = prefs.autoSilentAtSchool,
            wasAtSchool = prefs.isAtSchoolActive,
            savedPreviousDndFilter = prefs.schoolPreviousDndFilter,
            todayScheduleSummary = scheduleSummary,
            forceSimulateArrival = simulateArrival,
            isSchoolTime = TimetableLogic.isSchoolTime(
                java.time.LocalDateTime.now(), uiState.value.timetableSlots, prefs.weekAReferenceMondayEpochDay
            ),
            persistState = { inside, prevDnd ->
                repository.prefs.updateSchoolGeofenceState(inside, prevDnd)
            }
        )
        _lastGeofenceStatus.value = res
        val isTransition = res.statusKind == GeofenceStatusKind.ENTERED || res.statusKind == GeofenceStatusKind.EXITED
        if (!notifyOnlyOnTransition || isTransition) {
            showMessage(res.message)
        }
    }

    fun leaveSchoolMode(context: Context) = viewModelScope.launch {
        val appContext = context.applicationContext
        val prefs = repository.prefs.preferences.first()
        val res = SchoolGeofenceManager.evaluateAndApply(
            context = appContext,
            schoolName = prefs.schoolName,
            schoolLat = prefs.schoolLat,
            schoolLng = prefs.schoolLng,
            radiusMeters = prefs.schoolRadiusMeters,
            autoSilent = prefs.autoSilentAtSchool,
            wasAtSchool = prefs.isAtSchoolActive,
            savedPreviousDndFilter = prefs.schoolPreviousDndFilter,
            todayScheduleSummary = "",
            forceExit = true,
            persistState = { inside, prevDnd ->
                repository.prefs.updateSchoolGeofenceState(inside, prevDnd)
            }
        )
        _lastGeofenceStatus.value = res
        showMessage(res.message)
    }

    // --- Global Live Focus Timer (delegated to FocusTimerService) ---
    fun startFocusSession(
        context: Context,
        title: String,
        subjectId: String?,
        minutes: Int = uiState.value.preferences.pomodoroFocusMinutes,
        linkedTodoId: String? = null,
        linkedEventId: String? = null,
        openFullScreen: Boolean = false
    ) {
        val appContext = context.applicationContext
        val subLabel = uiState.value.subjects.firstOrNull { it.id == subjectId }?.shortCode ?: "Studio"
        val intent = Intent(appContext, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_START
            putExtra(FocusTimerService.EXTRA_TITLE, title.ifBlank { "Sessione di studio" })
            putExtra(FocusTimerService.EXTRA_SUBJECT_ID, subjectId)
            putExtra(FocusTimerService.EXTRA_SUBJECT_LABEL, subLabel)
            putExtra(FocusTimerService.EXTRA_CAREER_ID, uiState.value.activeCareer?.id)
            putExtra(FocusTimerService.EXTRA_LINKED_TODO_ID, linkedTodoId)
            putExtra(FocusTimerService.EXTRA_LINKED_EVENT_ID, linkedEventId)
            putExtra(FocusTimerService.EXTRA_MINUTES, minutes.coerceIn(1, 180))
            putExtra(FocusTimerService.EXTRA_OPEN_FULL_SCREEN, openFullScreen)
        }
        FocusTimerService.sendAction(appContext, intent)
    }

    fun toggleFocusPause(context: Context) {
        val cur = FocusTimerStateHolder.state.value
        if (!cur.isActive) return
        val appContext = context.applicationContext
        val intent = Intent(appContext, FocusTimerService::class.java).apply {
            action = if (cur.isRunning) FocusTimerService.ACTION_PAUSE else FocusTimerService.ACTION_RESUME
        }
        FocusTimerService.sendAction(appContext, intent)
    }

    fun setFocusFullScreen(open: Boolean) {
        FocusTimerStateHolder.setFullScreen(open)
    }

    fun startEarlyBreak(context: Context) {
        if (!FocusTimerStateHolder.state.value.isActive) return
        val appContext = context.applicationContext
        val intent = Intent(appContext, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_EARLY_BREAK
        }
        FocusTimerService.sendAction(appContext, intent)
    }

    fun completeFocusNow(context: Context) {
        if (!FocusTimerStateHolder.state.value.isActive) return
        val appContext = context.applicationContext
        val intent = Intent(appContext, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_COMPLETE
        }
        FocusTimerService.sendAction(appContext, intent)
    }

    fun stopFocusSession(context: Context) {
        val appContext = context.applicationContext
        val intent = Intent(appContext, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_STOP
        }
        FocusTimerService.sendAction(appContext, intent)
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

    val phoneCalendarEnabled: StateFlow<Boolean> = repository.prefs.phoneCalendarEnabled

    fun setPhoneCalendar(context: Context, enabled: Boolean) = viewModelScope.launch {
        val app = context.applicationContext
        repository.prefs.setPhoneCalendarEnabled(enabled)
        val result = if (enabled) repository.updatePhoneCalendar() else PhoneCalendarSync.remove(app)
        if (enabled && result.isFailure) repository.prefs.setPhoneCalendarEnabled(false)
        showMessage(
            when {
                result.isFailure -> "Non riesco a usare il calendario di questo telefono."
                enabled -> "Fatto: trovi gli impegni nel calendario ValutaMi."
                else -> "Calendario ValutaMi tolto dal telefono."
            }
        )
    }

    val autoBackup: StateFlow<AutoBackupState> = repository.prefs.autoBackupState()

    private val _backupBusy = MutableStateFlow(false)
    val backupBusy: StateFlow<Boolean> = _backupBusy.asStateFlow()

    fun enableAutoBackup(context: Context, uri: Uri) = backupJob { AutoBackup.enable(context.applicationContext, repository, uri) }

    fun runAutoBackupNow(context: Context) = backupJob { AutoBackup.run(context.applicationContext, repository) }

    private fun backupJob(block: suspend () -> Result<Unit>) = viewModelScope.launch {
        if (_backupBusy.value) return@launch
        _backupBusy.value = true
        try {
            block()
                .onSuccess { showMessage("Copia salvata.") }
                .onFailure { showMessage(it.message ?: "Copia non riuscita.") }
        } finally {
            _backupBusy.value = false
        }
    }

    fun disableAutoBackup(context: Context) {
        AutoBackup.disable(context.applicationContext, repository)
        showMessage("Copia automatica spenta. Il file già salvato resta dov'è.")
    }

    fun restoreBackup(payload: ValutaMiBackupPayload) = viewModelScope.launch {
        runCatching { repository.restoreBackup(payload) }
            .onSuccess { previous ->
                showMessage(
                    "Copia ripristinata.",
                    previous?.let { json ->
                        {
                            viewModelScope.launch {
                                runCatching { repository.undoRestore(json) }.onFailure { showMessage("Non sono riuscito ad annullare.") }
                            }
                        }
                    }
                )
            }
            .onFailure { showMessage("Ripristino non riuscito: non ho cambiato nulla.") }
    }

    fun signInGoogle(activity: Activity) = viewModelScope.launch {
        syncManager.signInWithGoogle(activity)
            .onSuccess { showMessage(syncManager.syncNow().message) }
            .onFailure { err -> showMessage(err.message ?: "Accesso non riuscito.") }
    }

    fun signOutGoogle() = viewModelScope.launch {
        syncManager.signOut()
        showMessage("Account scollegato. I dati restano sul telefono.")
    }

    fun triggerSyncNow(mergeAccounts: Boolean = false) = viewModelScope.launch {
        showMessage(syncManager.syncNow(mergeAccounts).message)
    }

    fun deleteCloudAccount() = viewModelScope.launch {
        showMessage(syncManager.deleteCloudAccount().message)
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
