package com.valutami.app.system

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

enum class HapticStyle {
    TICK,
    CLICK,
    HEAVY,
    SUCCESS,
    WARNING,
    TIMER_DONE
}

@Immutable
class ValutaMiHapticsController(
    context: Context,
    val enabled: Boolean,
    val intensity: Int
) {
    private val appContext = context.applicationContext

    fun trigger(style: HapticStyle) {
        if (!enabled) return
        performVibration(appContext, style, intensity)
    }

    companion object {
        fun performVibration(context: Context, style: HapticStyle, intensity: Int) {
            runCatching {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    manager?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                } ?: return

                if (!vibrator.hasVibrator()) return

                val level = intensity.coerceIn(0, 2)
                val ampScale = when (level) {
                    0 -> 0.48f
                    2 -> 1.0f
                    else -> 0.72f
                }
                val durScale = when (level) {
                    0 -> 0.8f
                    2 -> 1.25f
                    else -> 1.0f
                }

                fun amp(base: Int): Int = (base * ampScale).toInt().coerceIn(1, 255)
                fun ms(base: Long): Long = (base * durScale).toLong().coerceAtLeast(8L)

                val effect = when (style) {
                    HapticStyle.TICK -> VibrationEffect.createOneShot(ms(10), amp(90))
                    HapticStyle.CLICK -> VibrationEffect.createOneShot(ms(16), amp(140))
                    HapticStyle.HEAVY -> VibrationEffect.createOneShot(ms(30), amp(220))
                    HapticStyle.SUCCESS -> VibrationEffect.createWaveform(
                        longArrayOf(0, ms(18), 55, ms(28)),
                        intArrayOf(0, amp(140), 0, amp(220)),
                        -1
                    )
                    HapticStyle.WARNING -> VibrationEffect.createWaveform(
                        longArrayOf(0, ms(36), 60, ms(36)),
                        intArrayOf(0, amp(200), 0, amp(170)),
                        -1
                    )
                    HapticStyle.TIMER_DONE -> VibrationEffect.createWaveform(
                        longArrayOf(0, ms(60), 80, ms(60), 80, ms(120)),
                        intArrayOf(0, amp(180), 0, amp(200), 0, amp(255)),
                        -1
                    )
                }
                vibrator.vibrate(effect)
            }
        }
    }
}

val LocalValutaMiHaptics = staticCompositionLocalOf<ValutaMiHapticsController?> { null }
