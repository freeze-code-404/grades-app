package com.valutami.app.domain.calculator

import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.ExamStatus
import com.valutami.app.data.local.entities.PartialExamEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.UniversityExamEntity
import java.util.Locale
import kotlin.math.roundToInt

data class PartialProposal(
    val average: Double?,
    val roundedGrade: Int?,
    val totalWeightPercent: Double,
    val remainingWeightPercent: Double
)

data class TargetEvaluationResult(
    val isTargetReached: Boolean,
    val requiredAverage: Double?,
    val currentAverage: Double?,
    val delta: Double?,
    val message: String,
    val secondaryHint: String = ""
)

data class UniversityCareerSummary(
    val weightedAverage: Double?,
    val arithmeticAverage: Double?,
    val earnedCfu: Int,
    val countedCfu: Int,
    val passedExamsCount: Int,
    val plannedExamsCount: Int,
    val minGrade: Int? = null,
    val maxGrade: Int? = null,
    val medianGrade: Double? = null,
    val lodeCount: Int = 0,
    val highGradesCount: Int = 0,
    val targetsReachedCount: Int = 0,
    val baseDegreeGrade: Double?,
    val projectedDegreeGrade: Double?,
    val trendPoints: List<TrendPoint>,
    val gradeDistribution: Map<Int, Int>
)

object UniversityPerformanceCalculator {

    private fun fmt(v: Double): String = String.format(Locale.ITALY, "%.2f", v)

    private fun medianOf(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }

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

        val numericGrades = passed.filter { !it.isIdoneita }.mapNotNull { it.grade }
        val lodeCount = passed.count { it.isLode && !it.isIdoneita }
        val highCount = numericGrades.count { it >= 28 }

        val subjectMap = subjects.associateBy { it.id }
        val targetsReached = passed.count { exam ->
            if (exam.isIdoneita) return@count true
            val subTarget = subjectMap[exam.subjectId]?.targetGrade ?: return@count false
            val eff = effectiveExamValue(exam, career.lodeValue) ?: return@count false
            eff + 1e-6 >= subTarget
        }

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
        val trend = sortedCounted.map { (v, e) ->
            runWeightedSum += v * e.cfu
            runCfu += e.cfu
            val label = subjectMap[e.subjectId]?.shortCode ?: "${e.grade ?: ""}"
            TrendPoint(
                epochDay = e.dateEpochDay ?: 0L,
                label = label,
                value = runWeightedSum / runCfu.toDouble(),
                singleValue = v,
                subjectLabel = label
            )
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
            minGrade = numericGrades.minOrNull(),
            maxGrade = numericGrades.maxOrNull(),
            medianGrade = medianOf(numericGrades.map { it.toDouble() }),
            lodeCount = lodeCount,
            highGradesCount = highCount,
            targetsReachedCount = targetsReached,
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

    fun evaluatePartialTarget(
        partials: List<PartialExamEntity>,
        targetScore: Double
    ): TargetEvaluationResult {
        val proposal = computePartialProposal(partials)
        val avg = proposal.average
        if (avg == null) {
            return TargetEvaluationResult(
                isTargetReached = false,
                requiredAverage = targetScore,
                currentAverage = null,
                delta = null,
                message = "Inserisci almeno una prova parziale per stimare l'obiettivo."
            )
        }
        val req = requiredScoreForRemainingPartial(partials, targetScore)
        val delta = avg - targetScore
        if (avg + 1e-6 >= targetScore) {
            val safeDelta = delta.coerceAtLeast(0.0)
            return TargetEvaluationResult(
                isTargetReached = true,
                requiredAverage = req,
                currentAverage = avg,
                delta = safeDelta,
                message = "Obiettivo raggiunto! Media parziali ${fmt(avg)} (+${fmt(safeDelta)} su ${fmt(targetScore)}).",
                secondaryHint = if (req != null && proposal.remainingWeightPercent > 0.0) {
                    if (req <= 18.0) "Obiettivo al sicuro nel restante ${proposal.remainingWeightPercent.toInt()}%!"
                    else "Per mantenerlo nel restante ${proposal.remainingWeightPercent.toInt()}% basta almeno ${fmt(req)}."
                } else "Tutte le prove parziali sono state registrate."
            )
        }
        val msg = when {
            req == null -> "Volevi ${targetScore.toInt()}: la media dei parziali è ${fmt(avg)}."
            req <= 30.0 -> "Per ${targetScore.toInt()} ti serve almeno ${fmt(req)} nel restante ${proposal.remainingWeightPercent.toInt()}%."
            else -> "A ${targetScore.toInt()} non si arriva più: puntando a 30 nel resto puoi ancora migliorare."
        }
        return TargetEvaluationResult(
            isTargetReached = false,
            requiredAverage = req,
            currentAverage = avg,
            delta = delta,
            message = msg,
            secondaryHint = if (req == null) "" else "Finora la media dei parziali è ${fmt(avg)}."
        )
    }

    fun evaluateGpaTarget(
        currentWeightedAverage: Double?,
        currentCountedCfu: Int,
        remainingCfu: Int,
        targetAverage: Double
    ): TargetEvaluationResult {
        if (currentWeightedAverage == null) {
            return TargetEvaluationResult(
                isTargetReached = false,
                requiredAverage = targetAverage,
                currentAverage = null,
                delta = null,
                message = "Registra il primo esame per attivare il calcolo obiettivo."
            )
        }
        val req = requiredAverageForTargetGpa(currentWeightedAverage, currentCountedCfu, remainingCfu, targetAverage)
        val delta = currentWeightedAverage - targetAverage
        if (currentWeightedAverage + 1e-6 >= targetAverage) {
            val safeDelta = delta.coerceAtLeast(0.0)
            return TargetEvaluationResult(
                isTargetReached = true,
                requiredAverage = req,
                currentAverage = currentWeightedAverage,
                delta = safeDelta,
                message = "Obiettivo raggiunto! Media ${fmt(currentWeightedAverage)} (+${fmt(safeDelta)} su ${fmt(targetAverage)}).",
                secondaryHint = if (req != null && remainingCfu > 0) {
                    if (req <= 18.0) "Media blindata anche con voti da 18 sui restanti $remainingCfu CFU."
                    else "Per mantenerla sui restanti $remainingCfu CFU basta una media di ${fmt(req)}."
                } else "Tutti i CFU previsti sono stati completati."
            )
        }
        return TargetEvaluationResult(
            isTargetReached = false,
            requiredAverage = req,
            currentAverage = currentWeightedAverage,
            delta = delta,
            message = when {
                req == null -> "Media attuale ${fmt(currentWeightedAverage)} (${fmt(delta)} su ${fmt(targetAverage)})."
                req <= 30.0 -> "Per chiudere con media ${fmt(targetAverage)} sui restanti $remainingCfu CFU serve ${fmt(req)}."
                else -> "Servirebbe una media di ${fmt(req)} sui restanti $remainingCfu CFU (oltre il 30)."
            },
            secondaryHint = "Media attuale: ${fmt(currentWeightedAverage)}"
        )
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
