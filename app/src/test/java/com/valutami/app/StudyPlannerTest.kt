package com.valutami.app

import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.domain.planner.Readiness
import com.valutami.app.domain.planner.SpreadItem
import com.valutami.app.domain.planner.StudyCalendar
import com.valutami.app.domain.planner.StudyPhase
import com.valutami.app.domain.planner.StudyPlan
import com.valutami.app.domain.planner.StudyPlanGenerator
import com.valutami.app.domain.planner.StudyPlanIds
import com.valutami.app.domain.planner.StudyPlanRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

class StudyPlannerTest {
    private val monday: LocalDate = LocalDate.of(2026, 10, 12)
    private val now: LocalDateTime = monday.atTime(14, 0)
    private val fourTopics = listOf("Cinematica", "Dinamica", "Energia", "Attrito")

    private fun event(id: String, day: LocalDate, type: AgendaEventType, start: Int? = null, end: Int? = null, minutes: Int = 45) =
        AgendaEventEntity(id, "c", type = type, title = id, dateEpochDay = day.toEpochDay(), startMinuteOfDay = start, endMinuteOfDay = end, estimatedMinutes = minutes)

    private fun assertSane(plan: StudyPlan, exam: LocalDate, cap: Int) {
        plan.steps.groupBy { it.dateEpochDay }.forEach { (day, steps) ->
            assertTrue("after the test", day < exam.toEpochDay() && day >= monday.toEpochDay())
            assertTrue("over the daily limit", steps.sumOf { it.durationMinutes } <= cap)
            steps.filter { it.startMinuteOfDay != null }.sortedBy { it.startMinuteOfDay }.zipWithNext { a, b ->
                assertTrue("overlap: $a $b", a.startMinuteOfDay!! + a.durationMinutes <= b.startMinuteOfDay!!)
            }
        }
    }

    @Test
    fun everyTopicIsStudiedThenPractisedOnALaterDay() {
        val exam = monday.plusDays(9)
        val plan = StudyPlanGenerator.generate(StudyPlanRequest("Fisica", exam, fourTopics, maxMinutesPerDay = 60), StudyCalendar(now))
        assertSane(plan, exam, 60)
        fourTopics.forEach { topic ->
            val learn = plan.steps.single { it.phase == StudyPhase.LEARN && topic in it.title }
            val practice = plan.steps.single { it.phase == StudyPhase.PRACTICE && topic in it.title }
            assertTrue(practice.dateEpochDay > learn.dateEpochDay)
        }
        assertTrue(plan.steps.any { it.phase == StudyPhase.REVIEW })
        assertEquals(exam.minusDays(1).toEpochDay(), plan.steps.last().dateEpochDay)
        assertEquals(StudyPhase.EVE, plan.steps.last().phase)
        assertEquals(exam.minusDays(2).toEpochDay(), plan.steps.single { it.phase == StudyPhase.REHEARSAL }.dateEpochDay)
        assertTrue(plan.notes.isEmpty())
    }

    @Test
    fun plansStaySaneInEveryCombination() {
        for (days in 1L..30L) for (cap in listOf(20, 45, 60, 150)) for (readiness in Readiness.entries) for (topicCount in 0..8 step 2) {
            val exam = monday.plusDays(days)
            val plan = StudyPlanGenerator.generate(
                StudyPlanRequest("Prova", exam, (1..topicCount).map { "Arg $it" }, readiness = readiness, maxMinutesPerDay = cap),
                StudyCalendar(now)
            )
            assertTrue("empty: $days $cap $readiness $topicCount", plan.steps.isNotEmpty())
            assertSane(plan, exam, cap)
            // Whatever does not fit is said out loud, never dropped in silence.
            if (days >= 3) (1..topicCount).map { "Arg $it" }.forEach { topic ->
                assertTrue("$topic lost: $days $cap $readiness", plan.steps.any { topic in it.title } || plan.notes.any { topic in it })
            }
        }
    }

    @Test
    fun respectsLessonsAppointmentsAndRestDays() {
        val lessons = (1..5).map { TimetableSlotEntity("l$it", "c", "s", dayOfWeek = it, startMinuteOfDay = 8 * 60, endMinuteOfDay = 15 * 60) }
        val gym = event("palestra", monday.plusDays(1), AgendaEventType.COMPITO, 16 * 60, 18 * 60)
        val todo = StudentTodoEntity("t", "c", title = "x", dueDateEpochDay = monday.plusDays(2).toEpochDay(), scheduledStartMinute = 16 * 60, estimatedMinutes = 30)
        val calendar = StudyCalendar(now, lessons, monday.toEpochDay(), listOf(gym), listOf(todo))
        val exam = monday.plusDays(7)
        val plan = StudyPlanGenerator.generate(StudyPlanRequest("Storia", exam, fourTopics, restDays = setOf(DayOfWeek.SUNDAY)), calendar)
        assertSane(plan, exam, 60)
        assertTrue(plan.steps.none { LocalDate.ofEpochDay(it.dateEpochDay).dayOfWeek == DayOfWeek.SUNDAY })
        assertTrue(plan.steps.filter { LocalDate.ofEpochDay(it.dateEpochDay).dayOfWeek.value <= 5 }.all { it.startMinuteOfDay!! >= 16 * 60 })
        assertTrue(plan.steps.filter { it.dateEpochDay == monday.plusDays(1).toEpochDay() }.all { it.startMinuteOfDay!! >= 18 * 60 + 10 })
        assertTrue(plan.steps.filter { it.dateEpochDay == monday.plusDays(2).toEpochDay() }.all { it.startMinuteOfDay!! >= 16 * 60 + 40 })
    }

    @Test
    fun leavesRoomForOtherTestsAndPlans() {
        val otherTest = event("latino", monday.plusDays(3), AgendaEventType.VERIFICA)
        val otherSession = event("sessione", monday.plusDays(1), AgendaEventType.STUDIO, 15 * 60, 15 * 60 + 50, minutes = 50)
        val plan = StudyPlanGenerator.generate(
            StudyPlanRequest("Fisica", monday.plusDays(8), fourTopics, maxMinutesPerDay = 60),
            StudyCalendar(now, events = listOf(otherTest, otherSession))
        )
        fun minutesOn(offset: Long) = plan.steps.filter { it.dateEpochDay == monday.plusDays(offset).toEpochDay() }.sumOf { it.durationMinutes }
        assertTrue(minutesOn(1) <= 10)
        assertTrue(minutesOn(2) <= 30)
        assertTrue(plan.notes.any { "altre prove" in it })
    }

    @Test
    fun daysTakenByAnotherPlanAreToldAndTheEveSurvives() {
        val other = listOf(
            event("pieno", monday.plusDays(2), AgendaEventType.STUDIO, 15 * 60, 16 * 60 + 25, minutes = 85),
            event("quasi pieno", monday.plusDays(3), AgendaEventType.STUDIO, 15 * 60, 15 * 60 + 45, minutes = 45)
        )
        val plan = StudyPlanGenerator.generate(StudyPlanRequest("Storia", monday.plusDays(4)), StudyCalendar(now, events = other))
        assertTrue(plan.notes.any { "già pieni" in it })
        val eve = plan.steps.last()
        assertEquals(StudyPhase.EVE, eve.phase)
        assertEquals(monday.plusDays(3).toEpochDay(), eve.dateEpochDay)
        assertEquals(15, eve.durationMinutes)
    }

    @Test
    fun edgeDates() {
        assertTrue(StudyPlanGenerator.generate(StudyPlanRequest("X", monday), StudyCalendar(now)).steps.isEmpty())
        val late = StudyPlanGenerator.generate(StudyPlanRequest("X", monday.plusDays(1)), StudyCalendar(monday.atTime(22, 30)))
        assertNull(late.steps.single().startMinuteOfDay)
        val far = StudyPlanGenerator.generate(StudyPlanRequest("X", monday.plusDays(60)), StudyCalendar(now))
        assertTrue(far.steps.first().dateEpochDay >= monday.plusDays(39).toEpochDay())
        val today = StudyPlanGenerator.generate(StudyPlanRequest("X", monday.plusDays(1)), StudyCalendar(monday.atTime(18, 2)))
        assertTrue(today.steps.all { it.startMinuteOfDay!! >= 18 * 60 + 10 })
        assertEquals(2, today.steps.size)
    }

    @Test
    fun overdueWorkIsSpreadNotPiledUp() {
        val items = (1..5).map { SpreadItem("i$it", 45) } + SpreadItem("urgente", 45, monday)
        val placed = StudyPlanGenerator.spread(items, StudyCalendar(now)).associateBy { it.id }
        assertEquals(monday, placed.getValue("urgente").day)
        assertEquals(6, placed.size)
        assertTrue(placed.values.groupBy { it.day }.values.all { it.size <= 2 })
        assertEquals(6, placed.values.map { it.day to it.startMinuteOfDay }.distinct().size)
        // A plan session whose test is already over still finds a place today.
        assertEquals(monday, StudyPlanGenerator.spread(listOf(SpreadItem("x", 30, monday.minusDays(4))), StudyCalendar(now)).single().day)
    }

    @Test
    fun aDelayedPlanKeepsItsOrder() {
        // Studied late: "b" must not be practised before it has been studied.
        val exam = monday.plusDays(4)
        val items = listOf(
            SpreadItem("studia b", 60, exam, monday.minusDays(1), "p"),
            SpreadItem("esercizi a", 20, exam, monday, "p"),
            SpreadItem("esercizi b", 15, exam, monday, "p"),
            SpreadItem("vigilia", 20, exam, exam, "p")
        )
        for (hour in listOf(14, 18, 20, 21, 23)) {
            val order = StudyPlanGenerator.spread(items, StudyCalendar(monday.atTime(hour, 0)))
            assertEquals(items.map { it.id }, order.map { it.id })
            order.zipWithNext { a, b ->
                assertTrue("$hour: $a $b", a.day < b.day || a.day == b.day && a.startMinuteOfDay!! < b.startMinuteOfDay!!)
            }
            assertEquals("the eve is not brought forward", exam, order.last().day)
        }
    }

    @Test
    fun planIdsKeepTheTestTheyBelongTo() {
        val exam = "3f2a_with_underscore"
        assertEquals(exam, StudyPlanIds.keyOf(StudyPlanIds.newId(exam, "ab12")))
        assertNull(StudyPlanIds.keyOf("qualsiasi-altro-id"))
        assertFalse(StudyPlanIds.newId(exam, "a") == StudyPlanIds.newId(exam, "b"))
    }
}
