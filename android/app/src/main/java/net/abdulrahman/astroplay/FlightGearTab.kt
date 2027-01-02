package net.abdulrahman.astroplay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private val HudPal = Palette(
    bg = Hud.bg, surface = Hud.card, surfaceAlt = Color(0xFF2A333B), border = Hud.border, text = Hud.text, highlight = Hud.green, muted = Hud.muted,
    accent = Hud.green, accentText = Color(0xFF0B0F12), secondary = Hud.amber, success = Hud.green, pressed = Color(0xFF00B347), onPressed = Color.White, dark = true,
)

fun displayRotation(ctx: Context): Int {
    val a = ctx.findActivity() ?: return SteerMath.ROTATION_90
    return if (Build.VERSION.SDK_INT >= 30) (a.display?.rotation ?: SteerMath.ROTATION_90) else legacyRotation(a)
}

@Suppress("DEPRECATION")
private fun legacyRotation(a: android.app.Activity): Int = a.windowManager.defaultDisplay.rotation

/** keep the FlightGear address in step with the paired PC (DHCP can change it) unless the user typed a custom one */
fun syncFgHost() {
    val ph = Settings.pairing?.host ?: return
    if (Settings.fgHostAuto && ph != "127.0.0.1" && ph != Settings.fgHost) { Settings.fgHost = ph; Settings.save() }
}

/** the paired PC's address if it differs from the one currently typed */
fun suggestedPcHost(): String? {
    val ph = Settings.pairing?.host ?: return null
    return if (ph != "127.0.0.1" && ph != Settings.fgHost) ph else null
}

fun usePairedHost() { Settings.pairing?.host?.let { Settings.fgHost = it; Settings.fgHostAuto = true; Settings.save() } }

@Composable
fun FgDiagBox(modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val d = FlightGearService.diag
    if (d.isEmpty()) return
    val sug = suggestedPcHost()
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(p.bg).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Txt(S.t("fg_diag_$d"), Ty.Small, color = if (d == "ok") Hud.green else p.text)
        if (sug != null && (d == "ip_mismatch" || d == "pc_unreachable")) {
            PButton("${S.t("fg_use_pc")}  ${ltr(sug)}", { usePairedHost(); FlightGearService.start(Settings.fgHost, Settings.fgPort) }, icon = R.drawable.ic_wifi)
        }
    }
}

fun copyToClipboard(ctx: Context, text: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("AstroPlay", text))
    Toast.makeText(ctx, S.t("fg_copied"), Toast.LENGTH_SHORT).show()
}

// =====================================================================================================
// Tab (bottom bar): connection card + instructions
// =====================================================================================================
@Composable
fun FlightGearTab(onFly: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val conn = FlightGearService.conn
    LaunchedEffect(Settings.pairing) { syncFgHost() }
    val err = FlightGearService.lastError
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(R.drawable.fg_logo), "FlightGear", Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)))
            Column {
                Txt("FlightGear", Ty.Title, color = p.highlight)
                Txt(S.t("fg_sub"), Ty.Small, color = p.muted)
            }
        }
        Card {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(when (conn) { FgConn.Connected -> p.success; FgConn.Connecting -> Hud.amber; else -> p.border }))
                Txt(S.t(when (conn) { FgConn.Connected -> "fg_connected"; FgConn.Connecting -> "fg_connecting"; else -> "fg_disconnected" }), Ty.Body, bold = true, color = p.highlight)
            }
            if (conn == FgConn.Connecting && err.isNotEmpty()) {
                Txt(S.t("fg_err_" + FgLogic.friendlyError(err)), Ty.Small, color = p.text, modifier = Modifier.padding(top = 4.dp))
                Txt(err, Ty.Tiny, color = p.muted, mono = true)
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {           // IP / port are always left-to-right
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(Settings.fgHost, { Settings.fgHost = it.trim(); Settings.fgHostAuto = false }, label = { Txt(S.t("fg_ip"), Ty.Tiny, mono = true) }, singleLine = true, modifier = Modifier.weight(2f))
                    OutlinedTextField(Settings.fgPort.toString(), { Settings.fgPort = it.filter(Char::isDigit).take(5).toIntOrNull() ?: 0 }, label = { Txt(S.t("fg_port"), Ty.Tiny, mono = true) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
            }
            suggestedPcHost()?.let { ph ->
                Row(Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable { usePairedHost() }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ic(R.drawable.ic_wifi, tint = Hud.amber, size = 16.dp)
                    Txt("${S.t("fg_use_pc")}  ${ltr(ph)}", Ty.Small, color = Hud.amber, bold = true)
                }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (conn) {
                    FgConn.Disconnected -> PButton(S.t("fg_connect"), { Settings.save(); FlightGearService.start(Settings.fgHost, Settings.fgPort) }, icon = R.drawable.ic_wifi)
                    FgConn.Connecting -> {
                        PButton(S.t("fg_retry"), { Settings.save(); FlightGearService.start(Settings.fgHost, Settings.fgPort) }, icon = R.drawable.ic_rotate_ccw)
                        PButton(S.t("fg_diag"), { FlightGearService.diagnose() }, filled = false, icon = R.drawable.ic_info)
                        PButton(S.t("fg_cancel"), { FlightGearService.stop() }, filled = false)
                    }
                    FgConn.Connected -> PButton(S.t("fg_disconnect"), { FlightGearService.stop() }, filled = false, icon = R.drawable.ic_unplug)
                }
                PButton(S.t(if (conn == FgConn.Connected) "fg_fly" else "fg_fly_preview"), { Settings.save(); onFly() }, icon = R.drawable.ic_plane, filled = conn == FgConn.Connected)
            }
        }
        if (conn != FgConn.Connected) FgDiagBox()
        if (conn == FgConn.Connected) Card {
            val t = FlightGearService
            Txt(ltr("IAS ${fgFmt(t.num(FgPaths.IAS))} kt   ALT ${fgFmt(t.num(FgPaths.ALT))} ft   HDG ${fgFmt(t.num(FgPaths.HDG))}°"), Ty.Small, color = p.highlight, mono = true)
        }
        Card {
            Txt(S.t("fg_how"), Ty.Body)
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Txt(S.t("fg_path"), Ty.Small, color = p.muted)
                Box(Modifier.clip(RoundedCornerShape(6.dp)).background(p.bg).padding(horizontal = 8.dp, vertical = 2.dp)) { Txt("Settings → Additional Settings", Ty.Tiny, color = p.text, mono = true) }
            }
            Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF12161A)).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt("--httpd=8080", Ty.Label, color = Hud.green, mono = true, bold = true, modifier = Modifier.weight(1f))
                Box(Modifier.clip(RoundedCornerShape(8.dp)).clickable { copyToClipboard(ctx, "--httpd=8080") }.padding(horizontal = 12.dp, vertical = 10.dp)) { Txt(S.t("fg_copy"), Ty.Small, color = Hud.green, bold = true) }
            }
            Txt(S.t("fg_fw"), Ty.Small, color = p.muted, modifier = Modifier.padding(top = 8.dp))
        }
        Txt(S.t("fg_note"), Ty.Tiny, color = p.muted)
    }
}

// =====================================================================================================
// Cockpit (landscape, HUD theme, always left-to-right)
// =====================================================================================================
@Composable
fun FlightGearCockpit(onExit: () -> Unit) {
    GameWindow(keepOn = true)                                        // landscape + immersive + wake lock
    CompositionLocalProvider(LocalPalette provides HudPal, LocalLayoutDirection provides LayoutDirection.Ltr) {
        MaterialTheme(colorScheme = darkColorScheme(primary = Hud.green, onPrimary = Color(0xFF0B0F12), surface = Hud.card, onSurface = Hud.text, background = Hud.bg, outline = Hud.border)) {
            Cockpit(onExit)
        }
    }
}

private fun pageWatch(page: Int): List<String> = when (page) {
    0 -> FgDefs.flightWatch; 1 -> FgDefs.systemsWatch; 2 -> FgDefs.apWatch; else -> FgDefs.toolsWatch
}

@Composable
private fun Cockpit(onExit: () -> Unit) {
    val ctx = LocalContext.current
    var showSettings by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(0) }
    var throttle by remember { mutableFloatStateOf(0f) }
    var flaps by remember { mutableFloatStateOf(0f) }
    var trim by remember { mutableFloatStateOf(0f) }
    var view by remember { mutableIntStateOf(0) }
    var maxG by remember { mutableDoubleStateOf(1.0) }
    var minG by remember { mutableDoubleStateOf(1.0) }
    val conn = FlightGearService.conn
    BackHandler { onExit() }

    LaunchedEffect(Unit) { syncFgHost(); if (FlightGearService.conn == FgConn.Disconnected) FlightGearService.start(Settings.fgHost, Settings.fgPort) }
    LaunchedEffect(page) { FlightGearService.watch(pageWatch(page)) }
    DisposableEffect(Unit) { onDispose { FlightGearService.neutral(); FlightGearService.watch(emptyList()) } }
    LaunchedEffect(conn) {                                           // pick up the real flaps position when we connect
        if (conn == FgConn.Connected) { delay(900); FlightGearService.num(FgPaths.FLAP_POS)?.let { flaps = (it * 4).roundToInt() / 4f } }
    }
    val g = FlightGearService.gForce()
    LaunchedEffect(g) { if (g != null) { if (g > maxG) maxG = g; if (g < minG) minG = g } }
    val zone = if (g == null) 0 else FgLogic.gZone(g)
    LaunchedEffect(zone) { if (zone == 2) while (true) { Haptics.warn(); delay(900) } }
    DisposableEffect(Settings.fgTilt) {
        if (Settings.fgTilt) Tilt.start(ctx, { displayRotation(ctx) }) { roll, up ->
            val dead = Settings.fgDead / 100f
            FlightGearService.set(FgPaths.AILERON, FgLogic.shape(roll, dead, Settings.fgSens).toDouble())
            FlightGearService.set(FgPaths.ELEVATOR, FgLogic.elevator(up, Settings.fgInvertPitch, dead, Settings.fgSens).toDouble())
        }
        onDispose { Tilt.stop() }
    }

    fun setThrottle(v: Float) { throttle = v; FlightGearService.set(FgPaths.THROTTLE, v.toDouble()) }
    val left = Settings.fgLeftHanded

    Box(Modifier.fillMaxSize().background(Hud.bg)) {
        Row(Modifier.fillMaxSize().padding(start = 10.dp, end = 10.dp, top = 34.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!left) {
                ThrottleCol(throttle, ::setThrottle)
                CenterPanel(page, { page = it }, flaps, { flaps = it; FlightGearService.set(FgPaths.FLAPS, it.toDouble()) }, trim, { trim = it; FlightGearService.set(FgPaths.TRIM, it.toDouble()) },
                    view, { view = it; FlightGearService.set(FgPaths.VIEW, it) }, maxG, minG, { maxG = g ?: 1.0; minG = g ?: 1.0 })
                StickCol()
            } else {
                StickCol()
                CenterPanel(page, { page = it }, flaps, { flaps = it; FlightGearService.set(FgPaths.FLAPS, it.toDouble()) }, trim, { trim = it; FlightGearService.set(FgPaths.TRIM, it.toDouble()) },
                    view, { view = it; FlightGearService.set(FgPaths.VIEW, it) }, maxG, minG, { maxG = g ?: 1.0; minG = g ?: 1.0 })
                ThrottleCol(throttle, ::setThrottle)
            }
        }

        // ------------------------------------------------ top bar
        Row(Modifier.align(Alignment.TopCenter).padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.clip(CircleShape).clickable { onExit() }.padding(8.dp)) { Ic(R.drawable.ic_x, tint = Hud.muted, size = 18.dp) }
            Box(Modifier.size(10.dp).clip(CircleShape).background(when (conn) { FgConn.Connected -> Hud.green; FgConn.Connecting -> Hud.amber; else -> Hud.red }))
            Txt(
                when (conn) {
                    FgConn.Connected -> "CONNECTED  ${Settings.fgHost}:${Settings.fgPort}  ${FlightGearService.transport}"
                    FgConn.Connecting -> "CONNECTING…  ${Settings.fgHost}:${Settings.fgPort}"
                    else -> "DISCONNECTED"
                }, Ty.Small, color = if (conn == FgConn.Connected) Hud.green else Hud.amber, mono = true, maxLines = 1,
            )
            if (conn != FgConn.Connected) Box(Modifier.clip(RoundedCornerShape(8.dp)).border(1.dp, Hud.amber, RoundedCornerShape(8.dp)).clickable { FlightGearService.start(Settings.fgHost, Settings.fgPort) }.padding(horizontal = 10.dp, vertical = 3.dp)) {
                Txt("RETRY", Ty.Small, color = Hud.amber, mono = true, bold = true)
            }
            Box(Modifier.clip(RoundedCornerShape(8.dp)).border(1.dp, Hud.border, RoundedCornerShape(8.dp)).clickable { Settings.fgLeftHanded = !Settings.fgLeftHanded; Settings.save() }.padding(horizontal = 8.dp, vertical = 3.dp)) {
                Txt(if (left) "STICK L" else "STICK R", Ty.Tiny, color = Hud.text, mono = true, bold = true)
            }
            Box(Modifier.clip(CircleShape).clickable { showSettings = true }.padding(8.dp)) { Ic(R.drawable.ic_sliders_horizontal, tint = Hud.muted, size = 18.dp) }
        }
    }
    if (showSettings) FgSettingsDialog(onDismiss = { showSettings = false })
}

@Composable
private fun RowScope.ThrottleCol(throttle: Float, onThrottle: (Float) -> Unit) {
    Column(Modifier.weight(0.22f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ThrottleSlider(throttle, onThrottle, Modifier.weight(0.8f).fillMaxHeight(), Hud.green, Hud.red, Hud.card, Hud.border)
            Column(Modifier.weight(1.2f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.weight(0.8f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Txt("${(throttle * 100).roundToInt()}%", Ty.Heading, color = if (throttle >= 0.995f) Hud.red else Hud.green, mono = true, bold = true)
                }
                HudButton("IDLE", Modifier.weight(1f).fillMaxWidth(), onDown = { Haptics.tapIf(Settings.fgHaptic); onThrottle(0f) })
                HudButton("MIL\n80%", Modifier.weight(1f).fillMaxWidth(), onDown = { Haptics.tapIf(Settings.fgHaptic); onThrottle(0.8f) })
                HudButton("MAX\n100%", Modifier.weight(1f).fillMaxWidth(), danger = true, onDown = { Haptics.tapIf(Settings.fgHaptic); onThrottle(1f) })
            }
        }
        Txt("RUDDER", Ty.Tiny, color = Hud.muted, mono = true)
        CenteringSlider(Modifier.fillMaxWidth().height(46.dp), Hud.green, Hud.card, Hud.border) { FlightGearService.set(FgPaths.RUDDER, it.toDouble()) }
    }
}

@Composable
private fun RowScope.StickCol() {
    BoxWithConstraints(Modifier.weight(0.26f).fillMaxHeight(), contentAlignment = Alignment.Center) {
        val s = if (maxWidth < maxHeight) maxWidth else maxHeight
        JoystickWidget(Modifier.size(s).alpha(if (Settings.fgTilt) 0.45f else 1f), Hud.green, Hud.green, Hud.border) { x, y ->
            val dead = Settings.fgDead / 100f
            FlightGearService.set(FgPaths.AILERON, FgLogic.shape(x, dead, Settings.fgSens).toDouble())
            FlightGearService.set(FgPaths.ELEVATOR, FgLogic.elevator(y, Settings.fgInvertPitch, dead, Settings.fgSens).toDouble())
        }
        if (Settings.fgTilt) Txt("TILT", Ty.Tiny, color = Hud.amber, mono = true, bold = true, modifier = Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun RowScope.CenterPanel(
    page: Int, onPage: (Int) -> Unit, flaps: Float, onFlaps: (Float) -> Unit, trim: Float, onTrim: (Float) -> Unit,
    view: Int, onView: (Int) -> Unit, maxG: Double, minG: Double, onResetG: () -> Unit,
) {
    val t = FlightGearService
    Column(Modifier.weight(0.52f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        // fixed HUD strip: IAS | HDG | ALT | VS
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tile("IAS KT", fgFmt(t.num(FgPaths.IAS)), Modifier.weight(1f))
            Tile("HDG °", t.num(FgPaths.HDG)?.let { String.format(Locale.ROOT, "%03d", it.roundToInt() % 360) } ?: "--", Modifier.weight(1f))
            Tile("ALT FT", fgFmt(t.num(FgPaths.ALT)), Modifier.weight(1.3f))
            Tile("VS FPM", t.num(FgPaths.VS_FPS)?.let { String.format(Locale.ROOT, "%+d", FgLogic.vsFpm(it).roundToInt()) } ?: "--", Modifier.weight(1.1f))
        }
        val warnings = fgWarnings()
        if (warnings.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Hud.red.copy(alpha = 0.22f)).padding(vertical = 1.dp), contentAlignment = Alignment.Center) {
                Txt(warnings.joinToString("  ·  "), Ty.Tiny, color = Hud.red, mono = true, bold = true, maxLines = 1, modifier = Modifier.alpha(pulse()))
            }
        }
        // sub-tabs
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("FLIGHT", "SYSTEMS", "AP & NAV", "TOOLS").forEachIndexed { i, name ->
                val on = page == i
                val shape = RoundedCornerShape(8.dp)
                Box(Modifier.weight(1f).height(26.dp).clip(shape).background(if (on) Hud.green.copy(alpha = 0.18f) else Hud.card).border(1.dp, if (on) Hud.green else Hud.border, shape).clickable { onPage(i) }, contentAlignment = Alignment.Center) {
                    Txt(name, Ty.Tiny, color = if (on) Hud.green else Hud.muted, mono = true, bold = true, maxLines = 1)
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (page) {
                0 -> FlightPage(flaps, onFlaps, trim, onTrim, view, onView, maxG, minG, onResetG)
                1 -> SystemsPage()
                2 -> ApNavPage()
                else -> ToolsPage(onCalibrateTilt = { Tilt.calibrate() })
            }
            if (t.conn != FgConn.Connected) {
                Box(Modifier.matchParentSize().background(Hud.bg.copy(alpha = 0.86f)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Txt(if (t.conn == FgConn.Connecting) "CONNECTING…" else "DISCONNECTED", Ty.Heading, color = Hud.amber, mono = true, bold = true)
                        Txt("${Settings.fgHost}:${Settings.fgPort}", Ty.Small, color = Hud.muted, mono = true)
                        if (t.lastError.isNotEmpty()) Txt(t.lastError, Ty.Tiny, color = Hud.muted, mono = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PButton("RETRY", { FlightGearService.start(Settings.fgHost, Settings.fgPort) }, icon = R.drawable.ic_rotate_ccw)
                            PButton(S.t("fg_diag"), { FlightGearService.diagnose() }, filled = false, icon = R.drawable.ic_info)
                        }
                        suggestedPcHost()?.let { ph ->
                            PButton("USE ${ltr(ph)}", { usePairedHost(); FlightGearService.start(Settings.fgHost, Settings.fgPort) }, filled = false, icon = R.drawable.ic_wifi)
                        }
                        FgDiagBox(Modifier.padding(horizontal = 8.dp))
                    }
                }
            }
        }
    }
}

// =====================================================================================================
// Settings dialog
// =====================================================================================================
@Composable
private fun FgSettingsDialog(onDismiss: () -> Unit) {
    var host by remember { mutableStateOf(Settings.fgHost) }
    var port by remember { mutableStateOf(Settings.fgPort.toString()) }
    var tport by remember { mutableStateOf(Settings.fgTelnetPort.toString()) }
    val sw: @Composable (Boolean, (Boolean) -> Unit) -> Unit = { on, set -> ToggleSwitch(on, set, Hud.green, Color(0xFF0B0F12), Hud.bg, Hud.border, Hud.muted) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Hud.card,
        title = {
            Column {
                Txt(S.t("fg_settings"), Ty.Heading, color = Hud.green)
                Txt("${Settings.fgHost}:${Settings.fgPort}  ·  ${FlightGearService.transport.ifEmpty { "--" }}", Ty.Tiny, color = Hud.muted, mono = true)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(host, { host = it.trim(); Settings.fgHostAuto = (host == Settings.pairing?.host) }, label = { Txt(S.t("fg_ip"), Ty.Tiny, mono = true) }, singleLine = true, modifier = Modifier.weight(2f))
                    OutlinedTextField(port, { port = it.filter(Char::isDigit).take(5) }, label = { Txt(S.t("fg_port"), Ty.Tiny, mono = true) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Txt(S.t("fg_telnet"), Ty.Label, modifier = Modifier.weight(1f)); sw(Settings.fgTelnetEnabled) { Settings.fgTelnetEnabled = it }
                    OutlinedTextField(tport, { tport = it.filter(Char::isDigit).take(5); Settings.fgTelnetPort = tport.toIntOrNull() ?: 5500 }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.width(92.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) { Txt(S.t("fg_hand_l"), Ty.Label, modifier = Modifier.weight(1f)); sw(Settings.fgLeftHanded) { Settings.fgLeftHanded = it } }
                Row(verticalAlignment = Alignment.CenterVertically) { Txt(S.t("fg_tilt"), Ty.Label, modifier = Modifier.weight(1f)); sw(Settings.fgTilt) { Settings.fgTilt = it }
                    Box(Modifier.padding(start = 8.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, Hud.border, RoundedCornerShape(8.dp)).clickable { Tilt.calibrate() }.padding(horizontal = 8.dp, vertical = 3.dp)) { Txt(S.t("fg_calibrate"), Ty.Tiny, color = Hud.green, bold = true) } }
                Row(verticalAlignment = Alignment.CenterVertically) { Txt(S.t("fg_invert"), Ty.Label, modifier = Modifier.weight(1f)); sw(Settings.fgInvertPitch) { Settings.fgInvertPitch = it } }
                Row(verticalAlignment = Alignment.CenterVertically) { Txt(S.t("fg_haptic"), Ty.Label, modifier = Modifier.weight(1f)); sw(Settings.fgHaptic) { Settings.fgHaptic = it } }
                Row { Txt(S.t("fg_sens"), Ty.Label, modifier = Modifier.weight(1f)); Txt("${(Settings.fgSens * 100).roundToInt()}%", Ty.Label, color = Hud.green, mono = true) }
                ThinSlider(Settings.fgSens, 0.5f..1.5f, { Settings.fgSens = it }, Modifier.fillMaxWidth(), Hud.green, Hud.border)
                Row { Txt(S.t("fg_dead"), Ty.Label, modifier = Modifier.weight(1f)); Txt("${Settings.fgDead.roundToInt()}%", Ty.Label, color = Hud.green, mono = true) }
                ThinSlider(Settings.fgDead, 0f..30f, { Settings.fgDead = it }, Modifier.fillMaxWidth(), Hud.green, Hud.border)
                Txt(S.t("fg_log"), Ty.Small, color = Hud.muted, bold = true)
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Hud.bg).padding(6.dp)) {
                    if (FlightGearService.log.isEmpty()) Txt("—", Ty.Tiny, color = Hud.muted, mono = true)
                    FlightGearService.log.takeLast(10).reversed().forEach { Txt(it, Ty.Tiny, color = Hud.muted, mono = true, maxLines = 2) }
                    if (FlightGearService.lastWriteError.isNotEmpty()) Txt("write: ${FlightGearService.lastWriteError}", Ty.Tiny, color = Hud.amber, mono = true)
                }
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
