package com.valutami.app

import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.AttendanceType
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.local.entities.StudySessionEntity
import com.valutami.app.data.local.entities.ValutaMiBackupPayload
import com.valutami.app.domain.calculator.AttendanceCalculator
import com.valutami.app.domain.calculator.StudyAnalyticsCalculator
import com.valutami.app.domain.planner.StudyPlanGenerator
import com.valutami.app.system.SchoolGeofenceManager
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StudyPlanAndAnalyticsTest {

    @Test
    fun studyPlanGenerator_clampsAndCreatesGentleFinalDay() {
        val today = LocalDate.of(2026, 10, 15).toEpochDay()
        val oneDay = StudyPlanGenerator.generatePlan("Fisica", today + 1, 60, today)
        assertEquals(1, oneDay.size)
        assertEquals(60, oneDay.first().durationMinutes)

        val twoDays = StudyPlanGenerator.generatePlan("Storia", today + 2, 40, today)
        assertEquals(2, twoDays.size)
        assertEquals(40, twoDays[0].durationMinutes)
        assertEquals(30, twoDays[1].durationMinutes)

        val sixDays = StudyPlanGenerator.generatePlan("Rinascimento", today + 6, 45, today)
        assertEquals(6, sixDays.size)
        assertEquals(22, sixDays.last().durationMinutes)
        assertEquals(0, sixDays.last().energyLevel) // gentle rest day

        val clamped = StudyPlanGenerator.generatePlan("Maturità", today + 40, 45, today)
        assertEquals(14, clamped.size)
    }

    @Test
    fun attendanceCalculator_computesLegal25PercentLimit() {
        val today = LocalDate.of(2026, 10, 15)
        val records = listOf(
            AttendanceRecordEntity("a1", "c1", null, today.toEpochDay(), AttendanceType.ASSENZA, 100.0, true),
            AttendanceRecordEntity("a2", "c1", null, today.minusDays(1).toEpochDay(), AttendanceType.ASSENZA, 100.0, false),
            AttendanceRecordEntity("a3", "c1", null, today.minusMonths(1).toEpochDay(), AttendanceType.ASSENZA, 10.0, true),
            AttendanceRecordEntity("r1", "c1", null, today.toEpochDay(), AttendanceType.RITARDO, 0.5, false)
        )
        val summary = AttendanceCalculator.computeSchoolSummary(
            records = records,
            subjects = emptyList(),
            annualSchoolHours = 1000.0,
            maxAbsencePercent = 25.0,
            today = today
        )
        assertEquals(3, summary.totalAbsenceDays)
        assertEquals(2, summary.thisMonthAbsenceDays)
        assertEquals(210.0, summary.totalAbsenceHours, 0.01)
        assertEquals(21.0, summary.absenceHoursPercent, 0.01)
        assertEquals(40.0, summary.remainingSafeHours, 0.01)
        assertTrue(summary.isNearLegalLimit)
        assertFalse(summary.isOverLegalLimit)
    }

    @Test
    fun studyAnalytics_pagellaRoundingAndPlannedVsActualAndSubtasks() {
        assertEquals(8, StudyAnalyticsCalculator.autoPagellaGrade(7.50))
        assertEquals(7, StudyAnalyticsCalculator.autoPagellaGrade(7.49))
        assertEquals(9, StudyAnalyticsCalculator.resolvePagellaGrade(7.49, 9))
        assertEquals(0, StudyAnalyticsCalculator.autoPagellaGrade(0.0))

        val today = LocalDate.of(2026, 10, 15)
        val todayEpoch = today.toEpochDay()
        val todos = listOf(
            StudentTodoEntity("t1", "c1", title = "Limiti", dueDateEpochDay = todayEpoch, estimatedMinutes = 60, actualMinutes = 25, energyLevel = 2, subtasksText = "1|Teoria\n0|Esercizi"),
            StudentTodoEntity("t2", "c1", title = "Brain dump", isBrainDump = true, estimatedMinutes = 30, energyLevel = 0)
        )
        val events = listOf(
            AgendaEventEntity("e1", "c1", type = AgendaEventType.STUDIO, title = "Ripasso", dateEpochDay = todayEpoch, estimatedMinutes = 45, energyLevel = 2)
        )
        val sessions = listOf(
            StudySessionEntity("s1", "c1", dateEpochDay = todayEpoch, durationMinutes = 50)
        )
        val days = StudyAnalyticsCalculator.computePlannedVsActual(todos, events, sessions, daysCount = 3, today = today)
        assertEquals(3, days.size)
        assertEquals(105, days.last().plannedMinutes) // 60 todo + 45 event (brain dump excluded)
        assertEquals(50, days.last().actualMinutes)   // max(50 session, 25 todo)

        val energy = StudyAnalyticsCalculator.computeDailyEnergy(todos, events, todayEpoch)
        assertEquals(8, energy.totalEnergyPoints) // 4 + 4
        assertEquals(2, energy.highEnergyCount)
        assertEquals("Giornata intensa", energy.badgeLabel)

        val parsed = StudyAnalyticsCalculator.parseSubtasks("1|Teoria\n0|Esercizi")
        assertEquals(listOf(true to "Teoria", false to "Esercizi"), parsed)
        assertEquals("1|Teoria\n0|Esercizi", StudyAnalyticsCalculator.serializeSubtasks(parsed))
    }

    @Test
    fun geofenceDistance_haversineIsAccurate() {
        // Same point = 0m
        assertEquals(0.0, SchoolGeofenceManager.distanceMeters(45.4642, 9.1900, 45.4642, 9.1900), 0.1)
        // ~111m per 0.001 deg latitude
        val d = SchoolGeofenceManager.distanceMeters(45.4642, 9.1900, 45.4652, 9.1900)
        assertTrue("Expected ~111m but got $d", d in 105.0..118.0)
    }

    @Test
    fun backupPayload_deserializesV3JsonWithoutNewV4Fields() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val legacyV3Json = """{"schemaVersion":3,"careers":[{"id":"c1","name":"Liceo","type":"SCUOLA","academicYearLabel":"2026/27"}]}"""
        val decoded = json.decodeFromString(ValutaMiBackupPayload.serializer(), legacyV3Json)
        assertEquals(1, decoded.careers.size)
        assertEquals(1050.0, decoded.careers.first().annualSchoolHours, 0.01)
        assertEquals(25.0, decoded.careers.first().maxAbsencePercent, 0.01)
    }
}
