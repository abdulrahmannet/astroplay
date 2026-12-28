package net.abdulrahman.astroplay

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.min

/**
 * Dual-axis virtual joystick. Reports x (right = +1) and y (UP = +1) in -1..1 and springs smoothly back to the centre
 * on release (the spring animation also reports each frame so the aircraft centres its controls smoothly).
 * It tracks only the first finger that lands on it, so other widgets keep working at the same time (multi-touch).
 */
@Composable
fun JoystickWidget(modifier: Modifier = Modifier, ring: Color, knob: Color, grid: Color, onChange: (x: Float, y: Float) -> Unit) {
    var pos by remember { mutableStateOf(Offset.Zero) }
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
                            val c = Offset(size.width / 2f, size.height / 2f)
                            val travel = min(size.width, size.height) / 2f * 0.7f
                            var d = (ch.position - c) / travel
                            val len = d.getDistance()
                            if (len > 1f) d = d / len
                            pos = Offset(d.x, -d.y)
                            report(pos.x, pos.y)
                        } else {
                            tracked = null
                            val start = pos
                            springJob = scope.launch {
                                animate(1f, 0f, animationSpec = spring(dampingRatio = 0.7f, stiffness = 260f)) { f, _ ->
                                    pos = start * f
                                    report(pos.x, pos.y)
                                }
                                pos = Offset.Zero
                                report(0f, 0f)
                            }
                        }
                        ch.consume()
                    }
                }
            }
        },
    ) {
        val c = center
        val r = min(size.width, size.height) / 2f
        drawCircle(ring.copy(alpha = 0.10f), r, c)
        drawCircle(ring, r - 1.dp.toPx(), c, style = Stroke(2.dp.toPx()))
        drawCircle(grid, r * 0.7f, c, style = Stroke(1.dp.toPx()))
        drawLine(grid, Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1.dp.toPx(), StrokeCap.Round)
        drawLine(grid, Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1.dp.toPx(), StrokeCap.Round)
        val k = Offset(c.x + pos.x * r * 0.7f, c.y - pos.y * r * 0.7f)
        drawCircle(knob.copy(alpha = 0.25f), r * 0.30f, k)
        drawCircle(knob, r * 0.20f, k)
    }
}
