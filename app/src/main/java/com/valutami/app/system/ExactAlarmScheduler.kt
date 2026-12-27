package com.valutami.app.system

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.valutami.app.data.local.UserPreferences
import com.valutami.app.data.local.ValutaMiDao
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.StudentTodoEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class AlarmKind(val prefix: String) {
    EVENT_REMINDER("ev"),
    URGENT_CALL("urg"),
    TODO_REMINDER("td"),
    POST_EVENT("post"),
    SNOOZE("snz");

    companion object {
        fun fromPrefix(prefix: String?): AlarmKind =
            entries.firstOrNull { it.prefix == prefix } ?: EVENT_REMINDER
    }
}

object ExactAlarmScheduler {
    private const val PREFS_NAME = "valutami_scheduled_alarms"
    private const val KEY_ENTRIES = "entries"

    const val MAX_OFFSETS_PER_EVENT = 6
    private const val MAX_OFFSET_MINUTES = 43_200 // 30 days
    private const val WINDOW_DAYS_AHEAD = 30L
    private const val MAX_EVENT_REMINDERS = 60
    private const val MAX_URGENT_ALERTS = 20
    private const val MAX_TODO_REMINDERS = 30
    private const val MAX_POST_EVENT_PROMPTS = 30

    private val rescheduleMutex = Mutex()
    private val prefsLock = Any()

    val EVENT_OFFSET_PRESETS: List<Int> = listOf(0, 15, 60, 180, 1440, 4320, 10080)
    val TODO_OFFSET_PRESETS: List<Int?> = listOf(null, 0, 15, 60, 180, 1440)

    fun parseReminderOffsetsMinutes(csv: String): List<Int> =
        csv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 0..MAX_OFFSET_MINUTES }
            .distinct()
            .sorted()
            .take(MAX_OFFSETS_PER_EVENT)

    fun formatReminderOffsetsCsv(offsets: Collection<Int>): String =
        offsets
            .filter { it in 0..MAX_OFFSET_MINUTES }
            .distinct()
            .sorted()
            .take(MAX_OFFSETS_PER_EVENT)
            .joinToString(",")

    fun formatOffsetLabelIt(minutes: Int): String = when (minutes) {
        0 -> "All'ora"
        15 -> "15 min prima"
        30 -> "30 min prima"
        60 -> "1 ora prima"
        120 -> "2 ore prima"
        180 -> "3 ore prima"
        1440 -> "1 giorno prima"
        2880 -> "2 giorni prima"
        4320 -> "3 giorni prima"
        10080 -> "1 settimana prima"
        else -> when {
            minutes % 1440 == 0 -> "${minutes / 1440} giorni prima"
            minutes % 60 == 0 -> "${minutes / 60} ore prima"
            else -> "$minutes min prima"
        }
    }

    /** What the student needs to read in a reminder: when it is, not how the reminder was set. */
    fun formatEventWhenIt(event: AgendaEventEntity, today: LocalDate = LocalDate.now()): String {
        val days = event.dateEpochDay - today.toEpochDay()
        val day = when {
            days == 0L -> "Oggi"
            days == 1L -> "Domani"
            days > 1L -> "Tra $days giorni"
            days == -1L -> "Ieri"
            else -> "${-days} giorni fa"
        }
        val time = event.startMinuteOfDay?.coerceIn(0, 23 * 60 + 59) ?: return day
        return String.format(java.util.Locale.ITALY, "%s alle %02d:%02d", day, time / 60, time % 60)
    }

    fun computeEventAlarmMillis(
        event: AgendaEventEntity,
        offsetMinutes: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (offsetMinutes !in 0..MAX_OFFSET_MINUTES) return null
        val baseMinute = (event.startMinuteOfDay ?: (8 * 60)).coerceIn(0, 23 * 60 + 59)
        val baseInstant = LocalDateTime.of(
            LocalDate.ofEpochDay(event.dateEpochDay),
            LocalTime.of(baseMinute / 60, baseMinute % 60)
        ).atZone(zoneId).toInstant()
        return baseInstant.minus(offsetMinutes.toLong(), ChronoUnit.MINUTES).toEpochMilli()
    }

    fun computeUrgentAlarmMillis(
        event: AgendaEventEntity,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (!event.urgentCallAlert || event.isCompleted || event.convertedGradeOrExamId != null) return null
        val baseMinute = event.startMinuteOfDay?.coerceIn(0, 23 * 60 + 59)
        return if (baseMinute != null) {
            LocalDateTime.of(
                LocalDate.ofEpochDay(event.dateEpochDay),
                LocalTime.of(baseMinute / 60, baseMinute % 60)
            ).atZone(zoneId).toInstant().minus(15L, ChronoUnit.MINUTES).toEpochMilli()
        } else {
            LocalDateTime.of(
                LocalDate.ofEpochDay(event.dateEpochDay),
                LocalTime.of(7, 30)
            ).atZone(zoneId).toInstant().toEpochMilli()
        }
    }

    fun computeTodoAlarmMillis(
        todo: StudentTodoEntity,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val dueEpoch = todo.dueDateEpochDay ?: return null
        val offset = todo.reminderMinutesBefore ?: return null
        if (todo.isCompleted || todo.isBrainDump || offset !in 0..MAX_OFFSET_MINUTES) return null
        val baseMinute = (todo.scheduledStartMinute ?: (16 * 60)).coerceIn(0, 23 * 60 + 59)
        val baseInstant = LocalDateTime.of(
            LocalDate.ofEpochDay(dueEpoch),
            LocalTime.of(baseMinute / 60, baseMinute % 60)
        ).atZone(zoneId).toInstant()
        return baseInstant.minus(offset.toLong(), ChronoUnit.MINUTES).toEpochMilli()
    }

    fun computePostEventPromptMillis(
        event: AgendaEventEntity,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (!event.type.isGradable || event.convertedGradeOrExamId != null) return null
        val rawMinute = when {
            event.endMinuteOfDay != null -> event.endMinuteOfDay.coerceIn(0, 23 * 60 + 59) + 30
            event.startMinuteOfDay != null -> event.startMinuteOfDay.coerceIn(0, 23 * 60 + 59) + 90
            else -> 13 * 60 + 30
        }
        val clampedDays = rawMinute / (24 * 60)
        val minuteOfDay = rawMinute % (24 * 60)
        val date = LocalDate.ofEpochDay(event.dateEpochDay).plusDays(clampedDays.toLong())
        return LocalDateTime.of(date, LocalTime.of(minuteOfDay / 60, minuteOfDay % 60))
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
    }

    fun buildRequestCode(kind: AlarmKind, entityId: String, slot: Int): Int =
        (("${kind.prefix}|$entityId|$slot").hashCode() and 0x3FFFFFFF) + 10_000

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun canUseFullScreenIntent(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            nm.canUseFullScreenIntent()
        } else {
            true
        }
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    fun openFullScreenIntentSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    private fun alarmPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun readEntries(context: Context): MutableSet<String> =
        synchronized(prefsLock) {
            alarmPrefs(context).getStringSet(KEY_ENTRIES, emptySet())?.toMutableSet() ?: mutableSetOf()
        }

    private fun writeEntries(context: Context, entries: Set<String>) {
        synchronized(prefsLock) {
            alarmPrefs(context).edit().putStringSet(KEY_ENTRIES, entries.toSet()).apply()
        }
    }

    private fun addEntries(context: Context, newEntries: Collection<String>) {
        if (newEntries.isEmpty()) return
        synchronized(prefsLock) {
            val current = readEntries(context)
            current.addAll(newEntries)
            writeEntries(context, current)
        }
    }

    private fun cancelPendingIntent(context: Context, requestCode: Int, kindPrefix: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val action = actionForKind(AlarmKind.fromPrefix(kindPrefix))
        val intent = Intent(context, ValutaMiAlarmReceiver::class.java).apply { this.action = action }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        runCatching { am.cancel(pi) }
        pi.cancel()
    }

    private fun actionForKind(kind: AlarmKind): String = when (kind) {
        AlarmKind.EVENT_REMINDER -> ValutaMiAlarmReceiver.ACTION_FIRE_EVENT_REMINDER
        AlarmKind.URGENT_CALL -> ValutaMiAlarmReceiver.ACTION_FIRE_URGENT_CALL
        AlarmKind.TODO_REMINDER -> ValutaMiAlarmReceiver.ACTION_FIRE_TODO_REMINDER
        AlarmKind.POST_EVENT -> ValutaMiAlarmReceiver.ACTION_FIRE_POST_EVENT
        AlarmKind.SNOOZE -> ValutaMiAlarmReceiver.ACTION_FIRE_EVENT_REMINDER
    }

    fun scheduleTrigger(
        context: Context,
        requestCode: Int,
        triggerAtMillis: Long,
        intent: Intent,
        isUrgentAlarm: Boolean
    ): Boolean {
        val now = System.currentTimeMillis()
        if (triggerAtMillis <= now + 1_000L) return false
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val exactAllowed = canScheduleExact(context)
        return try {
            if (exactAllowed) {
                if (isUrgentAlarm) {
                    val showPi = SmartNotificationScheduler.buildMainActivityPendingIntent(
                        context = context,
                        requestCode = requestCode + 50_000,
                        navTab = 1
                    )
                    am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMillis, showPi), pi)
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                }
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
            true
        } catch (_: SecurityException) {
            runCatching {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                true
            }.getOrDefault(false)
        }
    }

    fun rescheduleEvent(context: Context, event: AgendaEventEntity, prefs: UserPreferences) {
        val appContext = context.applicationContext
        cancelEntity(appContext, event.id)
        if (!prefs.notificationsEnabled || event.isCompleted) return

        val now = System.currentTimeMillis()
        val maxEpoch = LocalDate.now().plusDays(WINDOW_DAYS_AHEAD).toEpochDay()
        if (event.dateEpochDay > maxEpoch) return

        val added = mutableListOf<String>()

        val offsets = parseReminderOffsetsMinutes(event.reminderOffsetsCsv)
        offsets.forEachIndexed { idx, offsetMin ->
            val triggerAt = computeEventAlarmMillis(event, offsetMin) ?: return@forEachIndexed
            if (triggerAt > now + 1_000L) {
                val req = buildRequestCode(AlarmKind.EVENT_REMINDER, event.id, offsetMin)
                val intent = Intent(appContext, ValutaMiAlarmReceiver::class.java).apply {
                    action = ValutaMiAlarmReceiver.ACTION_FIRE_EVENT_REMINDER
                    putExtra(ValutaMiAlarmReceiver.EXTRA_ENTITY_ID, event.id)
                    putExtra(ValutaMiAlarmReceiver.EXTRA_OFFSET_MINUTES, offsetMin)
                }
                if (scheduleTrigger(appContext, req, triggerAt, intent, isUrgentAlarm = false)) {
                    added.add("${event.id}|$req|${AlarmKind.EVENT_REMINDER.prefix}")
                }
            }
            if (idx >= MAX_OFFSETS_PER_EVENT - 1) return@forEachIndexed
        }

        if (prefs.urgentCallAlertsEnabled) {
            val urgentAt = computeUrgentAlarmMillis(event)
            if (urgentAt != null && urgentAt > now + 1_000L) {
                val req = buildRequestCode(AlarmKind.URGENT_CALL, event.id, 0)
                val intent = Intent(appContext, ValutaMiAlarmReceiver::class.java).apply {
                    action = ValutaMiAlarmReceiver.ACTION_FIRE_URGENT_CALL
                    putExtra(ValutaMiAlarmReceiver.EXTRA_ENTITY_ID, event.id)
                }
                if (scheduleTrigger(appContext, req, urgentAt, intent, isUrgentAlarm = true)) {
                    added.add("${event.id}|$req|${AlarmKind.URGENT_CALL.prefix}")
                }
            }
        }

        if (prefs.postEventPromptEnabled) {
            val postAt = computePostEventPromptMillis(event)
            if (postAt != null && postAt > now + 1_000L) {
                val req = buildRequestCode(AlarmKind.POST_EVENT, event.id, 0)
                val intent = Intent(appContext, ValutaMiAlarmReceiver::class.java).apply {
                    action = ValutaMiAlarmReceiver.ACTION_FIRE_POST_EVENT
                    putExtra(ValutaMiAlarmReceiver.EXTRA_ENTITY_ID, event.id)
                    putExtra(ValutaMiAlarmReceiver.EXTRA_ATTEMPT, 0)
                }
                if (scheduleTrigger(appContext, req, postAt, intent, isUrgentAlarm = false)) {
                    added.add("${event.id}|$req|${AlarmKind.POST_EVENT.prefix}")
                }
            }
        }

        addEntries(appContext, added)
    }

    fun rescheduleTodo(context: Context, todo: StudentTodoEntity, prefs: UserPreferences) {
        val appContext = context.applicationContext
        cancelEntity(appContext, todo.id)
        if (!prefs.notificationsEnabled || todo.isCompleted || todo.isBrainDump) return

        val triggerAt = computeTodoAlarmMillis(todo) ?: return
        val now = System.currentTimeMillis()
        if (triggerAt <= now + 1_000L) return

        val req = buildRequestCode(AlarmKind.TODO_REMINDER, todo.id, todo.reminderMinutesBefore ?: 0)
        val intent = Intent(appContext, ValutaMiAlarmReceiver::class.java).apply {
            action = ValutaMiAlarmReceiver.ACTION_FIRE_TODO_REMINDER
            putExtra(ValutaMiAlarmReceiver.EXTRA_ENTITY_ID, todo.id)
        }
        if (scheduleTrigger(appContext, req, triggerAt, intent, isUrgentAlarm = false)) {
            addEntries(appContext, listOf("${todo.id}|$req|${AlarmKind.TODO_REMINDER.prefix}"))
        }
    }

    suspend fun rescheduleAll(context: Context, dao: ValutaMiDao, prefs: UserPreferences) {
        rescheduleMutex.withLock {
            val appContext = context.applicationContext
            cancelAll(appContext)
            if (!prefs.notificationsEnabled) return@withLock

            val now = System.currentTimeMillis()
            val todayEpoch = LocalDate.now().toEpochDay()
            val maxEpoch = todayEpoch + WINDOW_DAYS_AHEAD
            val entries = mutableSetOf<String>()

            val events = dao.getAllActiveAgendaEvents()
                .filter { !it.isCompleted && it.dateEpochDay in (todayEpoch - 1)..maxEpoch }
                .sortedWith(compareBy({ it.dateEpochDay }, { it.startMinuteOfDay ?: 0 }))

            var eventCount = 0
            var urgentCount = 0
            var postCount = 0

            for (ev in events) {
                if (eventCount < MAX_EVENT_REMINDERS) {
                    for (offsetMin in parseReminderOffsetsMinutes(ev.reminderOffsetsCsv)) {
                        if (eventCount >= MAX_EVENT_REMINDERS) break
                        val triggerAt = computeEventAlarmMillis(ev, offsetMin) ?: continue
                        if (triggerAt <= now + 1_000L) continue
                        val req = buildRequestCode(AlarmKind.EVENT_REMINDER, ev.id, offsetMin)
                        val intent = Intent(appContext, ValutaMiAlarmReceiver::class.java).apply {
                            action = ValutaMiAlarmReceiver.ACTION_FIRE_EVENT_REMINDER
                            putExtra(ValutaMiAlarmReceiver.EXTRA_ENTITY_ID, ev.id)
                            putExtra(ValutaMiAlarmReceiver.EXTRA_OFFSET_MINUTES, offsetMin)
                        }
                        if (scheduleTrigger(appContext, req, triggerAt, intent, isUrgentAlarm = false)) {
                            entries.add("${ev.id}|$req|${AlarmKind.EVENT_REMINDER.prefix}")
                            eventCount++
                        }
                    }
                }

                if (prefs.urgentCallAlertsEnabled && urgentCount < MAX_URGENT_ALERTS) {
                    val urgentAt = computeUrgentAlarmMillis(ev)
                    if (urgentAt != null && urgentAt > now + 1_000L) {
                        val req = buildRequestCode(AlarmKind.URGENT_CALL, ev.id, 0)
                        val intent = Intent(appContext, ValutaMiAlarmReceiver::class.java).apply {
                            action = ValutaMiAlarmReceiver.ACTION_FIRE_URGENT_CALL
                            putExtra(ValutaMiAlarmReceiver.EXTRA_ENTITY_ID, ev.id)
                        }
                        if (scheduleTrigger(appContext, req, urgentAt, intent, isUrgentAlarm = true)) {
                            entries.add("${ev.id}|$req|${AlarmKind.URGENT_CALL.prefix}")
                            urgentCount++
                        }
                    }
                }

                if (prefs.postEventPromptEnabled && postCount < MAX_POST_EVENT_PROMPTS) {
                    val postAt = computePostEventPromptMillis(ev)
                    if (postAt != null && postAt > now + 1_000L) {
                        val req = buildRequestCode(AlarmKind.POST_EVENT, ev.id, 0)
                        val intent = Intent(appContext, ValutaMiAlarmReceiver::class.java).apply {
                            action = ValutaMiAlarmReceiver.ACTION_FIRE_POST_EVENT
                            putExtra(ValutaMiAlarmReceiver.EXTRA_ENTITY_ID, ev.id)
                            putExtra(ValutaMiAlarmReceiver.EXTRA_ATTEMPT, 0)
                        }
                        if (scheduleTrigger(appContext, req, postAt, intent, isUrgentAlarm = false)) {
                            entries.add("${ev.id}|$req|${AlarmKind.POST_EVENT.prefix}")
                            postCount++
                        }
                    }
                }
            }

            val todos = dao.getAllActiveTodos()
                .filter { !it.isCompleted && !it.isBrainDump && it.dueDateEpochDay != null && it.reminderMinutesBefore != null }
                .sortedWith(compareBy({ it.dueDateEpochDay }, { it.scheduledStartMinute ?: 0 }))

            var todoCount = 0
            for (td in todos) {
                if (todoCount >= MAX_TODO_REMINDERS) break
                val triggerAt = computeTodoAlarmMillis(td) ?: continue
                if (triggerAt <= now + 1_000L) continue
                val req = buildRequestCode(AlarmKind.TODO_REMINDER, td.id, td.reminderMinutesBefore ?: 0)
                val intent = Intent(appContext, ValutaMiAlarmReceiver::class.java).apply {
                    action = ValutaMiAlarmReceiver.ACTION_FIRE_TODO_REMINDER
                    putExtra(ValutaMiAlarmReceiver.EXTRA_ENTITY_ID, td.id)
                }
                if (scheduleTrigger(appContext, req, triggerAt, intent, isUrgentAlarm = false)) {
                    entries.add("${td.id}|$req|${AlarmKind.TODO_REMINDER.prefix}")
                    todoCount++
                }
            }

            addEntries(appContext, entries)
        }
    }

    fun scheduleSnooze(
        context: Context,
        kind: AlarmKind,
        entityId: String,
        snoozeMinutes: Int,
        attempt: Int,
        notificationId: Int,
        offsetMinutes: Int? = null
    ) {
        val appContext = context.applicationContext
        val safeMinutes = snoozeMinutes.coerceIn(1, 720)
        val triggerAt = System.currentTimeMillis() + safeMinutes * 60_000L
        val slot = 900 + attempt.coerceIn(0, 99)
        val req = buildRequestCode(AlarmKind.SNOOZE, "$entityId-$notificationId", slot)
        val targetAction = actionForKind(kind)
        val intent = Intent(appContext, ValutaMiAlarmReceiver::class.java).apply {
            action = targetAction
            putExtra(ValutaMiAlarmReceiver.EXTRA_ENTITY_ID, entityId)
            putExtra(ValutaMiAlarmReceiver.EXTRA_ATTEMPT, attempt)
            putExtra(ValutaMiAlarmReceiver.EXTRA_IS_SNOOZE, true)
            if (offsetMinutes != null && offsetMinutes in 0..MAX_OFFSET_MINUTES) {
                putExtra(ValutaMiAlarmReceiver.EXTRA_OFFSET_MINUTES, offsetMinutes)
            }
        }
        if (scheduleTrigger(appContext, req, triggerAt, intent, isUrgentAlarm = (kind == AlarmKind.URGENT_CALL))) {
            addEntries(appContext, listOf("$entityId|$req|${kind.prefix}"))
        }
    }

    fun cancelEntity(context: Context, entityId: String) {
        val appContext = context.applicationContext
        val toCancel = mutableListOf<Pair<Int, String>>()
        synchronized(prefsLock) {
            val entries = readEntries(appContext)
            val remaining = mutableSetOf<String>()
            entries.forEach { entry ->
                val parts = entry.split("|")
                if (parts.size == 3 && parts[0] == entityId) {
                    parts[1].toIntOrNull()?.let { req ->
                        toCancel.add(req to parts[2])
                    }
                } else {
                    remaining.add(entry)
                }
            }
            writeEntries(appContext, remaining)
        }
        toCancel.forEach { (req, prefix) ->
            cancelPendingIntent(appContext, req, prefix)
        }
    }

    fun cancelAll(context: Context) {
        val appContext = context.applicationContext
        val toCancel = mutableListOf<Pair<Int, String>>()
        synchronized(prefsLock) {
            val entries = readEntries(appContext)
            entries.forEach { entry ->
                val parts = entry.split("|")
                if (parts.size == 3) {
                    parts[1].toIntOrNull()?.let { req ->
                        toCancel.add(req to parts[2])
                    }
                }
            }
            writeEntries(appContext, emptySet())
        }
        toCancel.forEach { (req, prefix) ->
            cancelPendingIntent(appContext, req, prefix)
        }
    }

    internal fun trackedAlarmCount(context: Context): Int = readEntries(context).size
}
