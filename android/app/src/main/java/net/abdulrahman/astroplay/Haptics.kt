package net.abdulrahman.astroplay

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.max

object Haptics {
    @Suppress("DEPRECATION")
    private val vib: Vibrator? by lazy {
        val c = AstroPlayApp.instance
        if (Build.VERSION.SDK_INT >= 31) c.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else (c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
    }

    private fun amp(v: Int): Int = if (vib?.hasAmplitudeControl() == true) v.coerceIn(1, 255) else VibrationEffect.DEFAULT_AMPLITUDE

    /** short tick when a button is pressed */
    fun tap() {
        if (!Settings.hapticButtons) return
        vib?.vibrate(VibrationEffect.createOneShot(12, amp(140)))
    }

    /** same tick but controlled by a screen-specific switch (FlightGear settings) */
    fun tapIf(on: Boolean) {
        if (on) vib?.vibrate(VibrationEffect.createOneShot(12, amp(140)))
    }

    /** rumble coming from the game on the PC (XInput motors, 0..255) */
    fun rumble(large: Int, small: Int) {
        if (!Settings.hapticGame) return
        val m = max(large, small)
        if (m == 0) vib?.cancel() else vib?.vibrate(VibrationEffect.createOneShot(1500, amp(m)))
    }

    /** stronger pulse for warnings (blackout / redout G, fire ...) */
    fun warn() {
        if (Settings.fgHaptic) vib?.vibrate(VibrationEffect.createOneShot(180, amp(255)))
    }

    fun stop() { vib?.cancel() }
}
