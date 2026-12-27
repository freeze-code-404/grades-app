package com.valutami.app

import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.CategoryAverageMode
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.domain.agenda.QuickEventParser
import com.valutami.app.domain.calculator.AttendanceCalculator
import com.valutami.app.domain.calculator.SchoolPerformanceCalculator
import com.valutami.app.domain.calculator.StudyAnalyticsCalculator
import com.valutami.app.domain.help.HelpTopic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The guide must be simple to read, and its examples must match what the app really computes. */
class HelpTopicTest {
    private val career = CareerEntity(id = "c", name = "L", type = CareerType.SCUOLA, academicYearLabel = "x")
    private fun grade(value: Double, subject: String = "s", weight: Double = 100.0, category: GradeCategory = GradeCategory.SCRITTO) =
        SchoolGradeEntity("$subject$value$weight${System.nanoTime()}", "c", subject, "p", value, "", category, weight, true, 1L)

    @Test
    fun textsAreShortAndWithoutJargon() {
        val jargon = listOf("backup", "geofence", "dnd", "slot", "timebox", "brain", "database", "widgetkit", "json", "sync", "server", "what-if", "pomodoro", "focus")
        HelpTopic.entries.forEach { topic ->
            assertTrue("${topic.name}: ${topic.text.length}", topic.text.length in 40..330)
            topic.text.split(". ").forEach { sentence -> assertTrue("${topic.name}: $sentence", sentence.split(" ").size <= 32) }
            jargon.forEach { word -> assertTrue("${topic.name}: $word", word !in topic.text.lowercase().split(Regex("[^a-zàèéìòù-]+"))) }
        }
        assertEquals(HelpTopic.entries.size, HelpTopic.entries.map { it.title }.distinct().size)
    }

    @Test
    fun schoolExamplesAreTrue() {
        val subjects = listOf("mate", "storia").map { SubjectEntity(it, "c", name = it, shortCode = it, colorHex = "#000000") }
        val grades = listOf(grade(6.0, "mate")) + List(5) { grade(8.0, "storia") }
        assertEquals(7.0, SchoolPerformanceCalculator.computeSummary(career, subjects, grades).overallAverage!!, 0.001)
        assertEquals(7.0, SchoolPerformanceCalculator.computeWeightedAverage(listOf(grade(8.0), grade(5.0, weight = 50.0)))!!, 0.001)
        assertEquals(8.0, SchoolPerformanceCalculator.requiredNextGrade(career, listOf(grade(6.0), grade(7.0)), 7.0).requiredScore, 0.001)
        assertEquals(6, StudyAnalyticsCalculator.autoPagellaGrade(6.49))
        assertEquals(7, StudyAnalyticsCalculator.autoPagellaGrade(6.5))
        assertEquals(listOf(7.25, 7.5, 6.75), listOf(career.plusModifier, career.halfModifier, career.minusModifier).map { 7 + it })
        val mixed = listOf(grade(6.0), grade(6.0), grade(9.0, category = GradeCategory.ORALE))
        assertEquals(7.0, SchoolPerformanceCalculator.averageOf(career, mixed)!!, 0.001)
        assertEquals(7.5, SchoolPerformanceCalculator.averageOf(career.copy(categoryAverageMode = CategoryAverageMode.MEAN_OF_CATEGORIES), mixed)!!, 0.001)
        assertEquals(250.0, AttendanceCalculator.computeSchoolSummary(emptyList(), emptyList(), 1000.0, 25.0).remainingSafeHours, 0.001)
    }

    @Test
    fun universityExamplesAreTrue() {
        assertEquals(26.0, (30 * 6 + 24 * 12) / 18.0, 0.001)
        assertEquals(99.0, 27 * career.degreeBaseMultiplier + career.degreeBaseOffset, 0.05)
    }

    @Test
    fun theQuickAddExampleIsUnderstood() {
        val math = SubjectEntity("m", "c", name = "Matematica", shortCode = "MAT", colorHex = "#000000")
        val event = QuickEventParser.parse(HelpTopic.QUICK_ADD.example!!, listOf(math), LocalDate.of(2026, 10, 12))
        assertNotNull(event)
        assertEquals("m", event!!.subject?.id)
        assertEquals(8 * 60 + 15, event.startMinute)
    }

    @Test
    fun searchFindsWhatStudentsType() {
        assertEquals(HelpTopic.REPORT_CARD, HelpTopic.search("pagella").first())
        assertTrue(HelpTopic.DEGREE in HelpTopic.search("voto laurea"))
        assertTrue(HelpTopic.search("Dislessia").contains(HelpTopic.FONT))
        assertEquals(HelpTopic.entries.size, HelpTopic.search(" ").size)
        assertTrue(HelpTopic.search("zebra").isEmpty())
    }
}
