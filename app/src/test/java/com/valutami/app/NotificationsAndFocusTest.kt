package com.valutami.app.system

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.valutami.app.data.local.UserPreferences
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.local.entities.TimerRingtonePreset
import com.valutami.app.extractDeepLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class NotificationsAndFocusTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        ExactAlarmScheduler.cancelAll(context)
    }

    @Test
    fun parseReminderOffsetsSanitizesSortsDeduplicatesAndCapsAtSix() {
        val parsed = ExactAlarmScheduler.parseReminderOffsetsMinutes(
            " 1440, bad, -5, 60, 60, 0, 15, 180, 4320, 10080, 999999 "
        )
        assertEquals(listOf(0, 15, 60, 180, 1440, 4320), parsed)
        assertEquals("0,15,60,180,1440,4320", ExactAlarmScheduler.formatReminderOffsetsCsv(parsed))
        assertTrue(ExactAlarmScheduler.parseReminderOffsetsMinutes("").isEmpty())
    }

    @Test
    fun eventUrgentTodoAndPostEventAlarmMathAreAccurate() {
        val zone = ZoneId.of("Europe/Rome")
        val day = LocalDate.of(2026, 11, 10)

        val timedEvent = AgendaEventEntity(
            id = "e1",
            careerId = "c1",
            type = AgendaEventType.VERIFICA,
            title = "Derivate",
            dateEpochDay = day.toEpochDay(),
            startMinuteOfDay = 9 * 60 + 30,
            endMinuteOfDay = 10 * 60 + 30,
            urgentCallAlert = true
        )
        val expectedEvent60 = LocalDateTime.of(day, LocalTime.of(8, 30)).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedEvent60, ExactAlarmScheduler.computeEventAlarmMillis(timedEvent, 60, zone))
        val expectedEvent0 = LocalDateTime.of(day, LocalTime.of(9, 30)).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedEvent0, ExactAlarmScheduler.computeEventAlarmMillis(timedEvent, 0, zone))
        val expectedEvent1440 = LocalDateTime.of(day.minusDays(1), LocalTime.of(9, 30)).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedEvent1440, ExactAlarmScheduler.computeEventAlarmMillis(timedEvent, 1440, zone))

        val untimedEvent = timedEvent.copy(startMinuteOfDay = null, endMinuteOfDay = null)
        val expectedUntimed = LocalDateTime.of(day, LocalTime.of(8, 0)).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedUntimed, ExactAlarmScheduler.computeEventAlarmMillis(untimedEvent, 0, zone))

        val expectedUrgentTimed = LocalDateTime.of(day, LocalTime.of(9, 15)).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedUrgentTimed, ExactAlarmScheduler.computeUrgentAlarmMillis(timedEvent, zone))
        val expectedUrgentUntimed = LocalDateTime.of(day, LocalTime.of(7, 30)).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedUrgentUntimed, ExactAlarmScheduler.computeUrgentAlarmMillis(untimedEvent, zone))
        assertNull(ExactAlarmScheduler.computeUrgentAlarmMillis(timedEvent.copy(urgentCallAlert = false), zone))
        assertNull(ExactAlarmScheduler.computeUrgentAlarmMillis(timedEvent.copy(isCompleted = true), zone))
        assertNull(ExactAlarmScheduler.computeUrgentAlarmMillis(timedEvent.copy(convertedGradeOrExamId = "g1"), zone))

        // Post-event check-in timing
        val expectedPostWithEnd = LocalDateTime.of(day, LocalTime.of(11, 0)).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedPostWithEnd, ExactAlarmScheduler.computePostEventPromptMillis(timedEvent, zone))
        val expectedPostStartOnly = LocalDateTime.of(day, LocalTime.of(11, 0)).atZone(zone).toInstant().toEpochMilli()
        assertEquals(
            expectedPostStartOnly,
            ExactAlarmScheduler.computePostEventPromptMillis(timedEvent.copy(endMinuteOfDay = null), zone)
        )
        val expectedPostUntimed = LocalDateTime.of(day, LocalTime.of(13, 30)).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedPostUntimed, ExactAlarmScheduler.computePostEventPromptMillis(untimedEvent, zone))
        assertNull(
            ExactAlarmScheduler.computePostEventPromptMillis(timedEvent.copy(type = AgendaEventType.COMPITO), zone)
        )
        assertNull(
            ExactAlarmScheduler.computePostEventPromptMillis(timedEvent.copy(convertedGradeOrExamId = "g1"), zone)
        )

        // Todo alarm math
        val todo = StudentTodoEntity(
            id = "t1",
            careerId = "c1",
            title = "Esercizi",
            dueDateEpochDay = day.toEpochDay(),
            scheduledStartMinute = 17 * 60,
            reminderMinutesBefore = 60
        )
        assertEquals(
            LocalDateTime.of(day, LocalTime.of(16, 0)).atZone(zone).toInstant().toEpochMilli(),
            ExactAlarmScheduler.computeTodoAlarmMillis(todo, zone)
        )
        assertEquals(
            LocalDateTime.of(day, LocalTime.of(15, 0)).atZone(zone).toInstant().toEpochMilli(),
            ExactAlarmScheduler.computeTodoAlarmMillis(todo.copy(scheduledStartMinute = null), zone)
        )
        assertNull(ExactAlarmScheduler.computeTodoAlarmMillis(todo.copy(isCompleted = true), zone))
        assertNull(ExactAlarmScheduler.computeTodoAlarmMillis(todo.copy(isBrainDump = true), zone))
        assertNull(ExactAlarmScheduler.computeTodoAlarmMillis(todo.copy(dueDateEpochDay = null), zone))
        assertNull(ExactAlarmScheduler.computeTodoAlarmMillis(todo.copy(reminderMinutesBefore = null), zone))
    }

    @Test
    fun ensureChannelsCreatesAllFiveWithDynamicNullSoundOnUrgentAndFocusDone() {
        SmartNotificationScheduler.ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val expectedIds = listOf(
            SmartNotificationScheduler.CHANNEL_EVENTS,
            SmartNotificationScheduler.CHANNEL_URGENT,
            SmartNotificationScheduler.CHANNEL_POST,
            SmartNotificationScheduler.CHANNEL_FOCUS_DONE,
            SmartNotificationScheduler.CHANNEL_DIGEST
        )
        expectedIds.forEach { id ->
            assertNotNull("Missing channel $id", nm.getNotificationChannel(id))
        }
        assertNull(nm.getNotificationChannel(SmartNotificationScheduler.CHANNEL_URGENT).sound)
        assertNull(nm.getNotificationChannel(SmartNotificationScheduler.CHANNEL_FOCUS_DONE).sound)
    }

    @Test
    fun rescheduleEventFallsBackSafelyWhenExactAlarmPermissionDenied() {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(false)
        try {
            val futureEvent = AgendaEventEntity(
                id = "ev_future",
                careerId = "c1",
                type = AgendaEventType.VERIFICA,
                title = "Verifica Storia",
                dateEpochDay = LocalDate.now().plusDays(3).toEpochDay(),
                startMinuteOfDay = 10 * 60,
                endMinuteOfDay = 11 * 60,
                reminderOffsetsCsv = "60,1440",
                urgentCallAlert = true
            )
            val prefs = UserPreferences(
                notificationsEnabled = true,
                urgentCallAlertsEnabled = true,
                postEventPromptEnabled = true
            )

            ExactAlarmScheduler.rescheduleEvent(context, futureEvent, prefs)
            assertEquals(4, ExactAlarmScheduler.trackedAlarmCount(context)) // 2 reminders + 1 urgent + 1 post-event
            assertEquals(4, shadowOf(am).scheduledAlarms.size)

            ExactAlarmScheduler.cancelEntity(context, futureEvent.id)
            assertEquals(0, ExactAlarmScheduler.trackedAlarmCount(context))
            assertEquals(0, shadowOf(am).scheduledAlarms.size)
        } finally {
            org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(true)
        }
    }

    @Test
    fun ringtoneSynthesizerProducesDistinctValidPcmAndValidatesCustomAudio() {
        val builtIns = listOf(
            TimerRingtonePreset.CAMPANA_ZEN,
            TimerRingtonePreset.ARPA_ACCADEMICA,
            TimerRingtonePreset.CARILLON_CRISTALLO,
            TimerRingtonePreset.SVEGLIA_CLASSICA,
            TimerRingtonePreset.IMPULSO_DIGITALE
        )
        val lengths = mutableSetOf<Int>()
        for (preset in builtIns) {
            val pcm = RingtonePlayer.synthesizePresetPcm(preset, sampleRate = 16_000)
            assertTrue("Empty PCM for $preset", pcm.isNotEmpty())
            val peak = pcm.maxOf { abs(it.toInt()) }
            assertTrue("Silent PCM for $preset", peak > 1_000)
            assertTrue("Overflow PCM for $preset", peak <= Short.MAX_VALUE.toInt())
            lengths.add(pcm.size)
        }
        assertEquals(5, lengths.size)
        assertTrue(RingtonePlayer.synthesizePresetPcm(TimerRingtonePreset.SISTEMA_PREDEFINITA).isEmpty())
        assertTrue(RingtonePlayer.synthesizePresetPcm(TimerRingtonePreset.FILE_PERSONALE_PRO).isEmpty())

        assertTrue(RingtonePlayer.isAllowedCustomAudio("audio/mpeg", "suono.bin"))
        assertTrue(RingtonePlayer.isAllowedCustomAudio("audio/mpeg; charset=utf-8", "song.mp3"))
        assertTrue(RingtonePlayer.isAllowedCustomAudio("audio/mp4", null))
        assertTrue(RingtonePlayer.isAllowedCustomAudio("audio/x-m4a", "bell"))
        assertTrue(RingtonePlayer.isAllowedCustomAudio(null, "my_bell.MP3"))
        assertTrue(RingtonePlayer.isAllowedCustomAudio("application/octet-stream", "track.m4a"))
        assertFalse(RingtonePlayer.isAllowedCustomAudio("text/html", "evil.mp3"))
        assertFalse(RingtonePlayer.isAllowedCustomAudio("application/x-elf", "evil.mp3"))
        assertFalse(RingtonePlayer.isAllowedCustomAudio("image/jpeg", "evil.m4a"))
        assertFalse(RingtonePlayer.isAllowedCustomAudio("application/pdf", "notes.MP3"))
        assertFalse(RingtonePlayer.isAllowedCustomAudio("text/plain", "script.m4a"))
        assertFalse(RingtonePlayer.isAllowedCustomAudio("image/png", "photo.png"))
        assertFalse(RingtonePlayer.isAllowedCustomAudio("application/pdf", "report.pdf"))
        assertFalse(RingtonePlayer.isAllowedCustomAudio(null, ""))
    }

    @Test
    fun focusDeadlineMathClampsCleanlyWithoutDrift() {
        assertEquals(0, FocusTimerStateHolder.computeRemainingSeconds(10_000L, 10_000L))
        assertEquals(0, FocusTimerStateHolder.computeRemainingSeconds(10_000L, 12_500L))
        assertEquals(1, FocusTimerStateHolder.computeRemainingSeconds(10_001L, 10_000L))
        assertEquals(5, FocusTimerStateHolder.computeRemainingSeconds(15_000L, 10_000L))
        assertEquals(6, FocusTimerStateHolder.computeRemainingSeconds(15_200L, 10_000L))
    }

    @Test
    fun extractDeepLinkParsesAllExtrasAndClampsInvalidTabs() {
        assertNull(extractDeepLink(null))
        assertNull(extractDeepLink(Intent()))

        val full = Intent().apply {
            putExtra(ValutaMiDeepLinks.EXTRA_NAV_TAB, 99)
            putExtra(ValutaMiDeepLinks.EXTRA_OPEN_EVENT_ID, "ev-1")
            putExtra(ValutaMiDeepLinks.EXTRA_OPEN_GRADE_CONV_EVENT_ID, "ev-2")
            putExtra(ValutaMiDeepLinks.EXTRA_OPEN_FOCUS, true)
            putExtra(ValutaMiDeepLinks.EXTRA_CAREER_ID, "car-1")
        }
        val parsed = extractDeepLink(full)
        assertNotNull(parsed)
        assertEquals(4, parsed!!.navTab)
        assertEquals("ev-1", parsed.openEventId)
        assertEquals("ev-2", parsed.openGradeConvEventId)
        assertTrue(parsed.openFocus)
        assertEquals("car-1", parsed.careerId)

        val negativeTab = Intent().apply {
            putExtra(ValutaMiDeepLinks.EXTRA_NAV_TAB, -3)
        }
        assertEquals(0, extractDeepLink(negativeTab)!!.navTab)
    }

    @Test
    fun notificationIdsActionCodesAndUrisAvoidAdjacentAndSampleCollisions() {
        val postA = ValutaMiAlarmReceiver.notifIdFor(SmartNotificationScheduler.BAND_POST_EVENT, "event_0")
        val postB = ValutaMiAlarmReceiver.notifIdFor(SmartNotificationScheduler.BAND_POST_EVENT, "event_1")
        assertTrue(postA in SmartNotificationScheduler.BAND_POST_EVENT until (SmartNotificationScheduler.BAND_POST_EVENT + SmartNotificationScheduler.NOTIF_ID_RANGE))
        assertTrue(postB in SmartNotificationScheduler.BAND_POST_EVENT until (SmartNotificationScheduler.BAND_POST_EVENT + SmartNotificationScheduler.NOTIF_ID_RANGE))
        assertTrue(SmartNotificationScheduler.SAMPLE_POST_EVENT_NOTIF_ID !in SmartNotificationScheduler.BAND_POST_EVENT until (SmartNotificationScheduler.BAND_POST_EVENT + SmartNotificationScheduler.NOTIF_ID_RANGE))
        assertTrue(SmartNotificationScheduler.SAMPLE_URGENT_NOTIF_ID !in SmartNotificationScheduler.BAND_URGENT_CALL until (SmartNotificationScheduler.BAND_URGENT_CALL + SmartNotificationScheduler.NOTIF_ID_RANGE))

        // Open/Primary/Snooze/Fullscreen/Dismiss request codes are strictly disjoint even for adjacent IDs.
        val codes = setOf(
            SmartNotificationScheduler.actionRequestCode(postA, SmartNotificationScheduler.ACTION_SLOT_OPEN),
            SmartNotificationScheduler.actionRequestCode(postA, SmartNotificationScheduler.ACTION_SLOT_PRIMARY),
            SmartNotificationScheduler.actionRequestCode(postA, SmartNotificationScheduler.ACTION_SLOT_SNOOZE),
            SmartNotificationScheduler.actionRequestCode(postB, SmartNotificationScheduler.ACTION_SLOT_OPEN),
            SmartNotificationScheduler.actionRequestCode(postB, SmartNotificationScheduler.ACTION_SLOT_PRIMARY),
            SmartNotificationScheduler.actionRequestCode(postB, SmartNotificationScheduler.ACTION_SLOT_SNOOZE)
        )
        assertEquals(6, codes.size)

        // Action URIs make Intents distinct under filterEquals.
        val uriA = SmartNotificationScheduler.buildNotificationActionUri("post", "event_0", "register")
        val uriB = SmartNotificationScheduler.buildNotificationActionUri("post", "event_1", "open")
        val intentA = Intent(context, com.valutami.app.MainActivity::class.java).apply { data = uriA }
        val intentB = Intent(context, com.valutami.app.MainActivity::class.java).apply { data = uriB }
        assertFalse(intentA.filterEquals(intentB))

        // Disjoint 100k bands
        val bands = listOf(
            SmartNotificationScheduler.BAND_POST_EVENT,
            SmartNotificationScheduler.BAND_EVENT_REMINDER,
            SmartNotificationScheduler.BAND_URGENT_CALL,
            SmartNotificationScheduler.BAND_TODO_REMINDER
        )
        for (i in bands.indices) {
            for (j in i + 1 until bands.size) {
                assertTrue(abs(bands[i] - bands[j]) >= 100_000)
            }
        }
    }

    @Test
    fun sampleNotificationsOmitSnoozeAndRespectAreNotificationsEnabled() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)
        shadowNm.setNotificationsEnabled(true)
        nm.cancelAll()

        val app = context as Application
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        ValutaMiAlarmReceiver.showSampleUrgentNotification(context, playSound = false)
        val sampleUrgent = shadowNm.getNotification(SmartNotificationScheduler.SAMPLE_URGENT_NOTIF_ID)
        assertNotNull(sampleUrgent)
        assertFalse(sampleUrgent.actions.any { it.title?.toString()?.contains("+10 min") == true })

        ValutaMiAlarmReceiver.showUrgentNotification(
            context = context,
            notificationId = SmartNotificationScheduler.notifIdFor(SmartNotificationScheduler.BAND_URGENT_CALL, "ev-real"),
            eventId = "ev-real",
            careerId = "c1",
            title = "Verifica Fisica",
            subjectLabel = "Fisica",
            timeLabel = "09:00",
            attempt = 2,
            isSample = false
        )
        val realUrgent = shadowNm.getNotification(
            SmartNotificationScheduler.notifIdFor(SmartNotificationScheduler.BAND_URGENT_CALL, "ev-real")
        )
        assertNotNull(realUrgent)
        assertTrue(realUrgent.actions.any { it.title?.toString()?.contains("+10 min") == true })

        ValutaMiAlarmReceiver.showSamplePostEventNotification(context)
        val samplePost = shadowNm.getNotification(SmartNotificationScheduler.SAMPLE_POST_EVENT_NOTIF_ID)
        assertNotNull(samplePost)
        assertFalse(samplePost.actions.any { it.title?.toString()?.contains("Rimanda") == true })

        // When notifications are disabled at OS level, sample urgent neither posts nor starts RingtonePlayer.
        nm.cancelAll()
        shadowNm.setNotificationsEnabled(false)
        assertFalse(SmartNotificationScheduler.canPostNotifications(context))
        ValutaMiAlarmReceiver.showSampleUrgentNotification(context, playSound = true)
        assertNull(shadowNm.getNotification(SmartNotificationScheduler.SAMPLE_URGENT_NOTIF_ID))
        assertFalse(RingtonePlayer.isPlaying())
        shadowNm.setNotificationsEnabled(true)
    }

    @Test
    fun dstSpringAndFallOffsetsAreExactAndNegativeEndMinuteDoesNotThrow() {
        val rome = ZoneId.of("Europe/Rome")

        val springEvent = AgendaEventEntity(
            id = "ev_spring",
            careerId = "c1",
            type = AgendaEventType.VERIFICA,
            title = "DST Spring",
            dateEpochDay = LocalDate.of(2026, 3, 29).toEpochDay(),
            startMinuteOfDay = 3 * 60,
            endMinuteOfDay = -40,
            urgentCallAlert = true
        )
        val s0 = ExactAlarmScheduler.computeEventAlarmMillis(springEvent, 0, rome)!!
        val s60 = ExactAlarmScheduler.computeEventAlarmMillis(springEvent, 60, rome)!!
        assertEquals(60L, (s0 - s60) / 60_000L)

        // Negative endMinuteOfDay clamps safely to 00:00 + 30 min without DateTimeException.
        val expectedNegativeClamped = LocalDateTime.of(LocalDate.of(2026, 3, 29), LocalTime.of(0, 30))
            .atZone(rome).toInstant().toEpochMilli()
        assertEquals(expectedNegativeClamped, ExactAlarmScheduler.computePostEventPromptMillis(springEvent, rome))

        val fallEvent = springEvent.copy(
            dateEpochDay = LocalDate.of(2026, 10, 25).toEpochDay(),
            startMinuteOfDay = 3 * 60 + 30,
            endMinuteOfDay = 4 * 60 + 30
        )
        val f0 = ExactAlarmScheduler.computeEventAlarmMillis(fallEvent, 0, rome)!!
        val f60 = ExactAlarmScheduler.computeEventAlarmMillis(fallEvent, 60, rome)!!
        assertEquals(60L, (f0 - f60) / 60_000L)

        val springTodo = StudentTodoEntity(
            id = "td_spring",
            careerId = "c1",
            title = "Ripasso DST",
            dueDateEpochDay = LocalDate.of(2026, 3, 29).toEpochDay(),
            scheduledStartMinute = 3 * 60,
            reminderMinutesBefore = 60
        )
        val t0 = ExactAlarmScheduler.computeTodoAlarmMillis(springTodo.copy(reminderMinutesBefore = 0), rome)!!
        val t60 = ExactAlarmScheduler.computeTodoAlarmMillis(springTodo, rome)!!
        assertEquals(60L, (t0 - t60) / 60_000L)

        // Snooze preserves EXTRA_OFFSET_MINUTES
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        ExactAlarmScheduler.scheduleSnooze(
            context = context,
            kind = AlarmKind.EVENT_REMINDER,
            entityId = "ev_snz",
            snoozeMinutes = 30,
            attempt = 1,
            notificationId = 400_001,
            offsetMinutes = 1440
        )
        val alarm = shadowOf(am).scheduledAlarms.last()
        val savedIntent = shadowOf(alarm.operation).savedIntent
        assertEquals(1440, savedIntent.getIntExtra(ValutaMiAlarmReceiver.EXTRA_OFFSET_MINUTES, -1))
    }

    @Test
    fun focusTimerStopInactiveDoesNotStartServiceAndDoubleCompleteEmitsOnce() = kotlinx.coroutines.runBlocking {
        FocusTimerStateHolder.reset()
        val app = context as Application
        shadowOf(app).clearStartedServices()

        FocusTimerService.sendAction(
            context,
            Intent(context, FocusTimerService::class.java).apply { action = FocusTimerService.ACTION_STOP }
        )
        FocusTimerService.sendAction(
            context,
            Intent(context, FocusTimerService::class.java).apply { action = FocusTimerService.ACTION_COMPLETE }
        )
        FocusTimerService.sendAction(
            context,
            Intent(context, FocusTimerService::class.java).apply { action = FocusTimerService.ACTION_PAUSE }
        )
        assertNull(shadowOf(app).nextStartedService)

        // Paused break text phrasing check
        val pausedBreak = FocusTimerNotificationManager.buildRunningNotification(
            context = context,
            title = "Analisi",
            subjectLabel = "Pausa",
            remainingSeconds = 120,
            totalSeconds = 300,
            isPaused = true,
            isBreakPhase = true
        )
        val text = pausedBreak.extras.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString().orEmpty()
        assertTrue("Expected 'Pausa in sospeso', got '$text'", text.contains("Pausa in sospeso"))
        assertFalse(text.contains("Pausa in pausa"))

        // Rapid double ACTION_COMPLETE synchronously clears active state and emits completion only once.
        val emitted = mutableListOf<FocusCompletionEvent>()
        val collectJob = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined).launch {
            FocusTimerStateHolder.completionEvents.collect { emitted.add(it) }
        }
        val controller = org.robolectric.Robolectric.buildService(FocusTimerService::class.java).create()
        val svc = controller.get()
        try {
            svc.onStartCommand(
                Intent(context, FocusTimerService::class.java).apply {
                    action = FocusTimerService.ACTION_START
                    putExtra(FocusTimerService.EXTRA_TITLE, "Test Double Complete")
                    putExtra(FocusTimerService.EXTRA_MINUTES, 25)
                },
                0,
                1
            )
            assertTrue(FocusTimerStateHolder.state.value.isActive)

            val completeIntent = Intent(context, FocusTimerService::class.java).apply {
                action = FocusTimerService.ACTION_COMPLETE
            }
            svc.onStartCommand(completeIntent, 0, 2)
            assertFalse(FocusTimerStateHolder.state.value.isActive)
            svc.onStartCommand(completeIntent, 0, 3)

            // Wait for Dispatchers.IO -> Main.immediate resume deterministically, then confirm no duplicate arrives.
            val deadline = System.currentTimeMillis() + 2_000L
            while (emitted.isEmpty() && System.currentTimeMillis() < deadline) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                Thread.sleep(10L)
            }
            Thread.sleep(60L)
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            assertEquals(1, emitted.size)
            // Completed at once: no study time may be invented.
            assertEquals(0, emitted.single().minutesRecorded)
        } finally {
            collectJob.cancel()
            controller.destroy()
            FocusTimerStateHolder.reset()
        }
    }

    @Test
    fun focusTimerKeepsCpuAwakeWhileRunningAndReleasesOnPauseAndStop() {
        org.robolectric.shadows.ShadowPowerManager.reset()
        val controller = org.robolectric.Robolectric.buildService(FocusTimerService::class.java).create()
        val service = controller.get()
        fun send(name: String) = service.onStartCommand(
            Intent(context, FocusTimerService::class.java).apply {
                action = name
                putExtra(FocusTimerService.EXTRA_MINUTES, 25)
            },
            0,
            1
        )
        fun lock() = org.robolectric.shadows.ShadowPowerManager.getLatestWakeLock()

        send(FocusTimerService.ACTION_START)
        assertTrue(lock().isHeld)
        send(FocusTimerService.ACTION_PAUSE)
        assertFalse(lock().isHeld)
        send(FocusTimerService.ACTION_RESUME)
        assertTrue(lock().isHeld)
        send(FocusTimerService.ACTION_STOP)
        assertFalse(lock().isHeld)
        controller.destroy()
    }

    private fun fakeDao(events: List<AgendaEventEntity>) = java.lang.reflect.Proxy.newProxyInstance(
        com.valutami.app.data.local.ValutaMiDao::class.java.classLoader,
        arrayOf(com.valutami.app.data.local.ValutaMiDao::class.java)
    ) { _, method, _ -> if (method.name == "getAllActiveAgendaEvents") events else emptyList<Any>() } as com.valutami.app.data.local.ValutaMiDao

    private fun scheduledActions() =
        shadowOf(context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager).scheduledAlarms
            .map { shadowOf(it.operation).savedIntent.action to it.triggerAtTime }

    @Test
    fun postponedReminderSurvivesReopeningTheApp() = kotlinx.coroutines.runBlocking {
        val event = AgendaEventEntity(id = "ev", careerId = "c", title = "t", type = AgendaEventType.COMPITO,
            dateEpochDay = java.time.LocalDate.now().toEpochDay(), startMinuteOfDay = 0, reminderOffsetsCsv = "")
        ExactAlarmScheduler.cancelAll(context)
        ExactAlarmScheduler.scheduleSnooze(context, AlarmKind.EVENT_REMINDER, "ev", 30, 1, 77, 60)
        val before = scheduledActions().single()

        ExactAlarmScheduler.rescheduleAll(context, fakeDao(listOf(event)), UserPreferences())
        assertEquals(before, scheduledActions().single())
        // The event was deleted meanwhile: nothing to remind.
        ExactAlarmScheduler.rescheduleAll(context, fakeDao(emptyList()), UserPreferences())
        assertEquals(0, scheduledActions().size)
    }

    @Test
    fun tickedTestStillAsksHowItWentButNoLongerReminds() {
        ExactAlarmScheduler.cancelAll(context)
        val event = AgendaEventEntity(id = "ev", careerId = "c", title = "t", type = AgendaEventType.VERIFICA, urgentCallAlert = true,
            dateEpochDay = java.time.LocalDate.now().plusDays(3).toEpochDay(), startMinuteOfDay = 600, reminderOffsetsCsv = "60")
        ExactAlarmScheduler.rescheduleEvent(context, event, UserPreferences())
        assertEquals(3, scheduledActions().size)
        ExactAlarmScheduler.rescheduleEvent(context, event.copy(isCompleted = true), UserPreferences())
        assertEquals(listOf(ValutaMiAlarmReceiver.ACTION_FIRE_POST_EVENT), scheduledActions().map { it.first })
        ExactAlarmScheduler.rescheduleEvent(context, event.copy(isCompleted = true, convertedGradeOrExamId = "g"), UserPreferences())
        assertEquals(0, scheduledActions().size)
    }

    @Test
    fun reminderTextSaysWhenTheEventIs() {
        val today = java.time.LocalDate.of(2026, 12, 27)
        fun label(days: Long, minute: Int?) = ExactAlarmScheduler.formatEventWhenIt(
            AgendaEventEntity(
                id = "e",
                careerId = "c",
                title = "t",
                type = AgendaEventType.VERIFICA,
                dateEpochDay = today.toEpochDay() + days,
                startMinuteOfDay = minute
            ),
            today
        )
        assertEquals("Oggi alle 08:05", label(0, 485))
        assertEquals("Domani", label(1, null))
        assertEquals("Tra 3 giorni alle 10:30", label(3, 630))
    }

    @Test
    fun openingFromActionButtonClearsOnlyItsOwnNotification() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)
        shadowNm.setNotificationsEnabled(true)
        shadowOf(context as Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        nm.cancelAll()
        fun show(id: String) = SmartNotificationScheduler.notifIdFor(SmartNotificationScheduler.BAND_URGENT_CALL, id).also {
            ValutaMiAlarmReceiver.showUrgentNotification(context, it, id, "c1", "Verifica", "Fisica", "09:00")
        }
        val first = show("ev-1")
        val second = show("ev-2")

        SmartNotificationScheduler.clearForActionUri(
            context,
            SmartNotificationScheduler.buildNotificationActionUri("urg", "ev-1", "open")
        )
        assertNull(shadowNm.getNotification(first))
        assertNotNull(shadowNm.getNotification(second))

        SmartNotificationScheduler.clearForActionUri(context, android.net.Uri.parse("https://example.com/urg/ev-2/open"))
        assertNotNull(shadowNm.getNotification(second))
    }

    @Test
    fun exactAlarmSchedulerConcurrentRescheduleAllRemainsConsistent() = kotlinx.coroutines.runBlocking {
        val tomorrow = LocalDate.now().plusDays(2).toEpochDay()
        val events = (1..5).map { i ->
            AgendaEventEntity(
                id = "conc_ev_$i",
                careerId = "c1",
                type = AgendaEventType.VERIFICA,
                title = "Verifica $i",
                dateEpochDay = tomorrow,
                startMinuteOfDay = 9 * 60,
                endMinuteOfDay = 10 * 60,
                reminderOffsetsCsv = "60,1440",
                urgentCallAlert = true
            )
        }
        val todos = (1..3).map { i ->
            StudentTodoEntity(
                id = "conc_td_$i",
                careerId = "c1",
                title = "Todo $i",
                dueDateEpochDay = tomorrow,
                scheduledStartMinute = 16 * 60,
                reminderMinutesBefore = 30
            )
        }
        val daoProxy = java.lang.reflect.Proxy.newProxyInstance(
            com.valutami.app.data.local.ValutaMiDao::class.java.classLoader,
            arrayOf(com.valutami.app.data.local.ValutaMiDao::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "getAllActiveAgendaEvents" -> events
                "getAllActiveTodos" -> todos
                else -> emptyList<Any>()
            }
        } as com.valutami.app.data.local.ValutaMiDao

        val prefs = UserPreferences(
            notificationsEnabled = true,
            urgentCallAlertsEnabled = true,
            postEventPromptEnabled = true
        )
        val jobs = (1..4).map {
            async(kotlinx.coroutines.Dispatchers.IO) {
                ExactAlarmScheduler.rescheduleAll(context, daoProxy, prefs)
            }
        }
        jobs.forEach { it.await() }

        // 5 events * (2 reminders + 1 urgent + 1 post-event) + 3 todos = 23 tracked alarms
        assertEquals(23, ExactAlarmScheduler.trackedAlarmCount(context))
    }
}
