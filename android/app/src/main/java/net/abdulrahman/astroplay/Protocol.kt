package net.abdulrahman.astroplay

import java.net.URLDecoder
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** XInput/XUSB button bits (identical on the PC side, see PROTOCOL.md). */
object Btn {
    const val DPAD_UP = 0x0001
    const val DPAD_DOWN = 0x0002
    const val DPAD_LEFT = 0x0004
    const val DPAD_RIGHT = 0x0008
    const val START = 0x0010
    const val BACK = 0x0020
    const val L3 = 0x0040
    const val R3 = 0x0080
    const val LB = 0x0100
    const val RB = 0x0200
    const val GUIDE = 0x0400
    const val A = 0x1000
    const val B = 0x2000
    const val X = 0x4000
    const val Y = 0x8000
}

data class PadSnapshot(
    val buttons: Int = 0, val lt: Int = 0, val rt: Int = 0,
    val lx: Int = 0, val ly: Int = 0, val rx: Int = 0, val ry: Int = 0,
) {
    val neutral: Boolean get() = buttons == 0 && lt == 0 && rt == 0 && lx == 0 && ly == 0 && rx == 0 && ry == 0
}

class Ping(val session: Int, val ts: Long)

object Proto {
    const val VERSION = 1
    const val STATE_SIZE = 20
    const val PING_SIZE = 13
    const val MSG_STATE = 1
    const val MSG_RUMBLE = 2
    const val MSG_PING = 3
    const val MSG_PONG = 4

    private fun le(a: ByteArray) = ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN)

    fun packState(out: ByteArray, seq: Int, session: Int, s: PadSnapshot) {
        val b = le(out)
        b.put(0, MSG_STATE.toByte()); b.put(1, 0)
        b.putShort(2, seq.toShort()); b.putInt(4, session)
        b.putShort(8, s.buttons.toShort())
        b.put(10, s.lt.toByte()); b.put(11, s.rt.toByte())
        b.putShort(12, s.lx.toShort()); b.putShort(14, s.ly.toShort())
        b.putShort(16, s.rx.toShort()); b.putShort(18, s.ry.toShort())
    }

    fun packPing(out: ByteArray, session: Int, ts: Long) {
        val b = le(out)
        b.put(0, MSG_PING.toByte()); b.putInt(1, session); b.putLong(5, ts)
    }

    fun parsePong(d: ByteArray): Ping? {
        if (d.size != PING_SIZE || d[0].toInt() != MSG_PONG) return null
        val b = le(d)
        return Ping(b.getInt(1), b.getLong(5))
    }

    /** returns (large, small) motor 0..255 or null */
    fun parseRumble(d: ByteArray): Pair<Int, Int>? =
        if (d.size >= 3 && d[0].toInt() == MSG_RUMBLE) Pair(d[1].toInt() and 0xFF, d[2].toInt() and 0xFF) else null
}

data class Pairing(val host: String, val wsPort: Int, val udpPort: Int, val token: String, val name: String)

object PairingParser {
    /** astroplay://<ip>:<port>?k=<code>&u=<udp>&n=<pc name> */
    fun parse(text: String): Pairing? {
        val t = text.trim()
        if (!t.startsWith("astroplay://")) return null
        val rest = t.removePrefix("astroplay://")
        val q = rest.indexOf('?')
        val hostPort = (if (q < 0) rest else rest.substring(0, q)).trimEnd('/')
        val query = if (q < 0) "" else rest.substring(q + 1)
        val colon = hostPort.lastIndexOf(':')
        if (colon <= 0) return null
        val host = hostPort.substring(0, colon)
        val port = hostPort.substring(colon + 1).toIntOrNull() ?: return null
        val params = query.split('&').filter { it.isNotEmpty() }.associate {
            val i = it.indexOf('=')
            if (i < 0) it to "" else it.substring(0, i) to URLDecoder.decode(it.substring(i + 1), "UTF-8")
        }
        val k = params["k"]?.takeIf { it.isNotEmpty() } ?: return null
        return Pairing(host, port, params["u"]?.toIntOrNull() ?: 8766, k, params["n"] ?: host)
    }
}
