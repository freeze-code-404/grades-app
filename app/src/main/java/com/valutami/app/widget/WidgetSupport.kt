package com.valutami.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.ContentScale
import androidx.glance.text.FontWeight
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.valutami.app.MainActivity
import com.valutami.app.R
import com.valutami.app.ValutaMiApplication
import com.valutami.app.data.local.UserPreferences
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.domain.timetable.TimetableLogic
import com.valutami.app.system.ValutaMiDeepLinks
import com.valutami.app.ui.theme.parseHexColor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

enum class WidgetLook(val labelIt: String) { AUTO("Come il telefono"), LIGHT("Chiaro"), DARK("Scuro"), VIVID("Colorato") }

enum class WidgetEventFilter(val labelIt: String) { ALL("Tutto"), TESTS("Solo prove"), TASKS("Solo compiti e studio") }

/** Choices of a single widget on the home screen: two copies can look different. */
data class WidgetOptions(
    val look: WidgetLook = WidgetLook.AUTO,
    val opacityPercent: Int = 100,
    val largeText: Boolean = false,
    val filter: WidgetEventFilter = WidgetEventFilter.ALL,
    val showDetails: Boolean = true
) {
    fun size(base: Int): TextUnit = (if (largeText) base + 3 else base).sp

    companion object {
        val LOOK = stringPreferencesKey("look")
        val OPACITY = intPreferencesKey("opacity")
        val LARGE = booleanPreferencesKey("large_text")
        val FILTER = stringPreferencesKey("filter")
        val DETAILS = booleanPreferencesKey("details")
        val TICK = longPreferencesKey("tick")

        fun from(prefs: Preferences) = WidgetOptions(
            look = WidgetLook.entries.firstOrNull { it.name == prefs[LOOK] } ?: WidgetLook.AUTO,
            opacityPercent = (prefs[OPACITY] ?: 100).coerceIn(30, 100),
            largeText = prefs[LARGE] ?: false,
            filter = WidgetEventFilter.entries.firstOrNull { it.name == prefs[FILTER] } ?: WidgetEventFilter.ALL,
            showDetails = prefs[DETAILS] ?: true
        )
    }
}

class WidgetColors(val background: ColorProvider, val text: ColorProvider, val muted: ColorProvider, val accent: ColorProvider, val onAccent: ColorProvider)

fun widgetColors(options: WidgetOptions): WidgetColors {
    val alpha = options.opacityPercent / 100f
    fun pair(day: Color, night: Color) = when (options.look) {
        WidgetLook.AUTO -> ColorProvider(day = day, night = night)
        WidgetLook.LIGHT -> ColorProvider(day = day, night = day)
        WidgetLook.DARK -> ColorProvider(day = night, night = night)
        WidgetLook.VIVID -> error("handled below")
    }
    if (options.look == WidgetLook.VIVID) {
        fun fixed(c: Color) = ColorProvider(day = c, night = c)
        return WidgetColors(fixed(Color(0xFF3730A3).copy(alpha = alpha)), fixed(Color.White), fixed(Color(0xFFD9DCFF)), fixed(Color(0xFFFDE68A)), fixed(Color(0xFF17181C)))
    }
    return WidgetColors(
        background = pair(Color(0xFFFFFDF8).copy(alpha = alpha), Color(0xFF14161D).copy(alpha = alpha)),
        text = pair(Color(0xFF17181C), Color(0xFFF5F6FA)),
        muted = pair(Color(0xFF5A5D66), Color(0xFFAEB4C2)),
        accent = pair(Color(0xFF4F46E5), Color(0xFFA5B4FC)),
        onAccent = pair(Color.White, Color(0xFF14161D))
    )
}

fun style(color: ColorProvider, size: TextUnit, bold: Boolean = false) =
    TextStyle(color = color, fontSize = size, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)

/** Lightened on dark backgrounds, where a deep blue subject would vanish. */
fun subjectColor(hex: String?, options: WidgetOptions): ColorProvider {
    val base = parseHexColor(hex ?: "#7A7D86")
    val light = lerp(base, Color.White, 0.4f)
    return when (options.look) {
        WidgetLook.AUTO -> ColorProvider(day = base, night = light)
        WidgetLook.LIGHT -> ColorProvider(day = base, night = base)
        WidgetLook.DARK, WidgetLook.VIVID -> ColorProvider(day = light, night = light)
    }
}

/** A tinted shape, because Glance rounds corners by itself only from Android 12. */
fun GlanceModifier.card(colors: WidgetColors) =
    background(ImageProvider(R.drawable.widget_card), ContentScale.FillBounds, ColorFilter.tint(colors.background))

/** Reading the tick makes the widget recompute the time whenever a refresh is requested. */
@Composable
fun currentWidgetOptions(): Pair<WidgetOptions, LocalDateTime> {
    val prefs = currentState<Preferences>()
    prefs[WidgetOptions.TICK]
    return WidgetOptions.from(prefs) to LocalDateTime.now()
}

fun openApp(context: Context, tab: Int, eventId: String? = null, careerId: String? = null): Intent =
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        // The action makes each destination a distinct PendingIntent.
        action = "com.valutami.app.widget.OPEN_${tab}_${eventId.orEmpty()}"
        putExtra(ValutaMiDeepLinks.EXTRA_NAV_TAB, tab)
        eventId?.let { putExtra(ValutaMiDeepLinks.EXTRA_OPEN_EVENT_ID, it) }
        careerId?.let { putExtra(ValutaMiDeepLinks.EXTRA_CAREER_ID, it) }
    }

data class WidgetData(
    val prefs: UserPreferences = UserPreferences(),
    val career: CareerEntity? = null,
    val subjects: Map<String, SubjectEntity> = emptyMap(),
    val slots: List<TimetableSlotEntity> = emptyList(),
    val events: List<AgendaEventEntity> = emptyList(),
    val minutesStudiedByDay: Map<Long, Int> = emptyMap()
)

/** Live from the database, so ticking a task updates the widget at once. */
@OptIn(ExperimentalCoroutinesApi::class)
fun observeWidgetData(context: Context): Flow<WidgetData> {
    val app = context.applicationContext as? ValutaMiApplication ?: return flowOf(WidgetData())
    val dao = app.database.dao()
    return combine(app.preferencesRepository.preferences, dao.observeCareers()) { prefs, careers ->
        prefs to (careers.firstOrNull { it.id == prefs.activeCareerId } ?: careers.firstOrNull())
    }.flatMapLatest { (prefs, career) ->
        if (career == null) flowOf(WidgetData(prefs)) else combine(
            dao.observeSubjects(career.id),
            dao.observeTimetableSlots(career.id),
            dao.observeAgendaEvents(career.id),
            dao.observeStudySessions(career.id)
        ) { subjects, slots, events, sessions ->
            WidgetData(prefs, career, subjects.associateBy { it.id }, slots, events, sessions.groupBy { it.dateEpochDay }.mapValues { (_, s) -> s.sumOf { it.durationMinutes } })
        }
    }
}

object ValutaMiWidgetUpdater {
    private const val REFRESH = "valutami_widget_refresh"
    private const val NEXT_LESSON = "valutami_widget_next_lesson"
    private val widgets: List<GlanceAppWidget> = listOf(ValutaMiTodayWidget(), ValutaMiTimetableWidget(), ValutaMiAgendaWidget(), ValutaMiFocusWidget())

    fun enqueueRefresh(context: Context) {
        // A widget that cannot refresh must never break the timer or a save.
        runCatching {
            WorkManager.getInstance(context).enqueueUniqueWork(REFRESH, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<ValutaMiWidgetRefreshWorker>().build())
        }
    }

    suspend fun refreshAll(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        var placed = false
        widgets.forEach { widget ->
            manager.getGlanceIds(widget.javaClass).forEach { id ->
                placed = true
                updateAppWidgetState(context, id) { it[WidgetOptions.TICK] = System.currentTimeMillis() }
                widget.update(context, id)
            }
        }
        val work = WorkManager.getInstance(context)
        if (!placed) {
            work.cancelUniqueWork(NEXT_LESSON)
            return
        }
        // Wake up exactly when a lesson starts or ends (or the day changes), not every few minutes.
        val data = observeWidgetData(context).first()
        val minutes = TimetableLogic.minutesToNextChange(LocalDateTime.now(), data.slots, data.prefs.weekAReferenceMondayEpochDay)
        work.enqueueUniqueWork(
            NEXT_LESSON,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<ValutaMiWidgetRefreshWorker>().setInitialDelay(minutes * 60L + 5L, TimeUnit.SECONDS).build()
        )
    }
}

class ValutaMiWidgetRefreshWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        ValutaMiWidgetUpdater.refreshAll(applicationContext)
        return Result.success()
    }
}
