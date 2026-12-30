package net.abdulrahman.astroplay

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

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
    val off = Color(0xFF3A444D)
}

fun fgFmt(v: Double?, decimals: Int = 0): String = if (v == null) "--" else String.format(Locale.ROOT, "%.${decimals}f", v)

/** Small read-out tile: label + big number (LTR, monospace). */
@Composable
fun Tile(label: String, value: String, modifier: Modifier = Modifier, small: Boolean = false, color: Color = Hud.green) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier.clip(shape).background(Hud.card).border(1.dp, Hud.border, shape).padding(horizontal = 6.dp, vertical = if (small) 2.dp else 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Txt(label, Ty.Small, color = Hud.muted, mono = true, maxLines = 1)
        Txt(value, if (small) Ty.Label else Ty.Heading, color = color, mono = true, bold = true, maxLines = 1)
    }
}

/**
- Touch button with press/release callbacks (hold = brakes). [led] != null draws a status LED bar (green/amber when ON, dark grey when OFF).
- Labels may contain "\n"; [sub] is a tiny second line.
 */
@Composable
fun HudButton(
    label: String, modifier: Modifier = Modifier, led: Boolean? = null, danger: Boolean = false, warn: Boolean = false, sub: String? = null,
    fill: Boolean = false, onUp: () -> Unit = {}, onDown: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val accent = if (danger) Hud.red else if (warn) Hud.amber else Hud.green
    val on = led == true
    val down by rememberUpdatedState(onDown)
    val up by rememberUpdatedState(onUp)
    Box(
        modifier.clip(shape).background(if (on || fill) accent.copy(alpha = 0.20f) else Hud.card)
            .border(1.5.dp, if (on || danger || fill) accent else Hud.border, shape)
            .pointerInput(Unit) { detectTapGestures(onPress = { down(); try { tryAwaitRelease() } finally { up() } }) },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Txt(label, Ty.Small, color = if (on || fill) accent else if (danger) Hud.red else Hud.text, mono = true, bold = true, maxLines = 2, align = TextAlign.Center)
            if (sub != null) Txt(sub, Ty.Tiny, color = Hud.muted, mono = true, maxLines = 1)
        }
        if (led != null) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).width(26.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (on) accent else Hud.off))
    }
}

/** Top-half arc G meter: -3..+9 G with green / amber / red zones, MAX/MIN memory and RST. */
@Composable
fun GForceGauge(g: Double?, maxG: Double, minG: Double, onReset: () -> Unit, modifier: Modifier = Modifier) {
    val zone = if (g == null) 0 else FgLogic.gZone(g)
    val col = when (zone) { 2 -> Hud.red; 1 -> Hud.amber; else -> Hud.green }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomCenter) {
            Canvas(Modifier.fillMaxWidth().fillMaxHeight()) {
                val lo = -3.0; val hi = 9.0
                val stroke = 7.dp.toPx()
                val d = minOf(size.width - stroke, (size.height - 2f) * 2f - stroke)
                val tl = Offset((size.width - d) / 2f, size.height - d / 2f - stroke / 2f)
                fun seg(a: Double, b: Double, c: Color) {
                    val s = 180f + ((a - lo) / (hi - lo) * 180.0).toFloat()
                    val w = ((b - a) / (hi - lo) * 180.0).toFloat()
                    drawArc(c, s, w, false, tl, Size(d, d), style = Stroke(stroke))
                }
                seg(-3.0, -2.0, Hud.red); seg(-2.0, 0.0, Hud.amber); seg(0.0, 4.5, Hud.green.copy(alpha = 0.85f)); seg(4.5, 7.0, Hud.amber); seg(7.0, 9.0, Hud.red)
                val c = Offset(size.width / 2f, tl.y + d / 2f)
                fun mark(v: Double, color: Color, len: Float, w: Float) {
                    val f = ((v.coerceIn(lo, hi) - lo) / (hi - lo)).toFloat()
                    val a = Math.toRadians(180.0 + f * 180.0)
                    val r1 = d / 2f - stroke * 1.4f; val r0 = r1 - len
                    drawLine(color, Offset(c.x + (r0 * cos(a)).toFloat(), c.y + (r0 * sin(a)).toFloat()), Offset(c.x + (r1 * cos(a)).toFloat(), c.y + (r1 * sin(a)).toFloat()), w, StrokeCap.Round)
                }
                mark(maxG, Hud.muted, 8.dp.toPx(), 2.dp.toPx()); mark(minG, Hud.muted, 8.dp.toPx(), 2.dp.toPx())
                if (g != null) mark(g, col, d / 2f - stroke * 2.2f, 3.dp.toPx())
            }
            Txt(if (g == null) "--" else FgLogic.fmtG(g), Ty.Heading, color = col, mono = true, bold = true, modifier = Modifier.padding(bottom = 2.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Txt("MIN ${FgLogic.fmtG(minG)}", Ty.Tiny, color = Hud.muted, mono = true, maxLines = 1)
            Box(Modifier.clip(RoundedCornerShape(6.dp)).border(1.dp, Hud.border, RoundedCornerShape(6.dp)).clickable(onClick = onReset).padding(horizontal = 6.dp, vertical = 1.dp)) {
                Txt("RST", Ty.Tiny, color = Hud.green, mono = true, bold = true)
            }
            Txt("MAX ${FgLogic.fmtG(maxG)}", Ty.Tiny, color = Hud.muted, mono = true, maxLines = 1)
        }
    }
}

/** Mini artificial horizon (roll + pitch). */
@Composable
fun ArtificialHorizonMini(rollDeg: Double?, pitchDeg: Double?, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = minOf(size.width, size.height) / 2f
        val c = center
        val circle = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c.x - r, c.y - r, c.x + r, c.y + r)) }
        val roll = (rollDeg ?: 0.0).toFloat()
        val pitchPx = ((pitchDeg ?: 0.0).toFloat() / 30f).coerceIn(-1f, 1f) * r
        clipPath(circle) {
            rotate(-roll, c) {
                drawRect(Color(0xFF2B5C8A), Offset(c.x - r * 2, c.y - r * 2 + pitchPx), Size(r * 4, r * 2))              // sky
                drawRect(Color(0xFF7A5230), Offset(c.x - r * 2, c.y + pitchPx), Size(r * 4, r * 2))                      // ground
                drawLine(Color.White, Offset(c.x - r * 2, c.y + pitchPx), Offset(c.x + r * 2, c.y + pitchPx), 2.dp.toPx())
            }
        }
        drawCircle(Hud.border, r, c, style = Stroke(2.dp.toPx()))
        drawLine(Hud.green, Offset(c.x - r * 0.55f, c.y), Offset(c.x - r * 0.18f, c.y), 3.dp.toPx(), StrokeCap.Round)       // fixed aircraft symbol
        drawLine(Hud.green, Offset(c.x + r * 0.18f, c.y), Offset(c.x + r * 0.55f, c.y), 3.dp.toPx(), StrokeCap.Round)
        drawCircle(Hud.green, 3.dp.toPx(), c)
        if (rollDeg == null) drawRoundRect(Hud.bg.copy(alpha = 0.7f), Offset(c.x - r, c.y - r), Size(r * 2, r * 2), CornerRadius(r))
    }
}

/** 0.3..1 alpha pulse for warnings. */
@Composable
fun pulse(): Float {
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(550), RepeatMode.Reverse), label = "a")
    return a
}

/** Thin horizontal slider (also used by the Android settings screen). */
@Composable
fun ThinSlider(value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, modifier: Modifier = Modifier, active: Color, track: Color, onFinish: () -> Unit = {}) {
    val change by rememberUpdatedState(onChange)
    val fin by rememberUpdatedState(onFinish)
    fun frac(x: Float, w: Float) = (x / w).coerceIn(0f, 1f) * (range.endInclusive - range.start) + range.start
    Canvas(
        modifier.height(28.dp)
            .pointerInput(Unit) { detectTapGestures { o -> change(frac(o.x, size.width.toFloat())); fin() } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> change(frac(o.x, size.width.toFloat())) },
                    onDragEnd = { fin() }, onDragCancel = { fin() },
                    onHorizontalDrag = { c, _ -> c.consume(); change(frac(c.position.x, size.width.toFloat())) },
                )
            },
    ) {
        val h = 4.dp.toPx(); val y = size.height / 2f
        val f = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
        drawRoundRect(track, Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h))
        drawRoundRect(active, Offset(0f, y - h / 2), Size(size.width * f, h), CornerRadius(h))
        drawCircle(active, 9.dp.toPx(), Offset(size.width * f, y))
    }
}

/** Compact on/off switch (smaller than the Material one, clear ON/OFF colours). */
@Composable
fun ToggleSwitch(on: Boolean, onChange: (Boolean) -> Unit, active: Color, thumbOn: Color, offTrack: Color, border: Color, thumbOff: Color) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        Modifier.width(40.dp).height(22.dp).clip(shape).background(if (on) active else offTrack).border(1.dp, if (on) active else border, shape).clickable { onChange(!on) },
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.padding(3.dp).size(14.dp).clip(RoundedCornerShape(999.dp)).background(if (on) thumbOn else thumbOff))
    }
}

/** Unicode isolates so numbers / paths / IPs inside Arabic text keep their own direction. */
fun ltr(s: String) = "\u2066$s\u2069"