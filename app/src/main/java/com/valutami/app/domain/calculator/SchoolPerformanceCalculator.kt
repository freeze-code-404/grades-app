package com.valutami.app.domain.calculator

import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.CategoryAverageMode
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.SchoolYearTier
import com.valutami.app.data.local.entities.SubjectEntity
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.round
import kotlin.math.sqrt

data class TrendPoint(
    val epochDay: Long,
    val label: String,
    val value: Double,
    val singleValue: Double? = null,
    val subjectLabel: String = ""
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
    val gapToTarget: Double?,
    val isTargetReached: Boolean = false,
    val targetDelta: Double? = null,
    val minGrade: Double? = null,
    val maxGrade: Double? = null,
    val medianGrade: Double? = null,
    val lastGradeDelta: Double? = null
)

data class CreditEstimate(
    val roundedAverage: Double,
    val minCredits: Int,
    val maxCredits: Int,
    val bandLabel: String
)

data class SchoolCareerSummary(
    val overallAverage: Double?,
    val arithmeticOverallAverage: Double? = null,
    val insufficientSubjectsCount: Int,
    val targetsReachedCount: Int = 0,
    val gradedSubjectsCount: Int = 0,
    val minGrade: Double? = null,
    val maxGrade: Double? = null,
    val medianGrade: Double? = null,
    val stdDeviation: Double? = null,
    val categoryAverages: Map<GradeCategory, Double> = emptyMap(),
    val periodAverages: Map<String, Double> = emptyMap(),
    val closestUpgradeHint: String? = null,
    val subjectStats: List<SchoolSubjectStats>,
    val trendPoints: List<TrendPoint>,
    val gradeDistribution: Map<Int, Int>,
    val creditEstimate: CreditEstimate?
)

data class RequiredGradeResult(
    val requiredScore: Double,
    val requiredNumeric: Double? = requiredScore,
    val isTargetReached: Boolean = false,
    val isAlreadyGuaranteed: Boolean = false,
    val isAchievableInOneTest: Boolean,
    val isImpossibleInOneTest: Boolean = !isAchievableInOneTest,
    val suggestedCountToReach: Int,
    val currentAverage: Double? = null,
    val targetDelta: Double? = null,
    val maintenanceNumeric: Double? = null,
    val message: String,
    val secondaryHint: String = ""
)

data class ScrutinioRow(
    val subject: SubjectEntity,
    val computedAverage: Double?,
    val proposedFinalGrade: Int
)

object SchoolPerformanceCalculator {

    private fun fmt(v: Double): String = String.format(Locale.ITALY, "%.2f", v)

    private fun medianOf(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }

    private fun stdDevOf(values: List<Double>): Double? {
        if (values.size < 2) return null
        val mean = values.average()
        val variance = values.sumOf { (it - mean) * (it - mean) } / values.size
        return sqrt(variance)
    }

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

        val numericVals = counting.map { it.numericValue }
        val sortedByDate = counting.sortedBy { it.dateEpochDay }
        val lastDelta = if (sortedByDate.size >= 2) {
            sortedByDate.last().numericValue - sortedByDate[sortedByDate.lastIndex - 1].numericValue
        } else null

        val targetDelta = overall?.let { it - subject.targetGrade }
        val isReached = overall != null && (overall + 1e-6 >= subject.targetGrade)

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
            gapToTarget = targetDelta,
            isTargetReached = isReached,
            targetDelta = targetDelta,
            minGrade = numericVals.minOrNull(),
            maxGrade = numericVals.maxOrNull(),
            medianGrade = medianOf(numericVals),
            lastGradeDelta = lastDelta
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
        val targetsReached = stats.count { it.isTargetReached }
        val gradedSubjects = stats.count { it.overallAverage != null }

        val subjectMap = subjects.associateBy { it.id }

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
            TrendPoint(
                epochDay = g.dateEpochDay,
                label = g.displayLabel,
                value = runSum / runW,
                singleValue = g.numericValue,
                subjectLabel = subjectMap[g.subjectId]?.shortCode ?: ""
            )
        }

        val allValues = filteredGrades.map { it.numericValue }
        val arithmeticOverall = if (allValues.isNotEmpty()) allValues.average() else null

        val categoryAverages = GradeCategory.entries.mapNotNull { cat ->
            computeWeightedAverage(filteredGrades.filter { it.category == cat })?.let { cat to it }
        }.toMap()

        val periodAverages = grades
            .filter { it.countsInAverage && it.weightPercent > 0.0 }
            .groupBy { it.periodId }
            .mapNotNull { (pid, list) -> computeWeightedAverage(list)?.let { pid to it } }
            .toMap()

        // Istogramma distribuzione voti (1..10)
        val distribution = (1..10).associateWith { bucket ->
            grades.count {
                (periodId == null || it.periodId == periodId) &&
                    it.countsInAverage &&
                    it.weightPercent > 0.0 &&
                    round(it.numericValue).toInt().coerceIn(1, 10) == bucket
            }
        }

        val scrutinioRows = stats.filter { it.overallAverage != null }.map {
            ScrutinioRow(it.subject, it.overallAverage, round(it.overallAverage!!).toInt().coerceIn(1, 10))
        }
        val creditEstimate = if (career.type != CareerType.SCUOLA_MEDIA && scrutinioRows.isNotEmpty()) {
            estimateCredits(career.schoolYearTier, scrutinioRows.map { it.proposedFinalGrade }.average())
        } else null

        // Suggerimento intelligente: materia più vicina allo scatto di voto intero superiore
        val closestUpgrade = stats
            .mapNotNull { st ->
                val avg = st.overallAverage ?: return@mapNotNull null
                val curRounded = round(avg).toInt().coerceIn(1, 10)
                if (curRounded >= 10) return@mapNotNull null
                val nextThreshold = curRounded + 0.5
                val missing = nextThreshold - avg
                if (missing > 0.0 && missing <= 0.65) {
                    Triple(st.subject.name, missing, curRounded + 1)
                } else null
            }
            .minByOrNull { it.second }
            ?.let { (name, missing, targetInt) ->
                "$name è a soli ${fmt(missing)} punti dal $targetInt in pagella!"
            }

        return SchoolCareerSummary(
            overallAverage = overallAverage,
            arithmeticOverallAverage = arithmeticOverall,
            insufficientSubjectsCount = insufficient,
            targetsReachedCount = targetsReached,
            gradedSubjectsCount = gradedSubjects,
            minGrade = allValues.minOrNull(),
            maxGrade = allValues.maxOrNull(),
            medianGrade = medianOf(allValues),
            stdDeviation = stdDevOf(allValues),
            categoryAverages = categoryAverages,
            periodAverages = periodAverages,
            closestUpgradeHint = closestUpgrade,
            subjectStats = stats,
            trendPoints = trend,
            gradeDistribution = distribution,
            creditEstimate = creditEstimate
        )
    }

    /**
     * Formula: v_req = (T * (W + w_new) - S) / w_new
     * Fix v1.5: verifica esplicitamente se la media attuale ha già raggiunto/superato targetAverage.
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
                requiredNumeric = req,
                isTargetReached = false,
                isAlreadyGuaranteed = false,
                isAchievableInOneTest = true,
                isImpossibleInOneTest = false,
                suggestedCountToReach = 1,
                currentAverage = null,
                targetDelta = null,
                maintenanceNumeric = null,
                message = "Serve almeno ${fmt(req)} alla prossima prova.",
                secondaryHint = "Aggiungi almeno un voto per vedere la media attuale."
            )
        }

        val currentAvg = currentWeightedSum / currentTotalWeight
        val req = (targetAverage * (currentTotalWeight + wNew) - currentWeightedSum) / wNew
        val delta = currentAvg - targetAverage

        if (currentAvg + 1e-6 >= targetAverage) {
            val safeDelta = delta.coerceAtLeast(0.0)
            val mainMsg = if (safeDelta < 0.005) {
                "Obiettivo raggiunto! Media ${fmt(currentAvg)} perfettamente in linea con ${fmt(targetAverage)}."
            } else {
                "Obiettivo raggiunto! Media ${fmt(currentAvg)} (+${fmt(safeDelta)} rispetto a ${fmt(targetAverage)})."
            }
            val hint = when {
                req <= 1.0 -> "Obiettivo blindato anche con 1,00 alla prossima prova (${nextWeightPercent.toInt()}%)."
                req <= 10.0 -> "Per mantenerlo alla prossima prova (${nextWeightPercent.toInt()}%) basta almeno ${fmt(req)}."
                else -> "Continua così per consolidare il vantaggio."
            }
            return RequiredGradeResult(
                requiredScore = req,
                requiredNumeric = null,
                isTargetReached = true,
                isAlreadyGuaranteed = req <= 1.0,
                isAchievableInOneTest = true,
                isImpossibleInOneTest = false,
                suggestedCountToReach = 0,
                currentAverage = currentAvg,
                targetDelta = safeDelta,
                maintenanceNumeric = req.coerceAtLeast(1.0),
                message = mainMsg,
                secondaryHint = hint
            )
        }

        return when {
            req <= 1.0 -> RequiredGradeResult(
                requiredScore = req,
                requiredNumeric = 1.0,
                isTargetReached = true,
                isAlreadyGuaranteed = true,
                isAchievableInOneTest = true,
                isImpossibleInOneTest = false,
                suggestedCountToReach = 0,
                currentAverage = currentAvg,
                targetDelta = delta,
                maintenanceNumeric = 1.0,
                message = "Obiettivo già al sicuro! Anche con 1,00 mantieni la media.",
                secondaryHint = "Media attuale: ${fmt(currentAvg)}"
            )
            req <= 10.0 -> RequiredGradeResult(
                requiredScore = req,
                requiredNumeric = req,
                isTargetReached = false,
                isAlreadyGuaranteed = false,
                isAchievableInOneTest = true,
                isImpossibleInOneTest = false,
                suggestedCountToReach = 1,
                currentAverage = currentAvg,
                targetDelta = delta,
                maintenanceNumeric = null,
                message = "Ti serve almeno ${fmt(req)}${if (nextWeightPercent == 100.0) "" else " (in una prova che pesa ${nextWeightPercent.toInt()}%)"} per arrivare a ${fmt(targetAverage)}.",
                secondaryHint = "Media attuale ${fmt(currentAvg)} (${fmt(delta)} rispetto all'obiettivo)."
            )
            else -> {
                val assumedScore = 9.0
                val n = if (assumedScore > targetAverage) {
                    ceil((targetAverage * currentTotalWeight - currentWeightedSum) / (wNew * (assumedScore - targetAverage))).toInt().coerceAtLeast(2)
                } else {
                    10
                }
                RequiredGradeResult(
                    requiredScore = req,
                    requiredNumeric = req,
                    isTargetReached = false,
                    isAlreadyGuaranteed = false,
                    isAchievableInOneTest = false,
                    isImpossibleInOneTest = true,
                    suggestedCountToReach = n,
                    currentAverage = currentAvg,
                    targetDelta = delta,
                    maintenanceNumeric = null,
                    message = "Servirebbe ${fmt(req)} (oltre il 10). Con voti da 9 servono circa $n prove.",
                    secondaryHint = "Media attuale ${fmt(currentAvg)} (${fmt(delta)} rispetto a ${fmt(targetAverage)})."
                )
            }
        }
    }

    fun simulateWhatIf(
        existingGrades: List<SchoolGradeEntity>,
        hypotheticalGrades: List<Pair<Double, Double>> // (voto, pesoPercent)
    ): Double? {
        val validExisting = existingGrades.filter {
            it.countsInAverage && it.weightPercent.isFinite() && it.weightPercent > 0.0 && it.numericValue.isFinite()
        }
        val baseSum = validExisting.sumOf { it.numericValue * (it.weightPercent / 100.0) }
        val baseW = validExisting.sumOf { it.weightPercent / 100.0 }
        val validExtra = hypotheticalGrades.filter { (v, p) -> v.isFinite() && p.isFinite() && p > 0.0 }
        val extraSum = validExtra.sumOf { (v, p) -> v * (p / 100.0) }
        val extraW = validExtra.sumOf { (_, p) -> p / 100.0 }
        val totW = baseW + extraW
        return if (totW <= 0.0) null else (baseSum + extraSum) / totW
    }

    /**
     * Tabella ministeriale MIM Crediti Scolastici (Allegato A D.Lgs. 62/2017).
     */
    fun estimateCredits(tier: SchoolYearTier, roundedFinalAverage: Double): CreditEstimate? {
        val (minC, maxC, band) = when (tier) {
            SchoolYearTier.SCUOLA_MEDIA -> return null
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
