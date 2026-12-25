package com.valutami.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.valutami.app.data.local.entities.AcademicPeriodEntity
import com.valutami.app.data.local.entities.AgendaBoardEntity
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.PartialExamEntity
import com.valutami.app.data.local.entities.SchoolGradeEntity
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
        StudySessionEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(ValutaMiConverters::class)
abstract class ValutaMiDatabase : RoomDatabase() {
    abstract fun dao(): ValutaMiDao

    companion object {
        @Volatile
        private var instance: ValutaMiDatabase? = null

        fun getInstance(context: Context): ValutaMiDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ValutaMiDatabase::class.java,
                    "valutami_database.db"
                ).fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
