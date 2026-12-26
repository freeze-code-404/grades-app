package com.valutami.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.valutami.app.data.local.entities.AcademicPeriodEntity
import com.valutami.app.data.local.entities.ActivityHistoryEntity
import com.valutami.app.data.local.entities.AgendaBoardEntity
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.PartialExamEntity
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.local.entities.StudySessionEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.UniversityExamEntity

@Database(
    entities = [
        CareerEntity::class,
        AgendaBoardEntity::class,
        AcademicPeriodEntity::class,
        SubjectEntity::class,
        SchoolGradeEntity::class,
        UniversityExamEntity::class,
        PartialExamEntity::class,
        TimetableSlotEntity::class,
        AgendaEventEntity::class,
        AttendanceRecordEntity::class,
        StudySessionEntity::class,
        StudentTodoEntity::class,
        ActivityHistoryEntity::class
    ],
    version = 5,
    exportSchema = false
)
@TypeConverters(ValutaMiConverters::class)
abstract class ValutaMiDatabase : RoomDatabase() {
    abstract fun dao(): ValutaMiDao

    companion object {
        @Volatile
        private var instance: ValutaMiDatabase? = null

        private fun SupportSQLiteDatabase.hasColumn(table: String, column: String): Boolean {
            query("PRAGMA table_info(`$table`)").use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                if (nameIndex < 0) return false
                while (cursor.moveToNext()) {
                    if (cursor.getString(nameIndex) == column) return true
                }
            }
            return false
        }

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `agendas` (
                        `id` TEXT NOT NULL,
                        `careerId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `needsSync` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_agendas_careerId` ON `agendas` (`careerId`)")

                if (!db.hasColumn("subjects", "building")) {
                    db.execSQL("ALTER TABLE `subjects` ADD COLUMN `building` TEXT NOT NULL DEFAULT ''")
                }
                if (!db.hasColumn("subjects", "syllabusNotes")) {
                    db.execSQL("ALTER TABLE `subjects` ADD COLUMN `syllabusNotes` TEXT NOT NULL DEFAULT ''")
                }
                if (!db.hasColumn("agenda_events", "agendaId")) {
                    db.execSQL("ALTER TABLE `agenda_events` ADD COLUMN `agendaId` TEXT")
                }
                if (!db.hasColumn("agenda_events", "priority")) {
                    db.execSQL("ALTER TABLE `agenda_events` ADD COLUMN `priority` INTEGER NOT NULL DEFAULT 1")
                }
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_agenda_events_agendaId` ON `agenda_events` (`agendaId`)")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!db.hasColumn("careers", "targetAverage")) {
                    db.execSQL("ALTER TABLE `careers` ADD COLUMN `targetAverage` REAL NOT NULL DEFAULT 7.5")
                    db.execSQL("UPDATE `careers` SET `targetAverage` = 27.0 WHERE `type` = 'UNIVERSITA' AND `targetAverage` < 11.0")
                }
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `student_todos` (
                        `id` TEXT NOT NULL,
                        `careerId` TEXT NOT NULL,
                        `subjectId` TEXT,
                        `title` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `dueDateEpochDay` INTEGER,
                        `priority` INTEGER NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `needsSync` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_student_todos_careerId` ON `student_todos` (`careerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_student_todos_subjectId` ON `student_todos` (`subjectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_student_todos_isCompleted` ON `student_todos` (`isCompleted`)")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!db.hasColumn("careers", "annualSchoolHours")) {
                    db.execSQL("ALTER TABLE `careers` ADD COLUMN `annualSchoolHours` REAL NOT NULL DEFAULT 1050.0")
                }
                if (!db.hasColumn("careers", "maxAbsencePercent")) {
                    db.execSQL("ALTER TABLE `careers` ADD COLUMN `maxAbsencePercent` REAL NOT NULL DEFAULT 25.0")
                }
                if (!db.hasColumn("subjects", "officialReportCardTerm1")) {
                    db.execSQL("ALTER TABLE `subjects` ADD COLUMN `officialReportCardTerm1` INTEGER")
                }
                if (!db.hasColumn("subjects", "officialReportCardTerm2")) {
                    db.execSQL("ALTER TABLE `subjects` ADD COLUMN `officialReportCardTerm2` INTEGER")
                }
                if (!db.hasColumn("agenda_events", "energyLevel")) {
                    db.execSQL("ALTER TABLE `agenda_events` ADD COLUMN `energyLevel` INTEGER NOT NULL DEFAULT 1")
                }
                if (!db.hasColumn("agenda_events", "estimatedMinutes")) {
                    db.execSQL("ALTER TABLE `agenda_events` ADD COLUMN `estimatedMinutes` INTEGER NOT NULL DEFAULT 45")
                }
                if (!db.hasColumn("agenda_events", "actualMinutes")) {
                    db.execSQL("ALTER TABLE `agenda_events` ADD COLUMN `actualMinutes` INTEGER NOT NULL DEFAULT 0")
                }
                if (!db.hasColumn("student_todos", "isBrainDump")) {
                    db.execSQL("ALTER TABLE `student_todos` ADD COLUMN `isBrainDump` INTEGER NOT NULL DEFAULT 0")
                }
                if (!db.hasColumn("student_todos", "estimatedMinutes")) {
                    db.execSQL("ALTER TABLE `student_todos` ADD COLUMN `estimatedMinutes` INTEGER NOT NULL DEFAULT 30")
                }
                if (!db.hasColumn("student_todos", "actualMinutes")) {
                    db.execSQL("ALTER TABLE `student_todos` ADD COLUMN `actualMinutes` INTEGER NOT NULL DEFAULT 0")
                }
                if (!db.hasColumn("student_todos", "scheduledStartMinute")) {
                    db.execSQL("ALTER TABLE `student_todos` ADD COLUMN `scheduledStartMinute` INTEGER")
                }
                if (!db.hasColumn("student_todos", "energyLevel")) {
                    db.execSQL("ALTER TABLE `student_todos` ADD COLUMN `energyLevel` INTEGER NOT NULL DEFAULT 1")
                }
                if (!db.hasColumn("student_todos", "subtasksText")) {
                    db.execSQL("ALTER TABLE `student_todos` ADD COLUMN `subtasksText` TEXT NOT NULL DEFAULT ''")
                }
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `activity_history` (
                        `id` TEXT NOT NULL,
                        `careerId` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        `category` TEXT NOT NULL,
                        `actionTitle` TEXT NOT NULL,
                        `details` TEXT NOT NULL,
                        `entityId` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_activity_history_careerId` ON `activity_history` (`careerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_activity_history_timestampMillis` ON `activity_history` (`timestampMillis`)")

                if (!db.hasColumn("agenda_events", "urgentCallAlert")) {
                    db.execSQL("ALTER TABLE `agenda_events` ADD COLUMN `urgentCallAlert` INTEGER NOT NULL DEFAULT 0")
                }
                if (!db.hasColumn("student_todos", "reminderMinutesBefore")) {
                    db.execSQL("ALTER TABLE `student_todos` ADD COLUMN `reminderMinutesBefore` INTEGER")
                }
            }
        }

        fun getInstance(context: Context): ValutaMiDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ValutaMiDatabase::class.java,
                    "valutami_database.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
