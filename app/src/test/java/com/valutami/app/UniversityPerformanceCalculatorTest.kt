package com.valutami.app.domain.calculator

import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.ExamStatus
import com.valutami.app.data.local.entities.PartialExamEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.UniversityExamEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class UniversityPerformanceCalculatorTest {

    private val uniCareer = CareerEntity(
        id = "u1",
        name = "Informatica",
        type = CareerType.UNIVERSITA,
        academicYearLabel = "2026/2027",
        lodeValue = 30.0,
        totalTargetCfu = 180,
        degreeBaseMultiplier = 110.0 / 30.0,
        estimatedThesisPoints = 4.0,
        estimatedBonusPoints = 1.0
    )

    private val subjects = listOf(
        SubjectEntity("s1", "u1", null, "Algoritmi", "ASD", "#3949AB", cfu = 12),
        SubjectEntity("s2", "u1", null, "Analisi", "AN1", "#00897B", cfu = 6),
        SubjectEntity("s3", "u1", null, "Inglese B2", "B2", "#43A047", cfu = 3, countsInAverage = false)
    )

    private val exams = listOf(
        UniversityExamEntity("e1", "u1", "s1", null, ExamStatus.SUPERATO, 30, true, false, 12, true, 1L),
        UniversityExamEntity("e2", "u1", "s2", null, ExamStatus.SUPERATO, 24, false, false, 6, true, 2L),
        UniversityExamEntity("e3", "u1", "s3", null, ExamStatus.SUPERATO, null, false, true, 3, false, 3L)
    )

    @Test
    fun weightedArithmeticAndCfuWithIdoneita() {
        val summary = UniversityPerformanceCalculator.computeSummary(uniCareer, subjects, exams, emptyList())
        assertEquals(21, summary.earnedCfu)
        assertEquals(18, summary.countedCfu)
        assertEquals(28.0, summary.weightedAverage!!, 0.001)
        assertEquals(27.0, summary.arithmeticAverage!!, 0.001)
        assertEquals(28.0 * (110.0 / 30.0), summary.baseDegreeGrade!!, 0.01)
        assertEquals(28.0 * (110.0 / 30.0) + 5.0, summary.projectedDegreeGrade!!, 0.01)
    }

    @Test
    fun customLodeValueChangesWeightedAverage() {
        val lode33Career = uniCareer.copy(lodeValue = 33.0)
        val summary = UniversityPerformanceCalculator.computeSummary(lode33Career, subjects, exams, emptyList())
        // (33*12 + 24*6) / 18 = (396 + 144) / 18 = 30.0
        assertEquals(30.0, summary.weightedAverage!!, 0.001)
    }

    @Test
    fun partialExamsProposalAndRequiredScore() {
        val partials = listOf(
            PartialExamEntity("p1", "u1", "e1", "1° Esonero", 26.0, 50.0, 1L)
        )
        val proposal = UniversityPerformanceCalculator.computePartialProposal(partials)
        assertEquals(26.0, proposal.average!!, 0.001)
        assertEquals(50.0, proposal.remainingWeightPercent, 0.001)

        val required = UniversityPerformanceCalculator.requiredScoreForRemainingPartial(partials, 28.0)!!
        assertEquals(30.0, required, 0.001)
    }

    @Test
    fun whatIfAndTargetGpaCalculation() {
        val (simWeighted, _) = UniversityPerformanceCalculator.simulateWhatIf(
            uniCareer, exams, listOf(30.0 to 18)
        )
        assertEquals(29.0, simWeighted!!, 0.001)

        val needed = UniversityPerformanceCalculator.requiredAverageForTargetGpa(28.0, 18, 18, 29.0)!!
        assertEquals(30.0, needed, 0.001)
    }

    @Test
    fun evaluatePartialAndGpaTargetsReportReachedProperly() {
        val partials = listOf(PartialExamEntity("p1", "u1", "e1", "1° Esonero", 29.0, 50.0, 1L))
        val pEval = UniversityPerformanceCalculator.evaluatePartialTarget(partials, 27.0)
        assertEquals(true, pEval.isTargetReached)
        assertEquals(true, pEval.message.contains("Obiettivo raggiunto"))

        val gEval = UniversityPerformanceCalculator.evaluateGpaTarget(28.5, 60, 120, 28.0)
        assertEquals(true, gEval.isTargetReached)
        assertEquals(true, gEval.message.contains("Obiettivo raggiunto"))
    }
}
