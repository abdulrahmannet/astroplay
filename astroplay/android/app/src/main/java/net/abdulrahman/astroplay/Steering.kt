package net.abdulrahman.astroplay

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/** Tilt steering from the accelerometer (phone held in landscape like a wheel). */
object Steering : SensorEventListener {
    private var sm: SensorManager? = null
    private var rotation: () -> Int = { SteerMath.ROTATION_90 }
    private var onChange: (Float) -> Unit = {}
    private var gx = 0f
    private var gy = 0f
    private var primed = false
    private var zero = 0f
    @Volatile var angle = 0f
        private set

    fun start(ctx: Context, rotationProvider: () -> Int, listener: (Float) -> Unit): Boolean {
        stop()
        val m = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
        val s = m.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return false
        rotation = rotationProvider; onChange = listener; primed = false; zero = 0f
        sm = m
        return m.registerListener(this, s, 10_000)   // ~100 Hz
    }

    fun stop() { sm?.unregisterListener(this); sm = null }

    /** make the current wheel position the straight-ahead position */
    fun recenter() { zero = angle }

    override fun onSensorChanged(e: SensorEvent) {
        val a = 0.35f                                   // light low-pass to remove hand tremor
        if (!primed) { gx = e.values[0]; gy = e.values[1]; primed = true } else { gx += a * (e.values[0] - gx); gy += a * (e.values[1] - gy) }
        angle = SteerMath.angleDeg(rotation(), gx, gy)
        onChange(SteerMath.output(angle, zero, Settings.sensitivity, Settings.deadzone, Settings.invert))
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
