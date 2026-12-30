package net.abdulrahman.astroplay

import kotlin.math.abs
import kotlin.math.hypot

/**
 * One on-screen control. x,y = centre as a fraction of the canvas width/height;
 * w,h = size as a fraction of the canvas HEIGHT (so circles stay circles on any aspect ratio).
 */
data class Ctl(
    val id: String, val type: String,
    val x: Float, val y: Float, val w: Float, val h: Float,
    val label: String = "", val bit: Int = 0, val axis: String = "",
) {
    companion object {
        const val BTN = "btn"; const val TRIG = "trig"; const val PEDAL = "pedal"
        const val STICK = "stick"; const val DPAD = "dpad"; const val RECENTER = "recenter"
    }
}

/** For built-in layouts [name] is a string key; for custom layouts it is the user's text. */
data class PadLayout(val id: String, val name: String, val builtin: Boolean, val gyro: Boolean, val controls: List<Ctl>)

object Geometry {
    fun hit(cs: List<Ctl>, x: Float, y: Float, W: Float, H: Float): Ctl? {
        for (c in cs.asReversed()) {
            val cx = c.x * W; val cy = c.y * H
            val ok = if (c.type == Ctl.PEDAL) {
                abs(x - cx) <= c.w * H / 2f && abs(y - cy) <= c.h * H / 2f
            } else hypot(x - cx, y - cy) <= c.w * H / 2f * 1.12f
            if (ok) return c
        }
        return null
    }
}

object Builtins {
    private fun btn(id: String, x: Float, y: Float, s: Float, label: String, bit: Int) = Ctl(id, Ctl.BTN, x, y, s, s, label, bit)
    private fun trig(id: String, x: Float, y: Float, s: Float, label: String) = Ctl(id, Ctl.TRIG, x, y, s, s, label, axis = label)
    private fun stick(id: String, x: Float, y: Float, s: Float, axis: String) = Ctl(id, Ctl.STICK, x, y, s, s, axis = axis)
    private fun dpad(x: Float, y: Float, s: Float) = Ctl("dpad", Ctl.DPAD, x, y, s, s)
    private fun pedal(id: String, x: Float, label: String) = Ctl(id, Ctl.PEDAL, x, 0.52f, 0.17f, 0.86f, label, axis = label)
    private fun recenter(x: Float, y: Float) = Ctl("recenter", Ctl.RECENTER, x, y, 0.10f, 0.10f)

    private fun menu() = listOf(
        btn("back", 0.43f, 0.17f, 0.10f, "view", Btn.BACK),
        btn("guide", 0.50f, 0.17f, 0.10f, "guide", Btn.GUIDE),
        btn("start", 0.57f, 0.17f, 0.10f, "menu", Btn.START),
    )

    val game = PadLayout("builtin:game", "layout_game", true, false, listOf(
        trig("lt", 0.07f, 0.16f, 0.19f, "LT"), btn("lb", 0.17f, 0.34f, 0.15f, "LB", Btn.LB),
        trig("rt", 0.93f, 0.16f, 0.19f, "RT"), btn("rb", 0.83f, 0.34f, 0.15f, "RB", Btn.RB),
        dpad(0.12f, 0.72f, 0.38f),
        stick("ls", 0.37f, 0.74f, 0.34f, "L"), stick("rs", 0.64f, 0.74f, 0.34f, "R"),
        btn("l3", 0.45f, 0.46f, 0.10f, "L3", Btn.L3), btn("r3", 0.55f, 0.46f, 0.10f, "R3", Btn.R3),
        btn("y", 0.88f, 0.54f, 0.16f, "Y", Btn.Y), btn("a", 0.88f, 0.86f, 0.16f, "A", Btn.A),
        btn("x", 0.815f, 0.70f, 0.16f, "X", Btn.X), btn("b", 0.945f, 0.70f, 0.16f, "B", Btn.B),
    ) + menu())

    val racing1 = PadLayout("builtin:racing1", "layout_racing1", true, true, listOf(
        btn("lb", 0.065f, 0.16f, 0.13f, "LB", Btn.LB), btn("rb", 0.135f, 0.16f, 0.13f, "RB", Btn.RB),
        btn("y", 0.12f, 0.44f, 0.15f, "Y", Btn.Y), btn("a", 0.12f, 0.76f, 0.15f, "A", Btn.A),
        btn("x", 0.06f, 0.60f, 0.15f, "X", Btn.X), btn("b", 0.18f, 0.60f, 0.15f, "B", Btn.B),
        btn("l3", 0.22f, 0.92f, 0.09f, "L3", Btn.L3), btn("r3", 0.29f, 0.92f, 0.09f, "R3", Btn.R3),
        dpad(0.40f, 0.72f, 0.36f), stick("rs", 0.58f, 0.72f, 0.32f, "R"),
        recenter(0.50f, 0.36f),
        pedal("lt", 0.82f, "LT"), pedal("rt", 0.92f, "RT"),
    ) + menu())

    val racing2 = PadLayout("builtin:racing2", "layout_racing2", true, true, listOf(
        trig("lt", 0.06f, 0.16f, 0.19f, "LT"), btn("lb", 0.15f, 0.34f, 0.15f, "LB", Btn.LB),
        dpad(0.13f, 0.72f, 0.38f),
        btn("l3", 0.46f, 0.56f, 0.09f, "L3", Btn.L3), btn("r3", 0.54f, 0.56f, 0.09f, "R3", Btn.R3),
        recenter(0.50f, 0.36f),
        stick("rs", 0.66f, 0.74f, 0.36f, "R"),
        trig("rt", 0.94f, 0.16f, 0.19f, "RT"), btn("rb", 0.85f, 0.34f, 0.15f, "RB", Btn.RB),
        btn("y", 0.88f, 0.56f, 0.16f, "Y", Btn.Y), btn("a", 0.88f, 0.88f, 0.16f, "A", Btn.A),
        btn("x", 0.815f, 0.72f, 0.16f, "X", Btn.X), btn("b", 0.945f, 0.72f, 0.16f, "B", Btn.B),
    ) + menu())

    val all = listOf(game, racing1, racing2)
}

/** Things the editor can add. */
object Templates {
    class T(val key: String, val make: (id: String) -> Ctl)

    private fun b(label: String, bit: Int, s: Float = 0.15f) = T(label) { Ctl(it, Ctl.BTN, 0.5f, 0.5f, s, s, label, bit) }
    private fun tr(label: String) = T(label) { Ctl(it, Ctl.TRIG, 0.5f, 0.5f, 0.17f, 0.17f, label, axis = label) }

    val all: List<T> = listOf(
        b("A", Btn.A, 0.16f), b("B", Btn.B, 0.16f), b("X", Btn.X, 0.16f), b("Y", Btn.Y, 0.16f),
        b("LB", Btn.LB), b("RB", Btn.RB), tr("LT"), tr("RT"),
        b("L3", Btn.L3, 0.10f), b("R3", Btn.R3, 0.10f),
        b("menu", Btn.START, 0.10f), b("view", Btn.BACK, 0.10f), b("guide", Btn.GUIDE, 0.10f),
        T("dpad") { Ctl(it, Ctl.DPAD, 0.5f, 0.5f, 0.38f, 0.38f) },
        T("lstick") { Ctl(it, Ctl.STICK, 0.5f, 0.5f, 0.34f, 0.34f, axis = "L") },
        T("rstick") { Ctl(it, Ctl.STICK, 0.5f, 0.5f, 0.34f, 0.34f, axis = "R") },
        T("lpedal") { Ctl(it, Ctl.PEDAL, 0.5f, 0.5f, 0.17f, 0.86f, "LT", axis = "LT") },
        T("rpedal") { Ctl(it, Ctl.PEDAL, 0.5f, 0.5f, 0.17f, 0.86f, "RT", axis = "RT") },
        T("recenter") { Ctl(it, Ctl.RECENTER, 0.5f, 0.5f, 0.10f, 0.10f) },
    )
}
