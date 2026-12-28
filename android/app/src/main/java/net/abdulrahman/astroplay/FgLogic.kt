package net.abdulrahman.astroplay

import java.util.Locale
import kotlin.math.abs

/** FlightGear property paths used by the cockpit screen (FlightGear 2024.1, F-16CJ and generic aircraft). */
object FgPaths {
    const val IAS = "/velocities/airspeed-kt"
    const val ALT = "/position/altitude-ft"
    const val HDG = "/orientation/heading-deg"
    const val VS_FPS = "/velocities/vertical-speed-fps"
    const val FUEL = "/consumables/fuel/total-fuel-lbs"
    const val GEAR_POS = "/gear/gear[0]/position-norm"
    const val FLAP_POS = "/surface-positions/flap-pos-norm"

    const val AILERON = "/controls/flight/aileron"
    const val ELEVATOR = "/controls/flight/elevator"
    const val RUDDER = "/controls/flight/rudder"
    const val THROTTLE = "/controls/engines/engine[0]/throttle"
    const val GEAR = "/controls/gear/gear-down"
    const val PARKING = "/controls/gear/brake-parking"
    const val BRAKE_L = "/controls/gear/brake-left"
    const val BRAKE_R = "/controls/gear/brake-right"
    const val SPEEDBRAKE = "/controls/flight/speedbrake"
    const val FLAPS = "/controls/flight/flaps"
    const val TRIM = "/controls/flight/elevator-trim"
    const val PAUSE = "/sim/freeze/master"
    const val VIEW = "/sim/current-view/view-number"
    val LIGHTS = listOf("/controls/lighting/landing-lights", "/controls/lighting/nav-lights", "/controls/lighting/strobe")
}

/** Pure helpers (unit-tested). */
object FgLogic {
    /** v in -1..1, dead = 0..1 (fraction), sens = multiplier. Dead zone is removed from the range so output still reaches 1. */
    fun shape(v: Float, dead: Float, sens: Float): Float {
        val a = abs(v)
        if (a <= dead) return 0f
        val s = (a - dead) / (1f - dead) * sens
        return (if (v < 0f) -s else s).coerceIn(-1f, 1f)
    }

    /** Screen-up (stick forward) = nose DOWN = positive elevator in FlightGear. [invert] flips it (flight-sim "Invert Pitch"). */
    fun elevator(stickUp: Float, invert: Boolean, dead: Float, sens: Float): Float {
        val v = shape(stickUp, dead, sens)
        return if (invert) -v else v
    }

    fun vsFpm(fps: Double): Double = fps * 60.0

    private fun jsonNumber(d: Double) = String.format(Locale.ROOT, "%.4f", d)

    /** One WebSocket message that sets several properties at once (FlightGear PropertyListener "set" with nodes/values). */
    fun setBatch(values: Map<String, Any>): String {
        val nodes = values.keys.joinToString(",") { "\"$it\"" }
        val vals = values.values.joinToString(",") {
            when (it) {
                is Boolean -> it.toString()
                is Int -> it.toString()
                is Number -> jsonNumber(it.toDouble())
                else -> "\"$it\""
            }
        }
        return "{\"command\":\"set\",\"nodes\":[$nodes],\"values\":[$vals]}"
    }

    /** HTTP fallback value string for /props/<path>/?value=..&submit=update */
    fun httpValue(v: Any): String = when (v) {
        is Boolean -> v.toString()
        is Int -> v.toString()
        is Number -> jsonNumber(v.toDouble())
        else -> v.toString()
    }
}
