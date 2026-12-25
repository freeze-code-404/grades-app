package com.valutami.app.domain.calculator

import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.AttendanceType
import com.valutami.app.data.local.entities.SubjectEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceCalculatorTest {

    private val subject = SubjectEntity(
        id = "s1", careerId = "c1", name = "Fisica", shortCode = "FIS",
        colorHex = "#00897B", maxAbsencesCount = 10, minAttendancePercent = 75
    )

    @Test
    fun schoolAttendanceDetectsUnjustifiedAndNearLimit() {
        val records = listOf(
            AttendanceRecordEntity("a1", "c1", "s1", 1L, AttendanceType.ASSENZA, 8.0, false),
            AttendanceRecordEntity("a2", "c1", "s1", 2L, AttendanceType.RITARDO, 0.5, true)
        )
        val summary = AttendanceCalculator.computeSchoolSummary(records, listOf(subject))
        assertEquals(8.0, summary.totalAbsenceHours, 0.001)
        assertEquals(1, summary.totalDelays)
        assertEquals(1, summary.unjustifiedCount)
        assertEquals(1, summary.subjectsNearLimit.size)
    }

    @Test
    fun universityAttendanceComputesPercentageAndThreshold() {
        val okRecords = listOf(
            AttendanceRecordEntity("a1", "c1", "s1", 1L, AttendanceType.PRESENZA_LEZIONE, 8.0, true),
            AttendanceRecordEntity("a2", "c1", "s1", 2L, AttendanceType.ASSENZA, 2.0, false)
        )
        val okStats = AttendanceCalculator.computeSubjectStats(subject, okRecords, isUniversity = true)
        assertEquals(80.0, okStats.attendancePercent!!, 0.001)
        assertFalse(okStats.isBelowThreshold)

        val lowRecords = listOf(
            AttendanceRecordEntity("a3", "c1", "s1", 1L, AttendanceType.PRESENZA_LEZIONE, 6.0, true),
            AttendanceRecordEntity("a4", "c1", "s1", 2L, AttendanceType.ASSENZA, 4.0, false)
        )
        val lowStats = AttendanceCalculator.computeSubjectStats(subject, lowRecords, isUniversity = true)
        assertEquals(60.0, lowStats.attendancePercent!!, 0.001)
        assertTrue(lowStats.isBelowThreshold)
    }
}
