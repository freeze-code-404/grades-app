package com.valutami.app.domain.calculator

import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.ExamStatus
import com.valutami.app.data.local.entities.PartialExamEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.UniversityExamEntity
import kotlin.math.roundToInt

data class PartialProposal(
    val average: Double?,
    val roundedGrade: Int?,
    val totalWeightPercent: Double,
    val remainingWeightPercent: Double
)

data class UniversityCareerSummary(
    val weightedAverage: Double?,
    val arithmeticAverage: Double?,
    val earnedCfu: Int,
    val countedCfu: Int,
    val passedExamsCount: Int,
    val plannedExamsCount: Int,
    val baseDegreeGrade: Double?,
    val projectedDegreeGrade: Double?,
    val trendPoints: List<TrendPoint>,
    val gradeDistribution: Map<Int, Int>
)

object UniversityPerformanceCalculator {

    fun effectiveExamValue(exam: UniversityExamEntity, lodeValue: Double): Double? {
        if (exam.status != ExamStatus.SUPERATO || exam.isIdoneita || !exam.countsInAverage) return null
        val g = exam.grade ?: return null
        return if (exam.isLode && g == 30) lodeValue else g.toDouble()
    }

    fun computeSummary(
        career: CareerEntity,
        subjects: List<SubjectEntity>,
        exams: List<UniversityExamEntity>,
        partialExams: List<PartialExamEntity>
    ): UniversityCareerSummary {
        val passed = exams.filter { it.status == ExamStatus.SUPERATO }
        val earnedCfu = passed.sumOf { it.cfu }
        val counted = passed.mapNotNull { exam ->
            effectiveExamValue(exam, career.lodeValue)?.let { value -> value to exam }
        }
        val countedCfu = counted.sumOf { it.second.cfu }
        val weightedAvg = if (countedCfu > 0) {
            counted.sumOf { (v, e) -> v * e.cfu } / countedCfu.toDouble()
        } else null
        val arithAvg = if (counted.isNotEmpty()) {
            counted.map { it.first }.average()
        } else null

        val baseDegree = weightedAvg?.let {
            (it * career.degreeBaseMultiplier + career.degreeBaseOffset).coerceIn(0.0, 110.0)
        }
        val projected = baseDegree?.let {
            (it + career.estimatedThesisPoints + career.estimatedBonusPoints).coerceIn(0.0, 113.0)
        }

        // Serie storica media ponderata
        val sortedCounted = counted.sortedBy { it.second.dateEpochDay ?: 0L }
        var runWeightedSum = 0.0
        var runCfu = 0
        val subjectMap = subjects.associateBy { it.id }
        val trend = sortedCounted.map { (v, e) ->
            runWeightedSum += v * e.cfu
            runCfu += e.cfu
            val label = subjectMap[e.subjectId]?.shortCode ?: "${e.grade ?: ""}"
            TrendPoint(e.dateEpochDay ?: 0L, label, runWeightedSum / runCfu.toDouble())
        }

        val distribution = (18..30).associateWith { bucket ->
            passed.count { !it.isIdoneita && it.grade == bucket }
        }

        return UniversityCareerSummary(
            weightedAverage = weightedAvg,
            arithmeticAverage = arithAvg,
            earnedCfu = earnedCfu,
            countedCfu = countedCfu,
            passedExamsCount = passed.size,
            plannedExamsCount = exams.count { it.status != ExamStatus.SUPERATO } +
                (subjects.size - exams.map { it.subjectId }.distinct().size).coerceAtLeast(0),
            baseDegreeGrade = baseDegree,
            projectedDegreeGrade = projected,
            trendPoints = trend,
            gradeDistribution = distribution
        )
    }

    fun computePartialProposal(partials: List<PartialExamEntity>): PartialProposal {
        val valid = partials.filter { it.weightPercent > 0.0 }
        if (valid.isEmpty()) return PartialProposal(null, null, 0.0, 100.0)
        val totalW = valid.sumOf { it.weightPercent }
        val avg = valid.sumOf { it.score * it.weightPercent } / totalW
        return PartialProposal(
            average = avg,
            roundedGrade = avg.roundToInt().coerceIn(0, 30),
            totalWeightPercent = totalW,
            remainingWeightPercent = (100.0 - totalW).coerceAtLeast(0.0)
        )
    }

    fun requiredScoreForRemainingPartial(
        partials: List<PartialExamEntity>,
        targetScore: Double
    ): Double? {
        val totalW = partials.sumOf { it.weightPercent }
        val remainingW = 100.0 - totalW
        if (remainingW <= 0.0) return null
        val currentSum = partials.sumOf { it.score * it.weightPercent }
        return (targetScore * 100.0 - currentSum) / remainingW
    }

    fun simulateWhatIf(
        career: CareerEntity,
        exams: List<UniversityExamEntity>,
        hypotheticalExams: List<Pair<Double, Int>> // (voto, cfu)
    ): Pair<Double?, Double?> {
        val counted = exams.mapNotNull { exam ->
            effectiveExamValue(exam, career.lodeValue)?.let { it to exam.cfu }
        }
        val baseSum = counted.sumOf { (v, cfu) -> v * cfu }
        val baseCfu = counted.sumOf { it.second }
        val extraSum = hypotheticalExams.sumOf { (v, cfu) -> v * cfu }
        val extraCfu = hypotheticalExams.sumOf { it.second }
        val totalCfu = baseCfu + extraCfu
        if (totalCfu <= 0) return null to null
        val newWeighted = (baseSum + extraSum) / totalCfu.toDouble()
        val newProjected = (newWeighted * career.degreeBaseMultiplier + career.degreeBaseOffset +
            career.estimatedThesisPoints + career.estimatedBonusPoints).coerceIn(0.0, 113.0)
        return newWeighted to newProjected
    }

    fun requiredAverageForTargetGpa(
        currentWeightedAverage: Double,
        currentCountedCfu: Int,
        remainingCfu: Int,
        targetAverage: Double
    ): Double? {
        if (remainingCfu <= 0) return null
        return (targetAverage * (currentCountedCfu + remainingCfu) - currentWeightedAverage * currentCountedCfu) /
            remainingCfu.toDouble()
    }
}
