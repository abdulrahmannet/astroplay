package net.abdulrahman.astroplay

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

const val REPO_URL = "https://github.com/abdulrahmannet/astroplay"

private val OkGreen = Color(0xFF2ECC71)
private val WarnAmber = Color(0xFFF5B041)
private val BadRed = Color(0xFFE74C3C)

sealed interface Screen {
    data object Main : Screen
    data object Connect : Screen
    data class Play(val id: String) : Screen
    data class Edit(val id: String) : Screen
    data object FlightGear : Screen
}

@Composable
fun Root(onScan: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var screen by remember { mutableStateOf<Screen>(Screen.Main) }
    when (val s = screen) {
        Screen.Main -> MainShell(
            tab, { tab = it }, onConnect = { screen = Screen.Connect }, onPlay = { screen = Screen.Play(it) },
            onEdit = { id ->
                val l = LayoutStore.find(id)
                // built-in layouts are never edited in place: customise a copy
                screen = if (l != null && l.builtin) Screen.Edit(LayoutStore.duplicate(l, S.t(l.name)).id) else Screen.Edit(id)
            },
            onNew = { screen = Screen.Edit(LayoutStore.duplicate(Builtins.game, S.t("new_layout")).id) },
            onFly = { screen = Screen.FlightGear },
        )
        Screen.Connect -> ConnectScreen({ screen = Screen.Main }, onScan)
        Screen.FlightGear -> FlightGearCockpit { screen = Screen.Main }
        is Screen.Play -> { val l = LayoutStore.find(s.id); if (l == null) screen = Screen.Main else PlayScreen(l) { screen = Screen.Main } }
        is Screen.Edit -> {
            val l = LayoutStore.find(s.id)
            if (l == null) screen = Screen.Main
            else EditorScreen(l, onSave = { LayoutStore.upsert(it); screen = Screen.Main }, onCancel = { screen = Screen.Main })
        }
    }
}

// =====================================================================================================
// Shell + bottom bar (4 equal tabs, one-line labels)
// =====================================================================================================
@Composable
fun MainShell(tab: Int, onTab: (Int) -> Unit, onConnect: () -> Unit, onPlay: (String) -> Unit, onEdit: (String) -> Unit, onNew: () -> Unit, onFly: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(p.bg).systemBarsPadding()) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> HomeScreen(onConnect, onPlay, onNew)
                1 -> LayoutsScreen(onPlay, onEdit, onNew)
                3 -> FlightGearTab(onFly)
                else -> SettingsScreen()
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.border))
        Row(Modifier.fillMaxWidth().height(70.dp).background(p.surface)) {
            listOf(Triple(0, R.drawable.ic_house, "home"), Triple(1, R.drawable.ic_layout_grid, "layouts"), Triple(3, R.drawable.ic_plane, "flightgear"), Triple(2, R.drawable.ic_sliders_horizontal, "settings")).forEach { (i, icon, key) ->
                val on = tab == i
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable { onTab(i) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.clip(RoundedCornerShape(999.dp)).background(if (on) p.accent else Color.Transparent).padding(horizontal = 20.dp, vertical = 4.dp)) {
                        Ic(icon, tint = if (on) p.accentText else p.muted, size = 22.dp)
                    }
                    Txt(S.t(key), Ty.Small, color = if (on) p.highlight else p.muted, bold = on, maxLines = 1, align = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) = Txt(text, Ty.Heading, color = LocalPalette.current.highlight, modifier = Modifier.padding(top = 6.dp))

@Composable
private fun Badge(text: String, icon: Int? = null) {
    val p = LocalPalette.current
    Row(Modifier.clip(RoundedCornerShape(999.dp)).background(p.accent.copy(alpha = 0.16f)).padding(horizontal = 8.dp, vertical = 1.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (icon != null) Ic(icon, tint = p.highlight, size = 12.dp)
        Txt(text, Ty.Tiny, color = p.highlight, bold = true, maxLines = 1)
    }
}

// =====================================================================================================
// Home
// =====================================================================================================
private fun pingColor(ms: Float) = if (ms < 25f) OkGreen else if (ms < 60f) WarnAmber else BadRed

@Composable
fun StatusCard(onConnect: () -> Unit) {
    val p = LocalPalette.current
    val st = Link.state
    Card {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(when (st) {
                is LinkState.Connected -> OkGreen; is LinkState.Connecting -> WarnAmber; is LinkState.Failed -> BadRed; LinkState.Idle -> p.border }))
            Column(Modifier.weight(1f)) {
                Txt(
                    when (st) {
                        is LinkState.Connected -> S.t("connected_to") + " " + st.pc
                        is LinkState.Connecting -> S.t("connecting")
                        is LinkState.Failed -> S.errorText(st.code)
                        LinkState.Idle -> S.t("not_connected")
                    }, Ty.Body, bold = true, color = p.highlight, maxLines = 2,
                )
                if (st is LinkState.Connected) Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Txt("P${st.pad} · " + (if (st.usb) "USB" else if (st.viaUdp) "Wi-Fi UDP" else "Wi-Fi WS"), Ty.Small, color = p.muted, mono = true, maxLines = 1)
                    st.rttMs?.let { ms ->
                        Box(Modifier.clip(RoundedCornerShape(999.dp)).background(pingColor(ms).copy(alpha = 0.16f)).padding(horizontal = 8.dp, vertical = 1.dp)) {
                            Txt("${"%.0f".format(ms)} ms", Ty.Tiny, color = pingColor(ms), mono = true, bold = true, maxLines = 1)
                        }
                    }
                }
            }
            if (st is LinkState.Connected || st is LinkState.Connecting) PButton(S.t("disconnect"), { Link.disconnect() }, filled = false)
            else PButton(S.t("connect"), onConnect, icon = R.drawable.ic_scan_qr_code)
        }
    }
}

fun layoutName(l: PadLayout) = if (l.builtin) S.t(l.name) else l.name

@Composable
fun LayoutCard(l: PadLayout, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.clip(shape).background(p.surface).border(BorderStroke(1.dp, p.border), shape).clickable(onClick = onClick).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LayoutPreview(l)
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Txt(layoutName(l), Ty.Body, Modifier.weight(1f), maxLines = 1, bold = true)
            if (l.gyro) Badge(S.t("tilt_badge"), R.drawable.ic_rotate_ccw)
        }
    }
}

@Composable
private fun NewLayoutCard(modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(shape).clickable(onClick = onClick).drawBehind {
            drawRoundRect(p.border, cornerRadius = CornerRadius(16.dp.toPx()), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))))
        }.padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(2.1f), contentAlignment = Alignment.Center) { Ic(R.drawable.ic_plus, tint = p.accent, size = 30.dp) }
        Txt(S.t("new_layout_card"), Ty.Body, Modifier.padding(horizontal = 4.dp), maxLines = 1, bold = true, color = p.accent)
    }
}

@Composable
private fun LayoutGrid(items: List<PadLayout>, onClick: (PadLayout) -> Unit, onNew: (() -> Unit)? = null) {
    val cells: List<PadLayout?> = if (onNew != null) items + listOf<PadLayout?>(null) else items
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        cells.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { c -> if (c == null) NewLayoutCard(Modifier.weight(1f)) { onNew?.invoke() } else LayoutCard(c, Modifier.weight(1f)) { onClick(c) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun HomeScreen(onConnect: () -> Unit, onPlay: (String) -> Unit, onNew: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Ic(R.drawable.ic_gamepad_2, tint = p.accent, size = 26.dp)
            Txt("AstroPlay", Ty.Title, color = p.highlight)
        }
        StatusCard(onConnect)
        SectionTitle(S.t("layouts"))
        LayoutGrid(Builtins.all, { onPlay(it.id) }, onNew)
        SectionTitle(S.t("custom_layouts"))
        if (LayoutStore.custom.isEmpty()) {
            Card { Txt(S.t("empty_custom"), Ty.Small, color = p.muted) }
        } else LayoutGrid(LayoutStore.custom.toList(), { onPlay(it.id) })
    }
}

// =====================================================================================================
// Layouts tab
// =====================================================================================================
@Composable
private fun ActionChip(icon: Int, text: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.height(40.dp).clip(shape).border(1.dp, p.border, shape).clickable(onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Ic(icon, tint = p.highlight, size = 18.dp)
        Txt(text, Ty.Small, color = p.text, maxLines = 1)
    }
}

@Composable
fun LayoutsScreen(onPlay: (String) -> Unit, onEdit: (String) -> Unit, onNew: () -> Unit) {
    val p = LocalPalette.current
    var del by remember { mutableStateOf<PadLayout?>(null) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Txt(S.t("layouts"), Ty.Title, Modifier.weight(1f), color = p.highlight)
                PButton(S.t("new_layout"), onNew, icon = R.drawable.ic_plus)
            }
        }
        items(Builtins.all + LayoutStore.custom.toList(), key = { it.id }) { l ->
            Card(pad = 10.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.width(116.dp)) { LayoutPreview(l, ratio = 16f / 9f) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Txt(layoutName(l), Ty.Body, Modifier.weight(1f), maxLines = 1, bold = true)
                            Box {
                                Box(Modifier.clip(CircleShape).clickable { menuFor = l.id }.padding(6.dp)) { Ic(R.drawable.ic_ellipsis_vertical, tint = p.muted, size = 20.dp) }
                                DropdownMenu(menuFor == l.id, { menuFor = null }, containerColor = p.surface) {
                                    DropdownMenuItem(text = { Txt(S.t("edit"), Ty.Label) }, onClick = { menuFor = null; onEdit(l.id) })
                                    DropdownMenuItem(text = { Txt(S.t("duplicate"), Ty.Label) }, onClick = { menuFor = null; LayoutStore.duplicate(l, layoutName(l) + " 2") })
                                    if (!l.builtin) DropdownMenuItem(text = { Txt(S.t("delete"), Ty.Label, color = BadRed) }, onClick = { menuFor = null; del = l })
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Badge(S.t(if (l.builtin) "ready" else "custom"))
                            if (l.gyro) Badge(S.t("tilt_badge"), R.drawable.ic_rotate_ccw)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ActionChip(R.drawable.ic_play, S.t("play")) { onPlay(l.id) }
                            ActionChip(R.drawable.ic_pencil, S.t("edit")) { onEdit(l.id) }
                            ActionChip(R.drawable.ic_copy, S.t("duplicate")) { LayoutStore.duplicate(l, layoutName(l) + " 2") }
                        }
                    }
                }
            }
        }
    }
    del?.let { l ->
        AlertDialog(
            onDismissRequest = { del = null }, containerColor = p.surface,
            title = { Txt(S.t("delete"), Ty.Heading, color = p.highlight) }, text = { Txt(layoutName(l)) },
            confirmButton = { PButton(S.t("delete"), { LayoutStore.delete(l.id); del = null }) },
            dismissButton = { PButton(S.t("cancel"), { del = null }, filled = false) },
        )
    }
}

// =====================================================================================================
// Settings
// =====================================================================================================
@Composable
private fun SettingRow(title: String, sub: String? = null, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) { Txt(title, Ty.Body); if (sub != null) Txt(sub, Ty.Small, color = LocalPalette.current.muted) }
        content()
    }
}

@Composable
private fun SwitchRow(title: String, on: Boolean, sub: String? = null, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    SettingRow(title, sub) { ToggleSwitch(on, { onChange(it); Settings.save() }, p.accent, p.accentText, p.bg, p.border, p.muted) }
}

@Composable
private fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, unit: String, def: Float, onChange: (Float) -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(title, Ty.Body, modifier = Modifier.weight(1f))
            Txt("${value.roundToInt()}$unit", Ty.Label, color = p.highlight, mono = true, bold = true)
        }
        ThinSlider(value, range, onChange, Modifier.fillMaxWidth(), p.accent, p.surfaceAlt, onFinish = { Settings.save() })
        Row(
            Modifier.clip(RoundedCornerShape(6.dp)).clickable { onChange(def); Settings.save() }.padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Txt("${S.t("default")}: ${ltr("${def.roundToInt()}$unit")}", Ty.Small, color = p.muted)
            Ic(R.drawable.ic_rotate_ccw, tint = p.muted, size = 14.dp)
        }
    }
}

@Composable
fun SettingsScreen() {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val version = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" } catch (_: Exception) { "" } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Txt(S.t("settings"), Ty.Title, color = p.highlight)
        Card {
            SectionTitle(S.t("haptics"))
            SwitchRow(S.t("haptic_game"), Settings.hapticGame, S.t("haptic_game_sub")) { Settings.hapticGame = it }
            SwitchRow(S.t("haptic_buttons"), Settings.hapticButtons) { Settings.hapticButtons = it }
        }
        Card {
            SectionTitle(S.t("tilt_title"))
            SliderRow(S.t("sensitivity"), Settings.sensitivity, 15f..90f, "°", 60f) { Settings.sensitivity = it }
            SliderRow(S.t("deadzone"), Settings.deadzone, 0f..50f, "%", 10f) { Settings.deadzone = it }
            SwitchRow(S.t("invert"), Settings.invert) { Settings.invert = it }
        }
        Card {
            SectionTitle(S.t("display"))
            SliderRow(S.t("opacity"), Settings.opacity * 100f, 40f..100f, "%", 92f) { Settings.opacity = it / 100f }
            SwitchRow(S.t("keep_on"), Settings.keepOn) { Settings.keepOn = it }
            SettingRow(S.t("theme")) {
                Seg(listOf("system" to S.t("system"), "light" to S.t("light"), "dark" to S.t("dark")), Settings.theme, { Settings.theme = it; Settings.save() })
            }
            SettingRow(S.t("language")) {
                Seg(listOf("ar" to "العربية", "en" to "English"), Settings.lang, { Settings.lang = it; Settings.save() })
            }
        }
        Card {
            SectionTitle(S.t("about"))
            SettingRow("AstroPlay", S.t("about_sub")) { Txt(version, Ty.Label, color = p.muted, mono = true) }
            PButton("GitHub", { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL))) }, filled = false, icon = R.drawable.ic_info)
        }
    }
}

@Composable
fun ConnectScreen(onBack: () -> Unit, onScan: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val st = Link.state
    var manual by remember { mutableStateOf("") }
    var bad by remember { mutableStateOf(false) }
    LaunchedEffect(st) { if (st is LinkState.Connected) onBack() }
    androidx.activity.compose.BackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize().background(p.bg).systemBarsPadding().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.clip(CircleShape).clickable(onClick = onBack).padding(8.dp)) { Ic(R.drawable.ic_x, tint = p.highlight) }
            Txt(S.t("connect"), Ty.Title, color = p.highlight)
        }
        SectionTitle(S.t("device_type"))
        Card { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Ic(R.drawable.ic_monitor, tint = p.accent); Txt("Windows 10/11", mono = false, bold = true) } }
        SectionTitle(S.t("conn_type"))
        Seg(listOf("wifi" to "Wi-Fi", "usb" to "USB"), Settings.connMode, { Settings.connMode = it; Settings.save() }, mapOf("wifi" to R.drawable.ic_wifi, "usb" to R.drawable.ic_usb))
        SectionTitle(S.t("how_to"))
        val steps = if (Settings.connMode == "usb") listOf("usb1", "usb2", "usb3", "usb4") else listOf("wifi1", "wifi2", "wifi3")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            steps.forEachIndexed { i, k ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Txt("${i + 1}", color = p.accent, mono = true, bold = true)
                    Txt(S.t(k), modifier = Modifier.weight(1f))
                }
            }
        }
        Txt("github.com/abdulrahmannet/astroplay/releases", Ty.Small, color = p.accent, mono = true,
            modifier = Modifier.clickable { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$REPO_URL/releases/latest"))) })

        if (st is LinkState.Failed) Txt(S.errorText(st.code), color = p.highlight, bold = true)
        if (st is LinkState.Connecting) Txt(S.t("connecting"), color = p.muted)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PButton(S.t("scan"), onScan, icon = R.drawable.ic_scan_qr_code)
            Settings.pairing?.let { sp -> PButton(S.t("reconnect") + " " + sp.name, { Link.connect(sp, Settings.connMode == "usb") }, filled = false, icon = R.drawable.ic_play) }
        }
        SectionTitle(S.t("manual"))
        OutlinedTextField(manual, { manual = it; bad = false }, singleLine = true, placeholder = { Txt("astroplay://192.168.1.5:8765?k=…", Ty.Small, mono = true, color = p.muted) }, isError = bad, modifier = Modifier.fillMaxWidth())
        PButton(S.t("connect"), {
            val pr = PairingParser.parse(manual)
            if (pr == null) bad = true else { Settings.pairing = pr; Settings.save(); Link.connect(pr, Settings.connMode == "usb") }
        }, filled = false)
        if (bad) Txt(S.t("bad_qr"), Ty.Small, color = p.highlight)
    }
}
