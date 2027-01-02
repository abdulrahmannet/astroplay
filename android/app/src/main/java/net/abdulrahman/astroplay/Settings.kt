package net.abdulrahman.astroplay

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** All user settings as Compose state, persisted in SharedPreferences. */
object Settings {
    private lateinit var sp: SharedPreferences

    var lang by mutableStateOf("ar")             // brand default language
    var theme by mutableStateOf("system")        // system | light | dark
    var hapticGame by mutableStateOf(true)
    var hapticButtons by mutableStateOf(true)
    var sensitivity by mutableFloatStateOf(60f)  // degrees for full lock, 15..90
    var deadzone by mutableFloatStateOf(10f)     // %, 0..50
    var invert by mutableStateOf(false)
    var keepOn by mutableStateOf(true)
    var opacity by mutableFloatStateOf(0.92f)
    var connMode by mutableStateOf("wifi")       // wifi | usb
    var pairing: Pairing? by mutableStateOf(null)

    // FlightGear screen
    var fgHost by mutableStateOf("")
    var fgHostAuto by mutableStateOf(true)         // true: follow the paired PC's address automatically
    var fgPort by mutableStateOf(8080)
    var fgInvertPitch by mutableStateOf(false)
    var fgSens by mutableFloatStateOf(1.0f)       // stick sensitivity multiplier 0.5..1.5
    var fgDead by mutableFloatStateOf(5f)         // stick deadzone %, 0..30
    var fgHaptic by mutableStateOf(true)
    var fgLeftHanded by mutableStateOf(false)      // false: stick right / throttle left (HOTAS)
    var fgTelnetEnabled by mutableStateOf(false)
    var fgTelnetPort by mutableStateOf(5500)
    var fgTilt by mutableStateOf(false)            // tilt the phone to control pitch/roll

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("astroplay", Context.MODE_PRIVATE)
        lang = sp.getString("lang", "ar") ?: "ar"
        theme = sp.getString("theme", "system") ?: "system"
        hapticGame = sp.getBoolean("hapticGame", true)
        hapticButtons = sp.getBoolean("hapticButtons", true)
        sensitivity = sp.getFloat("sensitivity", 60f)
        deadzone = sp.getFloat("deadzone", 10f)
        invert = sp.getBoolean("invert", false)
        keepOn = sp.getBoolean("keepOn", true)
        opacity = sp.getFloat("opacity", 0.92f)
        connMode = sp.getString("connMode", "wifi") ?: "wifi"
        fgHost = sp.getString("fgHost", "") ?: ""
        fgHostAuto = sp.getBoolean("fgHostAuto", true)
        fgPort = sp.getInt("fgPort", 8080)
        fgInvertPitch = sp.getBoolean("fgInvertPitch", false)
        fgSens = sp.getFloat("fgSens", 1.0f)
        fgDead = sp.getFloat("fgDead", 5f)
        fgHaptic = sp.getBoolean("fgHaptic", true)
        fgLeftHanded = sp.getBoolean("fgLeftHanded", false)
        fgTelnetEnabled = sp.getBoolean("fgTelnetEnabled", false)
        fgTelnetPort = sp.getInt("fgTelnetPort", 5500)
        fgTilt = sp.getBoolean("fgTilt", false)
        val host = sp.getString("p_host", null)
        pairing = if (host == null) null else Pairing(
            host, sp.getInt("p_ws", 8765), sp.getInt("p_udp", 8766), sp.getString("p_token", "") ?: "", sp.getString("p_name", host) ?: host)
    }

    fun save() {
        val e = sp.edit()
            .putString("lang", lang).putString("theme", theme)
            .putBoolean("hapticGame", hapticGame).putBoolean("hapticButtons", hapticButtons)
            .putFloat("sensitivity", sensitivity).putFloat("deadzone", deadzone)
            .putBoolean("invert", invert).putBoolean("keepOn", keepOn).putFloat("opacity", opacity)
            .putString("connMode", connMode)
            .putString("fgHost", fgHost).putBoolean("fgHostAuto", fgHostAuto).putInt("fgPort", fgPort).putBoolean("fgInvertPitch", fgInvertPitch)
            .putFloat("fgSens", fgSens).putFloat("fgDead", fgDead).putBoolean("fgHaptic", fgHaptic)
            .putBoolean("fgLeftHanded", fgLeftHanded).putBoolean("fgTelnetEnabled", fgTelnetEnabled).putInt("fgTelnetPort", fgTelnetPort).putBoolean("fgTilt", fgTilt)
        pairing?.let { e.putString("p_host", it.host).putInt("p_ws", it.wsPort).putInt("p_udp", it.udpPort).putString("p_token", it.token).putString("p_name", it.name) }
        e.apply()
    }
}

/** Built-in + user layouts. Custom layouts are stored as JSON. */
object LayoutStore {
    private lateinit var sp: SharedPreferences
    val custom = mutableStateListOf<PadLayout>()

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("astroplay_layouts", Context.MODE_PRIVATE)
        custom.clear()
        try {
            val arr = JSONArray(sp.getString("custom", "[]"))
            for (i in 0 until arr.length()) custom.add(fromJson(arr.getJSONObject(i)))
        } catch (_: Exception) { /* corrupt data -> start empty */ }
    }

    private fun save() {
        val arr = JSONArray()
        custom.forEach { arr.put(toJson(it)) }
        sp.edit().putString("custom", arr.toString()).apply()
    }

    fun find(id: String): PadLayout? = Builtins.all.firstOrNull { it.id == id } ?: custom.firstOrNull { it.id == id }

    fun upsert(l: PadLayout) {
        val i = custom.indexOfFirst { it.id == l.id }
        if (i >= 0) custom[i] = l else custom.add(l)
        save()
    }

    fun delete(id: String) { custom.removeAll { it.id == id }; save() }

    fun duplicate(src: PadLayout, name: String): PadLayout {
        val copy = src.copy(id = "custom:" + System.nanoTime(), name = name, builtin = false)
        upsert(copy)
        return copy
    }

    private fun toJson(l: PadLayout) = JSONObject().put("id", l.id).put("name", l.name).put("gyro", l.gyro).put(
        "controls", JSONArray().also { a ->
            l.controls.forEach { c ->
                a.put(JSONObject().put("id", c.id).put("type", c.type).put("x", c.x.toDouble()).put("y", c.y.toDouble())
                    .put("w", c.w.toDouble()).put("h", c.h.toDouble()).put("label", c.label).put("bit", c.bit).put("axis", c.axis))
            }
        })

    private fun fromJson(o: JSONObject): PadLayout {
        val a = o.getJSONArray("controls")
        val cs = (0 until a.length()).map {
            val c = a.getJSONObject(it)
            Ctl(c.getString("id"), c.getString("type"), c.getDouble("x").toFloat(), c.getDouble("y").toFloat(),
                c.getDouble("w").toFloat(), c.getDouble("h").toFloat(), c.optString("label"), c.optInt("bit"), c.optString("axis"))
        }
        return PadLayout(o.getString("id"), o.getString("name"), false, o.optBoolean("gyro"), cs)
    }
}
