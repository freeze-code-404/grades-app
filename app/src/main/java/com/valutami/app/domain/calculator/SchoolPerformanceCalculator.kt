package com.valutami.app.domain.calculator

import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CategoryAverageMode
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.SchoolYearTier
import com.valutami.app.data.local.entities.SubjectEntity
import kotlin.math.ceil
import kotlin.math.round

data class TrendPoint(
    val epochDay: Long,
    val label: String,
    val value: Double
)

data class SchoolSubjectStats(
    val subject: SubjectEntity,
    val overallAverage: Double?,
    val writtenAverage: Double?,
    val oralAverage: Double?,
    val practicalAverage: Double?,
    val gradeCount: Int,
    val totalWeight: Double,
    val weightedSum: Double,
    val isSufficient: Boolean?,
    val gapToTarget: Double?
)

data class CreditEstimate(
    val roundedAverage: Double,
    val minCredits: Int,
    val maxCredits: Int,
    val bandLabel: String
)

data class SchoolCareerSummary(
    val overallAverage: Double?,
    val insufficientSubjectsCount: Int,
    val subjectStats: List<SchoolSubjectStats>,
    val trendPoints: List<TrendPoint>,
    val gradeDistribution: Map<Int, Int>,
    val creditEstimate: CreditEstimate?
)

data class RequiredGradeResult(
    val requiredScore: Double,
    val isAchievableInOneTest: Boolean,
    val suggestedCountToReach: Int,
    val message: String
)

data class ScrutinioRow(
    val subject: SubjectEntity,
    val computedAverage: Double?,
    val proposedFinalGrade: Int
)

object SchoolPerformanceCalculator {

    fun computeWeightedAverage(grades: List<SchoolGradeEntity>): Double? {
        val valid = grades.filter { it.countsInAverage && it.weightPercent > 0.0 }
        if (valid.isEmpty()) return null
        val totalWeight = valid.sumOf { it.weightPercent / 100.0 }
        if (totalWeight <= 0.0) return null
        return valid.sumOf { it.numericValue * (it.weightPercent / 100.0) } / totalWeight
    }

    fun computeSubjectStats(
        career: CareerEntity,
        subject: SubjectEntity,
        allGrades: List<SchoolGradeEntity>,
        periodId: String? = null
    ): SchoolSubjectStats {
        val subjectGrades = allGrades.filter {
            it.subjectId == subject.id && (periodId == null || it.periodId == periodId)
        }
        val written = computeWeightedAverage(subjectGrades.filter { it.category == GradeCategory.SCRITTO })
        val oral = computeWeightedAverage(subjectGrades.filter { it.category == GradeCategory.ORALE })
        val practical = computeWeightedAverage(subjectGrades.filter { it.category == GradeCategory.PRATICO })

        val counting = subjectGrades.filter { it.countsInAverage && it.weightPercent > 0.0 }
        val totalW = counting.sumOf { it.weightPercent / 100.0 }
        val weightedSum = counting.sumOf { it.numericValue * (it.weightPercent / 100.0) }

        val overall = when (career.categoryAverageMode) {
            CategoryAverageMode.UNIFIED_WEIGHTED -> computeWeightedAverage(subjectGrades)
            CategoryAverageMode.MEAN_OF_CATEGORIES -> {
                val cats = listOfNotNull(written, oral, practical)
                if (cats.isEmpty()) null else cats.average()
            }
        }

        return SchoolSubjectStats(
            subject = subject,
            overallAverage = overall,
            writtenAverage = written,
            oralAverage = oral,
            practicalAverage = practical,
            gradeCount = subjectGrades.size,
            totalWeight = totalW,
            weightedSum = weightedSum,
            isSufficient = overall?.let { it >= career.passingGrade },
            gapToTarget = overall?.let { it - subject.targetGrade }
        )
    }

    fun computeSummary(
        career: CareerEntity,
        subjects: List<SubjectEntity>,
        grades: List<SchoolGradeEntity>,
        periodId: String? = null
    ): SchoolCareerSummary {
        val stats = subjects.map { computeSubjectStats(career, it, grades, periodId) }
        val subjectAverages = stats.mapNotNull { it.overallAverage }
        val overallAverage = if (subjectAverages.isNotEmpty()) subjectAverages.average() else null
        val insufficient = stats.count { it.overallAverage != null && it.overallAverage < career.passingGrade }

        // Cronologia media cumulativa
        val filteredGrades = grades
            .filter { (periodId == null || it.periodId == periodId) && it.countsInAverage && it.weightPercent > 0.0 }
            .sortedBy { it.dateEpochDay }
        var runSum = 0.0
        var runW = 0.0
        val trend = filteredGrades.map { g ->
            val w = g.weightPercent / 100.0
            runSum += g.numericValue * w
            runW += w
            TrendPoint(g.dateEpochDay, g.displayLabel, runSum / runW)
        }

        // Istogramma distribuzione voti (1..10)
        val distribution = (1..10).associateWith { bucket ->
            grades.count {
                (periodId == null || it.periodId == periodId) &&
                    it.countsInAverage &&
                    round(it.numericValue).toInt().coerceIn(1, 10) == bucket
            }
        }

        val scrutinioRows = stats.filter { it.overallAverage != null }.map {
            ScrutinioRow(it.subject, it.overallAverage, round(it.overallAverage!!).toInt().coerceIn(1, 10))
        }
        val creditEstimate = if (scrutinioRows.isNotEmpty()) {
            estimateCredits(career.schoolYearTier, scrutinioRows.map { it.proposedFinalGrade }.average())
        } else null

        return SchoolCareerSummary(
            overallAverage = overallAverage,
            insufficientSubjectsCount = insufficient,
            subjectStats = stats,
            trendPoints = trend,
            gradeDistribution = distribution,
            creditEstimate = creditEstimate
        )
    }

    /**
     * Formula: v_req = (T * (W + w_new) - S) / w_new
     */
    fun calculateRequiredGrade(
        currentWeightedSum: Double,
        currentTotalWeight: Double,
        targetAverage: Double,
        nextWeightPercent: Double = 100.0
    ): RequiredGradeResult {
        val wNew = (nextWeightPercent / 100.0).coerceAtLeast(0.01)
        if (currentTotalWeight <= 0.0) {
            val req = targetAverage.coerceIn(1.0, 10.0)
            return RequiredGradeResult(
                requiredScore = req,
                isAchievableInOneTest = true,
                suggestedCountToReach = 1,
                message = "Serve almeno ${String.format(java.util.Locale.ITALY, "%.2f", req)} alla prossima prova."
            )
        }
        val req = (targetAverage * (currentTotalWeight + wNew) - currentWeightedSum) / wNew
        return when {
            req <= 1.0 -> RequiredGradeResult(
                requiredScore = req,
                isAchievableInOneTest = true,
                suggestedCountToReach = 1,
                message = "Obiettivo già al sicuro! Anche con 1.00 mantieni la media."
            )
            req <= 10.0 -> RequiredGradeResult(
                requiredScore = req,
                isAchievableInOneTest = true,
                suggestedCountToReach = 1,
                message = "Ti serve almeno ${String.format(java.util.Locale.ITALY, "%.2f", req)} (peso ${nextWeightPercent.toInt()}%)."
            )
            else -> {
                // Quante prove da 9.0 servono al massimo per superare l'obiettivo?
                val assumedScore = 9.0
                val n = if (assumedScore > targetAverage) {
                    ceil((targetAverage * currentTotalWeight - currentWeightedSum) / (wNew * (assumedScore - targetAverage))).toInt().coerceAtLeast(2)
                } else {
                    10
                }
                RequiredGradeResult(
                    requiredScore = req,
                    isAchievableInOneTest = false,
                    suggestedCountToReach = n,
                    message = "Servirebbe ${String.format(java.util.Locale.ITALY, "%.2f", req)} (oltre il 10). Con voti da 9 servono circa $n prove."
                )
            }
        }
    }

    fun simulateWhatIf(
        existingGrades: List<SchoolGradeEntity>,
        hypotheticalGrades: List<Pair<Double, Double>> // (voto, pesoPercent)
    ): Double? {
        val baseSum = existingGrades.filter { it.countsInAverage }.sumOf { it.numericValue * (it.weightPercent / 100.0) }
        val baseW = existingGrades.filter { it.countsInAverage }.sumOf { it.weightPercent / 100.0 }
        val extraSum = hypotheticalGrades.sumOf { (v, p) -> v * (p / 100.0) }
        val extraW = hypotheticalGrades.sumOf { (_, p) -> p / 100.0 }
        val totW = baseW + extraW
        return if (totW <= 0.0) null else (baseSum + extraSum) / totW
    }

    /**
     * Tabella ministeriale MIM Crediti Scolastici (Allegato A D.Lgs. 62/2017).
     */
    fun estimateCredits(tier: SchoolYearTier, roundedFinalAverage: Double): CreditEstimate? {
        val (minC, maxC, band) = when (tier) {
            SchoolYearTier.BIENNIO -> return null
            SchoolYearTier.TERZO_ANNO -> when {
                roundedFinalAverage < 6.0 -> Triple(0, 0, "Media < 6 (ammissione con recupero)")
                roundedFinalAverage == 6.0 -> Triple(7, 8, "M = 6")
                roundedFinalAverage <= 7.0 -> Triple(8, 9, "6 < M ≤ 7")
                roundedFinalAverage <= 8.0 -> Triple(9, 10, "7 < M ≤ 8")
                roundedFinalAverage <= 9.0 -> Triple(10, 11, "8 < M ≤ 9")
                else -> Triple(11, 12, "9 < M ≤ 10")
            }
            SchoolYearTier.QUARTO_ANNO -> when {
                roundedFinalAverage < 6.0 -> Triple(0, 0, "Media < 6 (ammissione con recupero)")
                roundedFinalAverage == 6.0 -> Triple(8, 9, "M = 6")
                roundedFinalAverage <= 7.0 -> Triple(9, 10, "6 < M ≤ 7")
                roundedFinalAverage <= 8.0 -> Triple(10, 11, "7 < M ≤ 8")
                roundedFinalAverage <= 9.0 -> Triple(11, 12, "8 < M ≤ 9")
                else -> Triple(12, 13, "9 < M ≤ 10")
            }
            SchoolYearTier.QUINTO_ANNO -> when {
                roundedFinalAverage < 6.0 -> Triple(0, 0, "Media < 6 (non ammesso)")
                roundedFinalAverage == 6.0 -> Triple(9, 10, "M = 6")
                roundedFinalAverage <= 7.0 -> Triple(10, 11, "6 < M ≤ 7")
                roundedFinalAverage <= 8.0 -> Triple(11, 12, "7 < M ≤ 8")
                roundedFinalAverage <= 9.0 -> Triple(12, 13, "8 < M ≤ 9")
                else -> Triple(13, 15, "9 < M ≤ 10")
            }
        }
        return CreditEstimate(roundedFinalAverage, minC, maxC, band)
    }
}
