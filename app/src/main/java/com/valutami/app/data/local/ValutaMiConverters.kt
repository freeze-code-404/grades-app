package com.valutami.app.data.local

import androidx.room.TypeConverter
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.AttendanceType
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.CategoryAverageMode
import com.valutami.app.data.local.entities.ExamStatus
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.data.local.entities.SchoolYearTier
import com.valutami.app.data.local.entities.WeekPattern

class ValutaMiConverters {
    @TypeConverter fun fromCareerType(value: CareerType): String = value.name
    @TypeConverter fun toCareerType(value: String): CareerType = CareerType.valueOf(value)

    @TypeConverter fun fromCategoryAverageMode(value: CategoryAverageMode): String = value.name
    @TypeConverter fun toCategoryAverageMode(value: String): CategoryAverageMode = CategoryAverageMode.valueOf(value)

    @TypeConverter fun fromSchoolYearTier(value: SchoolYearTier): String = value.name
    @TypeConverter fun toSchoolYearTier(value: String): SchoolYearTier = SchoolYearTier.valueOf(value)

    @TypeConverter fun fromGradeCategory(value: GradeCategory): String = value.name
    @TypeConverter fun toGradeCategory(value: String): GradeCategory = GradeCategory.valueOf(value)

    @TypeConverter fun fromExamStatus(value: ExamStatus): String = value.name
    @TypeConverter fun toExamStatus(value: String): ExamStatus = ExamStatus.valueOf(value)

    @TypeConverter fun fromWeekPattern(value: WeekPattern): String = value.name
    @TypeConverter fun toWeekPattern(value: String): WeekPattern = WeekPattern.valueOf(value)

    @TypeConverter fun fromAgendaEventType(value: AgendaEventType): String = value.name
    @TypeConverter fun toAgendaEventType(value: String): AgendaEventType = AgendaEventType.valueOf(value)

    @TypeConverter fun fromAttendanceType(value: AttendanceType): String = value.name
    @TypeConverter fun toAttendanceType(value: String): AttendanceType = AttendanceType.valueOf(value)
}
