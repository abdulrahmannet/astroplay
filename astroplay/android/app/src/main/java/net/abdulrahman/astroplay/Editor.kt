package net.abdulrahman.astroplay

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val shortLabels = setOf("A", "B", "X", "Y", "LB", "RB", "LT", "RT", "L3", "R3", "menu", "view", "guide")
private fun tplName(k: String) = if (k in shortLabels) (if (k == "menu" || k == "view" || k == "guide") S.t("ctl_$k") else k) else S.t("ctl_$k")

/** Drag controls around, add / remove / resize them, rename the layout, toggle tilt steering. */
@Composable
fun EditorScreen(initial: PadLayout, onSave: (PadLayout) -> Unit, onCancel: () -> Unit) {
    GameWindow()
    val pal = LocalPalette.current
    val measurer = rememberTextMeasurer(48)
    var layout by remember { mutableStateOf(initial) }
    var sel by remember { mutableStateOf<String?>(null) }
    var size by remember { mutableStateOf(IntSize(1, 1)) }
    var addMenu by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var tb by remember { mutableStateOf(IntOffset(0, 0)) }
    val curLayout by rememberUpdatedState(layout)
    val curSize by rememberUpdatedState(size)
    BackHandler { onCancel() }

    fun edit(f: (Ctl) -> Ctl) { layout = layout.copy(controls = layout.controls.map { if (it.id == sel) f(it) else it }) }

    Box(Modifier.fillMaxSize().background(pal.bg)) {
        Canvas(
            Modifier.fillMaxSize().onSizeChanged { size = it }
                .pointerInput(Unit) {
                    detectTapGestures { o -> sel = Geometry.hit(curLayout.controls, o.x, o.y, curSize.width.toFloat(), curSize.height.toFloat())?.id }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { o -> sel = Geometry.hit(curLayout.controls, o.x, o.y, curSize.width.toFloat(), curSize.height.toFloat())?.id ?: sel },
                        onDrag = { change, d ->
                            change.consume()
                            val w = curSize.width.toFloat(); val h = curSize.height.toFloat()
                            layout = curLayout.copy(controls = curLayout.controls.map {
                                if (it.id == sel) it.copy(x = (it.x + d.x / w).coerceIn(0.02f, 0.98f), y = (it.y + d.y / h).coerceIn(0.02f, 0.98f)) else it
                            })
                        },
                    )
                },
        ) { drawPad(layout, pal, measurer, 0.95f, selected = sel, steer = if (layout.gyro) 0f else null) }

        // floating, draggable toolbar
        val shape = RoundedCornerShape(999.dp)
        Row(
            Modifier.align(Alignment.TopCenter).offset { tb }.padding(top = 6.dp).clip(shape).background(pal.surface).border(1.dp, pal.border, shape)
                .pointerInput(Unit) { detectDragGestures { c, d -> c.consume(); tb = IntOffset(tb.x + d.x.roundToInt(), tb.y + d.y.roundToInt()) } }
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            ToolBtn(R.drawable.ic_layout_grid, null) {}  // drag handle (the whole bar is draggable)
            Box {
                ToolBtn(R.drawable.ic_plus, S.t("add")) { addMenu = true }
                DropdownMenu(addMenu, { addMenu = false }, containerColor = pal.surface) {
                    Templates.all.forEach { t ->
                        DropdownMenuItem(text = { Txt(tplName(t.key), Ty.Label) }, onClick = {
                            val c = t.make("c" + System.nanoTime())
                            layout = layout.copy(controls = layout.controls + c, gyro = layout.gyro || c.type == Ctl.RECENTER || c.type == Ctl.PEDAL)
                            sel = c.id; addMenu = false
                        })
                    }
                }
            }
            ToolBtn(null, "−") { if (sel != null) edit { it.copy(w = (it.w * 0.9f).coerceAtLeast(0.06f), h = if (it.type == Ctl.PEDAL) (it.h * 0.95f).coerceAtLeast(0.3f) else (it.h * 0.9f).coerceAtLeast(0.06f)) } }
            ToolBtn(null, "+") { if (sel != null) edit { it.copy(w = (it.w * 1.1f).coerceAtMost(0.7f), h = if (it.type == Ctl.PEDAL) (it.h * 1.05f).coerceAtMost(1f) else (it.h * 1.1f).coerceAtMost(0.7f)) } }
            ToolBtn(R.drawable.ic_trash, S.t("delete")) { sel?.let { id -> layout = layout.copy(controls = layout.controls.filter { it.id != id }); sel = null } }
            ToolBtn(R.drawable.ic_rotate_ccw, S.t("tilt"), active = layout.gyro) { layout = layout.copy(gyro = !layout.gyro) }
            ToolBtn(R.drawable.ic_pencil, S.t("rename")) { rename = true }
            ToolBtn(R.drawable.ic_check, S.t("save"), accent = true) { onSave(layout) }
            ToolBtn(R.drawable.ic_x, S.t("cancel")) { onCancel() }
        }
    }

    if (rename) {
        var text by remember { mutableStateOf(if (layout.builtin) "" else layout.name) }
        AlertDialog(
            onDismissRequest = { rename = false }, containerColor = pal.surface,
            title = { Txt(S.t("rename"), Ty.Title, color = pal.highlight) },
            text = { OutlinedTextField(text, { text = it.take(30) }, singleLine = true) },
            confirmButton = { PButton(S.t("save"), { if (text.isNotBlank()) layout = layout.copy(name = text.trim()); rename = false }) },
            dismissButton = { PButton(S.t("cancel"), { rename = false }, filled = false) },
        )
    }
}

@Composable
private fun ToolBtn(icon: Int?, label: String?, active: Boolean = false, accent: Boolean = false, onClick: () -> Unit) {
    val p = LocalPalette.current
    val bg = if (accent) p.accent else if (active) p.surfaceAlt else androidx.compose.ui.graphics.Color.Transparent
    val fg = if (accent) p.accentText else p.text
    Box(Modifier.clip(RoundedCornerShape(999.dp)).background(bg).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        if (icon != null) Ic(icon, tint = fg, size = 20.dp) else Txt(label ?: "", Ty.Body, color = fg, bold = true)
    }
}
