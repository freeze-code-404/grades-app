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
import com.valutami.app.MainActivity
import com.valutami.app.R
import java.util.Locale

object FocusTimerNotificationManager {
    private const val CHANNEL_ID = "valutami_focus_live"
    private const val NOTIFICATION_ID = 9401

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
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

    fun showRunning(
        context: Context,
        title: String,
        subjectLabel: String,
        remainingSeconds: Int,
        totalSeconds: Int,
        isPaused: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)
        val safeTotal = totalSeconds.coerceAtLeast(1)
        val elapsed = (safeTotal - remainingSeconds).coerceIn(0, safeTotal)
        val timeText = String.format(Locale.ITALY, "%02d:%02d", remainingSeconds / 60, remainingSeconds % 60)
        val statusPrefix = if (isPaused) "In pausa" else "In corso"
        val subtitle = "$statusPrefix • $timeText • $subjectLabel"

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Focus: $title")
            .setContentText(subtitle)
            .setProgress(safeTotal, elapsed, false)
            .setOngoing(!isPaused)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(pi)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}
