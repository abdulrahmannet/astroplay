package net.abdulrahman.astroplay

import java.util.Locale
import kotlin.math.abs

/** FlightGear property paths (FlightGear 2024.1, F-16CJ and generic aircraft). */
object FgPaths {
    // ---- telemetry
    const val IAS = "/velocities/airspeed-kt"
    const val MACH = "/velocities/mach"
    const val ALT = "/position/altitude-ft"
    const val AGL = "/position/altitude-agl-ft"
    const val HDG = "/orientation/heading-deg"
    const val VS_FPS = "/velocities/vertical-speed-fps"
    const val ROLL = "/orientation/roll-deg"
    const val PITCH = "/orientation/pitch-deg"
    const val AOA = "/orientation/alpha-deg"
    const val SLIP = "/orientation/side-slip-deg"
    const val G_PILOT_Z = "/accelerations/pilot/z-accel-fps_sec"
    const val G_NLF = "/accelerations/nlf"
    const val FUEL = "/consumables/fuel/total-fuel-lbs"
    const val FUEL_TANK0 = "/consumables/fuel/tank[0]/level-lbs"
    const val GEAR_POS = "/gear/gear[0]/position-norm"
    const val FLAP_POS = "/surface-positions/flap-pos-norm"
    const val FREEZE_MASTER = "/sim/freeze/master"
    const val FREEZE_CLOCK = "/sim/freeze/clock"
    const val N1 = "/engines/engine[0]/n1"
    const val N2 = "/engines/engine[0]/n2"
    const val FF_GPH = "/engines/engine[0]/fuel-flow-gph"
    const val FF_PPH = "/engines/engine[0]/fuel-flow_pph"
    const val THRUST = "/engines/engine[0]/thrust_lb"
    const val RUNNING = "/engines/engine[0]/running"
    const val FIRE = "/engines/engine[0]/fire"
    const val LAT = "/position/latitude-deg"
    const val LON = "/position/longitude-deg"
    const val GND_ELEV = "/position/ground-elev-ft"
    const val GLIDESLOPE = "/velocities/glideslope"
    const val ROLL_RATE = "/orientation/roll-rate-degps"
    const val PITCH_RATE = "/orientation/pitch-rate-degps"
    const val YAW_RATE = "/orientation/yaw-rate-degps"
    const val X_ACCEL = "/accelerations/pilot/x-accel-fps_sec"
    const val Y_ACCEL = "/accelerations/pilot/y-accel-fps_sec"
    const val AP_LOCK_HDG = "/autopilot/locks/heading"
    const val AP_LOCK_ALT = "/autopilot/locks/altitude"
    const val AP_LOCK_SPD = "/autopilot/locks/speed"

    // ---- flight controls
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
    const val AIL_TRIM = "/controls/flight/aileron-trim"
    const val RUD_TRIM = "/controls/flight/rudder-trim"
    const val SLATS = "/controls/flight/slats"
    const val SPOILERS = "/controls/flight/spoilers"
    const val VIEW = "/sim/current-view/view-number"
    val LIGHTS = listOf("/controls/lighting/landing-lights", "/controls/lighting/nav-lights", "/controls/lighting/strobe")
    val PAUSE_PROPS = listOf(FREEZE_MASTER, FREEZE_CLOCK)

    /** everything the cockpit header needs on every page */
    val BASE_WATCH = listOf(IAS, ALT, HDG, VS_FPS, G_PILOT_Z, G_NLF, FUEL, GEAR_POS, FLAP_POS, FREEZE_MASTER, MACH)
}

/** Pure helpers (unit-tested). */
object FgLogic {
    /** v in -1..1, dead = 0..1 (fraction), sens = multiplier. The dead zone is removed from the range so output still reaches 1. */
    fun shape(v: Float, dead: Float, sens: Float): Float {
        val a = abs(v)
        if (a <= dead) return 0f
        val s = (a - dead) / (1f - dead) * sens
        return (if (v < 0f) -s else s).coerceIn(-1f, 1f)
    }

    /** Screen-up (stick forward) = nose DOWN = positive elevator in FlightGear. [invert] flips it ("Invert Pitch"). */
    fun elevator(stickUp: Float, invert: Boolean, dead: Float, sens: Float): Float {
        val v = shape(stickUp, dead, sens)
        return if (invert) -v else v
    }

    fun vsFpm(fps: Double): Double = fps * 60.0

    /** pilot z acceleration (ft/s^2) -> G. Spec constant: -0.03108095 (= -1/32.174), so level flight reads +1.0 G. */
    fun gFromZAccel(zFps2: Double): Double = zFps2 * -0.03108095

    /** 0 = green (0..4.5), 1 = amber (4.5..7 or < 0), 2 = red (> 7 blackout, < -2 redout) */
    fun gZone(g: Double): Int = when {
        g > 7.0 || g < -2.0 -> 2
        g > 4.5 || g < 0.0 -> 1
        else -> 0
    }

    fun fmtG(g: Double): String = String.format(Locale.ROOT, "%+.1fG", g)

    /** Stall / high-AoA warning (degrees). Conservative generic threshold. */
    fun highAoa(alphaDeg: Double?): Boolean = alphaDeg != null && alphaDeg > 15.0

    private fun jsonNumber(d: Double) = String.format(Locale.ROOT, "%.4f", d)

    private fun jsonValue(v: Any): String = when (v) {
        is Boolean -> v.toString()                    // FlightGear's WebSocket handler maps true/false -> setBoolValue
        is Int -> v.toString()
        is Number -> jsonNumber(v.toDouble())
        else -> "\"${v.toString().replace("\\", "\\\\").replace("\"", "\\\"")}\""
    }

    /** One WebSocket message that sets several properties at once (PropertyListener "set" with nodes/values). */
    fun setBatch(values: Map<String, Any>): String {
        val nodes = values.keys.joinToString(",") { "\"$it\"" }
        val vals = values.values.joinToString(",") { jsonValue(it) }
        return "{\"command\":\"set\",\"nodes\":[$nodes],\"values\":[$vals]}"
    }

    fun addListener(paths: Collection<String>): String =
        "{\"command\":\"addListener\",\"nodes\":[${paths.joinToString(",") { "\"$it\"" }}]}"

    /** HTTP fallback value string for /props/<path>/?value=..&submit=update */
    fun httpValue(v: Any): String = when (v) {
        is Boolean -> v.toString()
        is Int -> v.toString()
        is Number -> jsonNumber(v.toDouble())
        else -> v.toString()
    }

    /** "/engines/engine[0]/n1" -> "/engines/engine[0]" */
    fun parentOf(path: String): String = path.substringBeforeLast('/').ifEmpty { "/" }

    /** Human readable error for the connection card (technical name is shown separately, small). */
    fun friendlyError(code: String): String = when {
        code.contains("Timeout", true) -> "timeout"
        code.contains("ConnectException", true) || code.contains("Refused", true) -> "refused"
        code.contains("UnknownHost", true) || code.contains("NoRoute", true) -> "unreachable"
        code.isEmpty() -> ""
        else -> "other"
    }
}
