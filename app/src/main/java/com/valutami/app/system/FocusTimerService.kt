package com.valutami.app.system

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.valutami.app.ValutaMiApplication
import com.valutami.app.data.local.entities.StudySessionEntity
import com.valutami.app.ui.LiveFocusState
import com.valutami.app.widget.ValutaMiWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

data class FocusCompletionEvent(
    val title: String,
    val minutesRecorded: Int,
    val isBreakPhase: Boolean,
    val isManualComplete: Boolean
)

object FocusTimerStateHolder {
    private val _state = MutableStateFlow(LiveFocusState())
    val state: StateFlow<LiveFocusState> = _state.asStateFlow()

    private val _completionEvents = MutableSharedFlow<FocusCompletionEvent>(extraBufferCapacity = 4)
    val completionEvents: SharedFlow<FocusCompletionEvent> = _completionEvents.asSharedFlow()

    fun computeRemainingSeconds(phaseEndElapsedMs: Long, nowElapsedMs: Long): Int {
        val remainingMs = phaseEndElapsedMs - nowElapsedMs
        if (remainingMs <= 0L) return 0
        return ((remainingMs + 999L) / 1000L).toInt()
    }

    internal fun update(newState: LiveFocusState) {
        _state.value = newState
    }

    internal fun emitCompletion(event: FocusCompletionEvent) {
        _completionEvents.tryEmit(event)
    }

    fun setFullScreen(open: Boolean) {
        val cur = _state.value
        if (cur.isActive) {
            _state.value = cur.copy(isFullScreen = open)
        }
    }

    fun reset() {
        _state.value = LiveFocusState()
    }
}

class FocusTimerService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sessionEpoch = AtomicLong(0L)
    @Volatile private var tickerJob: Job? = null
    @Volatile private var activeJob: Job? = null
    private var isCompleting: Boolean = false
    private var phaseEndElapsedMs: Long = 0L
    private var phaseStartElapsedMs: Long = 0L
    private var accumulatedElapsedSeconds: Int = 0
    private var subjectLabel: String = "Studio"
    private var careerId: String? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastStartId: Int = 0

    override fun onCreate() {
        super.onCreate()
        activeService = WeakReference(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    internal fun invalidateAndTakeActiveJob(): Job? {
        sessionEpoch.incrementAndGet()
        tickerJob?.cancel()
        tickerJob = null
        val job = activeJob
        activeJob = null
        isCompleting = false
        return job
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        val action = intent?.action
        if (action == null) {
            if (!FocusTimerStateHolder.state.value.isActive) {
                promoteToForeground(LiveFocusState(title = "Sessione di studio", totalSeconds = 60, remainingSeconds = 0))
                stopAndReset()
            }
            return START_NOT_STICKY
        }

        when (action) {
            ACTION_START -> {
                activeJob?.cancel()
                activeJob = null
                tickerJob?.cancel()
                tickerJob = null
                sessionEpoch.incrementAndGet()
                isCompleting = false

                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Sessione di studio" }
                val subjectId = intent.getStringExtra(EXTRA_SUBJECT_ID)
                subjectLabel = intent.getStringExtra(EXTRA_SUBJECT_LABEL).orEmpty().ifBlank { "Studio" }
                careerId = intent.getStringExtra(EXTRA_CAREER_ID)
                val linkedTodoId = intent.getStringExtra(EXTRA_LINKED_TODO_ID)
                val linkedEventId = intent.getStringExtra(EXTRA_LINKED_EVENT_ID)
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 25).coerceIn(1, 180)
                val openFullScreen = intent.getBooleanExtra(EXTRA_OPEN_FULL_SCREEN, false)
                val totalSeconds = minutes * 60

                val next = LiveFocusState(
                    isActive = true,
                    isRunning = true,
                    isBreakPhase = false,
                    isFullScreen = openFullScreen,
                    title = title,
                    subjectId = subjectId,
                    linkedTodoId = linkedTodoId,
                    linkedEventId = linkedEventId,
                    totalSeconds = totalSeconds,
                    remainingSeconds = totalSeconds,
                    elapsedSeconds = 0
                )
                accumulatedElapsedSeconds = 0
                val now = SystemClock.elapsedRealtime()
                phaseStartElapsedMs = now
                phaseEndElapsedMs = now + totalSeconds * 1000L
                FocusTimerStateHolder.update(next)
                promoteToForeground(next)
                startTicker()
            }

            ACTION_PAUSE -> {
                val cur = FocusTimerStateHolder.state.value
                if (cur.isActive && cur.isRunning && !isCompleting) {
                    tickerJob?.cancel()
                    tickerJob = null
                    val now = SystemClock.elapsedRealtime()
                    val remaining = FocusTimerStateHolder.computeRemainingSeconds(phaseEndElapsedMs, now)
                    accumulatedElapsedSeconds += ((now - phaseStartElapsedMs) / 1000L).toInt().coerceAtLeast(0)
                    val paused = cur.copy(
                        isRunning = false,
                        remainingSeconds = remaining,
                        elapsedSeconds = accumulatedElapsedSeconds.coerceAtMost(cur.totalSeconds)
                    )
                    releaseCpu()
                    FocusTimerStateHolder.update(paused)
                    promoteToForeground(paused)
                } else if (!cur.isActive) {
                    stopAndReset()
                }
            }

            ACTION_RESUME -> {
                val cur = FocusTimerStateHolder.state.value
                if (cur.isActive && !cur.isRunning && !isCompleting) {
                    val remaining = cur.remainingSeconds.coerceAtLeast(1)
                    val now = SystemClock.elapsedRealtime()
                    phaseStartElapsedMs = now
                    phaseEndElapsedMs = now + remaining * 1000L
                    val resumed = cur.copy(isRunning = true)
                    FocusTimerStateHolder.update(resumed)
                    promoteToForeground(resumed)
                    startTicker()
                } else if (!cur.isActive) {
                    stopAndReset()
                }
            }

            ACTION_EARLY_BREAK -> {
                val cur = FocusTimerStateHolder.state.value
                if (!cur.isActive || isCompleting) {
                    if (!cur.isActive && !isCompleting) stopAndReset()
                    return START_NOT_STICKY
                }
                isCompleting = true
                val epoch = sessionEpoch.incrementAndGet()
                tickerJob?.cancel()
                tickerJob = null
                val now = SystemClock.elapsedRealtime()
                val totalElapsed = computeCurrentElapsed(cur, now)
                val careerIdSnapshot = careerId
                activeJob?.cancel()
                activeJob = serviceScope.launch {
                    val app = application as? ValutaMiApplication
                    val breakMinutes = withContext(Dispatchers.IO) {
                        if (app != null && !cur.isBreakPhase && totalElapsed >= 60 && sessionEpoch.get() == epoch) {
                            persistFocusMinutes(app, cur, totalElapsed, careerIdSnapshot, epoch)
                        }
                        app?.preferencesRepository?.preferences?.first()?.pomodoroBreakMinutes ?: 5
                    }
                    if (sessionEpoch.get() != epoch) return@launch
                    val breakSeconds = breakMinutes.coerceIn(1, 30) * 60
                    accumulatedElapsedSeconds = 0
                    val tNow = SystemClock.elapsedRealtime()
                    phaseStartElapsedMs = tNow
                    phaseEndElapsedMs = tNow + breakSeconds * 1000L
                    val next = cur.copy(
                        isBreakPhase = true,
                        isRunning = true,
                        totalSeconds = breakSeconds,
                        remainingSeconds = breakSeconds,
                        elapsedSeconds = 0
                    )
                    isCompleting = false
                    FocusTimerStateHolder.update(next)
                    promoteToForeground(next)
                    startTicker()
                }
            }

            ACTION_COMPLETE -> {
                val cur = FocusTimerStateHolder.state.value
                if (!cur.isActive || isCompleting) {
                    if (!cur.isActive && !isCompleting) stopAndReset()
                    return START_NOT_STICKY
                }
                // Guard synchronously on Main before IO so rapid double-taps/races can never double-save.
                isCompleting = true
                val epoch = sessionEpoch.incrementAndGet()
                tickerJob?.cancel()
                tickerJob = null
                val now = SystemClock.elapsedRealtime()
                val elapsed = computeCurrentElapsed(cur, now)
                val careerIdSnapshot = careerId
                FocusTimerStateHolder.reset()
                activeJob?.cancel()
                activeJob = serviceScope.launch {
                    val app = application as? ValutaMiApplication
                    val recordedMinutes = withContext(Dispatchers.IO) {
                        if (app != null && !cur.isBreakPhase && sessionEpoch.get() == epoch) {
                            // Only time really studied counts, as when the session is stopped for a break.
                            if (elapsed >= 60) persistFocusMinutes(app, cur, elapsed, careerIdSnapshot, epoch) else 0
                        } else {
                            0
                        }
                    }
                    if (sessionEpoch.get() != epoch) return@launch
                    FocusTimerStateHolder.emitCompletion(
                        FocusCompletionEvent(
                            title = cur.title,
                            minutesRecorded = recordedMinutes,
                            isBreakPhase = cur.isBreakPhase,
                            isManualComplete = true
                        )
                    )
                    isCompleting = false
                    stopAndReset()
                }
            }

            ACTION_STOP -> {
                RingtonePlayer.stop()
                invalidateAndTakeActiveJob()?.cancel()
                stopAndReset()
            }
        }
        return START_NOT_STICKY
    }

    private fun computeCurrentElapsed(cur: LiveFocusState, nowElapsedMs: Long): Int {
        val runDelta = if (cur.isRunning) {
            ((nowElapsedMs - phaseStartElapsedMs) / 1000L).toInt().coerceAtLeast(0)
        } else {
            0
        }
        return (accumulatedElapsedSeconds + runDelta).coerceAtLeast(cur.elapsedSeconds)
    }

    private fun promoteToForeground(state: LiveFocusState) {
        ValutaMiWidgetUpdater.enqueueRefresh(this)
        val label = if (state.isBreakPhase) "Pausa" else subjectLabel
        val notification = FocusTimerNotificationManager.buildRunningNotification(
            context = this,
            title = state.title,
            subjectLabel = label,
            remainingSeconds = state.remainingSeconds,
            totalSeconds = state.totalSeconds,
            isPaused = !state.isRunning,
            isBreakPhase = state.isBreakPhase
        )
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(
                this,
                FocusTimerNotificationManager.NOTIFICATION_ID,
                notification,
                fgsType
            )
        }
    }

    /**
     * A foreground service does not keep the CPU awake: with the screen off the countdown would
     * stall and ring late. The timeout covers the phase plus the time to save and ring.
     */
    private fun holdCpuUntilPhaseEnd() {
        releaseCpu()
        val phaseMs = (phaseEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        wakeLock = (getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ValutaMi:FocusTimer")
            ?.apply {
                setReferenceCounted(false)
                acquire(phaseMs + RingtonePlayer.DEFAULT_MAX_LOOP_MS)
            }
    }

    private fun releaseCpu() {
        wakeLock?.let { lock -> if (lock.isHeld) runCatching { lock.release() } }
        wakeLock = null
    }

    private fun startTicker() {
        tickerJob?.cancel()
        holdCpuUntilPhaseEnd()
        val epoch = sessionEpoch.get()
        tickerJob = serviceScope.launch {
            while (true) {
                delay(1000L)
                if (sessionEpoch.get() != epoch || isCompleting) break
                val cur = FocusTimerStateHolder.state.value
                if (!cur.isActive || !cur.isRunning) break
                val now = SystemClock.elapsedRealtime()
                val remaining = FocusTimerStateHolder.computeRemainingSeconds(phaseEndElapsedMs, now)
                val elapsed = computeCurrentElapsed(cur, now).coerceAtMost(cur.totalSeconds)
                val updated = cur.copy(remainingSeconds = remaining, elapsedSeconds = elapsed)
                FocusTimerStateHolder.update(updated)
                val label = if (updated.isBreakPhase) "Pausa" else subjectLabel
                // Android ticks the countdown by itself; we only move the progress bar now and then.
                if (remaining % NOTIFICATION_REFRESH_SECONDS == 0) FocusTimerNotificationManager.showRunning(
                    context = this@FocusTimerService,
                    title = updated.title,
                    subjectLabel = label,
                    remainingSeconds = remaining,
                    totalSeconds = updated.totalSeconds,
                    isPaused = false,
                    isBreakPhase = updated.isBreakPhase
                )
                if (remaining == 0) {
                    activeJob?.cancel()
                    activeJob = serviceScope.launch {
                        onPhaseFinished(updated, epoch)
                    }
                    break
                }
            }
        }
    }

    private suspend fun onPhaseFinished(finished: LiveFocusState, expectedEpoch: Long) {
        if (isCompleting || sessionEpoch.get() != expectedEpoch) return
        isCompleting = true
        val careerIdSnapshot = careerId
        val app = application as? ValutaMiApplication ?: run {
            isCompleting = false
            stopAndReset()
            return
        }
        val prefs = withContext(Dispatchers.IO) {
            app.preferencesRepository.preferences.first()
        }
        if (sessionEpoch.get() != expectedEpoch) return

        // Save before ringing: a stop tapped as soon as it rings must not lose the studied minutes.
        val minutes = if (finished.isBreakPhase) {
            0
        } else {
            withContext(Dispatchers.IO) {
                persistFocusMinutes(
                    app = app,
                    state = finished,
                    elapsedSeconds = finished.totalSeconds.coerceAtLeast(finished.elapsedSeconds),
                    careerIdHint = careerIdSnapshot,
                    expectedEpoch = expectedEpoch
                )
            }
        }
        if (sessionEpoch.get() != expectedEpoch) return

        if (prefs.timerSoundEnabled && !prefs.mustStaySilentAtSchool) {
            RingtonePlayer.play(
                context = this,
                preset = prefs.timerRingtonePreset,
                customUriString = prefs.customTimerRingtoneUri,
                isPremiumUnlocked = prefs.isPremiumUnlocked,
                loop = false,
                usageAlarm = true,
                maxDurationMs = RingtonePlayer.DEFAULT_MAX_LOOP_MS
            )
        }
        if (prefs.hapticsEnabled && prefs.timerVibrationEnabled) {
            ValutaMiHapticsController.performVibration(this, HapticStyle.TIMER_DONE, prefs.hapticIntensity)
        }

        if (!finished.isBreakPhase) {
            val breakSeconds = prefs.pomodoroBreakMinutes.coerceIn(1, 30) * 60
            accumulatedElapsedSeconds = 0
            val breakReady = finished.copy(
                isRunning = false,
                isBreakPhase = true,
                totalSeconds = breakSeconds,
                remainingSeconds = breakSeconds,
                elapsedSeconds = 0
            )
            isCompleting = false
            FocusTimerStateHolder.update(breakReady)
            promoteToForeground(breakReady)
            FocusTimerNotificationManager.showPhaseComplete(
                context = this,
                title = "Sessione Focus completata!",
                body = "${finished.title} (+${minutes} min). Prenditi ${prefs.pomodoroBreakMinutes} minuti di pausa!"
            )
            FocusTimerStateHolder.emitCompletion(
                FocusCompletionEvent(
                    title = finished.title,
                    minutesRecorded = minutes,
                    isBreakPhase = false,
                    isManualComplete = false
                )
            )
        } else {
            FocusTimerNotificationManager.showPhaseComplete(
                context = this,
                title = "Pausa terminata!",
                body = "Pronto per ripartire con la prossima sessione di studio?"
            )
            FocusTimerStateHolder.emitCompletion(
                FocusCompletionEvent(
                    title = finished.title,
                    minutesRecorded = 0,
                    isBreakPhase = true,
                    isManualComplete = false
                )
            )
            isCompleting = false
            stopAndReset()
        }
    }

    private suspend fun persistFocusMinutes(
        app: ValutaMiApplication,
        state: LiveFocusState,
        elapsedSeconds: Int,
        careerIdHint: String?,
        expectedEpoch: Long
    ): Int {
        if (sessionEpoch.get() != expectedEpoch) return 0
        val minutes = (elapsedSeconds / 60).coerceAtLeast(1)
        val dao = app.database.dao()
        val resolvedCareerId = careerIdHint
            ?: app.preferencesRepository.preferences.first().activeCareerId
            ?: dao.getActiveCareers().firstOrNull()?.id
            ?: return minutes
        if (sessionEpoch.get() != expectedEpoch) return 0
        app.repository.saveStudySession(
            StudySessionEntity(
                id = UUID.randomUUID().toString(),
                careerId = resolvedCareerId,
                subjectId = state.subjectId,
                linkedEventId = state.linkedEventId,
                dateEpochDay = LocalDate.now().toEpochDay(),
                durationMinutes = minutes,
                pomodoroCyclesCompleted = 1,
                notes = state.title
            )
        )
        if (sessionEpoch.get() != expectedEpoch) return minutes
        state.linkedTodoId?.let { todoId ->
            dao.getTodoById(todoId)?.let { todo ->
                if (sessionEpoch.get() == expectedEpoch) {
                    app.repository.saveTodo(todo.copy(actualMinutes = todo.actualMinutes + minutes, updatedAt = System.currentTimeMillis()))
                }
            }
        }
        if (sessionEpoch.get() != expectedEpoch) return minutes
        state.linkedEventId?.let { evId ->
            dao.getAgendaEventById(evId)?.let { ev ->
                if (sessionEpoch.get() == expectedEpoch) {
                    app.repository.saveAgendaEvent(ev.copy(actualMinutes = ev.actualMinutes + minutes, updatedAt = System.currentTimeMillis()))
                }
            }
        }
        return minutes
    }

    private fun stopAndReset() {
        releaseCpu()
        tickerJob?.cancel()
        tickerJob = null
        activeJob = null
        isCompleting = false
        FocusTimerStateHolder.reset()
        ValutaMiWidgetUpdater.enqueueRefresh(this)
        FocusTimerNotificationManager.cancel(this)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        // With the id a start already queued behind this stop survives instead of being destroyed.
        stopSelf(lastStartId)
    }

    override fun onDestroy() {
        releaseCpu()
        sessionEpoch.incrementAndGet()
        tickerJob?.cancel()
        activeJob?.cancel()
        serviceScope.cancel()
        if (activeService?.get() === this) {
            activeService = null
            // Destroyed by the system mid-session: never leave a frozen "in corso" notification.
            FocusTimerStateHolder.reset()
            FocusTimerNotificationManager.cancel(this)
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.valutami.app.focus.START"
        const val ACTION_PAUSE = "com.valutami.app.focus.PAUSE"
        const val ACTION_RESUME = "com.valutami.app.focus.RESUME"
        const val ACTION_EARLY_BREAK = "com.valutami.app.focus.EARLY_BREAK"
        const val ACTION_COMPLETE = "com.valutami.app.focus.COMPLETE"
        const val ACTION_STOP = "com.valutami.app.focus.STOP"

        private const val NOTIFICATION_REFRESH_SECONDS = 15

        const val EXTRA_TITLE = "focus_title"
        const val EXTRA_SUBJECT_ID = "focus_subject_id"
        const val EXTRA_SUBJECT_LABEL = "focus_subject_label"
        const val EXTRA_CAREER_ID = "focus_career_id"
        const val EXTRA_LINKED_TODO_ID = "focus_linked_todo_id"
        const val EXTRA_LINKED_EVENT_ID = "focus_linked_event_id"
        const val EXTRA_MINUTES = "focus_minutes"
        const val EXTRA_OPEN_FULL_SCREEN = "focus_open_fullscreen"

        @Volatile
        private var activeService: WeakReference<FocusTimerService>? = null

        suspend fun cancelAndResetAwait(context: Context) {
            val appContext = context.applicationContext
            RingtonePlayer.stop()
            val inFlight = activeService?.get()?.invalidateAndTakeActiveJob()
            inFlight?.cancelAndJoin()
            FocusTimerStateHolder.reset()
            FocusTimerNotificationManager.cancel(appContext)
            FocusTimerNotificationManager.cancelCompletion(appContext)
            runCatching { appContext.stopService(Intent(appContext, FocusTimerService::class.java)) }
        }

        fun sendAction(context: Context, intent: Intent) {
            val appContext = context.applicationContext
            when (intent.action) {
                ACTION_START -> {
                    runCatching {
                        ContextCompat.startForegroundService(appContext, intent)
                    }
                }
                ACTION_STOP -> {
                    if (!FocusTimerStateHolder.state.value.isActive) {
                        RingtonePlayer.stop()
                        activeService?.get()?.invalidateAndTakeActiveJob()?.cancel()
                        FocusTimerStateHolder.reset()
                        FocusTimerNotificationManager.cancel(appContext)
                        runCatching { appContext.stopService(Intent(appContext, FocusTimerService::class.java)) }
                        return
                    }
                    runCatching { appContext.startService(intent) }
                        .onFailure {
                            RingtonePlayer.stop()
                            activeService?.get()?.invalidateAndTakeActiveJob()?.cancel()
                            FocusTimerStateHolder.reset()
                            FocusTimerNotificationManager.cancel(appContext)
                            runCatching { appContext.stopService(Intent(appContext, FocusTimerService::class.java)) }
                        }
                }
                else -> {
                    if (!FocusTimerStateHolder.state.value.isActive) return
                    runCatching { appContext.startService(intent) }
                }
            }
        }
    }
}
