package net.abdulrahman.astroplay

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Pure multi-touch -> gamepad state logic (no Android dependencies, unit-testable). */
class PadLogic(var layout: PadLayout) {
    private class Bind(val ctl: Ctl, var x: Float, var y: Float)

    private val binds = HashMap<Long, Bind>()
    var width = 1f
    var height = 1f

    /** @return the control that was grabbed, or null. A control can only be held by one finger. */
    fun down(pid: Long, x: Float, y: Float): Ctl? {
        val c = Geometry.hit(layout.controls, x, y, width, height) ?: return null
        if (binds.values.any { it.ctl.id == c.id }) return null
        binds[pid] = Bind(c, x, y)
        return c
    }

    fun move(pid: Long, x: Float, y: Float) { binds[pid]?.let { it.x = x; it.y = y } }
    fun up(pid: Long): Ctl? = binds.remove(pid)?.ctl
    fun releaseAll() = binds.clear()
    val active: Boolean get() = binds.isNotEmpty()

    fun pressedIds(): Set<String> = binds.values.map { it.ctl.id }.toSet()

    /** unit-circle deflection (screen coordinates, y down) */
    private fun stickVec(c: Ctl, x: Float, y: Float): Pair<Float, Float> {
        val r = c.w * height / 2f * 0.8f
        var dx = (x - c.x * width) / r
        var dy = (y - c.y * height) / r
        val len = hypot(dx, dy)
        if (len > 1f) { dx /= len; dy /= len }
        return Pair(dx, dy)
    }

    fun stickVectors(): Map<String, Pair<Float, Float>> =
        binds.values.filter { it.ctl.type == Ctl.STICK }.associate { it.ctl.id to stickVec(it.ctl, it.x, it.y) }

    private fun dpadBits(c: Ctl, x: Float, y: Float): Int {
        val r = c.w * height / 2f
        val nx = (x - c.x * width) / r
        val ny = (y - c.y * height) / r
        if (hypot(nx, ny) < 0.2f) return 0
        var b = 0
        if (nx < -0.38f) b = b or Btn.DPAD_LEFT
        if (nx > 0.38f) b = b or Btn.DPAD_RIGHT
        if (ny < -0.38f) b = b or Btn.DPAD_UP
        if (ny > 0.38f) b = b or Btn.DPAD_DOWN
        return b
    }

    fun dpadState(): Map<String, Int> =
        binds.values.filter { it.ctl.type == Ctl.DPAD }.associate { it.ctl.id to dpadBits(it.ctl, it.x, it.y) }

    /** @param steer -1..1 from the tilt sensor, or null when not steering */
    fun snapshot(steer: Float?): PadSnapshot {
        var b = 0; var lt = 0; var rt = 0; var lx = 0; var ly = 0; var rx = 0; var ry = 0
        for (bd in binds.values) {
            val c = bd.ctl
            when (c.type) {
                Ctl.BTN -> b = b or c.bit
                Ctl.TRIG, Ctl.PEDAL -> if (c.axis == "LT") lt = 255 else rt = 255
                Ctl.DPAD -> b = b or dpadBits(c, bd.x, bd.y)
                Ctl.STICK -> {
                    val (vx, vy) = stickVec(c, bd.x, bd.y)
                    val ix = (vx * 32767f).roundToInt(); val iy = (-vy * 32767f).roundToInt()
                    if (c.axis == "L") { lx = ix; ly = iy } else { rx = ix; ry = iy }
                }
            }
        }
        if (steer != null && layout.gyro) lx = (steer.coerceIn(-1f, 1f) * 32767f).roundToInt()
        return PadSnapshot(b, lt, rt, lx, ly, rx, ry)
    }
}

/** Tilt (phone rotated like a steering wheel, held in landscape) -> -1..1 */
object SteerMath {
    const val ROTATION_90 = 1
    const val ROTATION_270 = 3

    /** Angle of the wheel in degrees from accelerometer x/y; positive = turned clockwise (steer right). */
    fun angleDeg(rotation: Int, ax: Float, ay: Float): Float {
        val a = if (rotation == ROTATION_270) Math.atan2((-ay).toDouble(), (-ax).toDouble()) else Math.atan2(ay.toDouble(), ax.toDouble())
        return Math.toDegrees(a).toFloat()
    }

    fun wrap(d: Float): Float { var v = d; while (v > 180f) v -= 360f; while (v < -180f) v += 360f; return v }

    /** @param fullLockDeg angle for full steering (15..90); @param deadzonePct 0..50 */
    fun output(angle: Float, zero: Float, fullLockDeg: Float, deadzonePct: Float, invert: Boolean): Float {
        var v = wrap(angle - zero) / fullLockDeg
        if (invert) v = -v
        v = v.coerceIn(-1f, 1f)
        val dz = (deadzonePct / 100f).coerceIn(0f, 0.9f)
        val m = abs(v)
        if (m < dz) return 0f
        return Math.signum(v) * ((m - dz) / (1f - dz))
    }
}
