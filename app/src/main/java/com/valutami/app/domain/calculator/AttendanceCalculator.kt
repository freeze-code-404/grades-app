package com.valutami.app.domain.calculator

import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.AttendanceType
import com.valutami.app.data.local.entities.SubjectEntity

data class SchoolAttendanceSummary(
    val totalAbsenceHours: Double,
    val totalDelays: Int,
    val totalEarlyExits: Int,
    val unjustifiedCount: Int,
    val subjectsNearLimit: List<SubjectEntity>
)

data class SubjectAttendanceStats(
    val subject: SubjectEntity,
    val absenceHours: Double,
    val presentHours: Double,
    val unjustifiedCount: Int,
    val attendancePercent: Double?,
    val isBelowThreshold: Boolean
)

object AttendanceCalculator {
    fun computeSchoolSummary(
        records: List<AttendanceRecordEntity>,
        subjects: List<SubjectEntity>
    ): SchoolAttendanceSummary {
        val totalAbs = records.filter { it.type == AttendanceType.ASSENZA }.sumOf { it.hoursOrSlots }
        val totalDelays = records.count { it.type == AttendanceType.RITARDO }
        val totalEarly = records.count { it.type == AttendanceType.USCITA_ANTICIPATA }
        val unjustified = records.count {
            (it.type == AttendanceType.ASSENZA || it.type == AttendanceType.RITARDO || it.type == AttendanceType.USCITA_ANTICIPATA) &&
                !it.isJustified
        }
        val nearLimit = subjects.filter { sub ->
            val subHours = records.filter { it.subjectId == sub.id && it.type == AttendanceType.ASSENZA }
                .sumOf { it.hoursOrSlots }
            sub.maxAbsencesCount > 0 && subHours >= sub.maxAbsencesCount * 0.75
        }
        return SchoolAttendanceSummary(totalAbs, totalDelays, totalEarly, unjustified, nearLimit)
    }

    fun computeSubjectStats(
        subject: SubjectEntity,
        records: List<AttendanceRecordEntity>,
        isUniversity: Boolean
    ): SubjectAttendanceStats {
        val subRecords = records.filter { it.subjectId == subject.id }
        val absenceHours = subRecords.filter { it.type == AttendanceType.ASSENZA }.sumOf { it.hoursOrSlots }
        val presentHours = subRecords.filter { it.type == AttendanceType.PRESENZA_LEZIONE }.sumOf { it.hoursOrSlots }
        val unjustified = subRecords.count {
            it.type != AttendanceType.PRESENZA_LEZIONE && !it.isJustified
        }

        return if (isUniversity) {
            val trackedTotal = presentHours + absenceHours
            val pct = when {
                trackedTotal > 0.0 -> (presentHours / trackedTotal) * 100.0
                subject.totalPlannedHours > 0.0 && absenceHours > 0.0 ->
                    (((subject.totalPlannedHours - absenceHours) / subject.totalPlannedHours) * 100.0).coerceIn(0.0, 100.0)
                else -> null
            }
            val below = pct != null && pct < subject.minAttendancePercent
            SubjectAttendanceStats(subject, absenceHours, presentHours, unjustified, pct, below)
        } else {
            val pct = if (subject.maxAbsencesCount > 0) {
                (((subject.maxAbsencesCount - absenceHours) / subject.maxAbsencesCount) * 100.0).coerceIn(0.0, 100.0)
            } else null
            val below = subject.maxAbsencesCount > 0 && absenceHours >= subject.maxAbsencesCount
            SubjectAttendanceStats(subject, absenceHours, presentHours, unjustified, pct, below)
        }
    }
}
