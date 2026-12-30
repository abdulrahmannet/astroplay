package net.abdulrahman.astroplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp

/** One renderer for the game screen, the editor and the small previews. */
fun DrawScope.drawPad(
    layout: PadLayout, pal: Palette, measurer: TextMeasurer, alpha: Float,
    pressed: Set<String> = emptySet(), sticks: Map<String, Pair<Float, Float>> = emptyMap(), dpad: Map<String, Int> = emptyMap(),
    selected: String? = null, steer: Float? = null,
) {
    val W = size.width
    val H = size.height
    for (c in layout.controls) {
        val ctr = Offset(c.x * W, c.y * H)
        val on = c.id in pressed
        val fill = (if (on) pal.pressed else pal.accent).copy(alpha = alpha)
        val ink = if (on) pal.onPressed else pal.accentText
        val r = c.w * H / 2f
        when (c.type) {
            Ctl.BTN, Ctl.TRIG -> { drawCircle(fill, r, ctr); glyph(measurer, c.label, ctr, r, ink) }
            Ctl.PEDAL -> {
                val pw = c.w * H; val ph = c.h * H
                drawRoundRect(fill, Offset(ctr.x - pw / 2, ctr.y - ph / 2), Size(pw, ph), CornerRadius(pw * 0.4f))
                glyph(measurer, c.label, Offset(ctr.x, ctr.y + ph * 0.3f), pw / 2f, ink)
            }
            Ctl.STICK -> {
                drawCircle(pal.surfaceAlt.copy(alpha = alpha), r, ctr)
                drawCircle(pal.border, r, ctr, style = Stroke(2.dp.toPx()))
                val v = sticks[c.id] ?: Pair(0f, 0f)
                val knob = Offset(ctr.x + v.first * r * 0.8f, ctr.y + v.second * r * 0.8f)
                drawCircle(fill, r * 0.45f, knob)
            }
            Ctl.DPAD -> {
                drawCircle(fill, r, ctr)
                val bits = dpad[c.id] ?: 0
                val k = r * 0.16f
                for ((bit, d) in listOf(Btn.DPAD_UP to Offset(0f, -1f), Btn.DPAD_DOWN to Offset(0f, 1f), Btn.DPAD_LEFT to Offset(-1f, 0f), Btn.DPAD_RIGHT to Offset(1f, 0f))) {
                    val p = ctr + d * (r * 0.6f)
                    if (bits and bit != 0) drawCircle(pal.pressed.copy(alpha = alpha), r * 0.3f, p)
                    val perp = Offset(-d.y, d.x)
                    val tip = p + d * (k * 0.5f)
                    val a = p - d * (k * 0.5f) + perp * k
                    val b = p - d * (k * 0.5f) - perp * k
                    val sw = r * 0.09f
                    drawLine(pal.accentText, a, tip, sw, StrokeCap.Round)
                    drawLine(pal.accentText, b, tip, sw, StrokeCap.Round)
                }
            }
            Ctl.RECENTER -> {
                drawCircle(fill, r, ctr)
                drawCircle(ink, r * 0.45f, ctr, style = Stroke(r * 0.12f))
                drawCircle(ink, r * 0.13f, ctr)
            }
        }
        if (c.id == selected) {
            val bw = if (c.type == Ctl.PEDAL) c.w * H else c.w * H
            val bh = if (c.type == Ctl.PEDAL) c.h * H else c.h * H
            drawRoundRect(pal.highlight, Offset(ctr.x - bw / 2 - 6f, ctr.y - bh / 2 - 6f), Size(bw + 12f, bh + 12f), CornerRadius(18f),
                style = Stroke(3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))))
        }
    }
    if (steer != null) {                                   // wheel gauge between the menu row and the recenter button
        val cy = H * 0.265f
        val half = W * 0.12f
        drawRoundRect(pal.border, Offset(W / 2 - half, cy - 3.dp.toPx()), Size(half * 2, 6.dp.toPx()), CornerRadius(3.dp.toPx()))
        drawLine(pal.muted, Offset(W / 2, cy - 7.dp.toPx()), Offset(W / 2, cy + 7.dp.toPx()), 2.dp.toPx())
        drawCircle(pal.accent, 7.dp.toPx(), Offset(W / 2 + steer.coerceIn(-1f, 1f) * half, cy))
    }
}

private fun DrawScope.glyph(m: TextMeasurer, label: String, c: Offset, r: Float, ink: Color) {
    val sw = r * 0.11f
    when (label) {
        "menu" -> for (i in -1..1) drawLine(ink, Offset(c.x - r * 0.4f, c.y + i * r * 0.28f), Offset(c.x + r * 0.4f, c.y + i * r * 0.28f), sw, StrokeCap.Round)
        "view" -> {
            drawRoundRect(ink, Offset(c.x - r * 0.42f, c.y - r * 0.22f), Size(r * 0.55f, r * 0.45f), CornerRadius(sw), style = Stroke(sw))
            drawRoundRect(ink, Offset(c.x - r * 0.12f, c.y - r * 0.40f), Size(r * 0.55f, r * 0.45f), CornerRadius(sw), style = Stroke(sw))
        }
        "guide" -> {
            drawCircle(ink, r * 0.45f, c, style = Stroke(sw))
            drawLine(ink, Offset(c.x - r * 0.2f, c.y - r * 0.2f), Offset(c.x + r * 0.2f, c.y + r * 0.2f), sw, StrokeCap.Round)
            drawLine(ink, Offset(c.x + r * 0.2f, c.y - r * 0.2f), Offset(c.x - r * 0.2f, c.y + r * 0.2f), sw, StrokeCap.Round)
        }
        "" -> {}
        else -> {
            val style = TextStyle(color = ink, fontFamily = ExoFamily, fontWeight = FontWeight.SemiBold, fontSize = (r * (if (label.length > 1) 0.7f else 0.95f)).toSp())
            val t = m.measure(label, style)
            drawText(t, topLeft = Offset(c.x - t.size.width / 2f, c.y - t.size.height / 2f))
        }
    }
}

@Composable
fun LayoutPreview(layout: PadLayout, modifier: Modifier = Modifier, ratio: Float = 2.1f) {
    val pal = LocalPalette.current
    val m = rememberTextMeasurer(32)
    Canvas(modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(12.dp)).background(pal.bg)) {
        drawPad(layout, pal, m, 0.95f)
    }
}
