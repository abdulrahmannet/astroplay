package net.abdulrahman.astroplay

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class FgConn { Disconnected, Connecting, Connected }

data class FgTelemetry(
    val ias: Double? = null, val alt: Double? = null, val hdg: Double? = null, val vsFpm: Double? = null,
    val fuelLbs: Double? = null, val gearPos: Double? = null, val flapPos: Double? = null,
)

/**
 * Talks to FlightGear's built-in web server (start FlightGear with `--httpd=8080`) directly from the phone.
 *  - reads: HTTP GET /json/<property> every 200 ms
 *  - writes: WebSocket ws://host:port/PropertyListener  {"command":"set","nodes":[..],"values":[..]}  flushed every 25 ms (40 Hz, only changed values)
 *    with an HTTP fallback  GET /props/<property>/?value=..&submit=update  when the WebSocket is not available
 * Auto-reconnects forever; no call here can throw into the UI.
 */
object FlightGearService {
    var conn: FgConn by mutableStateOf(FgConn.Disconnected)
        private set
    var telemetry: FgTelemetry by mutableStateOf(FgTelemetry())
        private set
    var lastError: String by mutableStateOf("")
        private set

    @Volatile private var host = ""
    @Volatile private var port = 8080
    @Volatile private var running = false
    @Volatile private var ws: WebSocket? = null
    private val pending = ConcurrentHashMap<String, Any>()
    private var gen = 0

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder().socketFactory(Link.noDelay)
            .connectTimeout(1200, TimeUnit.MILLISECONDS).readTimeout(1200, TimeUnit.MILLISECONDS).callTimeout(1800, TimeUnit.MILLISECONDS).build()
    }
    private val wsClient: OkHttpClient by lazy { http.newBuilder().callTimeout(0, TimeUnit.MILLISECONDS).readTimeout(0, TimeUnit.MILLISECONDS).build() }

    fun start(h: String, p: Int) {
        stop()
        if (h.isBlank()) { lastError = "no host"; return }
        host = h.trim(); port = p; running = true; conn = FgConn.Connecting; lastError = ""
        val g = ++gen
        Thread({ pollLoop(g) }, "fg-poll").also { it.isDaemon = true; it.start() }
        Thread({ writeLoop(g) }, "fg-write").also { it.isDaemon = true; it.start() }
    }

    fun stop() {
        running = false; gen++
        try { ws?.close(1000, "bye") } catch (_: Exception) {}
        ws = null; pending.clear()
        conn = FgConn.Disconnected; telemetry = FgTelemetry()
    }

    /** queue a property write; only the latest value per property is kept (so fast sliders never flood the sim) */
    fun set(path: String, value: Any) { if (running) pending[path] = value }

    fun neutral() { set(FgPaths.AILERON, 0.0); set(FgPaths.ELEVATOR, 0.0); set(FgPaths.RUDDER, 0.0) }

    // ------------------------------------------------------------------ reading (200 ms)
    private fun poll(path: String): Double? {
        val req = Request.Builder().url("http://$host:$port/json$path").build()
        http.newCall(req).execute().use { r: Response ->
            if (!r.isSuccessful) return null
            val body = r.body?.string() ?: return null
            return JSONObject(body).opt("value")?.toString()?.toDoubleOrNull()
        }
    }

    private fun pollLoop(myGen: Int) {
        var fails = 0
        var next = System.nanoTime()
        var lastWsTry = 0L
        while (running && myGen == gen) {
            try {
                val ias = poll(FgPaths.IAS)                        // first request doubles as the connectivity check
                val t = FgTelemetry(
                    ias, poll(FgPaths.ALT), poll(FgPaths.HDG), poll(FgPaths.VS_FPS)?.let { FgLogic.vsFpm(it) },
                    poll(FgPaths.FUEL), poll(FgPaths.GEAR_POS), poll(FgPaths.FLAP_POS),
                )
                telemetry = t
                fails = 0
                if (conn != FgConn.Connected) { conn = FgConn.Connected; lastError = "" }
            } catch (e: Exception) {
                fails++
                lastError = e.javaClass.simpleName
                if (fails >= 3) { telemetry = FgTelemetry(); if (conn == FgConn.Connected) { conn = FgConn.Connecting; closeWs() } }
            }
            if (conn == FgConn.Connected && ws == null && System.nanoTime() - lastWsTry > 2_000_000_000L) { lastWsTry = System.nanoTime(); openWs(myGen) }
            next += 200_000_000L
            val sleepMs = (next - System.nanoTime()) / 1_000_000L
            if (sleepMs > 0) {
                try { Thread.sleep(sleepMs) } catch (_: InterruptedException) { return }
            } else {
                next = System.nanoTime()
            }
        }
    }

    // ------------------------------------------------------------------ writing (25 ms flush = 40 Hz)
    private fun openWs(myGen: Int) {
        try {
            val req = Request.Builder().url("ws://$host:$port/PropertyListener").build()
            ws = wsClient.newWebSocket(req, object : WebSocketListener() {
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { if (webSocket === ws) ws = null }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { if (webSocket === ws) ws = null }
            })
        } catch (_: Exception) { ws = null }
    }

    private fun closeWs() { try { ws?.close(1000, null) } catch (_: Exception) {}; ws = null }

    private fun writeLoop(myGen: Int) {
        while (running && myGen == gen) {
            try { Thread.sleep(25) } catch (_: InterruptedException) { return }
            if (pending.isEmpty() || conn != FgConn.Connected) continue
            val snap = HashMap(pending)
            for ((k, v) in snap) pending.remove(k, v)        // keep anything that changed while we were copying
            try {
                val w = ws
                if (w != null) w.send(FgLogic.setBatch(snap)) else httpFallback(snap)
            } catch (_: Exception) { /* connection problems are handled by the poll loop */ }
        }
    }

    private fun httpFallback(values: Map<String, Any>) {
        for ((path, v) in values) {
            // the trailing slash matters: FlightGear's /props handler strips one character before '?'
            val req = Request.Builder().url("http://$host:$port/props$path/?value=${FgLogic.httpValue(v)}&submit=update").build()
            try { http.newCall(req).execute().close() } catch (_: Exception) {}
        }
    }
}
