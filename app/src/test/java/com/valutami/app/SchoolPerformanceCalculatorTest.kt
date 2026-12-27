package com.valutami.app.domain.calculator

import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.CategoryAverageMode
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.SchoolYearTier
import com.valutami.app.data.local.entities.SubjectEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SchoolPerformanceCalculatorTest {

    private val career = CareerEntity(
        id = "c1",
        name = "Liceo",
        type = CareerType.SCUOLA,
        academicYearLabel = "2026/2027",
        schoolYearTier = SchoolYearTier.QUINTO_ANNO
    )
    private val math = SubjectEntity(
        id = "s1", careerId = "c1", name = "Matematica", shortCode = "MAT",
        colorHex = "#3949AB", targetGrade = 8.0
    )

    @Test
    fun weightedAverageIgnoresNonCountingGrades() {
        val grades = listOf(
            SchoolGradeEntity("g1", "c1", "s1", "p1", 6.0, "6", GradeCategory.SCRITTO, 100.0, true, 1L),
            SchoolGradeEntity("g2", "c1", "s1", "p1", 8.0, "8", GradeCategory.ORALE, 100.0, true, 2L),
            SchoolGradeEntity("g3", "c1", "s1", "p1", 2.0, "2", GradeCategory.PRATICO, 100.0, false, 3L)
        )
        assertEquals(7.0, SchoolPerformanceCalculator.computeWeightedAverage(grades)!!, 0.001)
    }

    @Test
    fun meanOfCategoriesVsUnifiedWeighted() {
        val grades = listOf(
            SchoolGradeEntity("g1", "c1", "s1", "p1", 6.0, "6", GradeCategory.SCRITTO, 100.0, true, 1L),
            SchoolGradeEntity("g2", "c1", "s1", "p1", 6.0, "6", GradeCategory.SCRITTO, 100.0, true, 2L),
            SchoolGradeEntity("g3", "c1", "s1", "p1", 9.0, "9", GradeCategory.ORALE, 100.0, true, 3L)
        )
        val unified = SchoolPerformanceCalculator.computeSubjectStats(career, math, grades)
        assertEquals(7.0, unified.overallAverage!!, 0.001)

        val meanCatCareer = career.copy(categoryAverageMode = CategoryAverageMode.MEAN_OF_CATEGORIES)
        val byCat = SchoolPerformanceCalculator.computeSubjectStats(meanCatCareer, math, grades)
        assertEquals(7.5, byCat.overallAverage!!, 0.001)
    }

    @Test
    fun calculateRequiredGradeAndWhatIf() {
        val req = SchoolPerformanceCalculator.calculateRequiredGrade(
            currentWeightedSum = 14.0, currentTotalWeight = 2.0, targetAverage = 8.0, nextWeightPercent = 100.0
        )
        assertEquals(10.0, req.requiredScore, 0.001)
        assertTrue(req.isAchievableInOneTest)

        val impossible = SchoolPerformanceCalculator.calculateRequiredGrade(
            currentWeightedSum = 12.0, currentTotalWeight = 2.0, targetAverage = 8.0, nextWeightPercent = 100.0
        )
        assertFalse(impossible.isAchievableInOneTest)
        assertTrue(impossible.suggestedCountToReach >= 2)

        val grades = listOf(
            SchoolGradeEntity("g1", "c1", "s1", "p1", 6.0, "6", GradeCategory.SCRITTO, 100.0, true, 1L)
        )
        val simulated = SchoolPerformanceCalculator.simulateWhatIf(career, grades, listOf(8.0 to GradeCategory.SCRITTO, 10.0 to GradeCategory.ORALE))
        assertEquals(8.0, simulated!!, 0.001)
    }

    @Test
    fun estimateCreditsMatchesMimBands() {
        assertNull(SchoolPerformanceCalculator.estimateCredits(SchoolYearTier.BIENNIO, 8.5))
        val fifth = SchoolPerformanceCalculator.estimateCredits(SchoolYearTier.QUINTO_ANNO, 9.2)!!
        assertEquals(14, fifth.minCredits)
        assertEquals(15, fifth.maxCredits)

        val fourth = SchoolPerformanceCalculator.estimateCredits(SchoolYearTier.QUARTO_ANNO, 7.5)!!
        assertEquals(10, fourth.minCredits)
        assertEquals(11, fourth.maxCredits)
    }

    @Test
    fun creditsAddUpToFortyAndSayNothingBelowSix() {
        val tiers = listOf(SchoolYearTier.TERZO_ANNO, SchoolYearTier.QUARTO_ANNO, SchoolYearTier.QUINTO_ANNO)
        assertEquals(40, tiers.sumOf { SchoolPerformanceCalculator.estimateCredits(it, 9.5)!!.maxCredits })
        assertEquals(listOf(7, 8, 9), tiers.map { SchoolPerformanceCalculator.estimateCredits(it, 6.0)!!.minCredits })
        assertEquals(listOf(10, 11, 13), tiers.map { SchoolPerformanceCalculator.estimateCredits(it, 8.4)!!.minCredits })
        tiers.forEach { assertNull(SchoolPerformanceCalculator.estimateCredits(it, 5.9)) }
    }

    @Test
    fun halfPointsRoundUpEverywhere() {
        listOf(5.5 to 6, 6.5 to 7, 7.5 to 8, 8.5 to 9).forEach { (average, expected) ->
            val grades = listOf(SchoolGradeEntity("g", "c1", "s1", "p1", average, "", GradeCategory.SCRITTO, 100.0, true, 1L))
            val summary = SchoolPerformanceCalculator.computeSummary(career, listOf(math), grades)
            assertEquals(1, summary.gradeDistribution[expected])
        }
    }

    @Test
    fun theRequiredGradeReallyReachesTheTargetWithBothFormulas() {
        val grades = listOf(
            SchoolGradeEntity("g1", "c1", "s1", "p1", 6.0, "6", GradeCategory.SCRITTO, 100.0, true, 1L),
            SchoolGradeEntity("g2", "c1", "s1", "p1", 6.5, "6½", GradeCategory.SCRITTO, 50.0, true, 2L),
            SchoolGradeEntity("g3", "c1", "s1", "p1", 7.0, "7", GradeCategory.ORALE, 100.0, true, 3L)
        )
        for (mode in CategoryAverageMode.entries) for (category in GradeCategory.entries) {
            val c = career.copy(categoryAverageMode = mode)
            val res = SchoolPerformanceCalculator.requiredNextGrade(c, grades, 7.0, category = category)
            val after = SchoolPerformanceCalculator.simulateWhatIf(c, grades, listOf(res.requiredScore to category))
            assertEquals("$mode $category", 7.0, after!!, 0.001)
            assertEquals(SchoolPerformanceCalculator.averageOf(c, grades)!!, res.currentAverage!!, 0.001)
        }
    }

    @Test
    fun unreachableTargetsAreSaidClearly() {
        val low = SchoolPerformanceCalculator.calculateRequiredGrade(10.0, 2.0, 9.0)
        assertTrue(low.message, "voti da 10" in low.message)
        assertEquals(8, low.suggestedCountToReach)
        val never = SchoolPerformanceCalculator.calculateRequiredGrade(10.0, 2.0, 10.0)
        assertTrue(never.message, "non si arriva" in never.message)
    }

    @Test
    fun targetReachedWhenAverageExceedsTarget_regressionBugFix() {
        // Bug segnalato: obiettivo 7.5, media 8.0 (es. un voto da 8.0 peso 100%)
        val res = SchoolPerformanceCalculator.calculateRequiredGrade(
            currentWeightedSum = 8.0, currentTotalWeight = 1.0, targetAverage = 7.5, nextWeightPercent = 100.0
        )
        assertTrue(res.isTargetReached)
        assertTrue(res.message.contains("Obiettivo raggiunto"))
        assertEquals(0.5, res.targetDelta!!, 0.001)
        assertEquals(7.0, res.maintenanceNumeric!!, 0.001)
        assertTrue(res.secondaryHint.contains("7,00"))

        // Esattamente uguale all'obiettivo
        val exact = SchoolPerformanceCalculator.calculateRequiredGrade(
            currentWeightedSum = 7.5, currentTotalWeight = 1.0, targetAverage = 7.5, nextWeightPercent = 100.0
        )
        assertTrue(exact.isTargetReached)
        assertTrue(exact.message.contains("Obiettivo raggiunto"))

        // Sotto l'obiettivo
        val below = SchoolPerformanceCalculator.calculateRequiredGrade(
            currentWeightedSum = 7.0, currentTotalWeight = 1.0, targetAverage = 7.5, nextWeightPercent = 100.0
        )
        assertFalse(below.isTargetReached)
        assertEquals(8.0, below.requiredNumeric!!, 0.001)
    }

    @Test
    fun summaryCountsTargetsReachedAndStats() {
        val phy = SubjectEntity("s2", "c1", name = "Fisica", shortCode = "FIS", colorHex = "#00897B", targetGrade = 7.5)
        val grades = listOf(
            SchoolGradeEntity("g1", "c1", "s1", "p1", 8.0, "8", GradeCategory.SCRITTO, 100.0, true, 1L),
            SchoolGradeEntity("g2", "c1", "s2", "p1", 8.0, "8", GradeCategory.ORALE, 100.0, true, 2L),
            SchoolGradeEntity("g3", "c1", "s1", "p1", 6.0, "6", GradeCategory.ORALE, 100.0, true, 3L)
        )
        val summary = SchoolPerformanceCalculator.computeSummary(career, listOf(math, phy), grades)
        assertEquals(2, summary.gradedSubjectsCount)
        assertEquals(1, summary.targetsReachedCount) // FIS 8.0 >= 7.5, MAT 7.0 < 8.0
        assertEquals(6.0, summary.minGrade!!, 0.001)
        assertEquals(8.0, summary.maxGrade!!, 0.001)
        assertEquals(8.0, summary.medianGrade!!, 0.001)
    }

    @Test
    fun scuolaMediaHasNoMimCreditsAndUsesSchool1To10Scale() {
        assertTrue(com.valutami.app.data.local.entities.CareerType.SCUOLA.isSchool1To10)
        assertTrue(com.valutami.app.data.local.entities.CareerType.SCUOLA_MEDIA.isSchool1To10)
        assertFalse(com.valutami.app.data.local.entities.CareerType.UNIVERSITA.isSchool1To10)

        assertEquals(
            null,
            SchoolPerformanceCalculator.estimateCredits(
                com.valutami.app.data.local.entities.SchoolYearTier.SCUOLA_MEDIA,
                8.5
            )
        )

        val mediaCareer = CareerEntity(
            id = "cm1",
            name = "2ª Media",
            type = com.valutami.app.data.local.entities.CareerType.SCUOLA_MEDIA,
            academicYearLabel = "2026/2027",
            schoolYearTier = com.valutami.app.data.local.entities.SchoolYearTier.QUARTO_ANNO
        )
        val grades = listOf(
            SchoolGradeEntity("gm1", "cm1", "s1", "p1", 8.5, "8½", GradeCategory.SCRITTO, 100.0, true, 1L)
        )
        val summary = SchoolPerformanceCalculator.computeSummary(mediaCareer, listOf(math.copy(careerId = "cm1")), grades)
        assertEquals(8.5, summary.overallAverage!!, 0.001)
        assertEquals(null, summary.creditEstimate)
    }

    @Test
    fun zeroWeightExcludedFromDistributionAndNegativeWeightIgnoredInWhatIf() {
        val grades = listOf(
            SchoolGradeEntity("g1", "c1", "s1", "p1", 6.0, "6", GradeCategory.SCRITTO, 100.0, true, 1L),
            SchoolGradeEntity("g2", "c1", "s1", "p1", 7.0, "7", GradeCategory.ORALE, 100.0, true, 2L),
            SchoolGradeEntity("g0", "c1", "s1", "p1", 4.0, "4", GradeCategory.PRATICO, 0.0, true, 3L)
        )
        val summary = SchoolPerformanceCalculator.computeSummary(career, listOf(math), grades)
        assertEquals(6.5, summary.overallAverage!!, 0.001)
        assertEquals(0, summary.gradeDistribution[4] ?: 0)
        assertEquals(2, summary.gradeDistribution.values.sum())

        val sim = SchoolPerformanceCalculator.simulateWhatIf(
            career, grades, listOf(Double.NaN to GradeCategory.SCRITTO)
        )
        assertEquals(6.5, sim!!, 0.001)
    }
}
