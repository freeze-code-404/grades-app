package com.valutami.app.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
enum class CareerType(val labelIt: String) {
    SCUOLA("Scuola Superiore"),
    SCUOLA_MEDIA("Scuola Media"),
    UNIVERSITA("Università");

    val isSchool1To10: Boolean
        get() = this == SCUOLA || this == SCUOLA_MEDIA
}

@Serializable
enum class CategoryAverageMode(val labelIt: String) {
    UNIFIED_WEIGHTED("Media unica pesata"),
    MEAN_OF_CATEGORIES("Media delle categorie")
}

@Serializable
enum class SchoolYearTier(val labelIt: String) {
    SCUOLA_MEDIA("Scuola Media (1ª–3ª)"),
    BIENNIO("Biennio Superiori (1ª–2ª)"),
    TERZO_ANNO("3° Anno (Triennio)"),
    QUARTO_ANNO("4° Anno (Triennio)"),
    QUINTO_ANNO("5° Anno (Maturità)")
}

@Serializable
enum class GradeCategory(val labelIt: String, val shortIt: String) {
    SCRITTO("Scritto", "SCR"),
    ORALE("Orale", "ORA"),
    PRATICO("Pratico", "PRA")
}

@Serializable
enum class ExamStatus(val labelIt: String) {
    PIANIFICATO("Pianificato"),
    IN_CORSO_PARZIALI("Parziali in corso"),
    SUPERATO("Superato")
}

@Serializable
enum class WeekPattern(val labelIt: String, val shortIt: String) {
    EVERY_WEEK("Ogni settimana", "Tutte"),
    WEEK_A("Settimana A", "Sett. A"),
    WEEK_B("Settimana B", "Sett. B")
}

@Serializable
enum class AgendaEventType(val labelIt: String, val isGradable: Boolean) {
    VERIFICA("Verifica", true),
    INTERROGAZIONE("Interrogazione", true),
    PRATICO("Prova pratica", true),
    ESAME("Esame", true),
    PARZIALE("Parziale / Esonero", true),
    COMPITO("Compito", false),
    STUDIO("Sessione studio", false)
}

@Serializable
enum class AttendanceType(val labelIt: String) {
    ASSENZA("Assenza"),
    RITARDO("Ritardo"),
    USCITA_ANTICIPATA("Uscita anticipata"),
    PRESENZA_LEZIONE("Presenza lezione")
}

@Serializable
enum class ThemeMode(val labelIt: String) {
    SYSTEM("Sistema"),
    LIGHT("Chiaro"),
    DARK("Scuro")
}

@Serializable
enum class GradientPreset(val labelIt: String, val subtitleIt: String) {
    INDACO_ACCADEMICO("Indaco Accademico", "Zaffiro intenso e ardesia"),
    AURORA_SMERALDO("Aurora Smeraldo", "Verde smeraldo e acqua marina"),
    TRAMONTO_AMBRA("Tramonto Ambra", "Corallo caldo e ambra dorata"),
    OCEANO_ARTICO("Oceano Artico", "Blu profondo e ghiaccio nordico"),
    FORESTA_SALVIA("Bosco & Salvia", "Verde botanico e carta naturale"),
    BORDEAUX_IMPERIALE("Bordeaux Imperiale", "Granato accademico e rosa antico")
}

@Serializable
enum class FontPreset(val labelIt: String, val subtitleIt: String) {
    MODERNO_GEOMETRICO("Plus Jakarta Sans", "Moderno, arioso e super leggibile"),
    EDITORIALE_CLASSICO("Editoriale Accademico", "Titoli con grazie ed eleganza classica"),
    COMPATTO_TECNICO("Tecnico & Tabulare", "Compatto con numeri monospazio"),
    ALTA_LEGGIBILITA("OpenDyslexic", "Font ad alta leggibilità anti-affaticamento")
}

@Serializable
enum class DesignStyle(val labelIt: String, val shortIt: String, val subtitleIt: String) {
    ELLIE_EDITORIAL("Ellie Editorial", "Stile B", "Carta avorio, bordi sottili, evidenziatore giallo e Timebox"),
    APPSCUOLA_BENTO("Appscuola Bento", "Stile C", "Blu reale vivace, orario a blocchi pieni e card Bento")
}

@Serializable
enum class AppIconVariant(
    val labelIt: String,
    val subtitleIt: String,
    val isPro: Boolean,
    val aliasClassName: String
) {
    CLASSICA("Classica ValutaMi", "Icona di default con spunta smeraldo", false, "com.valutami.app.MainActivityAliasDefault"),
    EDITORIAL("Editorial Paper", "Foglio avorio su antracite • Stile B", true, "com.valutami.app.MainActivityAliasEditorial"),
    BENTO("Vivid Bento", "Griglia 2×2 colorata • Stile C", true, "com.valutami.app.MainActivityAliasBento"),
    MIDNIGHT("Midnight Neon", "Anello ciano-lime su nero OLED", true, "com.valutami.app.MainActivityAliasMidnight")
}

@Serializable
enum class TimerRingtonePreset(
    val labelIt: String,
    val subtitleIt: String,
    val isPro: Boolean = false
) {
    CAMPANA_ZEN("Campana Zen", "Armonica rilassante a fine sessione"),
    ARPA_ACCADEMICA("Arpa Accademica", "Accordo ascendente luminoso"),
    CARILLON_CRISTALLO("Carillon Cristallo", "Melodia delicata a tre note"),
    SVEGLIA_CLASSICA("Sveglia Classica", "Doppio squillo deciso per non distrarsi"),
    IMPULSO_DIGITALE("Impulso Digitale", "Beep tecnico rapido"),
    SISTEMA_PREDEFINITA("Suoneria di Sistema", "Usa il tono notifiche/sveglia del telefono"),
    FILE_PERSONALE_PRO("File Audio (.mp3 / .m4a)", "Scegli una tua canzone o suoneria • PRO", isPro = true)
}

@Serializable
enum class EnergyLevel(val level: Int, val labelIt: String, val emoji: String) {
    BASSA(0, "Bassa", "🌿"),
    MEDIA(1, "Media", "🔋"),
    ALTA(2, "Alta", "⚡");

    companion object {
        fun fromInt(value: Int): EnergyLevel = entries.firstOrNull { it.level == value } ?: MEDIA
    }
}

@Serializable
enum class SyncEntityType {
    CAREER,
    AGENDA_BOARD,
    PERIOD,
    SUBJECT,
    SCHOOL_GRADE,
    UNIVERSITY_EXAM,
    PARTIAL_EXAM,
    TIMETABLE_SLOT,
    AGENDA_EVENT,
    ATTENDANCE,
    STUDY_SESSION,
    STUDENT_TODO
}

@Serializable
@Entity(tableName = "careers")
data class CareerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: CareerType,
    val academicYearLabel: String,
    val isActive: Boolean = true,
    val targetAverage: Double = 7.5,
    // Parametri Scuola
    val plusModifier: Double = 0.25,
    val minusModifier: Double = -0.25,
    val halfModifier: Double = 0.50,
    val passingGrade: Double = 6.0,
    val categoryAverageMode: CategoryAverageMode = CategoryAverageMode.UNIFIED_WEIGHTED,
    val schoolYearTier: SchoolYearTier = SchoolYearTier.QUARTO_ANNO,
    val annualSchoolHours: Double = 1050.0,
    val maxAbsencePercent: Double = 25.0,
    // Parametri Università
    val lodeValue: Double = 30.0,
    val totalTargetCfu: Int = 180,
    val degreeBaseMultiplier: Double = 110.0 / 30.0,
    val degreeBaseOffset: Double = 0.0,
    val estimatedThesisPoints: Double = 4.0,
    val estimatedBonusPoints: Double = 0.0,
    // Sync metadata
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val needsSync: Boolean = true
)

@Serializable
@Entity(
    tableName = "academic_periods",
    indices = [Index("careerId")]
)
data class AcademicPeriodEntity(
    @PrimaryKey val id: String,
    val careerId: String,
    val name: String,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long,
    val sortOrder: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val needsSync: Boolean = true
)

@Serializable
@Entity(
    tableName = "subjects",
    indices = [Index("careerId"), Index("periodId")]
)
data class SubjectEntity(
    @PrimaryKey val id: String,
    val careerId: String,
    val periodId: String? = null,
    val name: String,
    val shortCode: String,
    val colorHex: String,
    val iconName: String = "book",
    val teacherName: String = "",
    val teacherEmail: String = "",
    val defaultRoom: String = "",
    val building: String = "",
    val syllabusNotes: String = "",
    val targetGrade: Double = 7.0,
    val cfu: Int = 6,
    val countsInAverage: Boolean = true,
    val maxAbsencesCount: Int = 20,
    val minAttendancePercent: Int = 75,
    val totalPlannedHours: Double = 48.0,
    val officialReportCardTerm1: Int? = null,
    val officialReportCardTerm2: Int? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val needsSync: Boolean = true
)

@Serializable
@Entity(
    tableName = "school_grades",
    indices = [Index("careerId"), Index("subjectId"), Index("periodId")]
)
data class SchoolGradeEntity(
    @PrimaryKey val id: String,
    val careerId: String,
    val subjectId: String,
    val periodId: String,
    val numericValue: Double,
    val displayLabel: String,
    val category: GradeCategory = GradeCategory.SCRITTO,
    val weightPercent: Double = 100.0,
    val countsInAverage: Boolean = true,
    val dateEpochDay: Long,
    val topic: String = "",
    val notes: String = "",
    val sourceEventId: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val needsSync: Boolean = true
)

@Serializable
@Entity(
    tableName = "university_exams",
    indices = [Index("careerId"), Index("subjectId"), Index("periodId")]
)
data class UniversityExamEntity(
    @PrimaryKey val id: String,
    val careerId: String,
    val subjectId: String,
    val periodId: String? = null,
    val status: ExamStatus = ExamStatus.PIANIFICATO,
    val grade: Int? = null,
    val isLode: Boolean = false,
    val isIdoneita: Boolean = false,
    val cfu: Int = 6,
    val countsInAverage: Boolean = true,
    val dateEpochDay: Long? = null,
    val notes: String = "",
    val sourceEventId: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val needsSync: Boolean = true
)

@Serializable
@Entity(
    tableName = "partial_exams",
    indices = [Index("careerId"), Index("examId")]
)
data class PartialExamEntity(
    @PrimaryKey val id: String,
    val careerId: String,
    val examId: String,
    val title: String,
    val score: Double,
    val weightPercent: Double = 50.0,
    val dateEpochDay: Long,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val needsSync: Boolean = true
)

@Serializable
@Entity(
    tableName = "timetable_slots",
    indices = [Index("careerId"), Index("subjectId"), Index("periodId")]
)
data class TimetableSlotEntity(
    @PrimaryKey val id: String,
    val careerId: String,
    val subjectId: String,
    val periodId: String? = null,
    val dayOfWeek: Int, // 1 = Lunedì ... 7 = Domenica
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val weekPattern: WeekPattern = WeekPattern.EVERY_WEEK,
    val room: String = "",
    val building: String = "",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val needsSync: Boolean = true
)

@Serializable
@Entity(
    tableName = "agendas",
    indices = [Index("careerId")]
)
data class AgendaBoardEntity(
    @PrimaryKey val id: String,
    val careerId: String,
    val name: String,
    val colorHex: String = "#3949AB",
    val description: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val needsSync: Boolean = true
)

@Serializable
@Entity(
    tableName = "agenda_events",
    indices = [Index("careerId"), Index("subjectId"), Index("agendaId"), Index("dateEpochDay")]
)
data class AgendaEventEntity(
    @PrimaryKey val id: String,
    val careerId: String,
    val agendaId: String? = null,
    val subjectId: String? = null,
    val type: AgendaEventType,
    val priority: Int = 1, // 0 = Normale, 1 = Media, 2 = Alta
    val title: String,
    val description: String = "",
    val dateEpochDay: Long,
    val startMinuteOfDay: Int? = null,
    val endMinuteOfDay: Int? = null,
    val isCompleted: Boolean = false,
    val convertedGradeOrExamId: String? = null,
    val reminderOffsetsCsv: String = "1440,4320",
    val androidCalendarEventId: Long? = null,
    val energyLevel: Int = 1,
    val estimatedMinutes: Int = 45,
    val actualMinutes: Int = 0,
    val urgentCallAlert: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val needsSync: Boolean = true
)

@Serializable
@Entity(
    tableName = "attendance_records",
    indices = [Index("careerId"), Index("subjectId"), Index("dateEpochDay")]
)
data class AttendanceRecordEntity(
    @PrimaryKey val id: String,
    val careerId: String,
    val subjectId: String? = null,
    val dateEpochDay: Long,
    val type: AttendanceType,
    val hoursOrSlots: Double = 1.0,
    val isJustified: Boolean = false,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val needsSync: Boolean = true
)

@Serializable
@Entity(
    tableName = "study_sessions",
    indices = [Index("careerId"), Index("subjectId"), Index("dateEpochDay")]
)
data class StudySessionEntity(
    @PrimaryKey val id: String,
    val careerId: String,
    val subjectId: String? = null,
    val linkedEventId: String? = null,
    val dateEpochDay: Long,
    val durationMinutes: Int,
    val pomodoroCyclesCompleted: Int = 1,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val needsSync: Boolean = true
)

@Serializable
@Entity(
    tableName = "student_todos",
    indices = [Index("careerId"), Index("subjectId"), Index("isCompleted")]
)
data class StudentTodoEntity(
    @PrimaryKey val id: String,
    val careerId: String,
    val subjectId: String? = null,
    val title: String,
    val notes: String = "",
    val dueDateEpochDay: Long? = null,
    val priority: Int = 1, // 0 = Normale, 1 = Media, 2 = Alta
    val isPinned: Boolean = false,
    val isCompleted: Boolean = false,
    val isBrainDump: Boolean = false,
    val estimatedMinutes: Int = 30,
    val actualMinutes: Int = 0,
    val scheduledStartMinute: Int? = null,
    val energyLevel: Int = 1,
    val subtasksText: String = "",
    val reminderMinutesBefore: Int? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val needsSync: Boolean = true
)

@Serializable
@Entity(
    tableName = "activity_history",
    indices = [Index("careerId"), Index("timestampMillis")]
)
data class ActivityHistoryEntity(
    @PrimaryKey val id: String,
    val careerId: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val category: String, // VOTO, ESAME, AGENDA, ORARIO, MATERIA, STUDIO, BACKUP, SICUREZZA
    val actionTitle: String,
    val details: String = "",
    val entityId: String? = null
)

@Serializable
data class ValutaMiBackupPayload(
    val schemaVersion: Int = 5,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val careers: List<CareerEntity> = emptyList(),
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
    /** Which weeks are "A"; without it a restored A/B timetable could be a week off. */
    val weekAReferenceMondayEpochDay: Long? = null
)
