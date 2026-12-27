package com.valutami.app.system

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.valutami.app.ValutaMiApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

/**
 * Keeps the process in the foreground while an urgent alert rings. Without it Android 12+ may
 * freeze the cached process, so the auto-stop never runs and the looped ringtone never ends.
 */
class UrgentAlarmService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var ringJob: Job? = null
    private var foregroundId: Int = 0
    private var lastStartId: Int = 0

    override fun onCreate() {
        super.onCreate()
        active = WeakReference(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        val notificationId = intent?.getIntExtra(EXTRA_NOTIFICATION_ID, 0) ?: 0
        val eventId = intent?.getStringExtra(EXTRA_EVENT_ID)
        if (notificationId == 0 || eventId == null) {
            stopSelf(lastStartId)
            return START_NOT_STICKY
        }
        // A second alert must not wipe the notification of the first one.
        if (foregroundId != 0 && foregroundId != notificationId) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        }
        val notification = ValutaMiAlarmReceiver.buildUrgentNotification(
            context = this,
            notificationId = notificationId,
            eventId = eventId,
            careerId = intent.getStringExtra(EXTRA_CAREER_ID),
            title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
            subjectLabel = intent.getStringExtra(EXTRA_SUBJECT).orEmpty(),
            timeLabel = intent.getStringExtra(EXTRA_TIME_LABEL).orEmpty(),
            attempt = intent.getIntExtra(EXTRA_ATTEMPT, 0),
            isSample = false
        )
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        val promoted = runCatching {
            ServiceCompat.startForeground(this, notificationId, notification, type)
        }.isSuccess
        if (!promoted) {
            SmartNotificationScheduler.safeNotify(this, notificationId, notification)
            stopSelf(lastStartId)
            return START_NOT_STICKY
        }
        foregroundId = notificationId
        ringJob?.cancel()
        ringJob = scope.launch {
            val prefs = (application as ValutaMiApplication).preferencesRepository.preferences.first()
            ValutaMiAlarmReceiver.ring(this@UrgentAlarmService, prefs)
            delay(RingtonePlayer.DEFAULT_MAX_LOOP_MS)
            RingtonePlayer.stop()
            // Rings out but leaves the alert visible, like a missed call.
            foregroundId = 0
            ServiceCompat.stopForeground(this@UrgentAlarmService, ServiceCompat.STOP_FOREGROUND_DETACH)
            stopSelf(lastStartId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (ringJob?.isActive == true) RingtonePlayer.stop()
        scope.cancel()
        if (active?.get() === this) active = null
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_NOTIFICATION_ID = "notification_id"
        private const val EXTRA_EVENT_ID = "event_id"
        private const val EXTRA_CAREER_ID = "career_id"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUBJECT = "subject"
        private const val EXTRA_TIME_LABEL = "time_label"
        private const val EXTRA_ATTEMPT = "attempt"

        @Volatile
        private var active: WeakReference<UrgentAlarmService>? = null

        /** Returns false when the system refuses a background foreground-service start. */
        fun start(
            context: Context,
            notificationId: Int,
            eventId: String,
            careerId: String?,
            title: String,
            subjectLabel: String,
            timeLabel: String,
            attempt: Int
        ): Boolean = runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, UrgentAlarmService::class.java).apply {
                    putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                    putExtra(EXTRA_EVENT_ID, eventId)
                    putExtra(EXTRA_CAREER_ID, careerId)
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_SUBJECT, subjectLabel)
                    putExtra(EXTRA_TIME_LABEL, timeLabel)
                    putExtra(EXTRA_ATTEMPT, attempt)
                }
            )
        }.isSuccess

        /** Silences the ringtone and removes the alert, even while it is a foreground notification. */
        fun dismiss(context: Context, notificationId: Int) {
            RingtonePlayer.stop()
            active?.get()?.let { service ->
                if (notificationId == 0 || service.foregroundId == notificationId) {
                    service.ringJob?.cancel()
                    ServiceCompat.stopForeground(service, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    service.stopSelf(service.lastStartId)
                }
            }
            if (notificationId != 0) NotificationManagerCompat.from(context).cancel(notificationId)
        }
    }
}
