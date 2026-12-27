package com.valutami.app.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.valutami.app.MainActivity
import com.valutami.app.R
import com.valutami.app.ValutaMiApplication
import com.valutami.app.domain.notifications.PostEventPrompts
import com.valutami.app.domain.timetable.TimetableLogic
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object ValutaMiDeepLinks {
    const val EXTRA_NAV_TAB = "valutami_nav_tab"
    const val EXTRA_OPEN_EVENT_ID = "valutami_open_event_id"
    const val EXTRA_OPEN_GRADE_CONV_EVENT_ID = "valutami_open_grade_conv_event_id"
    const val EXTRA_OPEN_FOCUS = "valutami_open_focus"
    const val EXTRA_CAREER_ID = "valutami_career_id"
}

object SmartNotificationScheduler {
    const val CHANNEL_EVENTS = "valutami_events"
    const val CHANNEL_URGENT = "valutami_urgent"
    const val CHANNEL_POST = "valutami_post"
    const val CHANNEL_FOCUS_DONE = "valutami_focus_done"
    const val CHANNEL_DIGEST = "valutami_digest"

    // Disjoint 100k notification ID bands (% 50_000) with sample IDs outside all dynamic bands.
    const val NOTIF_ID_RANGE = 50_000
    const val BAND_POST_EVENT = 300_000
    const val BAND_EVENT_REMINDER = 400_000
    const val BAND_URGENT_CALL = 500_000
    const val BAND_TODO_REMINDER = 600_000
    const val SAMPLE_POST_EVENT_NOTIF_ID = 399_999
    const val SAMPLE_URGENT_NOTIF_ID = 599_999

    const val ACTION_SLOT_OPEN = 0
    const val ACTION_SLOT_PRIMARY = 1
    const val ACTION_SLOT_SNOOZE = 2
    const val ACTION_SLOT_FULLSCREEN = 3
    const val ACTION_SLOT_DISMISS = 4

    private const val WORK_DIGEST = "valutami_daily_digest"

    fun notifIdFor(bandBase: Int, entityId: String): Int =
        bandBase + ((entityId.hashCode() and 0x3FFFFFFF) % NOTIF_ID_RANGE)

    fun actionRequestCode(notificationId: Int, actionSlot: Int): Int =
        (actionSlot * 1_000_000) + notificationId

    fun buildNotificationActionUri(kind: String, entityId: String, action: String): Uri =
        Uri.Builder()
            .scheme("valutami")
            .authority("notif")
            .appendPath(kind)
            .appendPath(entityId)
            .appendPath(action)
            .build()

    /**
     * Android never auto-cancels a notification when one of its action buttons is tapped, so the
     * activity opened by the action clears it (and silences an urgent alert) from the action URI.
     */
    fun clearForActionUri(context: Context, uri: Uri?) {
        if (uri?.scheme != "valutami" || uri.authority != "notif") return
        val kind = uri.pathSegments.getOrNull(0) ?: return
        val entityId = uri.pathSegments.getOrNull(1) ?: return
        when (kind) {
            "urg" -> UrgentAlarmService.dismiss(
                context,
                if (entityId == "sample") SAMPLE_URGENT_NOTIF_ID else notifIdFor(BAND_URGENT_CALL, entityId)
            )
            "post" -> NotificationManagerCompat.from(context).cancel(
                if (entityId == "sample_post_event") SAMPLE_POST_EVENT_NOTIF_ID else notifIdFor(BAND_POST_EVENT, entityId)
            )
            "ev" -> NotificationManagerCompat.from(context).cancel(notifIdFor(BAND_EVENT_REMINDER, entityId))
            "td" -> NotificationManagerCompat.from(context).cancel(notifIdFor(BAND_TODO_REMINDER, entityId))
        }
    }

    fun hasNotificationPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun canPostNotifications(context: Context): Boolean =
        hasNotificationPermission(context) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val eventsChannel = NotificationChannel(
            CHANNEL_EVENTS,
            context.getString(R.string.notif_channel_events_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_events_desc)
        }

        // Sound is controlled dynamically by RingtonePlayer so mute/preset/custom MP3 toggles work on API 26+.
        val urgentChannel = NotificationChannel(
            CHANNEL_URGENT,
            context.getString(R.string.notif_channel_urgent_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_urgent_desc)
            setSound(null, null)
            enableVibration(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }

        val postChannel = NotificationChannel(
            CHANNEL_POST,
            context.getString(R.string.notif_channel_post_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_post_desc)
        }

        val focusDoneChannel = NotificationChannel(
            CHANNEL_FOCUS_DONE,
            context.getString(R.string.notif_channel_focus_done_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_focus_done_desc)
            setSound(null, null)
            enableVibration(false)
        }

        val digestChannel = NotificationChannel(
            CHANNEL_DIGEST,
            context.getString(R.string.notif_channel_digest_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_digest_desc)
        }

        manager.createNotificationChannel(eventsChannel)
        manager.createNotificationChannel(urgentChannel)
        manager.createNotificationChannel(postChannel)
        manager.createNotificationChannel(focusDoneChannel)
        manager.createNotificationChannel(digestChannel)
    }

    fun scheduleDailyDigest(context: Context, enabled: Boolean, eveningMinutesOfDay: Int = 20 * 60) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_DIGEST)
            return
        }
        val now = LocalDateTime.now()
        val targetTime = LocalTime.of((eveningMinutesOfDay / 60).coerceIn(0, 23), (eveningMinutesOfDay % 60).coerceIn(0, 59))
        var nextRun = LocalDateTime.of(now.toLocalDate(), targetTime)
        if (!nextRun.isAfter(now)) nextRun = nextRun.plusDays(1)
        val initialDelayMinutes = Duration.between(now, nextRun).toMinutes().coerceAtLeast(1)

        val request = PeriodicWorkRequestBuilder<DailyDigestWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(
            WORK_DIGEST,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun buildMainActivityPendingIntent(
        context: Context,
        requestCode: Int,
        navTab: Int? = null,
        openEventId: String? = null,
        openGradeConvEventId: String? = null,
        openFocus: Boolean = false,
        careerId: String? = null,
        actionUri: Uri? = null
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (actionUri != null) data = actionUri
            if (navTab != null) putExtra(ValutaMiDeepLinks.EXTRA_NAV_TAB, navTab)
            if (!openEventId.isNullOrBlank()) putExtra(ValutaMiDeepLinks.EXTRA_OPEN_EVENT_ID, openEventId)
            if (!openGradeConvEventId.isNullOrBlank()) {
                putExtra(ValutaMiDeepLinks.EXTRA_OPEN_GRADE_CONV_EVENT_ID, openGradeConvEventId)
            }
            if (openFocus) putExtra(ValutaMiDeepLinks.EXTRA_OPEN_FOCUS, true)
            if (!careerId.isNullOrBlank()) putExtra(ValutaMiDeepLinks.EXTRA_CAREER_ID, careerId)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun safeNotify(context: Context, id: Int, notification: android.app.Notification) {
        if (!canPostNotifications(context)) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently; ignore cleanly.
        }
    }

    fun showNotification(
        context: Context,
        channelId: String,
        id: Int,
        title: String,
        body: String,
        navTab: Int? = null,
        openEventId: String? = null
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val pi = buildMainActivityPendingIntent(
            context = context,
            requestCode = actionRequestCode(id, ACTION_SLOT_OPEN),
            navTab = navTab,
            openEventId = openEventId,
            actionUri = buildNotificationActionUri("general", openEventId ?: id.toString(), "open")
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_valutami)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        safeNotify(context, id, notification)
    }

    fun showPostEventFollowUpNotification(
        context: Context,
        notificationId: Int,
        eventId: String,
        careerId: String,
        title: String,
        body: String,
        registerLabel: String,
        snoozeLabel: String,
        openLabel: String,
        attempt: Int,
        isSample: Boolean = false
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)

        val openPi = buildMainActivityPendingIntent(
            context = context,
            requestCode = actionRequestCode(notificationId, ACTION_SLOT_OPEN),
            navTab = 1,
            openEventId = eventId,
            careerId = careerId,
            actionUri = buildNotificationActionUri("post", eventId, "open")
        )
        val registerPi = buildMainActivityPendingIntent(
            context = context,
            requestCode = actionRequestCode(notificationId, ACTION_SLOT_PRIMARY),
            navTab = 1,
            openGradeConvEventId = eventId,
            careerId = careerId,
            actionUri = buildNotificationActionUri("post", eventId, "register")
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_POST)
            .setSmallIcon(R.drawable.ic_stat_valutami)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPi)
            .addAction(0, registerLabel, registerPi)

        if (!isSample && eventId != "sample_post_event" && eventId.isNotBlank()) {
            val snoozeIntent = Intent(context, ValutaMiAlarmReceiver::class.java).apply {
                action = ValutaMiAlarmReceiver.ACTION_SNOOZE
                data = buildNotificationActionUri("post", eventId, "snooze")
                putExtra(ValutaMiAlarmReceiver.EXTRA_ALARM_KIND, AlarmKind.POST_EVENT.prefix)
                putExtra(ValutaMiAlarmReceiver.EXTRA_ENTITY_ID, eventId)
                putExtra(ValutaMiAlarmReceiver.EXTRA_SNOOZE_MINUTES, 120)
                putExtra(ValutaMiAlarmReceiver.EXTRA_ATTEMPT, attempt + 1)
                putExtra(ValutaMiAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val snoozePi = PendingIntent.getBroadcast(
                context,
                actionRequestCode(notificationId, ACTION_SLOT_SNOOZE),
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, snoozeLabel, snoozePi)
        }

        val notification = builder
            .addAction(0, openLabel, openPi)
            .setAutoCancel(true)
            .build()
        safeNotify(context, notificationId, notification)
    }
}

class DailyDigestWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ValutaMiApplication ?: return Result.success()
        val prefs = app.preferencesRepository.preferences.first()
        if (!prefs.notificationsEnabled) return Result.success()
        // Keeps the 30-day window moving for students who rarely open the app.
        runCatching { ExactAlarmScheduler.rescheduleAll(applicationContext, app.database.dao(), prefs) }

        val careers = app.database.dao().getActiveCareers()
        val active = careers.firstOrNull { it.id == prefs.activeCareerId } ?: careers.firstOrNull()
            ?: return Result.success()
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        val events = app.database.dao().getAgendaEventsForCareer(active.id)
        val timetable = app.database.dao().getTimetableForCareer(active.id)
        val subjects = app.database.dao().getSubjectsForCareer(active.id).associateBy { it.id }

        val tomorrowLessons = TimetableLogic.lessonsOn(tomorrow, timetable, prefs.weekAReferenceMondayEpochDay)
        val tomorrowEvents = events.filter { it.dateEpochDay == tomorrow.toEpochDay() && !it.isCompleted }
        val advanceDays = prefs.advanceWarningDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }
        val advanceEvents = events.filter { ev ->
            val daysLeft = (ev.dateEpochDay - today.toEpochDay()).toInt()
            // Tomorrow is already in the digest, and the event's own reminders cover their days.
            ev.type.isGradable && !ev.isCompleted && daysLeft > 1 && daysLeft in advanceDays &&
                daysLeft * 1440 !in ExactAlarmScheduler.parseReminderOffsetsMinutes(ev.reminderOffsetsCsv)
        }
        // Ask again a few times about the latest test, then stop: never nag forever about an old one.
        val awaitingGrade = events.lastOrNull {
            it.type.isGradable && it.convertedGradeOrExamId == null &&
                (today.toEpochDay() - it.dateEpochDay) in FOLLOW_UP_DAYS
        }

        if (tomorrowLessons.isNotEmpty() || tomorrowEvents.isNotEmpty()) {
            val evText = if (tomorrowEvents.isNotEmpty()) {
                " • In agenda: " + tomorrowEvents.joinToString(", ") {
                    val s = subjects[it.subjectId]?.name
                    if (s != null) "${it.type.labelIt} $s" else it.title
                }
            } else ""
            SmartNotificationScheduler.showNotification(
                applicationContext,
                SmartNotificationScheduler.CHANNEL_DIGEST,
                1001,
                "Domani • ${active.name}",
                when (tomorrowLessons.size) {
                    0 -> evText.removePrefix(" • ")
                    1 -> "1 lezione$evText"
                    else -> "${tomorrowLessons.size} lezioni$evText"
                },
                navTab = 1
            )
        }

        advanceEvents.take(2).forEachIndexed { idx, ev ->
            val daysLeft = (ev.dateEpochDay - today.toEpochDay()).toInt()
            val subName = subjects[ev.subjectId]?.name ?: ""
            SmartNotificationScheduler.showNotification(
                applicationContext,
                SmartNotificationScheduler.CHANNEL_EVENTS,
                2000 + idx,
                "Tra $daysLeft ${if (daysLeft == 1) "giorno" else "giorni"}: ${ev.type.labelIt} $subName".trim(),
                ev.title,
                navTab = 1,
                openEventId = ev.id
            )
        }

        if (prefs.postEventPromptEnabled && awaitingGrade != null) {
            val ev = awaitingGrade
            val daysPast = (today.toEpochDay() - ev.dateEpochDay).toInt().coerceAtLeast(1)
            val prompt = PostEventPrompts.pickFollowUpPrompt(
                eventType = ev.type,
                careerType = active.type,
                subjectName = subjects[ev.subjectId]?.name,
                eventTitle = ev.title,
                attempt = daysPast
            )
            val notifId = SmartNotificationScheduler.notifIdFor(SmartNotificationScheduler.BAND_POST_EVENT, ev.id)
            SmartNotificationScheduler.showPostEventFollowUpNotification(
                context = applicationContext,
                notificationId = notifId,
                eventId = ev.id,
                careerId = active.id,
                title = prompt.title,
                body = prompt.body,
                registerLabel = prompt.registerActionLabel,
                snoozeLabel = prompt.snoozeActionLabel,
                openLabel = prompt.openActionLabel,
                attempt = daysPast,
                isSample = false
            )
        }
        return Result.success()
    }

    private companion object {
        val FOLLOW_UP_DAYS = setOf(1L, 3L, 7L, 14L)
    }
}
