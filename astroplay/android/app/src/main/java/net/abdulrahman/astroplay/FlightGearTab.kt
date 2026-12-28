package net.abdulrahman.astroplay

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

/** FlightGear HUD palette (from the feature spec). */
object Hud {
    val bg = Color(0xFF12161A)
    val card = Color(0xFF1E252B)
    val border = Color(0xFF323C46)
    val green = Color(0xFF00FF66)
    val amber = Color(0xFFF5B041)
    val red = Color(0xFFE74C3C)
    val text = Color(0xFFE8EDF1)
    val muted = Color(0xFF8A97A3)
}

private val HudPal = Palette(
    bg = Hud.bg, surface = Hud.card, surfaceAlt = Color(0xFF2A333B), border = Hud.border, text = Hud.text, highlight = Hud.green, muted = Hud.muted,
    accent = Hud.green, accentText = Color(0xFF0B0F12), secondary = Hud.amber, success = Hud.green, pressed = Color(0xFF00B347), onPressed = Color.White, dark = true,
)

private fun fgFmt(v: Double?, decimals: Int = 0): String = if (v == null) "---" else String.format(Locale.ROOT, "%.${decimals}f", v)

// =====================================================================================================
// Tab (bottom bar): connection settings + start button
// =====================================================================================================
@Composable
fun FlightGearTab(onFly: () -> Unit) {
    val p = LocalPalette.current
    val conn = FlightGearService.conn
    LaunchedEffect(Unit) { if (Settings.fgHost.isBlank()) Settings.pairing?.host?.let { if (it != "127.0.0.1") Settings.fgHost = it } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(R.drawable.fg_logo), "FlightGear", Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
            Column {
                Txt("FlightGear", Ty.Title, color = p.highlight)
                Txt(S.t("fg_sub"), Ty.Small, color = p.muted)
            }
        }
        Card {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(when (conn) { FgConn.Connected -> p.success; FgConn.Connecting -> Hud.amber; else -> p.border }))
                Txt(S.t(when (conn) { FgConn.Connected -> "fg_connected"; FgConn.Connecting -> "fg_connecting"; else -> "fg_disconnected" }), bold = true, color = p.highlight)
            }
            if (conn == FgConn.Connecting && FlightGearService.lastError.isNotEmpty()) Txt(FlightGearService.lastError, Ty.Small, color = p.muted, mono = true)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(Settings.fgHost, { Settings.fgHost = it.trim() }, label = { Txt(S.t("fg_ip"), Ty.Small, mono = true) }, singleLine = true, modifier = Modifier.weight(2f))
                OutlinedTextField(Settings.fgPort.toString(), { Settings.fgPort = it.filter(Char::isDigit).take(5).toIntOrNull() ?: 0 }, label = { Txt(S.t("fg_port"), Ty.Small, mono = true) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (conn == FgConn.Disconnected) PButton(S.t("fg_connect"), { Settings.save(); FlightGearService.start(Settings.fgHost, Settings.fgPort) }, icon = R.drawable.ic_wifi)
                else PButton(S.t("fg_disconnect"), { FlightGearService.stop() }, filled = false, icon = R.drawable.ic_unplug)
                PButton(S.t("fg_fly"), { Settings.save(); onFly() }, icon = R.drawable.ic_play)
            }
        }
        if (conn == FgConn.Connected) Card {
            val t = FlightGearService.telemetry
            Txt("IAS ${fgFmt(t.ias)} kt   ALT ${fgFmt(t.alt)} ft   HDG ${fgFmt(t.hdg)}°   VS ${fgFmt(t.vsFpm)} fpm", color = p.highlight, mono = true)
        }
        Card {
            Txt(S.t("fg_how"))
            Txt("--httpd=8080", color = p.highlight, mono = true, bold = true, modifier = Modifier.padding(top = 6.dp))
            Txt(S.t("fg_fw"), Ty.Small, color = p.muted, modifier = Modifier.padding(top = 6.dp))
        }
        Txt(S.t("fg_note"), Ty.Small, color = p.muted)
    }
}

// =====================================================================================================
// Cockpit (landscape, HUD theme)
// =====================================================================================================
@Composable
fun FlightGearCockpit(onExit: () -> Unit) {
    GameWindow(keepOn = true)                                        // landscape + immersive + wake lock
    CompositionLocalProvider(LocalPalette provides HudPal) {
        MaterialTheme(colorScheme = darkColorScheme(primary = Hud.green, onPrimary = Color(0xFF0B0F12), surface = Hud.card, onSurface = Hud.text, background = Hud.bg, outline = Hud.border)) {
            Cockpit(onExit)
        }
    }
}

@Composable
private fun Cockpit(onExit: () -> Unit) {
    var showSettings by remember { mutableStateOf(false) }
    BackHandler { onExit() }
    LaunchedEffect(Unit) { if (FlightGearService.conn == FgConn.Disconnected) FlightGearService.start(Settings.fgHost, Settings.fgPort) }
    DisposableEffect(Unit) { onDispose { FlightGearService.neutral() } }

    val conn = FlightGearService.conn
    val tel = FlightGearService.telemetry
    var throttle by remember { mutableFloatStateOf(0f) }
    var gear by remember { mutableStateOf(true) }
    var park by remember { mutableStateOf(false) }
    var brake by remember { mutableStateOf(false) }
    var speedbrake by remember { mutableStateOf(false) }
    var flaps by remember { mutableFloatStateOf(0f) }
    var trim by remember { mutableFloatStateOf(0f) }
    var lights by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf(0) }

    LaunchedEffect(conn) {                                            // pick up the real gear/flaps state when we connect
        if (conn == FgConn.Connected) {
            delay(700)
            FlightGearService.telemetry.gearPos?.let { gear = it > 0.5 }
            FlightGearService.telemetry.flapPos?.let { flaps = (it * 4).roundToInt() / 4f }
        }
    }

    fun hap() = Haptics.tapIf(Settings.fgHaptic)
    fun put(path: String, v: Any) = FlightGearService.set(path, v)
    fun setThrottle(v: Float) { throttle = v; put(FgPaths.THROTTLE, v.toDouble()) }

    Box(Modifier.fillMaxSize().background(Hud.bg)) {
        Row(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 34.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // ------------------------------------------------ LEFT: throttle + rudder
            Column(Modifier.weight(0.26f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThrottleSlider(throttle, { setThrottle(it) }, Modifier.weight(1f).fillMaxHeight(), Hud.green, Hud.red, Hud.card, Hud.border)
                    Column(Modifier.weight(1.1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Txt("${(throttle * 100).roundToInt()}%", Ty.Title, color = if (throttle >= 0.995f) Hud.red else Hud.green, mono = true, bold = true)
                        }
                        HudButton("IDLE", Modifier.weight(1f).fillMaxWidth(), onDown = { hap(); setThrottle(0f) })
                        HudButton("MIL 80%", Modifier.weight(1f).fillMaxWidth(), onDown = { hap(); setThrottle(0.8f) })
                        HudButton("MAX 100%", Modifier.weight(1f).fillMaxWidth(), danger = true, onDown = { hap(); setThrottle(1f) })
                    }
                }
                Txt("RUDDER", Ty.Small, color = Hud.muted, mono = true)
                CenteringSlider(Modifier.fillMaxWidth().height(54.dp), Hud.green, Hud.card, Hud.border) { put(FgPaths.RUDDER, it.toDouble()) }
            }

            // ------------------------------------------------ CENTER: HUD telemetry + buttons
            Column(Modifier.weight(0.46f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tile("IAS KT", fgFmt(tel.ias), Modifier.weight(1f))
                    Tile("ALT FT", fgFmt(tel.alt), Modifier.weight(1.3f))
                    Tile("HDG °", tel.hdg?.let { String.format(Locale.ROOT, "%03d", it.roundToInt() % 360) } ?: "---", Modifier.weight(1f))
                    Tile("VS FPM", tel.vsFpm?.let { String.format(Locale.ROOT, "%+d", it.roundToInt()) } ?: "---", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tile("FUEL LB", fgFmt(tel.fuelLbs), Modifier.weight(1f), small = true)
                    Tile("GEAR %", tel.gearPos?.let { fgFmt(it * 100) } ?: "---", Modifier.weight(1f), small = true)
                    Tile("FLAP %", tel.flapPos?.let { fgFmt(it * 100) } ?: "---", Modifier.weight(1f), small = true)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudButton("GEAR", Modifier.weight(1f).fillMaxHeight(), active = gear, onDown = { hap(); gear = !gear; put(FgPaths.GEAR, gear) })
                        HudButton("PARKING BRAKE", Modifier.weight(1f).fillMaxHeight(), active = park, warn = true, onDown = { hap(); park = !park; put(FgPaths.PARKING, if (park) 1 else 0) })
                        HudButton("BRAKE (HOLD)", Modifier.weight(1f).fillMaxHeight(), active = brake, danger = true,
                            onDown = { hap(); brake = true; put(FgPaths.BRAKE_L, 1); put(FgPaths.BRAKE_R, 1) },
                            onUp = { brake = false; put(FgPaths.BRAKE_L, 0); put(FgPaths.BRAKE_R, 0) })
                    }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudButton("SPEEDBRAKE", Modifier.weight(1f).fillMaxHeight(), active = speedbrake, onDown = { hap(); speedbrake = !speedbrake; put(FgPaths.SPEEDBRAKE, if (speedbrake) 1.0 else 0.0) })
                        HudButton("FLAPS −", Modifier.weight(1f).fillMaxHeight(), onDown = { hap(); flaps = (flaps - 0.25f).coerceIn(0f, 1f); put(FgPaths.FLAPS, flaps.toDouble()) })
                        HudButton("FLAPS +  ${(flaps * 100).roundToInt()}%", Modifier.weight(1f).fillMaxHeight(), onDown = { hap(); flaps = (flaps + 0.25f).coerceIn(0f, 1f); put(FgPaths.FLAPS, flaps.toDouble()) })
                    }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudButton("TRIM −", Modifier.weight(1f).fillMaxHeight(), onDown = { hap(); trim = (trim - 0.02f).coerceIn(-1f, 1f); put(FgPaths.TRIM, trim.toDouble()) })
                        HudButton("TRIM 0", Modifier.weight(1f).fillMaxHeight(), onDown = { hap(); trim = 0f; put(FgPaths.TRIM, 0.0) })
                        HudButton("TRIM +", Modifier.weight(1f).fillMaxHeight(), onDown = { hap(); trim = (trim + 0.02f).coerceIn(-1f, 1f); put(FgPaths.TRIM, trim.toDouble()) })
                    }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudButton("LIGHTS", Modifier.weight(1f).fillMaxHeight(), active = lights, onDown = { hap(); lights = !lights; FgPaths.LIGHTS.forEach { put(it, if (lights) 1 else 0) } })
                        HudButton("VIEW", Modifier.weight(1f).fillMaxHeight(), onDown = { hap(); view = (view + 1) % 5; put(FgPaths.VIEW, view) })
                        HudButton("PAUSE", Modifier.weight(1f).fillMaxHeight(), active = paused, warn = true, onDown = { hap(); paused = !paused; put(FgPaths.PAUSE, paused) })
                    }
                }
            }

            // ------------------------------------------------ RIGHT: joystick
            BoxWithConstraints(Modifier.weight(0.28f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                val s = if (maxWidth < maxHeight) maxWidth else maxHeight
                JoystickWidget(Modifier.size(s), Hud.green, Hud.green, Hud.border) { x, y ->
                    val dead = Settings.fgDead / 100f
                    put(FgPaths.AILERON, FgLogic.shape(x, dead, Settings.fgSens).toDouble())
                    put(FgPaths.ELEVATOR, FgLogic.elevator(y, Settings.fgInvertPitch, dead, Settings.fgSens).toDouble())
                }
            }
        }

        // ------------------------------------------------ top bar
        Row(Modifier.align(Alignment.TopCenter).padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.clip(CircleShape).clickable { onExit() }.padding(8.dp)) { Ic(R.drawable.ic_x, tint = Hud.muted, size = 18.dp) }
            Box(Modifier.size(10.dp).clip(CircleShape).background(when (conn) { FgConn.Connected -> Hud.green; FgConn.Connecting -> Hud.amber; else -> Hud.red }))
            Txt(
                when (conn) { FgConn.Connected -> "CONNECTED  ${Settings.fgHost}:${Settings.fgPort}"; FgConn.Connecting -> "CONNECTING…"; else -> "DISCONNECTED" },
                Ty.Small, color = if (conn == FgConn.Connected) Hud.green else Hud.amber, mono = true,
            )
            Box(Modifier.clip(CircleShape).clickable { showSettings = true }.padding(8.dp)) { Ic(R.drawable.ic_settings, tint = Hud.muted, size = 18.dp) }
        }
    }

    if (showSettings) FgSettingsDialog(onDismiss = { showSettings = false })
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier, small: Boolean = false) {
    val shape = RoundedCornerShape(10.dp)
    Column(modifier.clip(shape).background(Hud.card).border(1.dp, Hud.border, shape).padding(horizontal = 8.dp, vertical = if (small) 3.dp else 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Txt(label, Ty.Small, color = Hud.muted, mono = true, maxLines = 1)
        Txt(value, if (small) Ty.Label else Ty.Title, color = Hud.green, mono = true, bold = true, maxLines = 1)
    }
}

/** Touch button with press/release callbacks (hold = brake) and a haptic tick from the caller. */
@Composable
private fun HudButton(
    label: String, modifier: Modifier = Modifier, active: Boolean = false, danger: Boolean = false, warn: Boolean = false,
    onUp: () -> Unit = {}, onDown: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val accent = if (danger) Hud.red else if (warn) Hud.amber else Hud.green
    val down by rememberUpdatedState(onDown)
    val up by rememberUpdatedState(onUp)
    Box(
        modifier.clip(shape).background(if (active) accent.copy(alpha = 0.18f) else Hud.card)
            .border(1.5.dp, if (active || danger) accent else Hud.border, shape)
            .pointerInput(Unit) { detectTapGestures(onPress = { down(); try { tryAwaitRelease() } finally { up() } }) },
        contentAlignment = Alignment.Center,
    ) {
        Txt(label, Ty.Label, color = if (active) accent else if (danger) Hud.red else Hud.text, mono = true, bold = true, maxLines = 2, align = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun FgSettingsDialog(onDismiss: () -> Unit) {
    var host by remember { mutableStateOf(Settings.fgHost) }
    var port by remember { mutableStateOf(Settings.fgPort.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Hud.card,
        title = { Txt(S.t("fg_settings"), Ty.Title, color = Hud.green) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(host, { host = it.trim() }, label = { Txt(S.t("fg_ip"), Ty.Small, mono = true) }, singleLine = true, modifier = Modifier.weight(2f))
                    OutlinedTextField(port, { port = it.filter(Char::isDigit).take(5) }, label = { Txt(S.t("fg_port"), Ty.Small, mono = true) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                val sw = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0B0F12), checkedTrackColor = Hud.green, uncheckedThumbColor = Hud.muted, uncheckedTrackColor = Hud.bg, uncheckedBorderColor = Hud.border)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Txt(S.t("fg_invert"), modifier = Modifier.weight(1f)); Switch(Settings.fgInvertPitch, { Settings.fgInvertPitch = it }, colors = sw)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Txt(S.t("fg_haptic"), modifier = Modifier.weight(1f)); Switch(Settings.fgHaptic, { Settings.fgHaptic = it }, colors = sw)
                }
                val sc = SliderDefaults.colors(thumbColor = Hud.green, activeTrackColor = Hud.green, inactiveTrackColor = Hud.border)
                Row { Txt(S.t("fg_sens"), modifier = Modifier.weight(1f)); Txt("${(Settings.fgSens * 100).roundToInt()}%", color = Hud.green, mono = true) }
                Slider(Settings.fgSens, { Settings.fgSens = it }, valueRange = 0.5f..1.5f, colors = sc)
                Row { Txt(S.t("fg_dead"), modifier = Modifier.weight(1f)); Txt("${Settings.fgDead.roundToInt()}%", color = Hud.green, mono = true) }
                Slider(Settings.fgDead, { Settings.fgDead = it }, valueRange = 0f..30f, colors = sc)
            }
        },
        confirmButton = {
            PButton(S.t("fg_connect"), {
                Settings.fgHost = host; Settings.fgPort = port.toIntOrNull() ?: 8080; Settings.save()
                FlightGearService.start(Settings.fgHost, Settings.fgPort); onDismiss()
            })
        },
        dismissButton = { PButton(S.t("save"), { Settings.fgHost = host; Settings.fgPort = port.toIntOrNull() ?: 8080; Settings.save(); onDismiss() }, filled = false) },
    )
}
