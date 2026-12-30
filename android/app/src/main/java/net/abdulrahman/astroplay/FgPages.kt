package net.abdulrahman.astroplay

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

// =====================================================================================================
// Data-driven control definitions (SYSTEMS / AP & NAV pages)
// =====================================================================================================
sealed class FgCtl(val path: String) {
    class Toggle(val label: String, path: String, val guarded: Boolean = false, val warn: Boolean = false, val numeric: Boolean = false) : FgCtl(path)
    class Step(val label: String, path: String, val step: Double, val lo: Double, val hi: Double, val wrap: Boolean = false, val dec: Int = 0) : FgCtl(path)
    class Choice(val label: String, path: String, val options: List<String>) : FgCtl(path)
    class Cycle(val label: String, path: String, val values: List<Double>, val names: List<String>) : FgCtl(path)
    class Hold(val label: String, path: String, val ms: Long = 1200) : FgCtl(path)
}

object FgDefs {
    val engine = listOf(
        FgCtl.Toggle("STARTER", "/controls/engines/engine[0]/starter"), FgCtl.Toggle("FUEL PUMP", "/controls/engines/engine[0]/fuel-pump"),
        FgCtl.Toggle("CUTOFF", "/controls/engines/engine[0]/cutoff", warn = true), FgCtl.Toggle("FIRE SW", "/controls/engines/engine[0]/fire-switch", guarded = true),
    )
    val electric = listOf(
        FgCtl.Toggle("BATTERY", "/controls/electric/battery-switch"), FgCtl.Toggle("EXT PWR", "/controls/electric/external-power"),
        FgCtl.Toggle("APU GEN", "/controls/electric/APU-generator"), FgCtl.Toggle("GENERATOR", "/controls/electric/engine[0]/generator"),
        FgCtl.Cycle("APU", "/controls/APU/off-start-run", listOf(0.0, 1.0, 2.0), listOf("OFF", "START", "RUN")),
    )
    val gear = listOf(
        FgCtl.Toggle("GEAR", FgPaths.GEAR), FgCtl.Toggle("PARK BRK", FgPaths.PARKING, warn = true), FgCtl.Toggle("ANTISKID", "/controls/gear/antiskid"),
        FgCtl.Toggle("TAILHOOK", "/controls/gear/tailhook"), FgCtl.Step("STEERING", "/controls/gear/steering", 0.1, -1.0, 1.0, dec = 1),
    )
    val lights = listOf(
        FgCtl.Toggle("LANDING", "/controls/lighting/landing-lights"), FgCtl.Toggle("TAXI", "/controls/lighting/taxi-light"),
        FgCtl.Toggle("NAV", "/controls/lighting/nav-lights"), FgCtl.Toggle("BEACON", "/controls/lighting/beacon"),
        FgCtl.Toggle("STROBE", "/controls/lighting/strobe"), FgCtl.Toggle("FORMATION", "/controls/lighting/formation-lights"),
        FgCtl.Step("PANEL", "/controls/lighting/panel-norm", 0.1, 0.0, 1.0, dec = 1),
    )
    val surfaces = listOf(
        FgCtl.Toggle("PITOT HEAT", "/controls/anti-ice/pitot-heat"), FgCtl.Toggle("WINDOW HEAT", "/controls/anti-ice/window-heat"),
        FgCtl.Step("AIL TRIM", FgPaths.AIL_TRIM, 0.01, -1.0, 1.0, dec = 2), FgCtl.Step("RUD TRIM", FgPaths.RUD_TRIM, 0.01, -1.0, 1.0, dec = 2),
        FgCtl.Toggle("SLATS", FgPaths.SLATS, numeric = true), FgCtl.Toggle("SPOILERS", FgPaths.SPOILERS, numeric = true),
    )
    val military = listOf(
        FgCtl.Toggle("MASTER ARM", "/controls/armament/master-arm", guarded = true, warn = true),
        FgCtl.Step("STATION", "/controls/armament/station-select", 1.0, 0.0, 9.0),
        FgCtl.Hold("JETTISON ALL", "/controls/armament/jettison-all"),
    )
    val ap = listOf(
        FgCtl.Choice("AP LATERAL", FgPaths.AP_LOCK_HDG, listOf("", "wing-leveler", "dg-heading-hold", "true-heading-hold", "nav1-hold")),
        FgCtl.Choice("AP VERTICAL", FgPaths.AP_LOCK_ALT, listOf("", "altitude-hold", "vertical-speed-hold", "agl-hold", "pitch-hold")),
        FgCtl.Choice("AP SPEED", FgPaths.AP_LOCK_SPD, listOf("", "speed-with-throttle", "speed-with-pitch-trim")),
        FgCtl.Toggle("AP ENGAGE", "/controls/autoflight/autopilot[0]/engage"), FgCtl.Toggle("A/THR", "/controls/autoflight/autothrottle-engage"),
        FgCtl.Toggle("HDG SEL", "/controls/autoflight/heading-select"), FgCtl.Toggle("ALT SEL", "/controls/autoflight/altitude-select"),
        FgCtl.Toggle("VS SEL", "/controls/autoflight/vertical-speed-select"),
    )
    val apTargets = listOf(
        FgCtl.Step("HDG BUG", "/autopilot/settings/heading-bug-deg", 1.0, 0.0, 360.0, wrap = true), FgCtl.Step("TRUE HDG", "/autopilot/settings/true-heading-deg", 1.0, 0.0, 360.0, wrap = true),
        FgCtl.Step("TGT ALT", "/autopilot/settings/target-altitude-ft", 100.0, 0.0, 60000.0), FgCtl.Step("TGT AGL", "/autopilot/settings/target-agl-ft", 50.0, 0.0, 20000.0),
        FgCtl.Step("TGT VS", "/autopilot/settings/vertical-speed-fpm", 100.0, -6000.0, 6000.0), FgCtl.Step("TGT KT", "/autopilot/settings/target-speed-kt", 1.0, 0.0, 700.0),
        FgCtl.Step("TGT MACH", "/autopilot/settings/target-speed-mach", 0.01, 0.0, 3.0, dec = 2),
    )

    fun paths(vararg groups: List<FgCtl>): List<String> = groups.flatMap { it.map { c -> c.path } }

    val systemsWatch = listOf(FgPaths.N1, FgPaths.N2, FgPaths.FF_GPH, FgPaths.FF_PPH, FgPaths.THRUST, FgPaths.RUNNING, FgPaths.FIRE, FgPaths.FUEL_TANK0) +
        paths(engine, electric, gear, lights, surfaces, military)
    val apWatch = listOf(FgPaths.LAT, FgPaths.LON, FgPaths.GND_ELEV, FgPaths.GLIDESLOPE) + paths(ap, apTargets)
    val flightWatch = listOf(FgPaths.AGL, FgPaths.ROLL, FgPaths.PITCH, FgPaths.AOA, FgPaths.SLIP, FgPaths.GEAR, FgPaths.PARKING, FgPaths.SPEEDBRAKE, FgPaths.FLAPS)
    val toolsWatch = listOf(FgPaths.ROLL_RATE, FgPaths.PITCH_RATE, FgPaths.YAW_RATE, FgPaths.X_ACCEL, FgPaths.Y_ACCEL, FgPaths.AOA, FgPaths.AGL, FgPaths.FIRE)
}

// =====================================================================================================
// Generic renderer
// =====================================================================================================
@Composable
fun SectionTitle2(text: String) = Txt(text, Ty.Tiny, color = Hud.muted, mono = true, bold = true, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))

@Composable
fun FgGrid(items: List<FgCtl>, cols: Int = 3) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        items.chunked(cols).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                row.forEach { c -> FgCell(c, Modifier.weight(1f).height(52.dp)) }
                repeat(cols - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun FgCell(c: FgCtl, modifier: Modifier) {
    when (c) {
        is FgCtl.Toggle -> FgToggle(c, modifier)
        is FgCtl.Step -> FgStepper(c, modifier)
        is FgCtl.Choice -> FgChoice(c, modifier)
        is FgCtl.Cycle -> FgCycle(c, modifier)
        is FgCtl.Hold -> FgHold(c, modifier)
    }
}

private fun hap() = Haptics.tapIf(Settings.fgHaptic)

/** reads the real value from FlightGear; our own write wins for 0.7 s so the LED never lags behind the finger */
@Composable
fun rememberFgBool(path: String, numeric: Boolean = false): Pair<Boolean, (Boolean) -> Unit> {
    var local by remember(path) { mutableStateOf(false) }
    var lastSet by remember(path) { mutableLongStateOf(0L) }
    val actual = FlightGearService.bool(path)
    val on = if (System.currentTimeMillis() - lastSet < 700L) local else (actual ?: local)
    val setter: (Boolean) -> Unit = { v ->
        local = v; lastSet = System.currentTimeMillis()
        FlightGearService.set(path, if (numeric) (if (v) 1.0 else 0.0) else v)
    }
    return Pair(on, setter)
}

@Composable
fun FgToggle(c: FgCtl.Toggle, modifier: Modifier) {
    val (on, setOn) = rememberFgBool(c.path, c.numeric)
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(armed) { if (armed) { delay(3000); armed = false } }
    HudButton(
        if (c.guarded && !armed && !on) "${c.label}\nCOVERED" else c.label, modifier, led = on, warn = c.warn || (c.guarded && armed), danger = c.guarded && (armed || on),
        onDown = {
            hap()
            if (c.guarded && !on && !armed) armed = true else { armed = false; setOn(!on) }
        },
    )
}

@Composable
fun FgStepper(c: FgCtl.Step, modifier: Modifier) {
    val cur = FlightGearService.num(c.path)
    fun bump(dir: Int) {
        hap()
        var v = (cur ?: 0.0) + dir * c.step
        v = if (c.wrap) ((v % c.hi) + c.hi) % c.hi else v.coerceIn(c.lo, c.hi)
        FlightGearService.set(c.path, v)
    }
    val shape = RoundedCornerShape(10.dp)
    Column(modifier.clip(shape).background(Hud.card).border(1.dp, Hud.border, shape), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Txt(c.label, Ty.Tiny, color = Hud.muted, mono = true, maxLines = 1)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).clickable { bump(-1) }, contentAlignment = Alignment.Center) { Txt("-", Ty.Heading, color = Hud.green, mono = true, bold = true) }
            Txt(fgFmt(cur, c.dec), Ty.Label, color = Hud.green, mono = true, bold = true, maxLines = 1)
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).clickable { bump(1) }, contentAlignment = Alignment.Center) { Txt("+", Ty.Heading, color = Hud.green, mono = true, bold = true) }
        }
    }
}

@Composable
fun FgChoice(c: FgCtl.Choice, modifier: Modifier) {
    val cur = FlightGearService.values[c.path] ?: ""
    val name = if (cur.isEmpty()) "OFF" else cur.replace("-hold", "").replace("-", " ").uppercase(Locale.ROOT)
    HudButton(c.label, modifier, sub = name, led = cur.isNotEmpty(), onDown = {
        hap()
        val i = c.options.indexOf(cur)
        FlightGearService.set(c.path, c.options[(i + 1) % c.options.size])
    })
}

@Composable
fun FgCycle(c: FgCtl.Cycle, modifier: Modifier) {
    val cur = FlightGearService.num(c.path)
    val idx = c.values.indexOfFirst { cur != null && kotlin.math.abs(it - cur) < 0.01 }.let { if (it < 0) 0 else it }
    HudButton(c.label, modifier, sub = c.names[idx], led = idx > 0, onDown = { hap(); FlightGearService.set(c.path, c.values[(idx + 1) % c.values.size]) })
}

/** press and keep holding for [FgCtl.Hold.ms] to fire (jettison and other irreversible actions) */
@Composable
fun FgHold(c: FgCtl.Hold, modifier: Modifier) {
    var progress by remember { mutableFloatStateOf(0f) }
    var pressed by remember { mutableStateOf(false) }
    val ms = c.ms
    LaunchedEffect(pressed) {
        if (!pressed) { progress = 0f; return@LaunchedEffect }
        val t0 = System.currentTimeMillis()
        while (pressed) {
            progress = ((System.currentTimeMillis() - t0).toFloat() / ms).coerceAtMost(1f)
            if (progress >= 1f) { Haptics.warn(); FlightGearService.set(c.path, true); pressed = false; break }
            delay(30)
        }
    }
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier.clip(shape).background(Hud.card).border(1.5.dp, Hud.red, shape).pointerInput(Unit) { detectTapGestures(onPress = { pressed = true; try { tryAwaitRelease() } finally { pressed = false } }) },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(progress).height(4.dp).background(Hud.red))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Txt(c.label, Ty.Small, color = Hud.red, mono = true, bold = true, maxLines = 1)
            Txt("HOLD ${(ms / 100) / 10.0}s", Ty.Tiny, color = Hud.muted, mono = true)
        }
    }
}


// =====================================================================================================
// Pages
// =====================================================================================================
@Composable
fun FlightPage(flaps: Float, onFlaps: (Float) -> Unit, trim: Float, onTrim: (Float) -> Unit, view: Int, onView: (Int) -> Unit, maxG: Double, minG: Double, onResetG: () -> Unit) {
    val tel = FlightGearService
    val (gear, setGear) = rememberFgBool(FgPaths.GEAR)
    val (park, setPark) = rememberFgBool(FgPaths.PARKING, numeric = true)
    val (sb, setSb) = rememberFgBool(FgPaths.SPEEDBRAKE, numeric = true)
    var brake by remember { mutableStateOf(false) }
    val paused = tel.bool(FgPaths.FREEZE_MASTER) ?: false
    var lightsOn by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.weight(0.44f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                ArtificialHorizonMini(tel.num(FgPaths.ROLL), tel.num(FgPaths.PITCH), Modifier.weight(0.8f).fillMaxHeight())
                GForceGauge(tel.gForce(), maxG, minG, onResetG, Modifier.weight(1.2f).fillMaxHeight())
            }
            val aoaHigh = FgLogic.highAoa(tel.num(FgPaths.AOA))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Tile("MACH", fgFmt(tel.num(FgPaths.MACH), 2), Modifier.weight(1f), small = true)
                Tile("AGL FT", fgFmt(tel.num(FgPaths.AGL)), Modifier.weight(1.2f), small = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Tile(if (aoaHigh) "AoA STALL!" else "AoA °", fgFmt(tel.num(FgPaths.AOA), 1), Modifier.weight(1f).alpha(if (aoaHigh) pulse() else 1f), small = true, color = if (aoaHigh) Hud.red else Hud.green)
                Tile("SLIP °", fgFmt(tel.num(FgPaths.SLIP), 1), Modifier.weight(1f), small = true)
            }
        }
        Column(Modifier.weight(0.56f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            val m = Modifier.weight(1f).fillMaxWidth()
            Row(m, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                HudButton("GEAR", Modifier.weight(1f).fillMaxHeight(), led = gear, onDown = { hap(); setGear(!gear) })
                HudButton("PARK\nBRK", Modifier.weight(1f).fillMaxHeight(), led = park, warn = true, onDown = { hap(); setPark(!park) })
                HudButton("BRAKES", Modifier.weight(1f).fillMaxHeight(), sub = "HOLD", danger = true, fill = brake,
                    onDown = { hap(); brake = true; FlightGearService.set(FgPaths.BRAKE_L, 1.0); FlightGearService.set(FgPaths.BRAKE_R, 1.0) },
                    onUp = { brake = false; FlightGearService.set(FgPaths.BRAKE_L, 0.0); FlightGearService.set(FgPaths.BRAKE_R, 0.0) })
            }
            Row(m, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                HudButton("SPEED\nBRAKE", Modifier.weight(1f).fillMaxHeight(), led = sb, onDown = { hap(); setSb(!sb) })
                HudButton("FLAPS -", Modifier.weight(1f).fillMaxHeight(), onDown = { hap(); onFlaps((flaps - 0.25f).coerceIn(0f, 1f)) })
                HudButton("FLAPS +", Modifier.weight(1f).fillMaxHeight(), onDown = { hap(); onFlaps((flaps + 0.25f).coerceIn(0f, 1f)) })
            }
            Row(m, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                HudButton("TRIM -", Modifier.weight(1f).fillMaxHeight(), onDown = { hap(); onTrim((trim - 0.02f).coerceIn(-1f, 1f)) })
                HudButton("TRIM 0", Modifier.weight(1f).fillMaxHeight(), onDown = { hap(); onTrim(0f) })
                HudButton("TRIM +", Modifier.weight(1f).fillMaxHeight(), onDown = { hap(); onTrim((trim + 0.02f).coerceIn(-1f, 1f)) })
            }
            Row(m, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                HudButton(if (paused) "PAUSED" else "PAUSE", Modifier.weight(1f).fillMaxHeight(), led = paused, warn = true, danger = paused, fill = paused, onDown = { hap(); FlightGearService.setPause(!paused) })
                HudButton("VIEW", Modifier.weight(1f).fillMaxHeight(), sub = "${view + 1}", onDown = { hap(); onView((view + 1) % 5) })
                HudButton("LIGHTS", Modifier.weight(1f).fillMaxHeight(), led = lightsOn, onDown = { hap(); lightsOn = !lightsOn; FgPaths.LIGHTS.forEach { FlightGearService.set(it, lightsOn) } })
            }
        }
    }
}

@Composable
fun SystemsPage() {
    val t = FlightGearService
    Column(Modifier.fillMaxWidth().fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle2("ENGINE")
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tile("N1 %", fgFmt(t.num(FgPaths.N1), 1), Modifier.weight(1f), small = true); Tile("N2 %", fgFmt(t.num(FgPaths.N2), 1), Modifier.weight(1f), small = true)
            Tile("THRUST LB", fgFmt(t.num(FgPaths.THRUST)), Modifier.weight(1.2f), small = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tile("FF GPH", fgFmt(t.num(FgPaths.FF_GPH), 1), Modifier.weight(1f), small = true); Tile("FF PPH", fgFmt(t.num(FgPaths.FF_PPH)), Modifier.weight(1f), small = true)
            val fire = t.bool(FgPaths.FIRE) == true
            Tile(if (fire) "FIRE!" else "RUN", if (t.bool(FgPaths.RUNNING) == true) "YES" else if (t.values[FgPaths.RUNNING] == null) "--" else "NO", Modifier.weight(1.2f).alpha(if (fire) pulse() else 1f), small = true, color = if (fire) Hud.red else Hud.green)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tile("FUEL LB (TOTAL)", fgFmt(t.num(FgPaths.FUEL)), Modifier.weight(1f), small = true); Tile("TANK 0 LB", fgFmt(t.num(FgPaths.FUEL_TANK0)), Modifier.weight(1f), small = true)
        }
        FgGrid(FgDefs.engine)
        SectionTitle2("ELECTRICAL / APU"); FgGrid(FgDefs.electric)
        SectionTitle2("GEAR / BRAKES"); FgGrid(FgDefs.gear)
        SectionTitle2("LIGHTS"); FgGrid(FgDefs.lights)
        SectionTitle2("ANTI-ICE / SURFACES"); FgGrid(FgDefs.surfaces)
        SectionTitle2("MILITARY (F-16CJ) — COVER + HOLD"); FgGrid(FgDefs.military)
    }
}

@Composable
fun ApNavPage() {
    val t = FlightGearService
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle2("AUTOPILOT"); FgGrid(FgDefs.ap)
        SectionTitle2("TARGETS"); FgGrid(FgDefs.apTargets)
        SectionTitle2("NAV")
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tile("LAT °", fgFmt(t.num(FgPaths.LAT), 4), Modifier.weight(1f), small = true); Tile("LON °", fgFmt(t.num(FgPaths.LON), 4), Modifier.weight(1f), small = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tile("GND ELEV FT", fgFmt(t.num(FgPaths.GND_ELEV)), Modifier.weight(1f), small = true); Tile("GLIDESLOPE °", fgFmt(t.num(FgPaths.GLIDESLOPE), 1), Modifier.weight(1f), small = true)
        }
        HudButton("OPEN PHI MAP", Modifier.fillMaxWidth().height(44.dp), sub = "http://${Settings.fgHost}:${Settings.fgPort}", onDown = {
            hap(); openUrl(ctx, "http://${Settings.fgHost}:${Settings.fgPort}/")
        })
    }
}

fun openUrl(ctx: android.content.Context, url: String) {
    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { }
}

@Composable
fun ToolsPage(onCalibrateTilt: () -> Unit) {
    val t = FlightGearService
    val ctx = LocalContext.current
    var running by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val base = System.currentTimeMillis() - elapsed
        while (running) { elapsed = System.currentTimeMillis() - base; delay(200) }
    }
    val s = elapsed / 1000
    Column(Modifier.fillMaxWidth().fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle2("FLIGHT TIMER")
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            Tile("TIME", String.format(Locale.ROOT, "%02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60), Modifier.weight(1.4f))
            HudButton(if (running) "STOP" else "START", Modifier.weight(1f).height(46.dp), led = running, onDown = { hap(); running = !running })
            HudButton("RESET", Modifier.weight(1f).height(46.dp), onDown = { hap(); running = false; elapsed = 0 })
        }
        SectionTitle2("CONTROL")
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            HudButton(if (Settings.fgLeftHanded) "STICK\nLEFT" else "STICK\nRIGHT", Modifier.weight(1f).height(52.dp), onDown = { hap(); Settings.fgLeftHanded = !Settings.fgLeftHanded; Settings.save() })
            HudButton("TILT\nMODE", Modifier.weight(1f).height(52.dp), led = Settings.fgTilt, onDown = { hap(); Settings.fgTilt = !Settings.fgTilt; Settings.save() })
            HudButton("CALIBRATE", Modifier.weight(1f).height(52.dp), onDown = { hap(); onCalibrateTilt() })
            HudButton("INVERT\nPITCH", Modifier.weight(1f).height(52.dp), led = Settings.fgInvertPitch, onDown = { hap(); Settings.fgInvertPitch = !Settings.fgInvertPitch; Settings.save() })
        }
        SectionTitle2("FLIGHT DYNAMICS")
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tile("ROLL °/s", fgFmt(t.num(FgPaths.ROLL_RATE), 1), Modifier.weight(1f), small = true); Tile("PITCH °/s", fgFmt(t.num(FgPaths.PITCH_RATE), 1), Modifier.weight(1f), small = true)
            Tile("YAW °/s", fgFmt(t.num(FgPaths.YAW_RATE), 1), Modifier.weight(1f), small = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tile("X ACCEL", fgFmt(t.num(FgPaths.X_ACCEL), 1), Modifier.weight(1f), small = true); Tile("Y ACCEL", fgFmt(t.num(FgPaths.Y_ACCEL), 1), Modifier.weight(1f), small = true)
        }
        SectionTitle2("LIVE VIEW (browser)")
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            HudButton("SCREEN\nSTREAM", Modifier.weight(1f).height(46.dp), sub = "MJPEG", onDown = { hap(); openUrl(ctx, "http://${Settings.fgHost}:${Settings.fgPort}/screenshot?stream=y") })
            HudButton("PHI MAP", Modifier.weight(1f).height(46.dp), onDown = { hap(); openUrl(ctx, "http://${Settings.fgHost}:${Settings.fgPort}/") })
        }
        SectionTitle2("LOG  ·  ${t.transport.ifEmpty { "—" }}")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Hud.card).padding(6.dp)) {
            if (t.log.isEmpty()) Txt("—", Ty.Tiny, color = Hud.muted, mono = true)
            t.log.takeLast(8).reversed().forEach { Txt(it, Ty.Tiny, color = Hud.muted, mono = true, maxLines = 2) }
            if (t.lastWriteError.isNotEmpty()) Txt("write: ${t.lastWriteError}", Ty.Tiny, color = Hud.amber, mono = true)
        }
    }
}

/** Active warnings (fire, low fuel, high G, gear up low and slow, stall) */
fun fgWarnings(): List<String> {
    val t = FlightGearService
    val w = ArrayList<String>()
    if (t.bool(FgPaths.FIRE) == true) w += "FIRE"
    t.num(FgPaths.FUEL)?.let { if (it < 500.0 && it > 0.0) w += "LOW FUEL" }
    t.gForce()?.let { if (FgLogic.gZone(it) == 2) w += "HIGH G" }
    val agl = t.num(FgPaths.AGL); val ias = t.num(FgPaths.IAS); val gp = t.num(FgPaths.GEAR_POS)
    if (agl != null && ias != null && gp != null && gp < 0.5 && agl < 500 && ias < 180 && agl > 5) w += "GEAR UP"
    if (FgLogic.highAoa(t.num(FgPaths.AOA))) w += "STALL / AoA"
    return w
}
