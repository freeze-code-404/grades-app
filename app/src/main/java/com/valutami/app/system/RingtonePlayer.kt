package com.valutami.app.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.valutami.app.data.local.entities.TimerRingtonePreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Process-wide audio controller synthesizing built-in DSP ringtones (zero pirated/missing assets),
 * playing the system alarm/notification tone, or playing Pro user-selected SAF MP3/M4A files with
 * graceful fallback to CAMPANA_ZEN and battery-safe loop auto-stop.
 */
object RingtonePlayer {
    const val DEFAULT_SAMPLE_RATE = 44_100
    const val DEFAULT_MAX_LOOP_MS = 45_000L

    private val allowedMimeTypes = setOf(
        "audio/mpeg",
        "audio/mp3",
        "audio/mp4",
        "audio/x-m4a",
        "audio/m4a",
        "audio/aac"
    )

    private var activeTrack: AudioTrack? = null
    private var activeMediaPlayer: MediaPlayer? = null
    private var activeRingtone: Ringtone? = null
    private var playing: Boolean = false
    private val _isPlayingFlow = MutableStateFlow(false)
    val isPlayingFlow: StateFlow<Boolean> = _isPlayingFlow.asStateFlow()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var autoStopRunnable: Runnable? = null

    fun isAllowedCustomAudio(mimeType: String?, displayName: String?): Boolean {
        val normMime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (normMime in allowedMimeTypes) return true
        if (normMime.isNotEmpty() && normMime != "application/octet-stream") return false
        val normName = displayName?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return normName.endsWith(".mp3") || normName.endsWith(".m4a")
    }

    /**
     * Synthesizes 16-bit mono PCM audio for the 5 built-in presets.
     * Returns an empty ShortArray for SISTEMA_PREDEFINITA and FILE_PERSONALE_PRO.
     */
    fun synthesizePresetPcm(
        preset: TimerRingtonePreset,
        sampleRate: Int = DEFAULT_SAMPLE_RATE
    ): ShortArray {
        val safeRate = sampleRate.coerceIn(8_000, 48_000)
        return when (preset) {
            TimerRingtonePreset.CAMPANA_ZEN -> synthesizeZenBell(safeRate)
            TimerRingtonePreset.ARPA_ACCADEMICA -> synthesizeHarpArpeggio(safeRate)
            TimerRingtonePreset.CARILLON_CRISTALLO -> synthesizeCrystalChime(safeRate)
            TimerRingtonePreset.SVEGLIA_CLASSICA -> synthesizeClassicAlarm(safeRate)
            TimerRingtonePreset.IMPULSO_DIGITALE -> synthesizeDigitalPulse(safeRate)
            TimerRingtonePreset.SISTEMA_PREDEFINITA,
            TimerRingtonePreset.FILE_PERSONALE_PRO -> ShortArray(0)
        }
    }

    private fun synthesizeZenBell(rate: Int): ShortArray {
        val durationSec = 2.2
        val total = (rate * durationSec).toInt()
        val out = ShortArray(total)
        val f0 = 528.0
        for (i in 0 until total) {
            val t = i.toDouble() / rate
            val attack = (t / 0.015).coerceIn(0.0, 1.0)
            val env = attack * exp(-t * 1.9)
            val sample =
                0.62 * sin(2.0 * PI * f0 * t) +
                    0.24 * sin(2.0 * PI * (f0 * 2.0) * t) * exp(-t * 1.2) +
                    0.14 * sin(2.0 * PI * (f0 * 3.0) * t) * exp(-t * 2.1)
            out[i] = (sample * env * 24_000.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeHarpArpeggio(rate: Int): ShortArray {
        val durationSec = 2.0
        val total = (rate * durationSec).toInt()
        val out = ShortArray(total)
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1046.50) // C5 E5 G5 B5 C6
        val spacing = 0.22
        for (i in 0 until total) {
            val t = i.toDouble() / rate
            var sum = 0.0
            for (n in notes.indices) {
                val dt = t - n * spacing
                if (dt >= 0.0) {
                    val attack = (dt / 0.008).coerceIn(0.0, 1.0)
                    val env = attack * exp(-dt * 3.4)
                    val f = notes[n]
                    sum += env * (0.75 * sin(2.0 * PI * f * dt) + 0.25 * sin(2.0 * PI * 2.0 * f * dt))
                }
            }
            out[i] = (sum * 0.45 * 24_000.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeCrystalChime(rate: Int): ShortArray {
        val durationSec = 1.8
        val total = (rate * durationSec).toInt()
        val out = ShortArray(total)
        val notes = doubleArrayOf(880.0, 1318.51, 1108.73) // A5 E6 C#6
        val starts = doubleArrayOf(0.0, 0.30, 0.62)
        for (i in 0 until total) {
            val t = i.toDouble() / rate
            var sum = 0.0
            for (n in notes.indices) {
                val dt = t - starts[n]
                if (dt >= 0.0) {
                    val attack = (dt / 0.006).coerceIn(0.0, 1.0)
                    val env = attack * exp(-dt * 4.2)
                    val f = notes[n]
                    sum += env * (0.70 * sin(2.0 * PI * f * dt) + 0.30 * sin(2.0 * PI * (f * 2.756) * dt) * exp(-dt * 3.0))
                }
            }
            out[i] = (sum * 0.50 * 24_000.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeClassicAlarm(rate: Int): ShortArray {
        val durationSec = 1.4
        val total = (rate * durationSec).toInt()
        val out = ShortArray(total)
        for (i in 0 until total) {
            val t = i.toDouble() / rate
            val inBurst1 = t in 0.0..0.46
            val inBurst2 = t in 0.64..1.10
            if (!inBurst1 && !inBurst2) continue
            val localT = if (inBurst1) t else t - 0.64
            val pulse = if (((localT / 0.055).toInt() % 2) == 0) 1.0 else 0.35
            val freq = if (((localT / 0.055).toInt() % 2) == 0) 880.0 else 1100.0
            val edge = ((localT / 0.008).coerceIn(0.0, 1.0)) * (((0.46 - localT) / 0.015).coerceIn(0.0, 1.0))
            val sample = (0.75 * sin(2.0 * PI * freq * t) + 0.25 * sin(2.0 * PI * freq * 2.0 * t)) * pulse * edge
            out[i] = (sample * 22_000.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeDigitalPulse(rate: Int): ShortArray {
        val durationSec = 0.8
        val total = (rate * durationSec).toInt()
        val out = ShortArray(total)
        for (i in 0 until total) {
            val t = i.toDouble() / rate
            val (freq, dt, len) = when {
                t in 0.0..0.18 -> Triple(1046.50, t, 0.18)
                t in 0.26..0.46 -> Triple(1318.51, t - 0.26, 0.20)
                else -> continue
            }
            val env = (dt / 0.006).coerceIn(0.0, 1.0) * ((len - dt) / 0.025).coerceIn(0.0, 1.0)
            val sample = (0.8 * sin(2.0 * PI * freq * dt) + 0.2 * sin(2.0 * PI * freq * 3.0 * dt)) * env
            out[i] = (sample * 23_000.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    @Synchronized
    fun isPlaying(): Boolean = playing

    @Synchronized
    fun play(
        context: Context,
        preset: TimerRingtonePreset,
        customUriString: String? = null,
        isPremiumUnlocked: Boolean = false,
        loop: Boolean = false,
        usageAlarm: Boolean = true,
        maxDurationMs: Long = DEFAULT_MAX_LOOP_MS,
        onFallback: ((String) -> Unit)? = null
    ) {
        stop()
        val appContext = context.applicationContext
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(if (usageAlarm) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        when (preset) {
            TimerRingtonePreset.FILE_PERSONALE_PRO -> {
                if (!isPremiumUnlocked || customUriString.isNullOrBlank()) {
                    onFallback?.invoke("File audio personalizzato non attivo: usata Campana Zen.")
                    playBuiltInTrack(TimerRingtonePreset.CAMPANA_ZEN, audioAttributes, loop, maxDurationMs)
                    return
                }
                val mp = MediaPlayer()
                activeMediaPlayer = mp
                playing = true
                _isPlayingFlow.value = true
                val started = runCatching {
                    mp.setAudioAttributes(audioAttributes)
                    mp.setDataSource(appContext, Uri.parse(customUriString))
                    mp.isLooping = loop
                    mp.setOnPreparedListener { preparedMp ->
                        var fallbackMsg: String? = null
                        synchronized(this@RingtonePlayer) {
                            if (activeMediaPlayer !== preparedMp) return@synchronized
                            val startedOk = runCatching {
                                preparedMp.start()
                                scheduleAutoStop(if (loop) maxDurationMs else maxDurationMs.coerceAtLeast(15_000L))
                            }.isSuccess
                            if (!startedOk) {
                                stop()
                                fallbackMsg = "File audio non più disponibile: usata Campana Zen."
                                playBuiltInTrack(TimerRingtonePreset.CAMPANA_ZEN, audioAttributes, loop, maxDurationMs)
                            }
                        }
                        fallbackMsg?.let { onFallback?.invoke(it) }
                    }
                    mp.setOnCompletionListener { completedMp ->
                        if (!loop) {
                            synchronized(this@RingtonePlayer) {
                                if (activeMediaPlayer === completedMp) {
                                    stop()
                                }
                            }
                        }
                    }
                    mp.setOnErrorListener { errorMp, _, _ ->
                        var fallbackMsg: String? = null
                        synchronized(this@RingtonePlayer) {
                            if (activeMediaPlayer !== errorMp) return@synchronized true
                            stop()
                            fallbackMsg = "File audio non più disponibile: usata Campana Zen."
                            playBuiltInTrack(TimerRingtonePreset.CAMPANA_ZEN, audioAttributes, loop, maxDurationMs)
                        }
                        fallbackMsg?.let { onFallback?.invoke(it) }
                        true
                    }
                    mp.prepareAsync()
                    scheduleAutoStop(if (loop) maxDurationMs else maxDurationMs.coerceAtLeast(15_000L))
                }.isSuccess
                if (!started) {
                    if (activeMediaPlayer === mp) {
                        stop()
                    } else {
                        runCatching { mp.release() }
                    }
                    onFallback?.invoke("File audio non più disponibile: usata Campana Zen.")
                    playBuiltInTrack(TimerRingtonePreset.CAMPANA_ZEN, audioAttributes, loop, maxDurationMs)
                }
            }

            TimerRingtonePreset.SISTEMA_PREDEFINITA -> {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = uri?.let { runCatching { RingtoneManager.getRingtone(appContext, it) }.getOrNull() }
                if (ringtone == null) {
                    playBuiltInTrack(TimerRingtonePreset.CAMPANA_ZEN, audioAttributes, loop, maxDurationMs)
                    return
                }
                runCatching {
                    ringtone.audioAttributes = audioAttributes
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                        ringtone.isLooping = loop
                    }
                    ringtone.play()
                    activeRingtone = ringtone
                    playing = true
                    _isPlayingFlow.value = true
                    scheduleAutoStop(if (loop) maxDurationMs else 10_000L)
                }.onFailure {
                    playBuiltInTrack(TimerRingtonePreset.CAMPANA_ZEN, audioAttributes, loop, maxDurationMs)
                }
            }

            else -> playBuiltInTrack(preset, audioAttributes, loop, maxDurationMs)
        }
    }

    private fun playBuiltInTrack(
        preset: TimerRingtonePreset,
        audioAttributes: AudioAttributes,
        loop: Boolean,
        maxDurationMs: Long
    ) {
        val samples = synthesizePresetPcm(preset, DEFAULT_SAMPLE_RATE)
        if (samples.isEmpty()) return
        runCatching {
            val byteSize = samples.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(DEFAULT_SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            if (loop) {
                track.setLoopPoints(0, samples.size, -1)
            }
            track.play()
            activeTrack = track
            playing = true
            _isPlayingFlow.value = true
            val timeoutMs = if (loop) {
                maxDurationMs
            } else {
                ((samples.size * 1000L) / DEFAULT_SAMPLE_RATE) + 400L
            }
            scheduleAutoStop(timeoutMs)
        }
    }

    private fun scheduleAutoStop(delayMs: Long) {
        autoStopRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { stop() }
        autoStopRunnable = r
        mainHandler.postDelayed(r, delayMs.coerceAtLeast(1_000L))
    }

    @Synchronized
    fun stop() {
        autoStopRunnable?.let { mainHandler.removeCallbacks(it) }
        autoStopRunnable = null

        activeTrack?.let { track ->
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
            }
            runCatching { track.release() }
        }
        activeTrack = null

        activeMediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.release() }
        }
        activeMediaPlayer = null

        activeRingtone?.let { r ->
            runCatching { r.stop() }
        }
        activeRingtone = null
        playing = false
        _isPlayingFlow.value = false
    }
}
