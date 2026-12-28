package net.abdulrahman.astroplay

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Large vertical throttle: stays where you leave it (no spring). value 0..1, bottom = idle. */
@Composable
fun ThrottleSlider(value: Float, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier, fill: Color, warn: Color, track: Color, border: Color) {
    val change by rememberUpdatedState(onValueChange)
    Canvas(
        modifier
            .pointerInput(Unit) { detectTapGestures { o -> change((1f - o.y / size.height).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { o -> change((1f - o.y / size.height).coerceIn(0f, 1f)) },
                    onDrag = { c, _ -> c.consume(); change((1f - c.position.y / size.height).coerceIn(0f, 1f)) },
                )
            },
    ) {
        val rr = CornerRadius(14.dp.toPx())
        drawRoundRect(track, Offset.Zero, size, rr)
        val h = size.height * value.coerceIn(0f, 1f)
        drawRoundRect(if (value >= 0.995f) warn else fill, Offset(0f, size.height - h), Size(size.width, h), rr)
        drawRoundRect(border, Offset.Zero, size, rr, style = Stroke(1.5.dp.toPx()))
        for (t in listOf(0.25f, 0.5f, 0.75f)) {                      // tick marks
            val y = size.height * (1f - t)
            drawLine(border, Offset(0f, y), Offset(size.width * 0.25f, y), 2.dp.toPx())
        }
    }
}

/** Horizontal slider that springs back to the centre on release (rudder / nose-wheel steering). value -1..1, right = +1. */
@Composable
fun CenteringSlider(modifier: Modifier = Modifier, fill: Color, track: Color, border: Color, onChange: (Float) -> Unit) {
    var v by remember { mutableStateOf(0f) }
    val scope = rememberCoroutineScope()
    var springJob: Job? by remember { mutableStateOf(null) }
    val report by rememberUpdatedState(onChange)
    Canvas(
        modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                var tracked: PointerId? = null
                while (true) {
                    val ev = awaitPointerEvent()
                    for (ch in ev.changes) {
                        if (tracked == null && ch.pressed && !ch.previousPressed) { tracked = ch.id; springJob?.cancel() }
                        if (ch.id != tracked) continue
                        if (ch.pressed) {
                            v = ((ch.position.x / size.width) * 2f - 1f).coerceIn(-1f, 1f)
                            report(v)
                        } else {
                            tracked = null
                            val start = v
                            springJob = scope.launch {
                                animate(1f, 0f, animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f)) { f, _ -> v = start * f; report(v) }
                                v = 0f; report(0f)
                            }
                        }
                        ch.consume()
                    }
                }
            }
        },
    ) {
        val rr = CornerRadius(12.dp.toPx())
        drawRoundRect(track, Offset.Zero, size, rr)
        val cx = size.width / 2f
        val x = cx + v * cx
        drawRoundRect(fill, Offset(minOf(cx, x), 0f), Size(kotlin.math.abs(x - cx), size.height), rr)
        drawRoundRect(border, Offset.Zero, size, rr, style = Stroke(1.5.dp.toPx()))
        drawLine(border, Offset(cx, 0f), Offset(cx, size.height), 2.dp.toPx())
    }
}
