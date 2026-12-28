package net.abdulrahman.astroplay

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.roundToInt

data class PadUi(val pressed: Set<String> = emptySet(), val sticks: Map<String, Pair<Float, Float>> = emptyMap(), val dpad: Map<String, Int> = emptyMap())

/** Touch + sensor -> PadSnapshot -> Link. UI state is published for the canvas. */
class Mixer(val logic: PadLogic) {
    var ui by mutableStateOf(PadUi())
        private set
    var steer by mutableFloatStateOf(0f)
        private set
    private var steering = false

    fun start(ctx: Context) {
        ActiveMixer.m = this
        val act = ctx.findActivity()
        if (logic.layout.gyro) {
            steering = Steering.start(ctx, { rotationOf(act) }) { v -> steer = v; push() }
        }
        push()
    }

    fun stop() {
        Steering.stop(); logic.releaseAll(); ui = PadUi()
        Link.submit(PadSnapshot())
        if (ActiveMixer.m === this) ActiveMixer.m = null
    }

    fun setSize(w: Float, h: Float) { logic.width = w; logic.height = h }

    fun down(pid: Long, p: Offset) {
        val c = logic.down(pid, p.x, p.y) ?: return
        if (c.type == Ctl.RECENTER) Steering.recenter()
        Haptics.tap()
        publish()
    }

    fun move(pid: Long, p: Offset) { logic.move(pid, p.x, p.y); publish() }
    fun up(pid: Long) { if (logic.up(pid) != null) publish() }
    fun releaseAll() { logic.releaseAll(); publish() }

    private fun push() = Link.submit(logic.snapshot(if (steering) steer else null))
    private fun publish() {
        ui = PadUi(logic.pressedIds(), logic.stickVectors(), logic.dpadState())
        push()
    }

    private fun rotationOf(a: Activity?): Int =
        if (a == null) SteerMath.ROTATION_90
        else if (Build.VERSION.SDK_INT >= 30) a.display?.rotation ?: SteerMath.ROTATION_90
        else @Suppress("DEPRECATION") a.windowManager.defaultDisplay.rotation
}

object ActiveMixer { @Volatile var m: Mixer? = null }

/** Landscape + immersive + keep-screen-on while a pad is on screen. */
@Composable
fun GameWindow(keepOn: Boolean = Settings.keepOn) {
    val act = LocalContext.current.findActivity() ?: return
    DisposableEffect(Unit) {
        val w = act.window
        act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val ctl = WindowCompat.getInsetsController(w, w.decorView)
        ctl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctl.hide(WindowInsetsCompat.Type.systemBars())
        if (Build.VERSION.SDK_INT >= 28) w.attributes = w.attributes.also { it.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        if (keepOn) w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            ctl.show(WindowInsetsCompat.Type.systemBars())
            w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

@Composable
fun PlayScreen(layout: PadLayout, onExit: () -> Unit) {
    GameWindow()
    val pal = LocalPalette.current
    val ctx = LocalContext.current
    val mixer = remember(layout.id) { Mixer(PadLogic(layout)) }
    val measurer = rememberTextMeasurer(48)
    var menu by remember { mutableStateOf(false) }
    DisposableEffect(mixer) { mixer.start(ctx); onDispose { mixer.stop() } }
    BackHandler { mixer.releaseAll(); menu = true }

    Box(Modifier.fillMaxSize().background(pal.bg)) {
        Canvas(
            Modifier.fillMaxSize()
                .onSizeChanged { mixer.setSize(it.width.toFloat(), it.height.toFloat()) }
                .pointerInput(menu) {
                    if (menu) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Main)
                            for (ch in ev.changes) {
                                val id = ch.id.value
                                if (ch.pressed && !ch.previousPressed) mixer.down(id, ch.position)
                                else if (ch.pressed) mixer.move(id, ch.position)
                                else if (!ch.pressed && ch.previousPressed) mixer.up(id)
                                ch.consume()
                            }
                        }
                    }
                },
        ) {
            val u = mixer.ui
            drawPad(layout, pal, measurer, Settings.opacity, u.pressed, u.sticks, u.dpad, steer = if (layout.gyro) mixer.steer else null)
        }

        Row(Modifier.align(Alignment.TopCenter).padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.clip(RoundedCornerShape(999.dp)).clickable { mixer.releaseAll(); menu = true }.padding(8.dp)) { Ic(R.drawable.ic_x, tint = pal.muted, size = 18.dp) }
            val st = Link.state
            Txt(
                when (st) {
                    is LinkState.Connected -> (if (st.usb) "USB" else if (st.viaUdp) "UDP" else "WS") + (st.rttMs?.let { "  ${"%.0f".format(it)} ms" } ?: "")
                    else -> S.t("not_connected")
                }, Ty.Small, color = pal.muted, mono = st is LinkState.Connected,
            )
        }
    }

    if (menu) {
        AlertDialog(
            onDismissRequest = { menu = false }, containerColor = pal.surface,
            title = { Txt(S.t("paused"), Ty.Title, color = pal.highlight) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (layout.gyro) PButton(S.t("recenter"), { Steering.recenter(); menu = false }, Modifier.fillMaxWidth(), icon = R.drawable.ic_rotate_ccw, filled = false)
                    if (Link.state is LinkState.Connected) PButton(S.t("disconnect"), { Link.disconnect(); menu = false; onExit() }, Modifier.fillMaxWidth(), icon = R.drawable.ic_unplug, filled = false)
                }
            },
            confirmButton = { PButton(S.t("resume"), { menu = false }) },
            dismissButton = { PButton(S.t("exit"), { menu = false; onExit() }, filled = false) },
        )
    }
}
