package com.valutami.app

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.valutami.app.data.local.UserPreferencesRepository
import com.valutami.app.data.local.ValutaMiDatabase
import com.valutami.app.data.local.entities.ThemeMode
import com.valutami.app.system.BiometricLockManager
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BiometricAndMigrationTest {

    @Test
    fun biometricAuthenticatorsAvoidUnsupportedCombinationOnApi26To29() {
        val strongPlusCredential =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val weakPlusCredential =
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL

        listOf(Build.VERSION_CODES.O, Build.VERSION_CODES.Q).forEach { sdk ->
            val flags = BiometricLockManager.allowedAuthenticatorsForSdk(sdk)
            assertTrue("API $sdk must include BIOMETRIC_WEAK", (flags and BiometricManager.Authenticators.BIOMETRIC_WEAK) != 0)
            assertTrue("API $sdk must include DEVICE_CREDENTIAL", (flags and BiometricManager.Authenticators.DEVICE_CREDENTIAL) != 0)
            assertEquals("API $sdk must equal WEAK | DEVICE_CREDENTIAL", weakPlusCredential, flags)
            assertFalse("API $sdk must not equal STRONG | DEVICE_CREDENTIAL", flags == strongPlusCredential)
        }

        listOf(Build.VERSION_CODES.R, 35).forEach { sdk ->
            val flags = BiometricLockManager.allowedAuthenticatorsForSdk(sdk)
            assertTrue("API $sdk must include BIOMETRIC_STRONG", (flags and BiometricManager.Authenticators.BIOMETRIC_STRONG) != 0)
            assertTrue("API $sdk must include BIOMETRIC_WEAK", (flags and BiometricManager.Authenticators.BIOMETRIC_WEAK) != 0)
            assertTrue("API $sdk must include DEVICE_CREDENTIAL", (flags and BiometricManager.Authenticators.DEVICE_CREDENTIAL) != 0)
        }
    }

    @Test
    fun fullMigrationChain1To5IsIdempotentAndPreservesData() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val dbName = "migration_1_to_5_test.db"
        context.deleteDatabase(dbName)

        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE `careers` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `academicYearLabel` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE `subjects` (
                        `id` TEXT NOT NULL,
                        `careerId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE `agenda_events` (
                        `id` TEXT NOT NULL,
                        `careerId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("INSERT INTO `careers` (`id`, `name`, `type`, `academicYearLabel`) VALUES ('c-sc', 'Liceo', 'SCUOLA', '2025/2026')")
                db.execSQL("INSERT INTO `careers` (`id`, `name`, `type`, `academicYearLabel`) VALUES ('c-uni', 'Informatica', 'UNIVERSITA', '2025/2026')")
                db.execSQL("INSERT INTO `subjects` (`id`, `careerId`, `name`) VALUES ('s-1', 'c-sc', 'Matematica')")
                db.execSQL("INSERT INTO `agenda_events` (`id`, `careerId`, `title`) VALUES ('ev-1', 'c-sc', 'Verifica Storia')")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        try {
            val db = helper.writableDatabase
            val migrations = listOf(
                ValutaMiDatabase.MIGRATION_1_2,
                ValutaMiDatabase.MIGRATION_2_3,
                ValutaMiDatabase.MIGRATION_3_4,
                ValutaMiDatabase.MIGRATION_4_5
            )
            // Run full chain twice to prove strict idempotency
            migrations.forEach { it.migrate(db) }
            migrations.forEach { it.migrate(db) }

            // Verify careers targetAverage migration and new v3/v4 columns
            db.query("SELECT `id`, `targetAverage`, `annualSchoolHours`, `maxAbsencePercent` FROM `careers` ORDER BY `id`").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("c-sc", c.getString(0))
                assertEquals(7.5, c.getDouble(1), 0.001)
                assertEquals(1050.0, c.getDouble(2), 0.001)
                assertEquals(25.0, c.getDouble(3), 0.001)
                assertTrue(c.moveToNext())
                assertEquals("c-uni", c.getString(0))
                assertEquals(27.0, c.getDouble(1), 0.001)
            }

            // Verify tables & columns added across 1->5
            assertTrue(readColumnNames(db, "subjects").containsAll(setOf("building", "syllabusNotes", "officialReportCardTerm1", "officialReportCardTerm2")))
            assertTrue(readColumnNames(db, "agenda_events").containsAll(setOf("agendaId", "priority", "energyLevel", "estimatedMinutes", "actualMinutes", "urgentCallAlert")))
            assertTrue(readColumnNames(db, "student_todos").containsAll(setOf("id", "careerId", "isBrainDump", "estimatedMinutes", "subtasksText", "reminderMinutesBefore")))
            assertEquals(
                setOf("id", "careerId", "timestampMillis", "category", "actionTitle", "details", "entityId"),
                readColumnNames(db, "activity_history")
            )

            // Verify indexes created on agendas, agenda_events, student_todos, and activity_history
            assertTrue(readIndexNames(db, "agendas").contains("index_agendas_careerId"))
            assertTrue(readIndexNames(db, "agenda_events").contains("index_agenda_events_agendaId"))
            assertTrue(readIndexNames(db, "student_todos").containsAll(setOf("index_student_todos_careerId", "index_student_todos_subjectId", "index_student_todos_isCompleted")))
            assertTrue(readIndexNames(db, "activity_history").containsAll(setOf("index_activity_history_careerId", "index_activity_history_timestampMillis")))

            // Verify existing rows preserved with safe defaults
            db.query("SELECT `title`, `urgentCallAlert` FROM `agenda_events` WHERE `id` = 'ev-1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Verifica Storia", c.getString(0))
                assertEquals(0, c.getInt(1))
            }

            db.execSQL("INSERT INTO `student_todos` (`id`, `careerId`, `title`, `notes`, `priority`, `isPinned`, `isCompleted`, `updatedAt`, `isDeleted`, `needsSync`) VALUES ('td-1', 'c-sc', 'Ripassare', '', 1, 0, 0, 1000, 0, 1)")
            db.query("SELECT `title`, `reminderMinutesBefore` FROM `student_todos` WHERE `id` = 'td-1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Ripassare", c.getString(0))
                assertTrue(c.isNull(1))
            }

            db.execSQL(
                """
                INSERT INTO `activity_history` (`id`, `careerId`, `timestampMillis`, `category`, `actionTitle`, `details`, `entityId`)
                VALUES ('h-1', 'c-sc', 1700000000000, 'VOTO', 'Voto aggiunto', '8 in Matematica', 'g-1')
                """.trimIndent()
            )
            db.query("SELECT COUNT(*) FROM `activity_history`").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun partialMigration4To5StatesSucceedIdempotently() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val states = listOf("only_table", "only_urgent", "only_reminder")
        states.forEach { state ->
            val dbName = "migration_partial_$state.db"
            context.deleteDatabase(dbName)
            val callback = object : SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    val urgentCol = if (state == "only_urgent") ", `urgentCallAlert` INTEGER NOT NULL DEFAULT 0" else ""
                    val reminderCol = if (state == "only_reminder") ", `reminderMinutesBefore` INTEGER" else ""
                    db.execSQL("CREATE TABLE `agenda_events` (`id` TEXT NOT NULL, `title` TEXT NOT NULL$urgentCol, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE `student_todos` (`id` TEXT NOT NULL, `title` TEXT NOT NULL$reminderCol, PRIMARY KEY(`id`))")
                    if (state == "only_table") {
                        db.execSQL("CREATE TABLE `activity_history` (`id` TEXT NOT NULL, `careerId` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, `category` TEXT NOT NULL, `actionTitle` TEXT NOT NULL, `details` TEXT NOT NULL, `entityId` TEXT, PRIMARY KEY(`id`))")
                    }
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }
            val helper = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context).name(dbName).callback(callback).build()
            )
            try {
                val db = helper.writableDatabase
                ValutaMiDatabase.MIGRATION_4_5.migrate(db)
                ValutaMiDatabase.MIGRATION_4_5.migrate(db)
                assertTrue("[$state] urgentCallAlert", readColumnNames(db, "agenda_events").contains("urgentCallAlert"))
                assertTrue("[$state] reminderMinutesBefore", readColumnNames(db, "student_todos").contains("reminderMinutesBefore"))
                assertTrue("[$state] activity_history indexes", readIndexNames(db, "activity_history").containsAll(setOf("index_activity_history_careerId", "index_activity_history_timestampMillis")))
            } finally {
                helper.close()
                context.deleteDatabase(dbName)
            }
        }
    }

    @Test
    fun userPreferencesMigratesAndIsolatesSchoolGpsAndClearsPersonalDataOnReset() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val dsFile = context.preferencesDataStoreFile("valutami_prefs")
        dsFile.delete()
        context.getSharedPreferences("valutami_local_private_prefs", Context.MODE_PRIVATE).edit().clear().commit()

        // Seed legacy GPS keys into DataStore before instantiating UserPreferencesRepository
        val seedJob = SupervisorJob()
        val seedScope = CoroutineScope(Dispatchers.IO + seedJob)
        val seedStore = PreferenceDataStoreFactory.create(scope = seedScope) { dsFile }
        seedStore.edit {
            it[stringPreferencesKey("school_name")] = "Liceo Volta"
            it[doublePreferencesKey("school_lat")] = 45.4642
            it[doublePreferencesKey("school_lng")] = 9.1900
            it[booleanPreferencesKey("is_at_school_active")] = true
            it[intPreferencesKey("school_previous_dnd_filter")] = 2
            it[stringPreferencesKey("theme_mode")] = ThemeMode.DARK.name
        }
        seedJob.cancel()
        seedJob.join()

        val repo = UserPreferencesRepository(context)
        val migrated = repo.preferences.first()
        assertEquals("Liceo Volta", migrated.schoolName)
        assertEquals(45.4642, migrated.schoolLat!!, 0.0001)
        assertEquals(9.1900, migrated.schoolLng!!, 0.0001)
        assertTrue(migrated.isAtSchoolActive)
        assertEquals(2, migrated.schoolPreviousDndFilter)
        assertEquals(ThemeMode.DARK, migrated.themeMode)

        // Confirm legacy keys were copied into local-only SharedPreferences and removed from DataStore bytes
        val localSp = context.getSharedPreferences("valutami_local_private_prefs", Context.MODE_PRIVATE)
        assertEquals("Liceo Volta", localSp.getString("school_name", null))
        assertTrue(localSp.contains("school_lat"))
        assertTrue(localSp.contains("school_lng"))
        val dsRaw = dsFile.readBytes().toString(Charsets.ISO_8859_1)
        assertFalse("school_lat must be removed from backed-up DataStore", dsRaw.contains("school_lat"))
        assertFalse("school_lng must be removed from backed-up DataStore", dsRaw.contains("school_lng"))
        assertFalse("school_name must be removed from backed-up DataStore", dsRaw.contains("school_name"))

        // Update personal/account/AI/sync/URI fields and school coordinates, then clearPersonalAndAccountData()
        repo.setActiveCareerId("c-1")
        repo.setOnboardingCompleted(true)
        repo.setTutorialCompleted(true)
        repo.setGoogleDriveBackupUri("content://drive/backup")
        repo.setGoogleDriveAccountHint("mario@gmail.com")
        repo.setAutoGoogleDriveBackup(true)
        repo.setLastGoogleDriveBackupMillis(12345L)
        repo.setCustomTimerRingtoneUri("content://audio/song.mp3")
        repo.setCustomTimerRingtoneName("song.mp3")
        repo.setAiEnabled(true)
        repo.setAiModel("custom-model")
        repo.setAiBaseUrl("https://example.invalid")
        repo.updateSyncTimestamps(999L, 888L)
        repo.updateSchoolGeofenceConfig(true, "Scuola Nuova", 41.9028, 12.4964, 300, true)

        val updated = repo.preferences.first()
        assertEquals("Scuola Nuova", updated.schoolName)
        assertEquals(41.9028, updated.schoolLat!!, 0.0001)
        assertEquals(12.4964, updated.schoolLng!!, 0.0001)

        repo.clearPersonalAndAccountData()
        val afterReset = repo.preferences.first()
        assertNull(afterReset.activeCareerId)
        assertFalse(afterReset.onboardingCompleted)
        assertFalse(afterReset.tutorialCompleted)
        assertEquals("La mia scuola", afterReset.schoolName)
        assertNull(afterReset.schoolLat)
        assertNull(afterReset.schoolLng)
        assertFalse(afterReset.isAtSchoolActive)
        assertEquals(-1, afterReset.schoolPreviousDndFilter)
        assertNull(afterReset.googleDriveBackupUri)
        assertEquals("", afterReset.googleDriveAccountHint)
        assertFalse(afterReset.autoGoogleDriveBackup)
        assertEquals(0L, afterReset.lastGoogleDriveBackupMillis)
        assertNull(afterReset.customTimerRingtoneUri)
        assertEquals("", afterReset.customTimerRingtoneName)
        assertFalse(afterReset.aiEnabled)
        assertEquals("gemini-2.5-flash", afterReset.aiModel)
        assertEquals("", afterReset.aiBaseUrl)
        assertEquals(0L, afterReset.lastCloudSyncMillis)
        assertEquals(0L, afterReset.lastPulledRemoteUpdatedAt)
        // Visual theme preference preserved
        assertEquals(ThemeMode.DARK, afterReset.themeMode)
        assertEquals(0, localSp.all.size)
    }

    private fun readColumnNames(db: SupportSQLiteDatabase, table: String): Set<String> {
        val cols = mutableSetOf<String>()
        db.query("PRAGMA table_info(`$table`)").use { c ->
            val idx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                cols.add(c.getString(idx))
            }
        }
        return cols
    }

    private fun readIndexNames(db: SupportSQLiteDatabase, table: String): Set<String> {
        val idxs = mutableSetOf<String>()
        db.query("PRAGMA index_list(`$table`)").use { c ->
            val idx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                idxs.add(c.getString(idx))
            }
        }
        return idxs
    }
}
