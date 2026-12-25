package com.valutami.app.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object SmartNotificationScheduler {
    const val CHANNEL_EVENTS = "valutami_events"
    const val CHANNEL_DIGEST = "valutami_digest"
    private const val WORK_DIGEST = "valutami_daily_digest"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val eventsChannel = NotificationChannel(
            CHANNEL_EVENTS,
            context.getString(R.string.notif_channel_events_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_events_desc)
        }
        val digestChannel = NotificationChannel(
            CHANNEL_DIGEST,
            context.getString(R.string.notif_channel_digest_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_digest_desc)
        }
        manager.createNotificationChannel(eventsChannel)
        manager.createNotificationChannel(digestChannel)
    }

    fun scheduleDailyDigest(context: Context, enabled: Boolean, eveningMinutesOfDay: Int = 20 * 60) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_DIGEST)
            return
        }
        val now = LocalDateTime.now()
        val targetTime = LocalTime.of((eveningMinutesOfDay / 60).coerceIn(0, 23), eveningMinutesOfDay % 60)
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

    fun showNotification(context: Context, channelId: String, id: Int, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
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

        val careers = app.database.dao().getActiveCareers()
        val active = careers.firstOrNull { it.id == prefs.activeCareerId } ?: careers.firstOrNull()
            ?: return Result.success()
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        val events = app.database.dao().getAgendaEventsForCareer(active.id)
        val timetable = app.database.dao().getTimetableForCareer(active.id)
        val subjects = app.database.dao().getSubjectsForCareer(active.id).associateBy { it.id }

        val tomorrowLessons = timetable.filter { it.dayOfWeek == tomorrow.dayOfWeek.value }
        val tomorrowEvents = events.filter { it.dateEpochDay == tomorrow.toEpochDay() && !it.isCompleted }
        val advanceDays = prefs.advanceWarningDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }
        val advanceEvents = events.filter { ev ->
            ev.type.isGradable && !ev.isCompleted && (ev.dateEpochDay - today.toEpochDay()).toInt() in advanceDays
        }
        val unconvertedPast = events.filter {
            it.type.isGradable && it.dateEpochDay < today.toEpochDay() && it.convertedGradeOrExamId == null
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
                "${tomorrowLessons.size} ore/lezioni previste$evText"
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
                ev.title
            )
        }

        if (prefs.postEventPromptEnabled && unconvertedPast.isNotEmpty()) {
            val ev = unconvertedPast.first()
            SmartNotificationScheduler.showNotification(
                applicationContext,
                SmartNotificationScheduler.CHANNEL_EVENTS,
                3001,
                "Com'è andata?",
                "Registra il voto per: ${ev.title}"
            )
        }
        return Result.success()
    }
}
