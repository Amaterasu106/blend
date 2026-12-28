package com.nudge.edge.system

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.nudge.edge.data.HapticStrength

/**
 * Strong multi-signature haptic engine tuned for modern linear resonant actuators (e.g. Pixel 8a).
 * Gracefully degrades across API 26–35 with zero crashes on devices without amplitude control.
 */
class HapticEngine(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private fun amp(base: Int, strength: HapticStrength): Int =
        (base * strength.amplitudeScale).toInt().coerceIn(40, 255)

    fun tick(strength: HapticStrength) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && strength == HapticStrength.CRISP) {
            v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
        } else {
            val dur = when (strength) {
                HapticStrength.CRISP -> 10L
                HapticStrength.STRONG -> 16L
                HapticStrength.MAX -> 22L
            }
            v.vibrate(VibrationEffect.createOneShot(dur, amp(165, strength)))
        }
    }

    fun limit(strength: HapticStrength) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        v.vibrate(VibrationEffect.createOneShot(22L, amp(205, strength)))
    }

    fun stageSnap(strength: HapticStrength) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val timings = longArrayOf(0, 14, 24, 22)
        val amps = intArrayOf(0, amp(140, strength), 0, amp(220, strength))
        v.vibrate(safeWaveform(v, timings, amps))
    }

    fun chargePulse(strength: HapticStrength, step: Int) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val base = when (step) {
            0 -> 95
            1 -> 135
            else -> 185
        }
        v.vibrate(VibrationEffect.createOneShot(12L, amp(base, strength)))
    }

    fun confirm(strength: HapticStrength) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val timings = longArrayOf(0, 28, 26, 46)
        val amps = intArrayOf(0, amp(220, strength), 0, amp(255, strength))
        v.vibrate(safeWaveform(v, timings, amps))
    }

    fun lock(strength: HapticStrength) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val timings = longArrayOf(0, 24, 34, 38)
        val amps = intArrayOf(0, amp(210, strength), 0, amp(255, strength))
        v.vibrate(safeWaveform(v, timings, amps))
    }

    private fun safeWaveform(v: Vibrator, timings: LongArray, amps: IntArray): VibrationEffect =
        if (v.hasAmplitudeControl()) {
            VibrationEffect.createWaveform(timings, amps, -1)
        } else {
            VibrationEffect.createWaveform(timings, -1)
        }
}
