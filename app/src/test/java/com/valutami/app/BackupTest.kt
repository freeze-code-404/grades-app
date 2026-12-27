package com.valutami.app

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.valutami.app.data.ValutaMiRepository
import com.valutami.app.data.backup.AutoBackup
import com.valutami.app.data.export.JsonBackupManager
import com.valutami.app.data.local.AutoBackupState
import com.valutami.app.data.local.DemoDataSeeder
import com.valutami.app.data.local.UserPreferencesRepository
import com.valutami.app.data.local.ValutaMiDatabase
import com.valutami.app.data.local.entities.StudentTodoEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
// Its own SDK level means its own sandbox: the DataStore singleton is not shared with other tests.
@Config(sdk = [35], application = Application::class)
class BackupTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, ValutaMiDatabase::class.java).allowMainThreadQueries().build()
    private val prefs = UserPreferencesRepository(context)
    private val repository = ValutaMiRepository(context, db.dao(), prefs, db)

    @After
    fun close() = db.close()

    private suspend fun counts() = db.dao().run {
        listOf(getActiveCareers().size, getAllActiveSubjects().size, getAllActiveSchoolGrades().size, getAllActiveAgendaEvents().size, getAllActiveTodos().size)
    }

    @Test
    fun aBackupBringsBackEverythingOnANewPhone() = runBlocking {
        repository.seedDemoData()
        prefs.setWeekAReferenceMonday(20_000L)
        val before = counts()
        val json = repository.buildBackupJson()
        repository.resetAllLocalData()
        prefs.setWeekAReferenceMonday(20_007L)
        assertEquals(listOf(0, 0, 0, 0, 0), counts())
        val previous = repository.restoreBackup(JsonBackupManager.deserialize(json).getOrThrow())
        assertNull("nothing to undo on an empty phone", previous)
        assertEquals(before, counts())
        val restored = prefs.preferences.first()
        assertEquals(20_000L, restored.weekAReferenceMondayEpochDay)
        assertTrue(restored.onboardingCompleted)
        assertNotNull(restored.activeCareerId)
    }

    @Test
    fun undoingARestorePutsBackExactlyWhatWasThere() = runBlocking {
        val demo = JsonBackupManager.deserialize(JsonBackupManager.serialize(DemoDataSeeder.buildDemoPayload())).getOrThrow()
        val mine = demo.careers.first().copy(id = "mia", name = "La mia")
        repository.saveCareer(mine, setActive = true)
        repository.saveTodo(StudentTodoEntity("nota", "mia", title = "prima"))
        val previous = repository.restoreBackup(demo)!!
        assertEquals(demo.careers.size + 1, db.dao().getActiveCareers().size)
        repository.undoRestore(previous)
        assertEquals(listOf("mia"), db.dao().getActiveCareers().map { it.id })
        assertEquals("prima", db.dao().getAllActiveTodos().single().title)
        assertEquals("mia", prefs.preferences.first().activeCareerId)
    }

    @Test
    fun wrongFilesAreRefusedInPlainItalian() {
        listOf("", "ciao", "{\"a\":1}", "{\"careers\":[]}", "[1,2]", "{\"careers\":[{\"id\":\"x\"", "{\"careers\":[{\"id\":\"x\",\"type\":\"ASTRONAUTA\"}]}").forEach { raw ->
            val error = JsonBackupManager.deserialize(raw).exceptionOrNull()
            assertNotNull(raw, error)
            assertTrue("$raw -> ${error!!.message}", error.message!!.startsWith("Questo"))
        }
    }

    @Test
    fun theAutomaticCopyNeverReplacesAFullFileWithAnEmptyOne() = runBlocking {
        val file = File(context.cacheDir, "copia.json").apply { writeText("copia piena") }
        val uri = Uri.parse("content://drive/copia")
        shadowOf(context.contentResolver).run {
            registerInputStreamSupplier(uri) { file.inputStream() }
            registerOutputStreamSupplier(uri) { file.outputStream() }
        }
        prefs.setAutoBackup(AutoBackupState(uri = uri.toString(), fileName = "copia.json"))
        AutoBackup.run(context, repository)
        assertEquals("copia piena", file.readText())

        repository.seedDemoData()
        assertTrue(AutoBackup.run(context, repository).isSuccess)
        assertEquals(counts()[2], JsonBackupManager.deserialize(file.readText()).getOrThrow().schoolGrades.size)
        assertTrue(prefs.autoBackupState().value.lastSuccessMillis > 0)

        repository.resetAllLocalData()
        assertNull("reset also forgets where the copy is", prefs.autoBackupState().value.uri)
        assertTrue(File(context.noBackupFilesDir, "copie").listFiles().isNullOrEmpty())
    }

    @Test
    fun aMissingFileIsReportedNotHidden() = runBlocking {
        repository.seedDemoData()
        val uri = Uri.parse("content://drive/sparito")
        shadowOf(context.contentResolver).registerOutputStreamSupplier(uri) { throw SecurityException("revoked") }
        prefs.setAutoBackup(AutoBackupState(uri = uri.toString()))
        assertTrue(AutoBackup.run(context, repository).isFailure)
        assertNotNull(prefs.autoBackupState().value.lastError)
        assertEquals(0L, prefs.autoBackupState().value.lastSuccessMillis)
    }
}
