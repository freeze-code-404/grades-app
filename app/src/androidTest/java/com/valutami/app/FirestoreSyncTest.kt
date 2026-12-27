package com.valutami.app

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.valutami.app.data.local.ValutaMiDatabase
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.sync.FirestoreRecordStore
import com.valutami.app.data.sync.RemoteRecord
import com.valutami.app.data.sync.SyncEngine
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * The real Firestore and Auth clients against the Firebase emulators, with the real security rules:
 * `firebase emulators:start --only firestore,auth --project demo-valutami` (ports 8080 and 9099).
 */
@RunWith(AndroidJUnit4::class)
class FirestoreSyncTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private inner class Phone(account: String) {
        private val app = FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder().setProjectId("demo-valutami").setApplicationId("1:1:android:1").setApiKey("fake").build(),
            UUID.randomUUID().toString()
        )
        private val auth = FirebaseAuth.getInstance(app).apply { useEmulator("10.0.2.2", 9099) }
        private val firestore = FirebaseFirestore.getInstance(app).apply { useEmulator("10.0.2.2", 8080) }
        val dao = Room.inMemoryDatabaseBuilder(context, ValutaMiDatabase::class.java).build().dao()
        val uid: String = runBlocking {
            val token = """{"sub":"$account","email":"$account@example.com","email_verified":true}"""
            auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await().user!!.uid
        }
        val store = storeOf(uid)
        private var cursor = 0L
        fun storeOf(owner: String) = FirestoreRecordStore(firestore, owner)
        suspend fun sync() = SyncEngine(dao, store).sync(cursor).also { cursor = it.cursor }
        suspend fun put(id: String, title: String, at: Long) = dao.upsertTodo(StudentTodoEntity(id, "c", title = title, updatedAt = at))
        suspend fun title(id: String) = dao.getTodoById(id)?.title
    }

    private fun account() = "studente" + UUID.randomUUID().toString().take(8)

    @Test
    fun twoPhonesShareTheSameWork() = runBlocking {
        val account = account()
        val a = Phone(account)
        val b = Phone(account)
        assertEquals(a.uid, b.uid)
        a.put("t1", "uno", 10)
        a.put("con/barra", "due", 10)
        assertEquals(2, a.sync().pushed)
        assertEquals(2, b.sync().pulled)
        assertEquals("due", b.title("con/barra"))

        b.put("t1", "vecchia, scritta offline", 20)
        a.put("t1", "recente", 30)
        a.sync(); b.sync(); a.sync()
        assertEquals("recente", a.title("t1"))
        assertEquals("recente", b.title("t1"))

        a.dao.softDeleteTodo("t1", 40)
        a.sync(); b.sync()
        assertTrue(b.dao.getTodoById("t1")!!.isDeleted)
    }

    @Test
    fun manyRecordsArriveInPagesAndCanBeDeleted() = runBlocking {
        val account = account()
        val a = Phone(account)
        val b = Phone(account)
        repeat(320) { a.put("n$it", "$it", 10) }
        assertEquals(320, a.sync().pushed)
        assertEquals(320, b.sync().pulled)
        a.store.deleteEverything()
        assertTrue(a.store.changesAfter(0L).records.isEmpty())
    }

    @Test
    fun anotherAccountIsLockedOut() = runBlocking {
        val owner = Phone(account())
        val stranger = Phone(account())
        owner.put("t", "privato", 10)
        owner.sync()
        fun denied(block: suspend () -> Unit) = assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            (runCatching { runBlocking { block() } }.exceptionOrNull() as? FirebaseFirestoreException)?.code
        )
        denied { stranger.storeOf(owner.uid).changesAfter(0L) }
        denied { stranger.storeOf(owner.uid).writeIfNewer(RemoteRecord("STUDENT_TODO", "t", "{}", 99, false)) }
        assertNull(stranger.title("t"))
    }
}
