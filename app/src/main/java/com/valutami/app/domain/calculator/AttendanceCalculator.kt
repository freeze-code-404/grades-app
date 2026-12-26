package com.valutami.app.domain.calculator

import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.AttendanceType
import com.valutami.app.data.local.entities.SubjectEntity
import java.time.LocalDate

data class SchoolAttendanceSummary(
    val totalAbsenceHours: Double,
    val totalDelays: Int,
    val totalEarlyExits: Int,
    val unjustifiedCount: Int,
    val subjectsNearLimit: List<SubjectEntity>,
    val totalAbsenceDays: Int = 0,
    val thisMonthAbsenceDays: Int = 0,
    val absenceDaysPercent: Double = 0.0,
    val annualSchoolHours: Double = 1050.0,
    val maxAbsencePercent: Double = 25.0,
    val absenceHoursPercent: Double = 0.0,
    val remainingSafeHours: Double = 262.5,
    val isNearLegalLimit: Boolean = false,
    val isOverLegalLimit: Boolean = false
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
        subjects: List<SubjectEntity>,
        annualSchoolHours: Double = 1050.0,
        maxAbsencePercent: Double = 25.0,
        today: LocalDate = LocalDate.now()
    ): SchoolAttendanceSummary {
        val safeAnnualHours = annualSchoolHours.coerceAtLeast(100.0)
        val safeMaxPct = maxAbsencePercent.coerceIn(5.0, 60.0)

        val absences = records.filter { it.type == AttendanceType.ASSENZA }
        val totalAbs = absences.sumOf { it.hoursOrSlots }
        val totalDelays = records.count { it.type == AttendanceType.RITARDO }
        val totalEarly = records.count { it.type == AttendanceType.USCITA_ANTICIPATA }
        val unjustified = records.count {
            (it.type == AttendanceType.ASSENZA || it.type == AttendanceType.RITARDO || it.type == AttendanceType.USCITA_ANTICIPATA) &&
                !it.isJustified
        }
        val nearLimit = subjects.filter { sub ->
            val subHours = absences.filter { it.subjectId == sub.id }
                .sumOf { it.hoursOrSlots }
            sub.maxAbsencesCount > 0 && subHours >= sub.maxAbsencesCount * 0.75
        }

        val distinctDays = absences.map { it.dateEpochDay }.distinct()
        val totalAbsenceDays = distinctDays.size
        val thisMonthAbsenceDays = distinctDays.count { epoch ->
            val date = LocalDate.ofEpochDay(epoch)
            date.year == today.year && date.monthValue == today.monthValue
        }
        val absenceDaysPercent = ((totalAbsenceDays.toDouble() / 200.0) * 100.0).coerceIn(0.0, 100.0)
        val absenceHoursPercent = ((totalAbs / safeAnnualHours) * 100.0).coerceAtLeast(0.0)
        val maxAllowedHours = safeAnnualHours * (safeMaxPct / 100.0)
        val remainingSafeHours = (maxAllowedHours - totalAbs).coerceAtLeast(0.0)

        return SchoolAttendanceSummary(
            totalAbsenceHours = totalAbs,
            totalDelays = totalDelays,
            totalEarlyExits = totalEarly,
            unjustifiedCount = unjustified,
            subjectsNearLimit = nearLimit,
            totalAbsenceDays = totalAbsenceDays,
            thisMonthAbsenceDays = thisMonthAbsenceDays,
            absenceDaysPercent = absenceDaysPercent,
            annualSchoolHours = safeAnnualHours,
            maxAbsencePercent = safeMaxPct,
            absenceHoursPercent = absenceHoursPercent,
            remainingSafeHours = remainingSafeHours,
            isNearLegalLimit = absenceHoursPercent >= safeMaxPct * 0.75,
            isOverLegalLimit = absenceHoursPercent > safeMaxPct
        )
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
