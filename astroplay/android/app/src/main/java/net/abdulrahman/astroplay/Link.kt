package net.abdulrahman.astroplay

import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.LockSupport
import javax.net.SocketFactory

sealed class LinkState {
    data object Idle : LinkState()
    data class Connecting(val attempt: Int) : LinkState()
    data class Connected(val pad: Int, val viaUdp: Boolean, val rttMs: Float?, val usb: Boolean, val pc: String) : LinkState()
    /** code: server close code (4001 bad code, 4002 version, 4003 full, 4004 driver, 4010 kicked) or 0 */
    data class Failed(val code: Int) : LinkState()
}

/**
 * Connection to the PC. WebSocket = handshake, rumble, stats (and input over USB);
 * UDP = input over Wi-Fi once a PONG proves it works (automatic fallback to WebSocket).
 */
object Link {
    var state: LinkState by mutableStateOf(LinkState.Idle)
        private set

    private val main = Handler(Looper.getMainLooper())
    internal val noDelay = object : SocketFactory() {
        private val d = SocketFactory.getDefault()
        private fun cfg(s: Socket) = s.also { it.tcpNoDelay = true }
        override fun createSocket(): Socket = cfg(d.createSocket())
        override fun createSocket(h: String, p: Int): Socket = cfg(d.createSocket(h, p))
        override fun createSocket(h: String, p: Int, a: InetAddress, lp: Int): Socket = cfg(d.createSocket(h, p, a, lp))
        override fun createSocket(a: InetAddress, p: Int): Socket = cfg(d.createSocket(a, p))
        override fun createSocket(a: InetAddress, p: Int, la: InetAddress, lp: Int): Socket = cfg(d.createSocket(a, p, la, lp))
    }
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder().socketFactory(noDelay).pingInterval(5, TimeUnit.SECONDS)
            .connectTimeout(4, TimeUnit.SECONDS).build()
    }

    @Volatile private var ws: WebSocket? = null
    @Volatile private var udp: DatagramSocket? = null
    @Volatile private var gen = 0
    @Volatile private var sender: Thread? = null
    @Volatile private var latest = PadSnapshot()
    @Volatile private var udpOk = false
    @Volatile private var lastUdpPong = 0L
    @Volatile private var session = 0
    @Volatile private var rtt: Float? = null

    private var wantConnected = false
    private var attempt = 0
    private var pairing: Pairing? = null
    private var usb = false

    fun connect(p: Pairing, useUsb: Boolean) {
        teardown()
        pairing = p; usb = useUsb; wantConnected = true; attempt = 0
        open()
    }

    fun disconnect() {
        wantConnected = false
        main.removeCallbacksAndMessages(null)
        ws?.let { try { it.send("{\"t\":\"bye\"}"); it.close(1000, "bye") } catch (_: Exception) {} }
        teardown()
        state = LinkState.Idle
    }

    /** called from the touch/sensor code; cheap and thread-safe */
    fun submit(s: PadSnapshot) {
        latest = s
        LockSupport.unpark(sender)
    }

    // ------------------------------------------------------------------ internals
    private fun open() {
        val p = pairing ?: return
        state = LinkState.Connecting(attempt)
        val host = if (usb) "127.0.0.1" else p.host
        val req = try { Request.Builder().url("ws://$host:${p.wsPort}/").build() } catch (e: Exception) { state = LinkState.Failed(0); return }
        ws = client.newWebSocket(req, listener)
    }

    private fun teardown() {
        gen++
        sender?.let { LockSupport.unpark(it) }
        sender = null
        udp?.close(); udp = null
        udpOk = false; rtt = null
        ws = null
        latest = PadSnapshot()
        Haptics.stop()
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            val p = pairing ?: return
            webSocket.send(JSONObject().put("t", "hello").put("v", Proto.VERSION).put("token", p.token)
                .put("name", Build.MODEL ?: "Android").toString())
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (webSocket !== ws) return
            try {
                val j = JSONObject(text)
                if (j.optString("t") == "welcome") welcomed(webSocket, j.getLong("session").toInt(), j.optInt("pad", 1), j.optInt("udp", pairing?.udpPort ?: 8766))
            } catch (_: Exception) { }
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            if (webSocket === ws) binary(bytes.toByteArray(), false)
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null); down(webSocket, code) }
        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = down(webSocket, code)
        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = down(webSocket, 0)
    }

    private fun welcomed(w: WebSocket, sid: Int, pad: Int, udpPort: Int) {
        val p = pairing ?: return
        session = sid; attempt = 0; udpOk = false; lastUdpPong = 0L
        state = LinkState.Connected(pad, false, null, usb, p.name)
        if (!usb) {
            try { udp = DatagramSocket().also { it.connect(InetSocketAddress(p.host, udpPort)); startUdpReader(it) } } catch (_: Exception) { udp = null }
        }
        val g = ++gen
        sender = Thread({ sendLoop(g, w) }, "astroplay-send").also { it.priority = Thread.MAX_PRIORITY; it.isDaemon = true; it.start() }
    }

    private fun down(w: WebSocket, code: Int) {
        if (w !== ws) return
        teardown()
        if (!wantConnected) return
        if (code in 4001..4010) { wantConnected = false; state = LinkState.Failed(code); return }
        attempt++
        state = LinkState.Connecting(attempt)
        main.postDelayed({ if (wantConnected) open() }, minOf(1000L * attempt, 5000L))
    }

    private fun startUdpReader(s: DatagramSocket) {
        Thread({
            val buf = ByteArray(32)
            while (true) {
                try {
                    val pk = DatagramPacket(buf, buf.size)
                    s.receive(pk)
                    binary(buf.copyOf(pk.length), true)
                } catch (_: Exception) { break }
            }
        }, "astroplay-udp").also { it.isDaemon = true; it.start() }
    }

    private fun binary(d: ByteArray, viaUdp: Boolean) {
        Proto.parseRumble(d)?.let { (l, s) -> Haptics.rumble(l, s); return }
        val pong = Proto.parsePong(d) ?: return
        val ms = (System.nanoTime() - pong.ts) / 1_000_000f
        if (viaUdp) { udpOk = true; lastUdpPong = System.nanoTime() }
        if (viaUdp == udpOk) {
            val prev = rtt
            rtt = if (prev == null) ms else prev * 0.7f + ms * 0.3f
            (state as? LinkState.Connected)?.let { state = it.copy(rttMs = rtt, viaUdp = udpOk) }
        }
    }

    private fun sendLoop(myGen: Int, w: WebSocket) {
        val buf = ByteArray(Proto.STATE_SIZE)
        val ping = ByteArray(Proto.PING_SIZE)
        var seq = 0
        var prev: PadSnapshot? = null
        var lastChange = System.nanoTime()
        var nextPing = 0L
        var nextStats = System.nanoTime() + 2_000_000_000L
        while (myGen == gen) {
            val now = System.nanoTime()
            val s = latest
            if (s != prev) { prev = s; lastChange = now }
            if (udpOk && now - lastUdpPong > 3_000_000_000L) udpOk = false      // UDP went silent -> WebSocket
            Proto.packState(buf, seq++, session, s)
            val u = udp
            if (udpOk && u != null) {
                try { u.send(DatagramPacket(buf, buf.size)) } catch (_: Exception) { udpOk = false }
            } else if (w.queueSize() < 8192) {
                w.send(buf.toByteString())
            }
            if (now >= nextPing) {                                              // latency probe, also keeps probing UDP
                nextPing = now + 1_000_000_000L
                Proto.packPing(ping, session, now)
                if (u != null) try { u.send(DatagramPacket(ping, ping.size)) } catch (_: Exception) {}
                if (!udpOk) w.send(ping.toByteString())
            }
            if (now >= nextStats) {
                nextStats = now + 2_000_000_000L
                rtt?.let { w.send(JSONObject().put("t", "stats").put("rtt", it.toDouble()).toString()) }
            }
            val active = !s.neutral || now - lastChange < 300_000_000L
            LockSupport.parkNanos(if (active) 8_000_000L else 33_000_000L)       // wakes instantly via submit()
        }
    }
}
