package com.valutami.app

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.valutami.app.data.export.JsonBackupManager
import com.valutami.app.system.PhoneCalendarSync
import android.provider.CalendarContract
import com.valutami.app.data.local.DemoDataSeeder
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.SchoolYearTier
import com.valutami.app.data.local.entities.StudySessionEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real app, used the way a student does. Every test starts from an app just installed. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AppFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as ValutaMiApplication
    private val dao get() = app.database.dao()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun reset() = runBlocking {
        app.repository.resetAllLocalData()
        app.preferencesRepository.setProtectSensitiveActions(false)
    }

    @After
    fun close() {
        scenario?.close()
    }

    private fun open() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun openWithDemo(careerType: CareerType = CareerType.SCUOLA) = runBlocking {
        app.repository.seedDemoData()
        app.preferencesRepository.setActiveCareerId(dao.getActiveCareers().first { it.type == careerType }.id)
        app.preferencesRepository.setTutorialCompleted(true)
        open()
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, 30_000)
    private fun waitFor(text: String) = waitFor(hasText(text, substring = true))

    private fun tap(text: String) = tap(hasText(text) and hasClickAction())
    private fun tap(matcher: SemanticsMatcher) {
        waitFor(matcher)
        val node = compose.onAllNodes(matcher).onFirst()
        runCatching { node.performScrollTo() }
        node.performClick()
        compose.waitForIdle()
    }

    private fun tapDescription(text: String) = tap(hasContentDescription(text, substring = true) and hasClickAction())
    private fun tab(name: String) =
        tap(hasText(name) and SemanticsMatcher("tab") { it.config.getOrNull(SemanticsProperties.Role) == Role.Tab })

    private fun type(hint: String, text: String) {
        val field = hasSetTextAction() and hasText(hint, substring = true)
        waitFor(field)
        val node = compose.onAllNodes(field).onFirst()
        runCatching { node.performScrollTo() }
        node.performTextInput(text)
        compose.waitForIdle()
    }

    private fun scrollDownTo(text: String, exact: Boolean = false) {
        waitFor(hasScrollToNodeAction())
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text, substring = !exact))
    }

    private fun eventually(message: String, check: suspend () -> Boolean) = compose.waitUntil(message, 20_000) { runBlocking { check() } }

    @Test
    fun firstLaunchAndTour() {
        open()
        tap(hasText("Scuola superiore") and hasClickAction())
        tap("5°")
        tap("Avanti")
        tap("Latino")
        type("Manca qualcosa", "robotica")
        compose.onAllNodes(hasSetTextAction()).onFirst().performImeAction()
        tap("Inizia")
        waitFor("Facciamo un giro")
        val career = runBlocking { dao.getActiveCareers().single() }
        assertEquals(SchoolYearTier.QUINTO_ANNO, career.schoolYearTier)
        val names = runBlocking { dao.getAllActiveSubjects().map { it.name } }
        assertTrue("$names", names.containsAll(listOf("Latino", "Robotica", "Italiano")))
        assertEquals("colours must differ", names.size, runBlocking { dao.getAllActiveSubjects().map { it.colorHex }.distinct().size })
        tap("Inizia")
        repeat(7) { tap("Avanti") }
        tap("Ho finito")
        eventually("tour remembered") { app.preferencesRepository.snapshot().tutorialCompleted }
    }

    @Test
    fun gradeIsNeverSavedByAccidentAndChangesTheAverage() {
        openWithDemo()
        val before = runBlocking { dao.getAllActiveSchoolGrades().size }
        tap("Voto")
        waitFor("Scegli la materia")
        tap("Fisica")
        waitFor("Scegli un voto")
        tap(hasContentDescription("9") and hasClickAction())
        tapDescription("Voto più")
        tap("Salva 9+")
        eventually("grade saved") { dao.getAllActiveSchoolGrades().size == before + 1 }
        val saved = runBlocking { dao.getAllActiveSchoolGrades().maxBy { it.updatedAt } }
        assertEquals(9.25, saved.numericValue, 0.001)
    }

    @Test
    fun todoWithSteps() {
        openWithDemo()
        tap("Nuova")
        type("Es. Finire", "Ricerca sui vulcani")
        type("Aggiungi un passo", "Trovare le fonti")
        tapDescription("Aggiungi il passo")
        type("Aggiungi un passo", "Scrivere la scaletta")
        tap("Domani")
        tap("Aggiungi")
        eventually("todo saved") { dao.getAllActiveTodos().any { it.title == "Ricerca sui vulcani" } }
        val todo = runBlocking { dao.getAllActiveTodos().first { it.title == "Ricerca sui vulcani" } }
        // The second step was typed but not confirmed: it must not be lost.
        assertEquals("0|Trovare le fonti\n0|Scrivere la scaletta", todo.subtasksText)
        assertEquals(java.time.LocalDate.now().plusDays(1).toEpochDay(), todo.dueDateEpochDay)
        assertFalse(todo.isBrainDump)
    }

    @Test
    fun quickAddThenPlanThenDeleteBothAndUndo() {
        openWithDemo()
        tab("Agenda")
        type("Es. verifica mate", "verifica fisica tra 9 giorni")
        tapDescription("Salva quello che hai scritto")
        eventually("test saved") { dao.getAllActiveAgendaEvents().any { it.type == AgendaEventType.VERIFICA && it.title.contains("isica") && !it.isCompleted } }
        val test = runBlocking { dao.getAllActiveAgendaEvents().maxBy { it.updatedAt } }
        tab("Oggi")
        tap("Piano")
        tap(hasText(test.title, substring = true) and hasClickAction())
        tap(SemanticsMatcher("add sessions") { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { Regex("Aggiungi \\d+ sessioni").matches(it.text) } } and hasClickAction())
        suspend fun plan() = dao.getAllActiveAgendaEvents().filter { it.id.startsWith("piano_${test.id}_") }
        eventually("plan saved") { plan().isNotEmpty() }
        val size = runBlocking { plan().size }

        tab("Agenda")
        scrollDownTo(test.title, exact = true)
        tap(hasText(test.title) and hasClickAction())
        tapDescription("Elimina")
        eventually("test and plan gone") { plan().isEmpty() && dao.getAgendaEventById(test.id)!!.isDeleted }
        tap("Annulla")
        eventually("both back") { plan().size == size && !dao.getAgendaEventById(test.id)!!.isDeleted }
    }

    @Test
    fun timetableFromTextAndUndo() {
        openWithDemo()
        val before = runBlocking { dao.getAllActiveTimetableSlots().map { it.id }.toSet() }
        val subjects = runBlocking { dao.getAllActiveSubjects().size }
        tab("Agenda")
        tap("Orario")
        tapDescription("Importa, esporta e altro")
        tap("Importa l'orario")
        tap(hasText("Scrivi", substring = true) and hasClickAction())
        type("Lunedì", "Lunedì\n8:15-9:15 Matematica\n9:15-10:15 Astronomia\nMartedì\n8:15-9:15 Italiano")
        tap(hasText("Controlla 3 lezioni") and hasClickAction())
        tap(hasText("Importa 3 lezioni") and hasClickAction())
        eventually("imported") { dao.getAllActiveSubjects().size == subjects + 1 }
        tap("Annulla")
        eventually("undone") { dao.getAllActiveSubjects().size == subjects && dao.getAllActiveTimetableSlots().map { it.id }.toSet() == before }
    }

    @Test
    fun universityExamWithHonours() {
        openWithDemo(CareerType.UNIVERSITA)
        tap("Esame")
        waitFor("Scegli l'esame")
        // Subjects are in a sideways list: the ones out of sight do not exist until it scrolls.
        val list = hasScrollToNodeAction() and hasAnyAncestor(isDialog())
        compose.onAllNodes(list).onFirst().performScrollToNode(hasText("Reti di Calcolatori"))
        tap("Reti di Calcolatori")
        waitFor("Scegli il voto")
        tapDescription("30 e lode")
        tap("Salva 30 e lode")
        eventually("exam saved") { dao.getAllActiveUniversityExams().any { it.isLode && it.dateEpochDay == java.time.LocalDate.now().toEpochDay() } }
        tab("Materie")
        tap(hasText("Basi di Dati") and hasClickAction())
        tap("+ Parziale")
        waitFor("Nuovo parziale")
        waitFor("Scegli il voto")
    }

    @Test
    fun everySettingsPageOpensAndTheGuideAnswers() {
        openWithDemo()
        tapDescription("Impostazioni")
        listOf("Il tuo percorso", "Aspetto", "Notifiche", "Timer di studio", "Silenzioso a scuola", "Backup e dati", "Privacy e sicurezza").forEach { name ->
            tap(hasText(name) and hasClickAction())
            waitFor(hasContentDescription("Indietro"))
            tapDescription("Indietro")
            waitFor("Backup e dati")
        }
        tap(hasText("Guida") and hasClickAction())
        type("Cerca", "pagella")
        tap(hasText("Il voto in pagella") and hasClickAction())
        waitFor("6,50 diventa 7")
    }

    @Test
    fun restoreCanBeUndone() {
        openWithDemo()
        val mine = runBlocking { dao.getActiveCareers().map { it.id }.toSet() }
        val other = DemoDataSeeder.buildScuolaMediaDemoPayload()
        val copy = JsonBackupManager.deserialize(JsonBackupManager.serialize(other)).getOrThrow()
        val previous = runBlocking { app.repository.restoreBackup(copy)!! }
        eventually("restored") { dao.getActiveCareers().size > mine.size }
        compose.onAllNodesWithText("Oggi").onFirst()
        runBlocking { app.repository.undoRestore(previous) }
        eventually("undone") { dao.getActiveCareers().map { it.id }.toSet() == mine }
        waitFor("LA TUA MEDIA")
    }

    @Test
    fun studySessionsCanBeDeletedOneByOneOrAllTogether() {
        openWithDemo()
        val career = runBlocking { dao.getActiveCareers().first { it.type == CareerType.SCUOLA } }
        suspend fun sessions() = dao.getAllActiveStudySessions().filter { it.careerId == career.id }
        val event = runBlocking { dao.getAllActiveAgendaEvents().first { it.careerId == career.id } }.copy(actualMinutes = 30)
        val linked = StudySessionEntity(
            id = "s_test", careerId = career.id, linkedEventId = event.id, durationMinutes = 13,
            dateEpochDay = java.time.LocalDate.now().toEpochDay() + 1, notes = "Prova"
        )
        runBlocking { dao.upsertAgendaEvent(event); dao.upsertStudySession(linked) }
        val all = runBlocking { sessions().map { it.id }.toSet() }

        tab("Studio")
        scrollDownTo("Le tue sessioni")
        tapDescription("Elimina la sessione di 13 minuti")
        eventually("one deleted, with its minutes") {
            sessions().map { it.id }.toSet() == all - "s_test" && dao.getAgendaEventById(event.id)!!.actualMinutes == 17
        }
        tap("Annulla")
        eventually("back") { sessions().size == all.size && dao.getAgendaEventById(event.id)!!.actualMinutes == 30 }

        // Clearing the list of actions leaves the sessions alone: they are the student's data.
        runBlocking { app.repository.clearActivityHistory(career.id) }
        assertEquals(all.size, runBlocking { sessions().size })

        tap("Elimina tutte")
        waitFor("Eliminare tutte le sessioni?")
        compose.onAllNodes(hasText("Elimina tutte") and hasClickAction()).onLast().performClick()
        eventually("all deleted") { sessions().isEmpty() }
        waitFor("Nessuna sessione ancora")
        assertTrue("other careers untouched", runBlocking { dao.getAllActiveStudySessions().none { it.careerId == career.id } })
    }

    @Test
    fun phoneCalendarIsOptionalAndNeverTouchesOtherCalendars() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        PhoneCalendarSync.PERMISSIONS.forEach { automation.grantRuntimePermission(app.packageName, it) }
        val calendars = CalendarContract.Calendars.CONTENT_URI
        fun local(uri: android.net.Uri, account: String) = uri.buildUpon()
            .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, account)
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL).build()
        val resolver = app.contentResolver
        val other = resolver.insert(local(calendars, "altro"), android.content.ContentValues().apply {
            put(CalendarContract.Calendars.ACCOUNT_NAME, "altro")
            put(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, "Famiglia")
            put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER)
            put(CalendarContract.Calendars.OWNER_ACCOUNT, "altro")
        })!!.lastPathSegment!!
        resolver.insert(CalendarContract.Events.CONTENT_URI, android.content.ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, other)
            put(CalendarContract.Events.TITLE, "Dentista")
            put(CalendarContract.Events.DTSTART, 1_800_000_000_000L)
            put(CalendarContract.Events.DTEND, 1_800_003_600_000L)
            put(CalendarContract.Events.EVENT_TIMEZONE, "Europe/Rome")
        })
        fun titles(account: String) = buildList {
            resolver.query(
                CalendarContract.Events.CONTENT_URI, arrayOf(CalendarContract.Events.TITLE),
                "${CalendarContract.Events.ACCOUNT_NAME} = ? AND ${CalendarContract.Events.DELETED} = 0", arrayOf(account), null
            )!!.use { while (it.moveToNext()) add(it.getString(0)) }
        }.sorted()
        suspend fun agenda() = dao.getAllActiveAgendaEvents().map { if (it.isCompleted) "✓ ${it.title}" else it.title }.sorted()

        try {
            openWithDemo()
            assertEquals("off until asked", emptyList<String>(), titles("ValutaMi"))
            tapDescription("Impostazioni")
            tap(hasText("Backup e dati") and hasClickAction())
            val page = hasScrollToNodeAction() and hasAnyDescendant(hasText("Ripristina una copia"))
            waitFor(page)
            val switch = hasText("Mostra lì i miei impegni") and isToggleable()
            compose.onAllNodes(page).onLast().performScrollToNode(switch)
            tap(switch)
            eventually("every event is there") { agenda().isNotEmpty() && titles("ValutaMi") == agenda() }

            val event = runBlocking { dao.getAllActiveAgendaEvents().first { !it.isCompleted } }
            runBlocking { app.repository.saveAgendaEvent(event.copy(title = "Titolo nuovo")) }
            eventually("a change arrives by itself") { "Titolo nuovo" in titles("ValutaMi") && titles("ValutaMi") == agenda() }
            runBlocking { app.repository.deleteAgendaEvent(event.id) }
            eventually("a deletion too") { "Titolo nuovo" !in titles("ValutaMi") && titles("ValutaMi") == agenda() }

            tap(switch)
            eventually("turned off, nothing left") { titles("ValutaMi").isEmpty() }
            assertEquals(listOf("Dentista"), titles("altro"))
        } finally {
            resolver.delete(local(calendars, "altro"), "${CalendarContract.Calendars.ACCOUNT_NAME} = 'altro'", null)
        }
    }
}
