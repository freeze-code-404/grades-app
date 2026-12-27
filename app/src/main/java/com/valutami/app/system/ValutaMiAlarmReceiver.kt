package com.valutami.app.system

import android.app.Notification
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.valutami.app.R
import com.valutami.app.ValutaMiApplication
import com.valutami.app.data.local.UserPreferences
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.domain.notifications.PostEventPrompts
import com.valutami.app.ui.UrgentAlertActivity
import com.valutami.app.widget.ValutaMiWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ValutaMiAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in ALLOWED_ACTIONS) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handleAction(appContext, action, intent)
            } catch (t: Throwable) {
                Log.e("ValutaMiAlarmReceiver", "Unhandled error handling $action", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleAction(context: Context, action: String, intent: Intent) {
        val entityId = intent.getStringExtra(EXTRA_ENTITY_ID)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
        val attempt = intent.getIntExtra(EXTRA_ATTEMPT, 0)

        when (action) {
            ACTION_DISMISS_ALARM -> UrgentAlarmService.dismiss(context, notificationId)

            ACTION_SNOOZE -> {
                UrgentAlarmService.dismiss(context, notificationId)
                val isSample = intent.getBooleanExtra(EXTRA_IS_SAMPLE, false) ||
                    entityId == "sample" ||
                    entityId == "sample_post_event"
                if (!isSample && !entityId.isNullOrBlank()) {
                    val kind = AlarmKind.fromPrefix(intent.getStringExtra(EXTRA_ALARM_KIND))
                    val minutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 30)
                    val offsetMinutes = intent.getIntExtra(EXTRA_OFFSET_MINUTES, -1).takeIf { it >= 0 }
                    ExactAlarmScheduler.scheduleSnooze(
                        context = context,
                        kind = kind,
                        entityId = entityId,
                        snoozeMinutes = minutes,
                        attempt = attempt,
                        notificationId = notificationId,
                        offsetMinutes = offsetMinutes
                    )
                }
            }

            ACTION_MARK_TODO_DONE -> {
                val app = context as? ValutaMiApplication ?: return
                if (!entityId.isNullOrBlank()) {
                    val todo = app.database.dao().getTodoById(entityId)
                    if (todo != null && !todo.isCompleted) {
                        app.repository.saveTodo(todo.copy(isCompleted = true, updatedAt = System.currentTimeMillis(), needsSync = true))
                        ValutaMiWidgetUpdater.enqueueRefresh(context)
                    }
                    ExactAlarmScheduler.cancelEntity(context, entityId)
                }
                if (notificationId != 0) NotificationManagerCompat.from(context).cancel(notificationId)
            }

            ACTION_MARK_EVENT_DONE -> {
                val app = context as? ValutaMiApplication ?: return
                if (!entityId.isNullOrBlank()) {
                    val ev = app.database.dao().getAgendaEventById(entityId)
                    if (ev != null && !ev.isCompleted) {
                        app.repository.saveAgendaEvent(ev.copy(isCompleted = true, updatedAt = System.currentTimeMillis(), needsSync = true))
                        ValutaMiWidgetUpdater.enqueueRefresh(context)
                    }
                    ExactAlarmScheduler.cancelEntity(context, entityId)
                }
                if (notificationId != 0) NotificationManagerCompat.from(context).cancel(notificationId)
            }

            ACTION_FIRE_EVENT_REMINDER -> {
                val app = context as? ValutaMiApplication ?: return
                val prefs = app.preferencesRepository.preferences.first()
                if (!prefs.notificationsEnabled || entityId.isNullOrBlank()) return
                if (!SmartNotificationScheduler.canPostNotifications(context)) return
                val ev = app.database.dao().getAgendaEventById(entityId) ?: return
                if (ev.isDeleted || ev.isCompleted) return
                val subjectName = ev.subjectId?.let { app.database.dao().getSubjectById(it)?.name }
                val offsetMin = intent.getIntExtra(EXTRA_OFFSET_MINUTES, 60)
                val notifId = notifIdFor(SmartNotificationScheduler.BAND_EVENT_REMINDER, ev.id)
                val openPi = SmartNotificationScheduler.buildMainActivityPendingIntent(
                    context = context,
                    requestCode = SmartNotificationScheduler.actionRequestCode(notifId, SmartNotificationScheduler.ACTION_SLOT_OPEN),
                    navTab = 1,
                    openEventId = ev.id,
                    careerId = ev.careerId,
                    actionUri = SmartNotificationScheduler.buildNotificationActionUri("ev", ev.id, "open")
                )
                val snoozePi = buildSnoozePi(
                    context = context,
                    requestCode = SmartNotificationScheduler.actionRequestCode(notifId, SmartNotificationScheduler.ACTION_SLOT_SNOOZE),
                    kind = AlarmKind.EVENT_REMINDER,
                    entityId = ev.id,
                    snoozeMinutes = 30,
                    nextAttempt = attempt + 1,
                    notificationId = notifId,
                    actionUri = SmartNotificationScheduler.buildNotificationActionUri("ev", ev.id, "snooze"),
                    offsetMinutes = offsetMin
                )
                SmartNotificationScheduler.ensureChannels(context)
                val subtitle = listOfNotNull(ExactAlarmScheduler.formatEventWhenIt(ev), ev.type.labelIt, subjectName).joinToString(" • ")
                val notification = NotificationCompat.Builder(context, SmartNotificationScheduler.CHANNEL_EVENTS)
                    .setSmallIcon(R.drawable.ic_stat_valutami)
                    .setContentTitle(ev.title)
                    .setContentText(subtitle)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(openPi)
                    .addAction(0, "Rimanda 30m", snoozePi)
                    .addAction(0, "Apri", openPi)
                    .setAutoCancel(true)
                    .build()
                SmartNotificationScheduler.safeNotify(context, notifId, notification)
            }

            ACTION_FIRE_URGENT_CALL -> {
                val app = context as? ValutaMiApplication ?: return
                val prefs = app.preferencesRepository.preferences.first()
                if (!prefs.notificationsEnabled || !prefs.urgentCallAlertsEnabled || entityId.isNullOrBlank()) return
                if (!SmartNotificationScheduler.canPostNotifications(context)) return
                val ev = app.database.dao().getAgendaEventById(entityId) ?: return
                if (ev.isDeleted || ev.isCompleted || ev.convertedGradeOrExamId != null) return
                val subjectName = ev.subjectId?.let { app.database.dao().getSubjectById(it)?.name }
                val timeLabel = ev.startMinuteOfDay?.let { String.format(java.util.Locale.ITALY, "%02d:%02d", it / 60, it % 60) } ?: "Oggi"

                val urgentNotifId = notifIdFor(SmartNotificationScheduler.BAND_URGENT_CALL, ev.id)
                val started = UrgentAlarmService.start(
                    context = context,
                    notificationId = urgentNotifId,
                    eventId = ev.id,
                    careerId = ev.careerId,
                    title = ev.title,
                    subjectLabel = subjectName ?: ev.type.labelIt,
                    timeLabel = timeLabel,
                    attempt = attempt
                )
                if (started) return

                ring(context, prefs)
                showUrgentNotification(
                    context = context,
                    notificationId = urgentNotifId,
                    eventId = ev.id,
                    careerId = ev.careerId,
                    title = ev.title,
                    subjectLabel = subjectName ?: ev.type.labelIt,
                    timeLabel = timeLabel,
                    attempt = attempt,
                    isSample = false
                )
            }

            ACTION_FIRE_TODO_REMINDER -> {
                val app = context as? ValutaMiApplication ?: return
                val prefs = app.preferencesRepository.preferences.first()
                if (!prefs.notificationsEnabled || entityId.isNullOrBlank()) return
                if (!SmartNotificationScheduler.canPostNotifications(context)) return
                val todo = app.database.dao().getTodoById(entityId) ?: return
                if (todo.isDeleted || todo.isCompleted || todo.isBrainDump) return
                val subjectName = todo.subjectId?.let { app.database.dao().getSubjectById(it)?.name }
                val notifId = notifIdFor(SmartNotificationScheduler.BAND_TODO_REMINDER, todo.id)
                val openPi = SmartNotificationScheduler.buildMainActivityPendingIntent(
                    context = context,
                    requestCode = SmartNotificationScheduler.actionRequestCode(notifId, SmartNotificationScheduler.ACTION_SLOT_OPEN),
                    navTab = 0,
                    careerId = todo.careerId,
                    actionUri = SmartNotificationScheduler.buildNotificationActionUri("td", todo.id, "open")
                )
                val doneIntent = Intent(context, ValutaMiAlarmReceiver::class.java).apply {
                    this.action = ACTION_MARK_TODO_DONE
                    data = SmartNotificationScheduler.buildNotificationActionUri("td", todo.id, "done")
                    putExtra(EXTRA_ENTITY_ID, todo.id)
                    putExtra(EXTRA_NOTIFICATION_ID, notifId)
                }
                val donePi = PendingIntent.getBroadcast(
                    context,
                    SmartNotificationScheduler.actionRequestCode(notifId, SmartNotificationScheduler.ACTION_SLOT_PRIMARY),
                    doneIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val snoozePi = buildSnoozePi(
                    context = context,
                    requestCode = SmartNotificationScheduler.actionRequestCode(notifId, SmartNotificationScheduler.ACTION_SLOT_SNOOZE),
                    kind = AlarmKind.TODO_REMINDER,
                    entityId = todo.id,
                    snoozeMinutes = 60,
                    nextAttempt = attempt + 1,
                    notificationId = notifId,
                    actionUri = SmartNotificationScheduler.buildNotificationActionUri("td", todo.id, "snooze")
                )
                SmartNotificationScheduler.ensureChannels(context)
                val body = listOfNotNull(subjectName, "${todo.estimatedMinutes} min stimati").joinToString(" • ")
                val notification = NotificationCompat.Builder(context, SmartNotificationScheduler.CHANNEL_EVENTS)
                    .setSmallIcon(R.drawable.ic_stat_valutami)
                    .setContentTitle("Impegno: ${todo.title}")
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(openPi)
                    .addAction(0, "Segna fatto", donePi)
                    .addAction(0, "Rimanda 1h", snoozePi)
                    .addAction(0, "Apri", openPi)
                    .setAutoCancel(true)
                    .build()
                SmartNotificationScheduler.safeNotify(context, notifId, notification)
            }

            ACTION_FIRE_POST_EVENT -> {
                val app = context as? ValutaMiApplication ?: return
                val prefs = app.preferencesRepository.preferences.first()
                if (!prefs.notificationsEnabled || !prefs.postEventPromptEnabled || entityId.isNullOrBlank()) return
                if (!SmartNotificationScheduler.canPostNotifications(context)) return
                val ev = app.database.dao().getAgendaEventById(entityId) ?: return
                if (ev.isDeleted || ev.convertedGradeOrExamId != null) return
                val careerType = app.database.dao().getCareerById(ev.careerId)?.type ?: CareerType.SCUOLA
                val subjectName = ev.subjectId?.let { app.database.dao().getSubjectById(it)?.name }
                val prompt = if (attempt > 0) {
                    PostEventPrompts.pickFollowUpPrompt(ev.type, careerType, subjectName, ev.title, attempt)
                } else {
                    PostEventPrompts.pickPrompt(ev.type, careerType, subjectName, ev.title, ev.dateEpochDay + ev.id.hashCode())
                }
                val notifId = notifIdFor(SmartNotificationScheduler.BAND_POST_EVENT, ev.id)
                SmartNotificationScheduler.ensureChannels(context)

                val openPi = SmartNotificationScheduler.buildMainActivityPendingIntent(
                    context = context,
                    requestCode = SmartNotificationScheduler.actionRequestCode(notifId, SmartNotificationScheduler.ACTION_SLOT_OPEN),
                    navTab = 1,
                    openEventId = ev.id,
                    careerId = ev.careerId,
                    actionUri = SmartNotificationScheduler.buildNotificationActionUri("post", ev.id, "open")
                )
                val snoozePi = buildSnoozePi(
                    context = context,
                    requestCode = SmartNotificationScheduler.actionRequestCode(notifId, SmartNotificationScheduler.ACTION_SLOT_SNOOZE),
                    kind = AlarmKind.POST_EVENT,
                    entityId = ev.id,
                    snoozeMinutes = 120,
                    nextAttempt = attempt + 1,
                    notificationId = notifId,
                    actionUri = SmartNotificationScheduler.buildNotificationActionUri("post", ev.id, "snooze")
                )

                val builder = NotificationCompat.Builder(context, SmartNotificationScheduler.CHANNEL_POST)
                    .setSmallIcon(R.drawable.ic_stat_valutami)
                    .setContentTitle(prompt.title)
                    .setContentText(prompt.body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(prompt.body))
                    .setContentIntent(openPi)
                    .setAutoCancel(true)

                if (ev.type.isGradable) {
                    val registerPi = SmartNotificationScheduler.buildMainActivityPendingIntent(
                        context = context,
                        requestCode = SmartNotificationScheduler.actionRequestCode(notifId, SmartNotificationScheduler.ACTION_SLOT_PRIMARY),
                        navTab = 1,
                        openGradeConvEventId = ev.id,
                        careerId = ev.careerId,
                        actionUri = SmartNotificationScheduler.buildNotificationActionUri("post", ev.id, "register")
                    )
                    builder.addAction(0, prompt.registerActionLabel, registerPi)
                } else {
                    val doneIntent = Intent(context, ValutaMiAlarmReceiver::class.java).apply {
                        this.action = ACTION_MARK_EVENT_DONE
                        data = SmartNotificationScheduler.buildNotificationActionUri("post", ev.id, "done")
                        putExtra(EXTRA_ENTITY_ID, ev.id)
                        putExtra(EXTRA_NOTIFICATION_ID, notifId)
                    }
                    val donePi = PendingIntent.getBroadcast(
                        context,
                        SmartNotificationScheduler.actionRequestCode(notifId, SmartNotificationScheduler.ACTION_SLOT_PRIMARY),
                        doneIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    builder.addAction(0, prompt.registerActionLabel, donePi)
                }
                builder.addAction(0, prompt.snoozeActionLabel, snoozePi)
                builder.addAction(0, prompt.openActionLabel, openPi)
                SmartNotificationScheduler.safeNotify(context, notifId, builder.build())
            }
        }
    }

    companion object {
        const val ACTION_FIRE_EVENT_REMINDER = "com.valutami.app.action.FIRE_EVENT_REMINDER"
        const val ACTION_FIRE_URGENT_CALL = "com.valutami.app.action.FIRE_URGENT_CALL"
        const val ACTION_FIRE_TODO_REMINDER = "com.valutami.app.action.FIRE_TODO_REMINDER"
        const val ACTION_FIRE_POST_EVENT = "com.valutami.app.action.FIRE_POST_EVENT"
        const val ACTION_SNOOZE = "com.valutami.app.action.SNOOZE_ALARM"
        const val ACTION_DISMISS_ALARM = "com.valutami.app.action.DISMISS_ALARM"
        const val ACTION_MARK_TODO_DONE = "com.valutami.app.action.MARK_TODO_DONE"
        const val ACTION_MARK_EVENT_DONE = "com.valutami.app.action.MARK_EVENT_DONE"

        const val EXTRA_ENTITY_ID = "entity_id"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
        const val EXTRA_OFFSET_MINUTES = "offset_minutes"
        const val EXTRA_ALARM_KIND = "alarm_kind"
        const val EXTRA_SNOOZE_MINUTES = "snooze_minutes"
        const val EXTRA_ATTEMPT = "attempt"
        const val EXTRA_IS_SNOOZE = "is_snooze"
        const val EXTRA_IS_SAMPLE = "is_sample"

        private val ALLOWED_ACTIONS = setOf(
            ACTION_FIRE_EVENT_REMINDER,
            ACTION_FIRE_URGENT_CALL,
            ACTION_FIRE_TODO_REMINDER,
            ACTION_FIRE_POST_EVENT,
            ACTION_SNOOZE,
            ACTION_DISMISS_ALARM,
            ACTION_MARK_TODO_DONE,
            ACTION_MARK_EVENT_DONE
        )

        internal fun notifIdFor(base: Int, entityId: String): Int =
            SmartNotificationScheduler.notifIdFor(base, entityId)

        private fun buildSnoozePi(
            context: Context,
            requestCode: Int,
            kind: AlarmKind,
            entityId: String,
            snoozeMinutes: Int,
            nextAttempt: Int,
            notificationId: Int,
            actionUri: Uri? = null,
            offsetMinutes: Int? = null,
            isSample: Boolean = false
        ): PendingIntent {
            val intent = Intent(context, ValutaMiAlarmReceiver::class.java).apply {
                action = ACTION_SNOOZE
                if (actionUri != null) data = actionUri
                putExtra(EXTRA_ALARM_KIND, kind.prefix)
                putExtra(EXTRA_ENTITY_ID, entityId)
                putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
                putExtra(EXTRA_ATTEMPT, nextAttempt)
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                if (offsetMinutes != null && offsetMinutes >= 0) {
                    putExtra(EXTRA_OFFSET_MINUTES, offsetMinutes)
                }
                if (isSample) {
                    putExtra(EXTRA_IS_SAMPLE, true)
                }
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        /** Urgent alerts are decoupled from the Focus Timer mute (prefs.timerSoundEnabled). */
        internal fun ring(context: Context, prefs: UserPreferences) {
            if (!prefs.mustStaySilentAtSchool) RingtonePlayer.play(
                context = context,
                preset = prefs.timerRingtonePreset,
                customUriString = prefs.customTimerRingtoneUri,
                isPremiumUnlocked = prefs.isPremiumUnlocked,
                loop = true,
                usageAlarm = true,
                maxDurationMs = RingtonePlayer.DEFAULT_MAX_LOOP_MS
            )
            if (prefs.hapticsEnabled) {
                ValutaMiHapticsController.performVibration(context, HapticStyle.TIMER_DONE, prefs.hapticIntensity)
            }
        }

        fun showUrgentNotification(
            context: Context,
            notificationId: Int,
            eventId: String?,
            careerId: String?,
            title: String,
            subjectLabel: String,
            timeLabel: String,
            attempt: Int = 0,
            isSample: Boolean = eventId.isNullOrBlank()
        ) {
            if (!SmartNotificationScheduler.canPostNotifications(context)) return
            val notification = buildUrgentNotification(
                context, notificationId, eventId, careerId, title, subjectLabel, timeLabel, attempt, isSample
            )
            SmartNotificationScheduler.safeNotify(context, notificationId, notification)
        }

        internal fun buildUrgentNotification(
            context: Context,
            notificationId: Int,
            eventId: String?,
            careerId: String?,
            title: String,
            subjectLabel: String,
            timeLabel: String,
            attempt: Int,
            isSample: Boolean
        ): Notification {
            SmartNotificationScheduler.ensureChannels(context)

            val uriKey = eventId?.takeIf { it.isNotBlank() } ?: "sample"
            val fullScreenIntent = Intent(context, UrgentAlertActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                data = SmartNotificationScheduler.buildNotificationActionUri("urg", uriKey, "fullscreen")
                putExtra(UrgentAlertActivity.EXTRA_EVENT_ID, eventId)
                putExtra(UrgentAlertActivity.EXTRA_CAREER_ID, careerId)
                putExtra(UrgentAlertActivity.EXTRA_TITLE, title)
                putExtra(UrgentAlertActivity.EXTRA_SUBJECT, subjectLabel)
                putExtra(UrgentAlertActivity.EXTRA_TIME_LABEL, timeLabel)
                putExtra(UrgentAlertActivity.EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(UrgentAlertActivity.EXTRA_ATTEMPT, attempt)
                putExtra(UrgentAlertActivity.EXTRA_IS_SAMPLE, isSample)
            }
            val fullScreenPi = PendingIntent.getActivity(
                context,
                SmartNotificationScheduler.actionRequestCode(notificationId, SmartNotificationScheduler.ACTION_SLOT_FULLSCREEN),
                fullScreenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val openPi = SmartNotificationScheduler.buildMainActivityPendingIntent(
                context = context,
                requestCode = SmartNotificationScheduler.actionRequestCode(notificationId, SmartNotificationScheduler.ACTION_SLOT_OPEN),
                navTab = 1,
                openEventId = eventId,
                careerId = careerId,
                actionUri = SmartNotificationScheduler.buildNotificationActionUri("urg", uriKey, "open")
            )

            val dismissIntent = Intent(context, ValutaMiAlarmReceiver::class.java).apply {
                action = ACTION_DISMISS_ALARM
                data = SmartNotificationScheduler.buildNotificationActionUri("urg", uriKey, "dismiss")
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            }
            val dismissPi = PendingIntent.getBroadcast(
                context,
                SmartNotificationScheduler.actionRequestCode(notificationId, SmartNotificationScheduler.ACTION_SLOT_DISMISS),
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, SmartNotificationScheduler.CHANNEL_URGENT)
                .setSmallIcon(R.drawable.ic_stat_valutami)
                .setContentTitle("Avviso urgente • $timeLabel")
                .setContentText("$title ($subjectLabel)")
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setAutoCancel(false)
                .setContentIntent(openPi)
                .setDeleteIntent(dismissPi)
                .addAction(0, "Silenzia", dismissPi)

            if (!isSample && !eventId.isNullOrBlank()) {
                val snoozePi = buildSnoozePi(
                    context = context,
                    requestCode = SmartNotificationScheduler.actionRequestCode(notificationId, SmartNotificationScheduler.ACTION_SLOT_SNOOZE),
                    kind = AlarmKind.URGENT_CALL,
                    entityId = eventId,
                    snoozeMinutes = 10,
                    nextAttempt = attempt + 1,
                    notificationId = notificationId,
                    actionUri = SmartNotificationScheduler.buildNotificationActionUri("urg", eventId, "snooze")
                )
                builder.addAction(0, "+10 min", snoozePi)
            }
            builder.addAction(0, "Apri", openPi)

            if (ExactAlarmScheduler.canUseFullScreenIntent(context)) {
                builder.setFullScreenIntent(fullScreenPi, true)
            }

            return builder.build()
        }

        fun showSamplePostEventNotification(
            context: Context,
            sampleTitle: String = "Verifica Matematica",
            careerType: CareerType = CareerType.SCUOLA,
            subjectName: String = "Matematica",
            eventId: String? = null
        ) {
            val eventType = if (careerType == CareerType.UNIVERSITA) AgendaEventType.ESAME else AgendaEventType.VERIFICA
            val prompt = PostEventPrompts.pickPrompt(
                eventType = eventType,
                careerType = careerType,
                subjectName = subjectName,
                eventTitle = sampleTitle,
                seed = System.currentTimeMillis()
            )
            val notifId = SmartNotificationScheduler.SAMPLE_POST_EVENT_NOTIF_ID
            SmartNotificationScheduler.showPostEventFollowUpNotification(
                context = context,
                notificationId = notifId,
                eventId = eventId ?: "sample_post_event",
                careerId = "",
                title = prompt.title,
                body = prompt.body,
                registerLabel = prompt.registerActionLabel,
                snoozeLabel = prompt.snoozeActionLabel,
                openLabel = prompt.openActionLabel,
                attempt = 0,
                isSample = eventId.isNullOrBlank()
            )
        }

        fun showSampleUrgentNotification(
            context: Context,
            sampleTitle: String = "Verifica di Matematica",
            subjectName: String = "Matematica",
            playSound: Boolean = true,
            ringtonePreset: com.valutami.app.data.local.entities.TimerRingtonePreset = com.valutami.app.data.local.entities.TimerRingtonePreset.SVEGLIA_CLASSICA,
            customUriString: String? = null,
            isPremiumUnlocked: Boolean = false
        ) {
            if (!SmartNotificationScheduler.canPostNotifications(context)) return
            if (playSound) {
                RingtonePlayer.play(
                    context = context,
                    preset = ringtonePreset,
                    customUriString = customUriString,
                    isPremiumUnlocked = isPremiumUnlocked,
                    loop = false,
                    usageAlarm = true,
                    maxDurationMs = 10_000L
                )
            }
            showUrgentNotification(
                context = context,
                notificationId = SmartNotificationScheduler.SAMPLE_URGENT_NOTIF_ID,
                eventId = null,
                careerId = null,
                title = sampleTitle,
                subjectLabel = subjectName,
                timeLabel = "Tra 15 min",
                attempt = 0,
                isSample = true
            )
        }
    }
}
