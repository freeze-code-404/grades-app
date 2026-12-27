package com.valutami.app.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.valutami.app.R
import java.util.Locale

object FocusTimerNotificationManager {
    const val CHANNEL_ID = "valutami_focus_live"
    const val NOTIFICATION_ID = 9401
    const val COMPLETION_NOTIFICATION_ID = 9402

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Timer Focus Live",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Mostra il countdown della sessione di studio sulla schermata di blocco."
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun buildRunningNotification(
        context: Context,
        title: String,
        subjectLabel: String,
        remainingSeconds: Int,
        totalSeconds: Int,
        isPaused: Boolean,
        isBreakPhase: Boolean = false
    ): Notification {
        ensureChannel(context)
        val safeTotal = totalSeconds.coerceAtLeast(1)
        val elapsed = (safeTotal - remainingSeconds).coerceIn(0, safeTotal)
        val timeText = String.format(Locale.ITALY, "%02d:%02d", remainingSeconds / 60, remainingSeconds % 60)
        val statusPrefix = when {
            isPaused && isBreakPhase -> "Pausa in sospeso"
            isPaused -> "In pausa"
            isBreakPhase -> "Pausa"
            else -> "In corso"
        }
        val subtitle = if (isPaused) "$statusPrefix • $timeText • $subjectLabel" else "$statusPrefix • $subjectLabel"

        val openPi = SmartNotificationScheduler.buildMainActivityPendingIntent(
            context = context,
            requestCode = NOTIFICATION_ID,
            navTab = 4,
            openFocus = true
        )

        val toggleIntent = Intent(context, FocusTimerService::class.java).apply {
            action = if (isPaused) FocusTimerService.ACTION_RESUME else FocusTimerService.ACTION_PAUSE
        }
        val togglePi = PendingIntent.getService(
            context,
            NOTIFICATION_ID + 1,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val completeIntent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_COMPLETE
        }
        val completePi = PendingIntent.getService(
            context,
            NOTIFICATION_ID + 2,
            completeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_STOP
        }
        val stopPi = PendingIntent.getService(
            context,
            NOTIFICATION_ID + 3,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_valutami)
            .setContentTitle(if (isBreakPhase) "Pausa: $title" else "Focus: $title")
            .setContentText(subtitle)
            .setProgress(safeTotal, elapsed, false)
            .setShowWhen(!isPaused)
            .setWhen(System.currentTimeMillis() + remainingSeconds * 1000L)
            .setUsesChronometer(!isPaused)
            .setChronometerCountDown(!isPaused)
            .setOngoing(!isPaused)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openPi)
            .addAction(0, if (isPaused) "Riprendi" else "Pausa", togglePi)
            .addAction(0, "Completa", completePi)
            .addAction(0, "Stop", stopPi)
            .build()
    }

    fun showRunning(
        context: Context,
        title: String,
        subjectLabel: String,
        remainingSeconds: Int,
        totalSeconds: Int,
        isPaused: Boolean,
        isBreakPhase: Boolean = false
    ) {
        if (!SmartNotificationScheduler.canPostNotifications(context)) return
        val notification = buildRunningNotification(
            context = context,
            title = title,
            subjectLabel = subjectLabel,
            remainingSeconds = remainingSeconds,
            totalSeconds = totalSeconds,
            isPaused = isPaused,
            isBreakPhase = isBreakPhase
        )
        SmartNotificationScheduler.safeNotify(context, NOTIFICATION_ID, notification)
    }

    fun showPhaseComplete(
        context: Context,
        title: String,
        body: String
    ) {
        if (!SmartNotificationScheduler.canPostNotifications(context)) return
        SmartNotificationScheduler.ensureChannels(context)
        val openPi = SmartNotificationScheduler.buildMainActivityPendingIntent(
            context = context,
            requestCode = COMPLETION_NOTIFICATION_ID,
            navTab = 4,
            openFocus = true
        )
        val notification = NotificationCompat.Builder(context, SmartNotificationScheduler.CHANNEL_FOCUS_DONE)
            .setSmallIcon(R.drawable.ic_stat_valutami)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .build()
        SmartNotificationScheduler.safeNotify(context, COMPLETION_NOTIFICATION_ID, notification)
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun cancelCompletion(context: Context) {
        NotificationManagerCompat.from(context).cancel(COMPLETION_NOTIFICATION_ID)
    }
}
