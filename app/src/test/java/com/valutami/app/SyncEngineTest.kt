package com.valutami.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.valutami.app.data.local.ValutaMiDatabase
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.sync.RemotePage
import com.valutami.app.data.sync.RemoteRecord
import com.valutami.app.data.sync.RemoteRecordStore
import com.valutami.app.data.sync.SyncEngine
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class SyncEngineTest {
    /** The cloud, with its own clock. */
    private class FakeCloud : RemoteRecordStore {
        val rows = LinkedHashMap<String, Pair<Long, RemoteRecord>>()
        var clock = 1_000L
        var failAfterWrites = Int.MAX_VALUE
        var onWrite: suspend (RemoteRecord) -> Unit = {}

        override suspend fun changesAfter(cursor: Long): RemotePage {
            val page = rows.values.filter { it.first > cursor }.sortedBy { it.first }.take(3)
            return RemotePage(page.map { it.second }, page.lastOrNull()?.first ?: cursor, page.size == 3)
        }

        override suspend fun writeIfNewer(record: RemoteRecord): RemoteRecord? {
            if (failAfterWrites-- <= 0) throw java.io.IOException("rete persa")
            val key = record.entityType + record.entityId
            rows[key]?.second?.takeIf { it.updatedAt > record.updatedAt }?.let { return it }
            rows[key] = ++clock to record
            onWrite(record)
            return null
        }
    }

    private inner class Phone(cloud: FakeCloud) {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), ValutaMiDatabase::class.java)
            .allowMainThreadQueries().build().also { opened += it }
        val dao = db.dao()
        private val engine = SyncEngine(dao, cloud)
        var cursor = 0L
        suspend fun sync() = engine.sync(cursor).also { cursor = it.cursor }
        suspend fun put(id: String, title: String, at: Long) = dao.upsertTodo(StudentTodoEntity(id, "c", title = title, updatedAt = at, needsSync = true))
        suspend fun title(id: String) = dao.getTodoById(id)?.title
    }

    private val opened = mutableListOf<ValutaMiDatabase>()

    @After
    fun close() = opened.forEach { it.close() }

    @Test
    fun itemsReachTheOtherPhoneAcrossPages() = runBlocking {
        val cloud = FakeCloud()
        val a = Phone(cloud); val b = Phone(cloud)
        a.dao.upsertCareer(CareerEntity(id = "c", name = "Liceo", type = CareerType.SCUOLA, academicYearLabel = "2026/2027", updatedAt = 5))
        repeat(10) { a.put("t$it", "Compito $it", 10L + it) }
        assertEquals(11, a.sync().pushed)
        assertEquals(11, b.sync().pulled)
        assertEquals("Compito 9", b.title("t9"))
        assertEquals(0, a.sync().pushed)
        assertEquals(0, b.sync().let { it.pushed + it.pulled })
    }

    @Test
    fun anOldPhoneComingBackNeverOverwritesNewerWork() = runBlocking {
        val cloud = FakeCloud()
        val a = Phone(cloud); val b = Phone(cloud)
        a.put("t", "originale", 10); a.sync(); b.sync()
        b.put("t", "vecchia modifica offline", 20)
        a.put("t", "modifica recente", 30); a.sync()
        b.sync(); a.sync()
        assertEquals("modifica recente", a.title("t"))
        assertEquals("modifica recente", b.title("t"))
        assertTrue(b.dao.getUnsyncedTodos().isEmpty())
    }

    @Test
    fun anEditMadeByTheOtherPhoneDuringTheUploadIsKept() = runBlocking {
        val cloud = FakeCloud()
        val a = Phone(cloud); val b = Phone(cloud)
        a.put("x", "x", 10); a.put("t", "vecchia", 20)
        // The other phone writes after this one has read the cloud and before it sends "t".
        cloud.onWrite = { if (it.entityId == "x") { cloud.onWrite = {}; b.put("t", "più nuova", 50); b.sync() } }
        a.sync()
        assertEquals("più nuova", a.title("t"))
        assertTrue("più nuova" in cloud.rows.getValue("STUDENT_TODOt").second.payloadJson)
    }

    @Test
    fun anEditMadeWhileSendingIsSentNextTime() = runBlocking {
        val cloud = FakeCloud()
        val a = Phone(cloud)
        a.put("t", "prima", 10)
        cloud.onWrite = { cloud.onWrite = {}; a.put("t", "dopo", 20) }
        a.sync()
        assertEquals(1, a.dao.getUnsyncedTodos().size)
        a.sync()
        assertTrue("dopo" in cloud.rows.getValue("STUDENT_TODOt").second.payloadJson)
    }

    @Test
    fun deletionsTravelAndLostConnectionsResume() = runBlocking {
        val cloud = FakeCloud()
        val a = Phone(cloud); val b = Phone(cloud)
        repeat(4) { a.put("t$it", "$it", 10) }
        cloud.failAfterWrites = 2
        assertTrue(runCatching { a.sync() }.isFailure)
        assertEquals(2, a.dao.getUnsyncedTodos().size)
        cloud.failAfterWrites = Int.MAX_VALUE
        a.sync(); b.sync()
        a.dao.softDeleteTodo("t0", 99); a.sync(); b.sync()
        assertTrue(b.dao.getTodoById("t0")!!.isDeleted)
        assertEquals(3, b.dao.getAllActiveTodos().size)
    }

    @Test
    fun recordsFromANewerVersionAreNotSkippedForever() = runBlocking {
        val cloud = FakeCloud()
        val a = Phone(cloud); val b = Phone(cloud)
        a.put("t", "ok", 10); a.sync()
        cloud.rows["futuro"] = ++cloud.clock to RemoteRecord("STUDENT_TODO", "f", """{"id":"f","nuovo":1}""", 10, false)
        cloud.rows["tipo"] = ++cloud.clock to RemoteRecord("NOVITA", "n", "{}", 10, false)
        val outcome = b.sync()
        assertEquals(2, outcome.unreadable)
        assertEquals("ok", b.title("t"))
        assertEquals(0L, b.cursor)
        cloud.rows["futuro"] = ++cloud.clock to RemoteRecord("STUDENT_TODO", "f", """{"id":"f","careerId":"c","title":"ora leggibile"}""", 11, false)
        b.sync()
        assertEquals("ora leggibile", b.title("f"))
    }

    @Test
    fun aHugeNoteDoesNotBlockTheRest() = runBlocking {
        val cloud = FakeCloud()
        val a = Phone(cloud)
        a.put("grande", "x".repeat(40_000), 10); a.put("t", "ok", 10)
        val outcome = a.sync()
        assertEquals(1, outcome.tooLarge)
        assertEquals(1, outcome.pushed)
        assertNotNull(cloud.rows["STUDENT_TODOt"])
        assertFalse("STUDENT_TODOgrande" in cloud.rows)
    }

    @Test
    fun switchingAccountSendsEverythingAgain() = runBlocking {
        val a = Phone(FakeCloud())
        a.put("t", "ok", 10); a.sync()
        assertTrue(a.dao.getUnsyncedTodos().isEmpty())
        a.dao.requeueEverything()
        assertEquals(1, a.dao.getUnsyncedTodos().size)
    }
}
