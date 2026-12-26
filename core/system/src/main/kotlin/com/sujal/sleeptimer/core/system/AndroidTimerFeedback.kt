package com.sujal.sleeptimer.core.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.sujal.sleeptimer.core.model.Diagnostics
import com.sujal.sleeptimer.core.model.TimerFeedback
import com.sujal.sleeptimer.core.model.WarningMode

class AndroidTimerFeedback(context: Context, private val diagnostics: Diagnostics) : TimerFeedback {
    private val appContext = context.applicationContext
    private val power = appContext.getSystemService(PowerManager::class.java)
    private val audio = appContext.getSystemService(AudioManager::class.java)

    @Suppress("DEPRECATION")
    private val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        appContext.getSystemService(Vibrator::class.java)
    }

    @Suppress("DEPRECATION")
    override fun warning(mode: WarningMode) {
        if (mode == WarningMode.OFF || !canVibrate()) {
            return
        }
        try {
            if (audio?.activePlaybackConfigurations.orEmpty().any {
                    it.audioAttributes.usage == AudioAttributes.USAGE_ALARM ||
                        it.audioAttributes.usage == AudioAttributes.USAGE_NOTIFICATION_RINGTONE
                }
            ) {
                return
            }
            val effect = warningEffect(mode, vibrator?.hasAmplitudeControl() == true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                vibrator?.vibrate(
                    effect,
                    VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_ALARM).build(),
                )
            } else {
                vibrator?.vibrate(
                    effect,
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
            }
            diagnostics.record("warning_vibration_requested")
        } catch (_: SecurityException) {
            diagnostics.record("warning_vibration_rejected")
        }
    }

    /** Two gentle pulses or three long ones. Without amplitude control, one short tick is the gentle choice. */
    private fun warningEffect(mode: WarningMode, amplitudeControl: Boolean): VibrationEffect {
        val strong = mode == WarningMode.STRONG
        val pulse = if (strong) STRONG_PULSE_MILLIS else SOFT_PULSE_MILLIS
        val amplitude = if (strong) STRONG_AMPLITUDE else SOFT_AMPLITUDE
        val steps = 2 * if (strong) STRONG_PULSES else SOFT_PULSES
        val timings = LongArray(steps) {
            if (it == 0) {
                0
            } else if (it % 2 == 0) {
                PULSE_GAP_MILLIS
            } else {
                pulse
            }
        }
        return when {
            amplitudeControl ->
                VibrationEffect.createWaveform(timings, IntArray(steps) { if (it % 2 == 0) 0 else amplitude }, -1)

            strong -> VibrationEffect.createWaveform(timings, -1)

            else -> VibrationEffect.createOneShot(pulse, VibrationEffect.DEFAULT_AMPLITUDE)
        }
    }

    override fun isInteractive(): Boolean = power?.isInteractive ?: true

    // Android applies the user's alarm-vibration settings. "Vibrate on tap" must not silence this warning (D080).
    private fun canVibrate(): Boolean = vibrator?.hasVibrator() == true && audio?.mode == AudioManager.MODE_NORMAL

    private companion object {
        // Small motors need roughly a third of full strength and 50 ms before anything can be felt (D087).
        const val SOFT_PULSE_MILLIS = 50L
        const val SOFT_PULSES = 2
        const val SOFT_AMPLITUDE = 90
        const val STRONG_PULSE_MILLIS = 150L
        const val STRONG_PULSES = 3
        const val STRONG_AMPLITUDE = 220
        const val PULSE_GAP_MILLIS = 100L
    }
}
