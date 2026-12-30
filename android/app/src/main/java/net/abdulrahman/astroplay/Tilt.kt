package net.abdulrahman.astroplay

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Tilt control for flying: rotate the phone like a yoke (roll) and tilt the screen toward/away from you (pitch).
 * Reports roll (-1..1, right = +) and "stick up" (-1..1, top of the phone tilted away = stick forward = +), both after Calibrate.
 */
object Tilt : SensorEventListener {
    private var sm: SensorManager? = null
    private var rotation: () -> Int = { SteerMath.ROTATION_90 }
    private var onChange: (roll: Float, stickUp: Float) -> Unit = { _, _ -> }
    private var gx = 0f
    private var gy = 0f
    private var gz = 0f
    private var primed = false
    private var zeroRoll = 0f
    private var zeroPitch = 0f
    @Volatile private var rollDeg = 0f
    @Volatile private var pitchDeg = 0f

    fun start(ctx: Context, rotationProvider: () -> Int, listener: (Float, Float) -> Unit): Boolean {
        stop()
        val m = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
        val s = m.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return false
        rotation = rotationProvider; onChange = listener; primed = false
        sm = m
        return m.registerListener(this, s, 20_000)      // ~50 Hz
    }

    fun stop() { sm?.unregisterListener(this); sm = null }

    /** make the current phone attitude the neutral position */
    fun calibrate() { zeroRoll = rollDeg; zeroPitch = pitchDeg }

    override fun onSensorChanged(e: SensorEvent) {
        val a = 0.3f
        if (!primed) { gx = e.values[0]; gy = e.values[1]; gz = e.values[2]; primed = true }
        else { gx += a * (e.values[0] - gx); gy += a * (e.values[1] - gy); gz += a * (e.values[2] - gz) }
        rollDeg = SteerMath.angleDeg(rotation(), gx, gy)
        pitchDeg = Math.toDegrees(atan2(gz.toDouble(), hypot(gx, gy).toDouble())).toFloat()
        val roll = (SteerMath.wrap(rollDeg - zeroRoll) / 35f).coerceIn(-1f, 1f)
        val up = ((pitchDeg - zeroPitch) / 25f).coerceIn(-1f, 1f)
        onChange(roll, up)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
