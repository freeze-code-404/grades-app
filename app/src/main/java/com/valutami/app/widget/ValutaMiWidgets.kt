package com.valutami.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.action.actionStartService
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.Text
import com.valutami.app.R
import com.valutami.app.ValutaMiApplication
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.domain.calculator.SchoolPerformanceCalculator
import com.valutami.app.domain.calculator.UniversityPerformanceCalculator
import com.valutami.app.domain.timetable.TimetableLogic
import com.valutami.app.system.FocusTimerService
import com.valutami.app.system.FocusTimerStateHolder
import com.valutami.app.ui.LiveFocusState
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun hhmm(minute: Int) = String.format(Locale.ITALY, "%02d:%02d", minute / 60, minute % 60)

private fun dayLabel(epochDay: Long, today: LocalDate): String {
    val date = LocalDate.ofEpochDay(epochDay)
    return when (date) {
        today -> "Oggi"
        today.plusDays(1) -> "Domani"
        else -> date.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ITALIAN))
    }
}

private fun openEvents(data: WidgetData, today: LocalDate, filter: WidgetEventFilter): List<AgendaEventEntity> =
    data.events.filter {
        !it.isCompleted && it.dateEpochDay >= today.toEpochDay() && when (filter) {
            WidgetEventFilter.ALL -> true
            WidgetEventFilter.TESTS -> it.type.isGradable
            WidgetEventFilter.TASKS -> !it.type.isGradable
        }
    }.sortedWith(compareBy({ it.dateEpochDay }, { it.startMinuteOfDay ?: -1 }))

@Composable
private fun Message(text: String, colors: WidgetColors, options: WidgetOptions, open: Action) {
    Box(GlanceModifier.fillMaxSize().card(colors).padding(16.dp).clickable(open), contentAlignment = Alignment.Center) {
        Text(text, style = style(colors.muted, options.size(14)))
    }
}

@Composable
private fun LessonLine(slot: TimetableSlotEntity, data: WidgetData, colors: WidgetColors, options: WidgetOptions, modifier: GlanceModifier = GlanceModifier) {
    val subject = data.subjects[slot.subjectId]
    Row(modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(hhmm(slot.startMinuteOfDay), style = style(colors.muted, options.size(13)))
        Spacer(GlanceModifier.width(8.dp))
        Spacer(GlanceModifier.width(4.dp).height(16.dp).background(subjectColor(subject?.colorHex, options)).cornerRadius(2.dp))
        Spacer(GlanceModifier.width(8.dp))
        Text(subject?.name ?: "Lezione", style = style(colors.text, options.size(14)), maxLines = 1, modifier = GlanceModifier.defaultWeight())
        if (options.showDetails && slot.room.isNotBlank()) Text(slot.room, style = style(colors.muted, options.size(12)), maxLines = 1)
    }
}

/** Average, today's lessons and the next test. */
class ValutaMiTodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = observeWidgetData(context)
        val first = data.first()
        val firstAverage = average(context, first)
        provideContent {
            val current by remember { combine(data, FocusTimerStateHolder.state) { d, _ -> d }.distinctUntilChangedBy { it } }.collectAsState(first)
            Content(current, firstAverage)
        }
    }

    private suspend fun average(context: Context, data: WidgetData): String? {
        val career = data.career ?: return null
        val dao = (context.applicationContext as? ValutaMiApplication)?.database?.dao() ?: return null
        val subjects = data.subjects.values.toList()
        val value = if (career.type.isSchool1To10) {
            SchoolPerformanceCalculator.computeSummary(career, subjects, dao.getSchoolGradesForCareer(career.id)).overallAverage
        } else {
            UniversityPerformanceCalculator.computeSummary(career, subjects, dao.getUniversityExamsForCareer(career.id), emptyList()).weightedAverage
        }
        return value?.let { String.format(Locale.ITALY, "%.2f", it) }
    }

    @Composable
    private fun Content(data: WidgetData, average: String?) {
        val (options, now) = currentWidgetOptions()
        val colors = widgetColors(options)
        val context = LocalContext.current
        val open = actionStartActivity(openApp(context, 0))
        if (data.career == null) return Message("Apri ValutaMi per iniziare", colors, options, open)
        val today = now.toLocalDate()
        val lessons = TimetableLogic.lessonsOn(today, data.slots, data.prefs.weekAReferenceMondayEpochDay)
        Column(GlanceModifier.fillMaxSize().card(colors).padding(16.dp).clickable(open)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    today.format(DateTimeFormatter.ofPattern("EEEE d MMM", Locale.ITALIAN)).replaceFirstChar { it.uppercase() },
                    style = style(colors.text, options.size(16), bold = true), maxLines = 1, modifier = GlanceModifier.defaultWeight()
                )
                // With the app lock on, grades stay off the home screen.
                if (average != null && !data.prefs.biometricLockEnabled) {
                    Text("Media ", style = style(colors.muted, options.size(12)))
                    Text(average, style = style(colors.accent, options.size(18), bold = true))
                }
            }
            Spacer(GlanceModifier.height(6.dp))
            if (lessons.isEmpty()) Text("Oggi nessuna lezione", style = style(colors.muted, options.size(14)))
            lessons.take(4).forEach { LessonLine(it, data, colors, options) }
            openEvents(data, today, WidgetEventFilter.TESTS).firstOrNull()?.let {
                Spacer(GlanceModifier.height(6.dp))
                Text("${dayLabel(it.dateEpochDay, today)}: ${it.title}", style = style(colors.accent, options.size(13), bold = true), maxLines = 1)
            }
        }
    }
}

/** What lesson is on now, until when, and what comes next. */
class ValutaMiTimetableWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE, TALL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = observeWidgetData(context)
        val first = data.first()
        provideContent {
            val current by remember { data }.collectAsState(first)
            Content(current)
        }
    }

    @Composable
    private fun Content(data: WidgetData) {
        val (options, now) = currentWidgetOptions()
        val colors = widgetColors(options)
        val open = actionStartActivity(openApp(LocalContext.current, 1))
        val live = TimetableLogic.live(now, data.slots, data.prefs.weekAReferenceMondayEpochDay)
        val main = live.current ?: live.next ?: return Message("Aggiungi il tuo orario in ValutaMi", colors, options, open)
        val subject = data.subjects[main.subjectId]
        val today = now.toLocalDate()
        val tall = LocalSize.current.height >= TALL.height
        Column(GlanceModifier.fillMaxSize().card(colors).padding(16.dp).clickable(open)) {
            Text(
                when {
                    live.current != null -> "Ora, fino alle ${hhmm(main.endMinuteOfDay)}"
                    live.nextDate == today -> "Prossima lezione, ${hhmm(main.startMinuteOfDay)}"
                    else -> "${dayLabel(live.nextDate!!.toEpochDay(), today)}, ${hhmm(main.startMinuteOfDay)}"
                },
                style = style(colors.muted, options.size(13)), maxLines = 1
            )
            Row(GlanceModifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(GlanceModifier.width(5.dp).height(26.dp).background(subjectColor(subject?.colorHex, options)).cornerRadius(3.dp))
                Spacer(GlanceModifier.width(10.dp))
                Text(subject?.name ?: "Lezione", style = style(colors.text, options.size(20), bold = true), maxLines = 1, modifier = GlanceModifier.defaultWeight())
                if (options.showDetails && main.room.isNotBlank() && LocalSize.current.width >= WIDE.width) {
                    Text(main.room, style = style(colors.text, options.size(14)), maxLines = 1)
                }
            }
            val shownDay = if (live.current != null) today else live.nextDate ?: today
            TimetableLogic.lessonsOn(shownDay, data.slots, data.prefs.weekAReferenceMondayEpochDay)
                .filter { it.startMinuteOfDay >= main.endMinuteOfDay }
                .take(if (tall) 6 else 1)
                .forEach { LessonLine(it, data, colors, options) }
        }
    }

    private companion object {
        val SMALL = DpSize(120.dp, 90.dp)
        val WIDE = DpSize(220.dp, 90.dp)
        val TALL = DpSize(220.dp, 190.dp)
    }
}

/** Upcoming commitments that can be ticked off without opening the app. */
class ValutaMiAgendaWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = observeWidgetData(context)
        val first = data.first()
        provideContent {
            val current by remember { data }.collectAsState(first)
            Content(current)
        }
    }

    @Composable
    private fun Content(data: WidgetData) {
        val (options, now) = currentWidgetOptions()
        val colors = widgetColors(options)
        val context = LocalContext.current
        val open = actionStartActivity(openApp(context, 1))
        val today = now.toLocalDate()
        val events = openEvents(data, today, options.filter).take(20)
        Column(GlanceModifier.fillMaxSize().card(colors).padding(top = 12.dp, start = 16.dp, end = 12.dp, bottom = 4.dp)) {
            Row(GlanceModifier.fillMaxWidth().clickable(open), verticalAlignment = Alignment.CenterVertically) {
                Text(if (options.filter == WidgetEventFilter.TESTS) "Prossime prove" else "Agenda", style = style(colors.text, options.size(16), bold = true), modifier = GlanceModifier.defaultWeight())
                Text("Apri", style = style(colors.accent, options.size(13), bold = true), modifier = GlanceModifier.padding(8.dp))
            }
            if (events.isEmpty()) {
                Text("Niente in programma", style = style(colors.muted, options.size(14)), modifier = GlanceModifier.padding(vertical = 8.dp))
            } else {
                LazyColumn(GlanceModifier.fillMaxWidth().defaultWeight()) {
                    items(events, itemId = { it.id.hashCode().toLong() }) { event ->
                        Row(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            CheckBox(checked = false, onCheckedChange = actionRunCallback<CompleteEventAction>(actionParametersOf(CompleteEventAction.EVENT_ID to event.id)))
                            Spacer(GlanceModifier.width(4.dp).height(28.dp).background(subjectColor(data.subjects[event.subjectId]?.colorHex, options)).cornerRadius(2.dp))
                            Column(
                                GlanceModifier.defaultWeight().padding(start = 10.dp, top = 4.dp, bottom = 4.dp)
                                    .clickable(actionStartActivity(openApp(context, 1, event.id, event.careerId)))
                            ) {
                                Text(event.title, style = style(colors.text, options.size(14), bold = true), maxLines = 1)
                                if (options.showDetails) {
                                    Text(
                                        dayLabel(event.dateEpochDay, today) + (event.startMinuteOfDay?.let { ", ${hhmm(it)}" } ?: ""),
                                        style = style(colors.muted, options.size(12)), maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

class CompleteEventAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as? ValutaMiApplication ?: return
        val event = app.database.dao().getAgendaEventById(parameters[EVENT_ID] ?: return) ?: return
        if (!event.isCompleted && !event.isDeleted) app.repository.saveAgendaEvent(event.copy(isCompleted = true))
        ValutaMiAgendaWidget().update(context, glanceId)
    }

    companion object {
        val EVENT_ID = ActionParameters.Key<String>("event_id")
    }
}

/** Starts, pauses and stops the study timer from the home screen. */
class ValutaMiFocusWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = observeWidgetData(context)
        val first = data.first()
        // Every second would drain the battery: only real changes redraw the widget.
        val timer = FocusTimerStateHolder.state.distinctUntilChangedBy { listOf(it.isActive, it.isRunning, it.isBreakPhase, it.title, it.totalSeconds) }
        val initialTimer = FocusTimerStateHolder.state.value
        provideContent {
            val current by remember { data }.collectAsState(first)
            val state by remember { timer }.collectAsState(initialTimer)
            Content(current, state)
        }
    }

    @Composable
    private fun Content(data: WidgetData, timer: LiveFocusState) {
        val (options, now) = currentWidgetOptions()
        val colors = widgetColors(options)
        val context = LocalContext.current
        val open = actionStartActivity(openApp(context, 4))
        Column(GlanceModifier.fillMaxSize().card(colors).padding(16.dp).clickable(open)) {
            if (timer.isActive) Running(timer, now, colors, options, context) else Idle(data, now, colors, options, context)
        }
    }

    @Composable
    private fun ColumnScope.Idle(data: WidgetData, now: LocalDateTime, colors: WidgetColors, options: WidgetOptions, context: Context) {
        val studied = data.minutesStudiedByDay[now.toLocalDate().toEpochDay()] ?: 0
        Text("Studiato oggi", style = style(colors.muted, options.size(13)))
        Text(if (studied < 60) "$studied min" else "${studied / 60} h ${studied % 60} min", style = style(colors.text, options.size(22), bold = true))
        Spacer(GlanceModifier.defaultWeight())
        val minutes = data.prefs.pomodoroFocusMinutes.coerceIn(1, 180)
        TimerButton("Studia $minutes min", colors, command(context, FocusTimerService.ACTION_START, foreground = true) {
            putExtra(FocusTimerService.EXTRA_MINUTES, minutes)
            putExtra(FocusTimerService.EXTRA_CAREER_ID, data.career?.id)
        }, GlanceModifier.fillMaxWidth())
    }

    @Composable
    private fun ColumnScope.Running(timer: LiveFocusState, now: LocalDateTime, colors: WidgetColors, options: WidgetOptions, context: Context) {
        Text(if (timer.isBreakPhase) "Pausa" else timer.title, style = style(colors.muted, options.size(13)), maxLines = 1)
        Text(
            if (timer.isRunning) "Fino alle " + LocalTime.of(now.hour, now.minute, now.second).plusSeconds(timer.remainingSeconds.toLong()).format(DateTimeFormatter.ofPattern("HH:mm"))
            else "In pausa, ${(timer.remainingSeconds + 59) / 60} min",
            style = style(colors.text, options.size(20), bold = true), maxLines = 1
        )
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth()) {
            val toggle = if (timer.isRunning) FocusTimerService.ACTION_PAUSE else FocusTimerService.ACTION_RESUME
            TimerButton(if (timer.isRunning) "Pausa" else "Riprendi", colors, command(context, toggle), GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(8.dp))
            TimerButton("Stop", colors, command(context, FocusTimerService.ACTION_STOP), GlanceModifier.defaultWeight())
        }
    }

    private fun command(context: Context, name: String, foreground: Boolean = false, extras: Intent.() -> Unit = {}): Action =
        actionStartService(Intent(context, FocusTimerService::class.java).apply { action = name; extras() }, isForegroundService = foreground)

    @Composable
    private fun TimerButton(text: String, colors: WidgetColors, action: Action, modifier: GlanceModifier) {
        Box(
            modifier.height(44.dp).background(ImageProvider(R.drawable.widget_card), ContentScale.FillBounds, ColorFilter.tint(colors.accent)).clickable(action),
            contentAlignment = Alignment.Center
        ) { Text(text, style = style(colors.onAccent, 15.sp, bold = true), maxLines = 1) }
    }
}

class ValutaMiTodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ValutaMiTodayWidget()
    override fun onEnabled(context: Context) { super.onEnabled(context); ValutaMiWidgetUpdater.enqueueRefresh(context) }
}

class ValutaMiTimetableWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ValutaMiTimetableWidget()
    override fun onEnabled(context: Context) { super.onEnabled(context); ValutaMiWidgetUpdater.enqueueRefresh(context) }
}

class ValutaMiAgendaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ValutaMiAgendaWidget()
    override fun onEnabled(context: Context) { super.onEnabled(context); ValutaMiWidgetUpdater.enqueueRefresh(context) }
}

class ValutaMiFocusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ValutaMiFocusWidget()
}
