package com.valutami.app.data.local

import com.valutami.app.data.local.entities.AcademicPeriodEntity
import com.valutami.app.data.local.entities.ActivityHistoryEntity
import com.valutami.app.data.local.entities.AgendaBoardEntity
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.AttendanceType
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.CategoryAverageMode
import com.valutami.app.data.local.entities.ExamStatus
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
import com.valutami.app.data.local.entities.WeekPattern
import java.time.LocalDate

object DemoDataSeeder {

    fun buildDemoPayload(today: LocalDate = LocalDate.now()): ValutaMiBackupPayload {
        val now = System.currentTimeMillis()
        val schoolCareerId = "demo-career-scuola"
        val uniCareerId = "demo-career-uni"
        val academicYear = "${today.year - if (today.monthValue < 9) 1 else 0}/${today.year + if (today.monthValue >= 9) 1 else 0}"
        val yearStart = LocalDate.of(today.year - if (today.monthValue < 9) 1 else 0, 9, 15)

        val careers = listOf(
            CareerEntity(
                id = schoolCareerId,
                name = "4ª Liceo Scientifico",
                type = CareerType.SCUOLA,
                academicYearLabel = academicYear,
                isActive = true,
                targetAverage = 7.5,
                plusModifier = 0.25,
                minusModifier = -0.25,
                halfModifier = 0.50,
                passingGrade = 6.0,
                categoryAverageMode = CategoryAverageMode.UNIFIED_WEIGHTED,
                schoolYearTier = SchoolYearTier.QUARTO_ANNO,
                updatedAt = now
            ),
            CareerEntity(
                id = uniCareerId,
                name = "Laurea in Informatica",
                type = CareerType.UNIVERSITA,
                academicYearLabel = academicYear,
                isActive = false,
                targetAverage = 28.0,
                lodeValue = 30.0,
                totalTargetCfu = 180,
                degreeBaseMultiplier = 110.0 / 30.0,
                degreeBaseOffset = 0.0,
                estimatedThesisPoints = 5.0,
                estimatedBonusPoints = 1.0,
                updatedAt = now
            )
        )

        val periods = listOf(
            AcademicPeriodEntity(
                id = "demo-p-trim",
                careerId = schoolCareerId,
                name = "Trimestre",
                startDateEpochDay = yearStart.toEpochDay(),
                endDateEpochDay = yearStart.plusMonths(3).plusDays(7).toEpochDay(),
                sortOrder = 0,
                updatedAt = now
            ),
            AcademicPeriodEntity(
                id = "demo-p-pent",
                careerId = schoolCareerId,
                name = "Pentamestre",
                startDateEpochDay = yearStart.plusMonths(3).plusDays(8).toEpochDay(),
                endDateEpochDay = yearStart.plusMonths(9).toEpochDay(),
                sortOrder = 1,
                updatedAt = now
            ),
            AcademicPeriodEntity(
                id = "demo-p-sem1",
                careerId = uniCareerId,
                name = "1° Semestre",
                startDateEpochDay = yearStart.toEpochDay(),
                endDateEpochDay = yearStart.plusMonths(5).toEpochDay(),
                sortOrder = 0,
                updatedAt = now
            ),
            AcademicPeriodEntity(
                id = "demo-p-sem2",
                careerId = uniCareerId,
                name = "2° Semestre",
                startDateEpochDay = yearStart.plusMonths(5).plusDays(1).toEpochDay(),
                endDateEpochDay = yearStart.plusMonths(10).toEpochDay(),
                sortOrder = 1,
                updatedAt = now
            )
        )

        val schoolSubjects = listOf(
            SubjectEntity(
                id = "demo-s-mat", careerId = schoolCareerId, name = "Matematica", shortCode = "MAT",
                colorHex = "#3949AB", teacherName = "Prof.ssa Bianchi", defaultRoom = "Aula 2B",
                targetGrade = 8.0, maxAbsencesCount = 18, updatedAt = now
            ),
            SubjectEntity(
                id = "demo-s-ita", careerId = schoolCareerId, name = "Italiano", shortCode = "ITA",
                colorHex = "#D81B60", teacherName = "Prof. Rossi", defaultRoom = "Aula 2B",
                targetGrade = 7.5, maxAbsencesCount = 18, updatedAt = now
            ),
            SubjectEntity(
                id = "demo-s-fis", careerId = schoolCareerId, name = "Fisica", shortCode = "FIS",
                colorHex = "#00897B", teacherName = "Prof. Conti", defaultRoom = "Lab Fisica",
                targetGrade = 7.5, maxAbsencesCount = 12, updatedAt = now
            ),
            SubjectEntity(
                id = "demo-s-ing", careerId = schoolCareerId, name = "Inglese", shortCode = "ING",
                colorHex = "#F4511E", teacherName = "Prof.ssa Galli", defaultRoom = "Aula 2B",
                targetGrade = 8.0, maxAbsencesCount = 12, updatedAt = now
            ),
            SubjectEntity(
                id = "demo-s-sto", careerId = schoolCareerId, name = "Storia", shortCode = "STO",
                colorHex = "#6D4C41", teacherName = "Prof. Ferrari", defaultRoom = "Aula 2B",
                targetGrade = 7.0, maxAbsencesCount = 10, updatedAt = now
            ),
            SubjectEntity(
                id = "demo-s-inf", careerId = schoolCareerId, name = "Informatica", shortCode = "INF",
                colorHex = "#1E88E5", teacherName = "Prof. Moretti", defaultRoom = "Lab 1",
                targetGrade = 9.0, maxAbsencesCount = 10, updatedAt = now
            )
        )

        val uniSubjects = listOf(
            SubjectEntity(
                id = "demo-u-alg", careerId = uniCareerId, periodId = "demo-p-sem1",
                name = "Algoritmi e Strutture Dati", shortCode = "ASD", colorHex = "#3949AB",
                teacherName = "Prof. Lombardi", defaultRoom = "Aula A1", cfu = 12,
                targetGrade = 28.0, minAttendancePercent = 75, totalPlannedHours = 96.0, updatedAt = now
            ),
            SubjectEntity(
                id = "demo-u-an1", careerId = uniCareerId, periodId = "demo-p-sem1",
                name = "Analisi Matematica I", shortCode = "AN1", colorHex = "#00897B",
                teacherName = "Prof.ssa Esposito", defaultRoom = "Aula Magna", cfu = 9,
                targetGrade = 27.0, minAttendancePercent = 70, totalPlannedHours = 72.0, updatedAt = now
            ),
            SubjectEntity(
                id = "demo-u-bd", careerId = uniCareerId, periodId = "demo-p-sem2",
                name = "Basi di Dati", shortCode = "BD", colorHex = "#8E24AA",
                teacherName = "Prof. Rinaldi", defaultRoom = "Lab 3", cfu = 9,
                targetGrade = 29.0, minAttendancePercent = 75, totalPlannedHours = 72.0, updatedAt = now
            ),
            SubjectEntity(
                id = "demo-u-so", careerId = uniCareerId, periodId = "demo-p-sem2",
                name = "Sistemi Operativi", shortCode = "SO", colorHex = "#F4511E",
                teacherName = "Prof. Greco", defaultRoom = "Aula C2", cfu = 9,
                targetGrade = 28.0, minAttendancePercent = 75, totalPlannedHours = 72.0, updatedAt = now
            ),
            SubjectEntity(
                id = "demo-u-ing", careerId = uniCareerId, periodId = "demo-p-sem1",
                name = "Idoneità Inglese B2", shortCode = "B2", colorHex = "#43A047",
                teacherName = "CLA", defaultRoom = "Centro Linguistico", cfu = 3,
                countsInAverage = false, targetGrade = 18.0, minAttendancePercent = 70,
                totalPlannedHours = 30.0, updatedAt = now
            ),
            SubjectEntity(
                id = "demo-u-ret", careerId = uniCareerId, periodId = "demo-p-sem2",
                name = "Reti di Calcolatori", shortCode = "RET", colorHex = "#039BE5",
                teacherName = "Prof. Villa", defaultRoom = "Aula B4", cfu = 6,
                targetGrade = 28.0, minAttendancePercent = 75, totalPlannedHours = 48.0, updatedAt = now
            )
        )

        val schoolGrades = listOf(
            SchoolGradeEntity("demo-g1", schoolCareerId, "demo-s-mat", "demo-p-trim", 7.25, "7+", GradeCategory.SCRITTO, 100.0, true, today.minusDays(28).toEpochDay(), "Funzioni esponenziali", updatedAt = now),
            SchoolGradeEntity("demo-g2", schoolCareerId, "demo-s-mat", "demo-p-trim", 8.50, "8½", GradeCategory.ORALE, 80.0, true, today.minusDays(14).toEpochDay(), "Logaritmi e disequazioni", updatedAt = now),
            SchoolGradeEntity("demo-g3", schoolCareerId, "demo-s-ita", "demo-p-trim", 7.00, "7", GradeCategory.SCRITTO, 100.0, true, today.minusDays(24).toEpochDay(), "Tema argomentativo", updatedAt = now),
            SchoolGradeEntity("demo-g4", schoolCareerId, "demo-s-ita", "demo-p-trim", 7.75, "8-", GradeCategory.ORALE, 100.0, true, today.minusDays(10).toEpochDay(), "Torquato Tasso", updatedAt = now),
            SchoolGradeEntity("demo-g5", schoolCareerId, "demo-s-fis", "demo-p-trim", 5.75, "6-", GradeCategory.SCRITTO, 100.0, true, today.minusDays(20).toEpochDay(), "Dinamica e attrito", updatedAt = now),
            SchoolGradeEntity("demo-g6", schoolCareerId, "demo-s-fis", "demo-p-trim", 6.50, "6½", GradeCategory.PRATICO, 50.0, true, today.minusDays(7).toEpochDay(), "Relazione piano inclinato", updatedAt = now),
            SchoolGradeEntity("demo-g7", schoolCareerId, "demo-s-ing", "demo-p-trim", 8.00, "8", GradeCategory.SCRITTO, 100.0, true, today.minusDays(18).toEpochDay(), "Reading & Use of English", updatedAt = now),
            SchoolGradeEntity("demo-g8", schoolCareerId, "demo-s-sto", "demo-p-trim", 7.50, "7½", GradeCategory.ORALE, 100.0, true, today.minusDays(12).toEpochDay(), "Rivoluzione industriale", updatedAt = now),
            SchoolGradeEntity("demo-g9", schoolCareerId, "demo-s-inf", "demo-p-trim", 9.00, "9", GradeCategory.PRATICO, 100.0, true, today.minusDays(9).toEpochDay(), "Algoritmi in Kotlin", updatedAt = now),
            SchoolGradeEntity("demo-g10", schoolCareerId, "demo-s-inf", "demo-p-trim", 8.75, "9-", GradeCategory.SCRITTO, 100.0, true, today.minusDays(3).toEpochDay(), "Strutture dati", updatedAt = now),
            SchoolGradeEntity("demo-g11", schoolCareerId, "demo-s-mat", "demo-p-trim", 6.00, "6", GradeCategory.PRATICO, 50.0, false, today.minusDays(5).toEpochDay(), "Esercitazione diagnostica", "Non fa media", updatedAt = now)
        )

        val uniExams = listOf(
            UniversityExamEntity("demo-e-alg", uniCareerId, "demo-u-alg", "demo-p-sem1", ExamStatus.SUPERATO, 30, true, false, 12, true, today.minusDays(65).toEpochDay(), "Progetto + orale", updatedAt = now),
            UniversityExamEntity("demo-e-an1", uniCareerId, "demo-u-an1", "demo-p-sem1", ExamStatus.SUPERATO, 26, false, false, 9, true, today.minusDays(45).toEpochDay(), "Appello invernale", updatedAt = now),
            UniversityExamEntity("demo-e-ing", uniCareerId, "demo-u-ing", "demo-p-sem1", ExamStatus.SUPERATO, null, false, true, 3, false, today.minusDays(30).toEpochDay(), "Certificazione B2 riconosciuta", updatedAt = now),
            UniversityExamEntity("demo-e-bd", uniCareerId, "demo-u-bd", "demo-p-sem2", ExamStatus.IN_CORSO_PARZIALI, null, false, false, 9, true, null, "Due esoneri completati", updatedAt = now),
            UniversityExamEntity("demo-e-so", uniCareerId, "demo-u-so", "demo-p-sem2", ExamStatus.PIANIFICATO, null, false, false, 9, true, today.plusDays(12).toEpochDay(), "1° appello estivo", updatedAt = now)
        )

        val partialExams = listOf(
            PartialExamEntity("demo-pe1", uniCareerId, "demo-e-bd", "1° Esonero (SQL & Algebra)", 27.0, 50.0, today.minusDays(22).toEpochDay(), updatedAt = now),
            PartialExamEntity("demo-pe2", uniCareerId, "demo-e-bd", "2° Esonero (Normalizzazione)", 29.0, 50.0, today.minusDays(6).toEpochDay(), updatedAt = now)
        )

        val todayDow = today.dayOfWeek.value
        val nextDow = if (todayDow >= 5) 1 else todayDow + 1
        val timetable = listOf(
            TimetableSlotEntity("demo-tt1", schoolCareerId, "demo-s-mat", null, todayDow, 8 * 60 + 15, 9 * 60 + 15, WeekPattern.EVERY_WEEK, "Aula 2B", "Sede Centrale", updatedAt = now),
            TimetableSlotEntity("demo-tt2", schoolCareerId, "demo-s-ita", null, todayDow, 9 * 60 + 15, 10 * 60 + 15, WeekPattern.EVERY_WEEK, "Aula 2B", "Sede Centrale", updatedAt = now),
            TimetableSlotEntity("demo-tt3", schoolCareerId, "demo-s-fis", null, todayDow, 10 * 60 + 30, 11 * 60 + 30, WeekPattern.WEEK_A, "Lab Fisica", "Ala Nord", updatedAt = now),
            TimetableSlotEntity("demo-tt4", schoolCareerId, "demo-s-inf", null, todayDow, 10 * 60 + 30, 11 * 60 + 30, WeekPattern.WEEK_B, "Lab 1", "Ala Est", updatedAt = now),
            TimetableSlotEntity("demo-tt5", schoolCareerId, "demo-s-ing", null, todayDow, 11 * 60 + 30, 12 * 60 + 30, WeekPattern.EVERY_WEEK, "Aula 2B", "Sede Centrale", updatedAt = now),
            TimetableSlotEntity("demo-tt6", schoolCareerId, "demo-s-sto", null, nextDow, 8 * 60 + 15, 9 * 60 + 15, WeekPattern.EVERY_WEEK, "Aula 2B", "Sede Centrale", updatedAt = now),
            TimetableSlotEntity("demo-tt7", schoolCareerId, "demo-s-mat", null, nextDow, 9 * 60 + 15, 10 * 60 + 15, WeekPattern.EVERY_WEEK, "Aula 2B", "Sede Centrale", updatedAt = now),
            TimetableSlotEntity("demo-tt8", schoolCareerId, "demo-s-inf", null, nextDow, 10 * 60 + 30, 12 * 60 + 30, WeekPattern.EVERY_WEEK, "Lab 1", "Ala Est", updatedAt = now),
            TimetableSlotEntity("demo-utt1", uniCareerId, "demo-u-bd", "demo-p-sem2", todayDow, 9 * 60, 11 * 60, WeekPattern.EVERY_WEEK, "Lab 3", "Edificio U1", updatedAt = now),
            TimetableSlotEntity("demo-utt2", uniCareerId, "demo-u-so", "demo-p-sem2", todayDow, 14 * 60, 16 * 60, WeekPattern.EVERY_WEEK, "Aula C2", "Edificio U2", updatedAt = now),
            TimetableSlotEntity("demo-utt3", uniCareerId, "demo-u-ret", "demo-p-sem2", nextDow, 10 * 60, 12 * 60, WeekPattern.WEEK_A, "Aula B4", "Edificio U1", updatedAt = now)
        )

        val events = listOf(
            AgendaEventEntity(
                id = "demo-ev-past", careerId = schoolCareerId, subjectId = "demo-s-fis",
                type = AgendaEventType.VERIFICA, title = "Verifica di Cinematica",
                description = "Moto parabolico e circolare uniforme",
                dateEpochDay = today.minusDays(1).toEpochDay(), startMinuteOfDay = 10 * 60 + 30,
                endMinuteOfDay = 11 * 60 + 30, isCompleted = true, updatedAt = now
            ),
            AgendaEventEntity(
                id = "demo-ev-1", careerId = schoolCareerId, subjectId = "demo-s-mat",
                type = AgendaEventType.VERIFICA, title = "Verifica su Limiti e Derivate",
                description = "Capitoli 12 e 13 del libro",
                dateEpochDay = today.plusDays(2).toEpochDay(), startMinuteOfDay = 8 * 60 + 15,
                endMinuteOfDay = 10 * 60 + 15, updatedAt = now
            ),
            AgendaEventEntity(
                id = "demo-ev-2", careerId = schoolCareerId, subjectId = "demo-s-sto",
                type = AgendaEventType.INTERROGAZIONE, title = "Interrogazione programmata",
                description = "Il Risorgimento italiano",
                dateEpochDay = today.plusDays(4).toEpochDay(), startMinuteOfDay = 8 * 60 + 15,
                endMinuteOfDay = 9 * 60 + 15, updatedAt = now
            ),
            AgendaEventEntity(
                id = "demo-ev-3", careerId = schoolCareerId, subjectId = "demo-s-ing",
                type = AgendaEventType.COMPITO, title = "Essay su AI e istruzione",
                description = "250 parole su Google Classroom",
                dateEpochDay = today.plusDays(1).toEpochDay(), updatedAt = now
            ),
            AgendaEventEntity(
                id = "demo-uev-1", careerId = uniCareerId, subjectId = "demo-u-bd",
                type = AgendaEventType.ESAME, title = "Verbalizzazione Basi di Dati",
                description = "Consegna progetto ER e colloquio",
                dateEpochDay = today.plusDays(5).toEpochDay(), startMinuteOfDay = 9 * 60 + 30,
                endMinuteOfDay = 11 * 60 + 30, updatedAt = now
            ),
            AgendaEventEntity(
                id = "demo-uev-2", careerId = uniCareerId, subjectId = "demo-u-so",
                type = AgendaEventType.ESAME, title = "Appello Sistemi Operativi",
                description = "Scritto su scheduling e semafori",
                dateEpochDay = today.plusDays(12).toEpochDay(), startMinuteOfDay = 14 * 60,
                endMinuteOfDay = 16 * 60, updatedAt = now
            )
        )

        val attendance = listOf(
            AttendanceRecordEntity("demo-att1", schoolCareerId, "demo-s-fis", today.minusDays(15).toEpochDay(), AttendanceType.ASSENZA, 2.0, false, "Visita medica da giustificare", updatedAt = now),
            AttendanceRecordEntity("demo-att2", schoolCareerId, "demo-s-mat", today.minusDays(8).toEpochDay(), AttendanceType.RITARDO, 0.5, true, "Ritardo treno", updatedAt = now),
            AttendanceRecordEntity("demo-att3", schoolCareerId, null, today.minusDays(22).toEpochDay(), AttendanceType.ASSENZA, 5.0, true, "Influenza", updatedAt = now),
            AttendanceRecordEntity("demo-uatt1", uniCareerId, "demo-u-bd", today.minusDays(10).toEpochDay(), AttendanceType.PRESENZA_LEZIONE, 2.0, true, updatedAt = now),
            AttendanceRecordEntity("demo-uatt2", uniCareerId, "demo-u-bd", today.minusDays(3).toEpochDay(), AttendanceType.PRESENZA_LEZIONE, 2.0, true, updatedAt = now),
            AttendanceRecordEntity("demo-uatt3", uniCareerId, "demo-u-so", today.minusDays(7).toEpochDay(), AttendanceType.ASSENZA, 2.0, false, "Assenza lezione", updatedAt = now)
        )

        val studySessions = listOf(
            StudySessionEntity("demo-ss1", schoolCareerId, "demo-s-mat", "demo-ev-1", today.minusDays(1).toEpochDay(), 50, 2, "Esercizi limiti notevoli", updatedAt = now),
            StudySessionEntity("demo-ss2", schoolCareerId, "demo-s-fis", null, today.minusDays(3).toEpochDay(), 25, 1, "Ripasso formule attrito", updatedAt = now),
            StudySessionEntity("demo-ss3", schoolCareerId, "demo-s-inf", null, today.minusDays(2).toEpochDay(), 75, 3, "Ripasso alberi binari", updatedAt = now),
            StudySessionEntity("demo-uss1", uniCareerId, "demo-u-bd", "demo-uev-1", today.minusDays(1).toEpochDay(), 100, 4, "Query SQL avanzate", updatedAt = now)
        )

        val agendas = listOf(
            AgendaBoardEntity("demo-ag-s-ver", schoolCareerId, "Verifiche & Interrogazioni", "#3949AB", "Prove scritte, orali e pratiche in classe", now),
            AgendaBoardEntity("demo-ag-s-comp", schoolCareerId, "Compiti & Progetti", "#00897B", "Consegne ed esercizi", now),
            AgendaBoardEntity("demo-ag-s-stu", schoolCareerId, "Piano di Studio", "#F4511E", "Ripasso personale", now),
            AgendaBoardEntity("demo-ag-u-app", uniCareerId, "Appelli & Esami", "#8E24AA", "Sessioni ufficiali ed esoneri", now),
            AgendaBoardEntity("demo-ag-u-lab", uniCareerId, "Progetti & Lab", "#00897B", "Consegne di laboratorio", now)
        )

        val linkedEvents = events.map { ev ->
            val agId = when {
                ev.careerId == schoolCareerId && ev.type.isGradable -> "demo-ag-s-ver"
                ev.careerId == schoolCareerId -> "demo-ag-s-comp"
                ev.type.isGradable -> "demo-ag-u-app"
                else -> "demo-ag-u-lab"
            }
            ev.copy(agendaId = agId, priority = if (ev.type.isGradable) 2 else 1)
        }

        val enrichedSubjects = (schoolSubjects + uniSubjects).map { s ->
            when (s.id) {
                "demo-s-mat" -> s.copy(building = "Sede Centrale", teacherEmail = "bianchi@liceo.edu.it", syllabusNotes = "1|Funzioni esponenziali e logaritmi\n1|Limiti notevoli\n0|Derivate e studio di funzione")
                "demo-s-fis" -> s.copy(building = "Ala Nord", syllabusNotes = "1|Dinamica e attrito\n1|Moto parabolico\n0|Lavoro ed energia")
                "demo-u-bd" -> s.copy(building = "Edificio U2", teacherEmail = "rinaldi@uni.it", syllabusNotes = "1|Algebra relazionale\n1|SQL avanzato\n0|Normalizzazione BCNF")
                else -> s
            }
        }

        val todos = listOf(
            StudentTodoEntity(
                id = "demo-todo-1",
                careerId = schoolCareerId,
                subjectId = "demo-s-mat",
                title = "Ripassare teoremi sui limiti notevoli",
                notes = "Pag. 214 es. 12-18 + scheda Classroom",
                dueDateEpochDay = today.toEpochDay(),
                priority = 2,
                isPinned = true,
                isCompleted = false,
                isBrainDump = false,
                estimatedMinutes = 45,
                actualMinutes = 20,
                scheduledStartMinute = 15 * 60,
                energyLevel = 2,
                subtasksText = "1|Ripassare tabella limiti notevoli\n0|Svolgere es. 12-15 pag. 214\n0|Controllare soluzioni su Classroom",
                updatedAt = now
            ),
            StudentTodoEntity(
                id = "demo-todo-2",
                careerId = schoolCareerId,
                subjectId = "demo-s-fis",
                title = "Giustificare assenza del lab fisica",
                notes = "Chiedere firma a casa",
                dueDateEpochDay = today.plusDays(1).toEpochDay(),
                priority = 1,
                isPinned = false,
                isCompleted = false,
                isBrainDump = false,
                estimatedMinutes = 15,
                scheduledStartMinute = 16 * 60 + 30,
                energyLevel = 0,
                updatedAt = now
            ),
            StudentTodoEntity(
                id = "demo-todo-bd1",
                careerId = schoolCareerId,
                subjectId = "demo-s-sto",
                title = "Schemi Risorgimento italiano",
                notes = "Mappa concettuale rapida da mettere in Timebox",
                dueDateEpochDay = null,
                priority = 1,
                isPinned = false,
                isCompleted = false,
                isBrainDump = true,
                estimatedMinutes = 40,
                energyLevel = 1,
                subtasksText = "0|Date principali 1848-1861\n0|Figure chiave (Cavour, Garibaldi, Mazzini)",
                updatedAt = now
            ),
            StudentTodoEntity(
                id = "demo-todo-bd2",
                careerId = schoolCareerId,
                subjectId = "demo-s-mat",
                title = "Comprare quaderno a quadretti + evidenziatore",
                notes = "",
                dueDateEpochDay = null,
                priority = 0,
                isPinned = false,
                isCompleted = false,
                isBrainDump = true,
                estimatedMinutes = 15,
                energyLevel = 0,
                updatedAt = now
            ),
            StudentTodoEntity(
                id = "demo-todo-3",
                careerId = schoolCareerId,
                subjectId = "demo-s-ing",
                title = "Rileggere essay su AI prima della consegna",
                notes = "Controllare 250 parole esatte",
                dueDateEpochDay = today.toEpochDay(),
                priority = 1,
                isPinned = false,
                isCompleted = true,
                estimatedMinutes = 30,
                actualMinutes = 25,
                energyLevel = 1,
                updatedAt = now
            ),
            StudentTodoEntity(
                id = "demo-utodo-1",
                careerId = uniCareerId,
                subjectId = "demo-u-bd",
                title = "Completare schema ER e normalizzazione BCNF",
                notes = "Esportare PDF per il colloquio",
                dueDateEpochDay = today.toEpochDay(),
                priority = 2,
                isPinned = true,
                isCompleted = false,
                estimatedMinutes = 60,
                actualMinutes = 30,
                scheduledStartMinute = 16 * 60,
                energyLevel = 2,
                subtasksText = "1|Revisione entità e cardinalità\n0|Verifica 3NF e BCNF\n0|Esportazione PDF",
                updatedAt = now
            ),
            StudentTodoEntity(
                id = "demo-utodo-2",
                careerId = uniCareerId,
                subjectId = "demo-u-so",
                title = "Esercizi su semafori e deadlock",
                notes = "Tracce appello 2025",
                dueDateEpochDay = null,
                priority = 1,
                isPinned = false,
                isCompleted = false,
                isBrainDump = true,
                estimatedMinutes = 45,
                energyLevel = 2,
                updatedAt = now
            )
        )

        return ValutaMiBackupPayload(
            schemaVersion = 5,
            careers = careers,
            agendas = agendas,
            periods = periods,
            subjects = enrichedSubjects,
            schoolGrades = schoolGrades,
            universityExams = uniExams,
            partialExams = partialExams,
            timetableSlots = timetable,
            agendaEvents = linkedEvents,
            attendanceRecords = attendance,
            studySessions = studySessions,
            todos = todos
        )
    }

    /**
     * Preset opzionale per test e demo del percorso Scuola Media (1ª–3ª).
     */
    fun buildScuolaMediaDemoPayload(): ValutaMiBackupPayload {
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val careerId = "demo-scuola-media"
        val p1 = "demo-sm-p1"
        val p2 = "demo-sm-p2"
        val academicYear = "${today.year - if (today.monthValue < 9) 1 else 0}/${today.year + if (today.monthValue >= 9) 1 else 0}"

        val career = CareerEntity(
            id = careerId,
            name = "2ª Media • Sez. B",
            type = CareerType.SCUOLA_MEDIA,
            academicYearLabel = academicYear,
            isActive = true,
            targetAverage = 8.0,
            schoolYearTier = SchoolYearTier.SCUOLA_MEDIA,
            updatedAt = now
        )
        val periods = listOf(
            AcademicPeriodEntity(p1, careerId, "1° Quadrimestre", today.minusMonths(3).toEpochDay(), today.plusDays(15).toEpochDay(), 0, updatedAt = now),
            AcademicPeriodEntity(p2, careerId, "2° Quadrimestre", today.plusDays(16).toEpochDay(), today.plusMonths(5).toEpochDay(), 1, updatedAt = now)
        )
        val subjects = listOf(
            SubjectEntity("demo-sm-ita", careerId, name = "Italiano", shortCode = "ITA", colorHex = "#3949AB", targetGrade = 8.0, updatedAt = now),
            SubjectEntity("demo-sm-mat", careerId, name = "Matematica", shortCode = "MAT", colorHex = "#E53935", targetGrade = 8.0, updatedAt = now),
            SubjectEntity("demo-sm-sci", careerId, name = "Scienze", shortCode = "SCI", colorHex = "#2E7D32", targetGrade = 8.0, updatedAt = now),
            SubjectEntity("demo-sm-sto", careerId, name = "Storia", shortCode = "STO", colorHex = "#8D6E63", targetGrade = 7.5, updatedAt = now),
            SubjectEntity("demo-sm-geo", careerId, name = "Geografia", shortCode = "GEO", colorHex = "#00897B", targetGrade = 7.5, updatedAt = now),
            SubjectEntity("demo-sm-ing", careerId, name = "Inglese", shortCode = "ING", colorHex = "#5E35B1", targetGrade = 8.5, updatedAt = now),
            SubjectEntity("demo-sm-fra", careerId, name = "Seconda lingua straniera", shortCode = "SL2", colorHex = "#F57C00", targetGrade = 7.5, updatedAt = now),
            SubjectEntity("demo-sm-tec", careerId, name = "Tecnologia", shortCode = "TEC", colorHex = "#0288D1", targetGrade = 8.0, updatedAt = now),
            SubjectEntity("demo-sm-art", careerId, name = "Arte e Immagine", shortCode = "ART", colorHex = "#D81B60", targetGrade = 8.5, updatedAt = now),
            SubjectEntity("demo-sm-mus", careerId, name = "Musica", shortCode = "MUS", colorHex = "#6D4C41", targetGrade = 8.5, updatedAt = now),
            SubjectEntity("demo-sm-edf", careerId, name = "Educazione Fisica", shortCode = "EDF", colorHex = "#43A047", targetGrade = 9.0, updatedAt = now),
            SubjectEntity("demo-sm-civ", careerId, name = "Educazione Civica", shortCode = "CIV", colorHex = "#1E88E5", targetGrade = 8.5, updatedAt = now)
        )
        val grades = listOf(
            SchoolGradeEntity("demo-sm-g1", careerId, "demo-sm-ita", p1, 8.5, "8½", GradeCategory.SCRITTO, 100.0, true, today.minusDays(18).toEpochDay(), "Tema descrittivo", updatedAt = now),
            SchoolGradeEntity("demo-sm-g2", careerId, "demo-sm-mat", p1, 7.25, "7+", GradeCategory.SCRITTO, 100.0, true, today.minusDays(12).toEpochDay(), "Frazioni e proporzioni", updatedAt = now),
            SchoolGradeEntity("demo-sm-g3", careerId, "demo-sm-ing", p1, 9.0, "9", GradeCategory.ORALE, 100.0, true, today.minusDays(7).toEpochDay(), "Dialogue & grammar", updatedAt = now),
            SchoolGradeEntity("demo-sm-g4", careerId, "demo-sm-tec", p1, 8.0, "8", GradeCategory.PRATICO, 100.0, true, today.minusDays(4).toEpochDay(), "Disegno assonometrico", updatedAt = now)
        )
        val agendas = listOf(
            AgendaBoardEntity("demo-sm-ag1", careerId, "Verifiche & Interrogazioni", "#3949AB", "Prove principali", updatedAt = now),
            AgendaBoardEntity("demo-sm-ag2", careerId, "Compiti & Progetti", "#00897B", "Consegne quotidiane", updatedAt = now)
        )
        val history = listOf(
            ActivityHistoryEntity(
                id = "demo-sm-h1",
                careerId = careerId,
                timestampMillis = now - 3_600_000L,
                category = "VOTO",
                actionTitle = "Voto aggiunto: Tecnologia 8",
                details = "Disegno assonometrico",
                entityId = "demo-sm-g4"
            )
        )
        return ValutaMiBackupPayload(
            schemaVersion = 5,
            careers = listOf(career),
            agendas = agendas,
            periods = periods,
            subjects = subjects,
            schoolGrades = grades,
            activityHistory = history
        )
    }
}
