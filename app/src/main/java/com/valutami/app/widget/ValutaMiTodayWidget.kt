package com.valutami.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.valutami.app.MainActivity
import com.valutami.app.ValutaMiApplication
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.WeekPattern
import com.valutami.app.domain.calculator.SchoolPerformanceCalculator
import com.valutami.app.domain.calculator.UniversityPerformanceCalculator
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

data class WidgetSnapshot(
    val careerName: String,
    val averageLabel: String,
    val averageCaption: String,
    val todayLessons: List<String>,
    val nextEventLabel: String?
)

class ValutaMiTodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        provideContent {
            GlanceTheme {
                WidgetContent(snapshot)
            }
        }
    }

    private suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        val app = context.applicationContext as? ValutaMiApplication
            ?: return WidgetSnapshot("ValutaMi", "—", "Media", emptyList(), null)
        val prefs = app.preferencesRepository.preferences.first()
        val dao = app.database.dao()
        val careers = dao.getActiveCareers()
        val career = careers.firstOrNull { it.id == prefs.activeCareerId } ?: careers.firstOrNull()
            ?: return WidgetSnapshot("ValutaMi", "—", "Avvia per configurare", emptyList(), null)

        val subjects = dao.getSubjectsForCareer(career.id)
        val subjectMap = subjects.associateBy { it.id }
        val today = LocalDate.now()
        val weeksSinceA = ChronoUnit.WEEKS.between(
            LocalDate.ofEpochDay(prefs.weekAReferenceMondayEpochDay),
            today
        )
        val isWeekA = (Math.floorMod(weeksSinceA, 2L) == 0L)

        val (avgText, caption) = if (career.type == CareerType.SCUOLA) {
            val grades = dao.getSchoolGradesForCareer(career.id)
            val summary = SchoolPerformanceCalculator.computeSummary(career, subjects, grades)
            val v = summary.overallAverage?.let { String.format(Locale.ITALY, "%.2f", it) } ?: "—"
            v to "Media scolastica"
        } else {
            val exams = dao.getUniversityExamsForCareer(career.id)
            val summary = UniversityPerformanceCalculator.computeSummary(career, subjects, exams, emptyList())
            val v = summary.weightedAverage?.let { String.format(Locale.ITALY, "%.2f", it) } ?: "—"
            v to "Media • ${summary.earnedCfu}/${career.totalTargetCfu} CFU"
        }

        val todayLessons = dao.getTimetableForCareer(career.id)
            .filter {
                it.dayOfWeek == today.dayOfWeek.value &&
                    (it.weekPattern == WeekPattern.EVERY_WEEK ||
                        (isWeekA && it.weekPattern == WeekPattern.WEEK_A) ||
                        (!isWeekA && it.weekPattern == WeekPattern.WEEK_B))
            }
            .sortedBy { it.startMinuteOfDay }
            .take(3)
            .map { slot ->
                val h = slot.startMinuteOfDay / 60
                val m = slot.startMinuteOfDay % 60
                val time = String.format(Locale.ITALY, "%02d:%02d", h, m)
                val sub = subjectMap[slot.subjectId]?.name ?: "Lezione"
                "$time $sub"
            }

        val nextEv = dao.getAgendaEventsForCareer(career.id)
            .filter { !it.isCompleted && it.dateEpochDay >= today.toEpochDay() }
            .minByOrNull { it.dateEpochDay }
            ?.let { ev ->
                val d = LocalDate.ofEpochDay(ev.dateEpochDay).format(DateTimeFormatter.ofPattern("dd/MM"))
                "$d • ${ev.type.labelIt}: ${ev.title}"
            }

        return WidgetSnapshot(career.name, avgText, caption, todayLessons, nextEv)
    }

    @Composable
    private fun WidgetContent(snapshot: WidgetSnapshot) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(16.dp)
                .padding(12.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.Top
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = snapshot.careerName,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = snapshot.averageCaption,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Column(
                    modifier = GlanceModifier
                        .background(GlanceTheme.colors.primaryContainer)
                        .cornerRadius(10.dp)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = snapshot.averageLabel,
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimaryContainer,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
            Spacer(modifier = GlanceModifier.height(8.dp))
            if (snapshot.todayLessons.isEmpty()) {
                Text(
                    text = "Nessuna lezione in orario oggi",
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp)
                )
            } else {
                snapshot.todayLessons.forEach { line ->
                    Text(
                        text = "• $line",
                        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp),
                        maxLines = 1
                    )
                }
            }
            snapshot.nextEventLabel?.let { ev ->
                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = ev,
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

class ValutaMiTodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ValutaMiTodayWidget()
}

class ValutaMiWidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        ValutaMiTodayWidget().updateAll(applicationContext)
        return Result.success()
    }
}

object ValutaMiWidgetUpdater {
    fun enqueueRefresh(context: Context) {
        val req = OneTimeWorkRequestBuilder<ValutaMiWidgetRefreshWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "valutami_widget_refresh",
            ExistingWorkPolicy.REPLACE,
            req
        )
    }
}
