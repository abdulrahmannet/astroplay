package net.abdulrahman.astroplay

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class FgConn { Disconnected, Connecting, Connected }

/**
 * Direct link to FlightGear's web server (start FlightGear with `--httpd=8080`).
 *  - reads:  HTTP  GET /json<parent>?d=1  (one request per parent node), falling back to GET /json<leaf>.
 *            Plus WebSocket addListener pushes (ws://host:port/PropertyListener); HTTP polling slows to 1 Hz while pushes arrive.
 *  - writes: WebSocket {"command":"set","nodes":[..],"values":[..]} flushed every 25 ms (40 Hz, only changed values),
 *            HTTP fallback GET /props<leaf>/?value=..&submit=update, optional Telnet (`run pause`) for the pause button.
 * Nothing here throws into the UI. Missing properties simply show "--".
 */
object FlightGearService {
    var conn: FgConn by mutableStateOf(FgConn.Disconnected)
        private set
    var lastError: String by mutableStateOf("")
        private set
    var lastWriteError: String by mutableStateOf("")
        private set
    var transport: String by mutableStateOf("")
        private set

    /** result of [diagnose]: "" | running | ok | ip_mismatch | port_closed | pc_unreachable */
    var diag: String by mutableStateOf("")
        private set

    /** latest raw value of every watched property ("95.2", "true", ...) */
    val values = mutableStateMapOf<String, String>()
    val log = mutableStateListOf<String>()

    @Volatile private var host = ""
    @Volatile private var port = 8080
    @Volatile private var running = false
    @Volatile private var ws: WebSocket? = null
    @Volatile private var lastPush = 0L
    @Volatile private var extra: Set<String> = emptySet()
    @Volatile private var listenerSent: Set<String> = emptySet()
    private val pending = ConcurrentHashMap<String, Any>()
    private val batchOk = ConcurrentHashMap<String, Boolean>()
    private var gen = 0

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder().socketFactory(Link.noDelay)
            .connectTimeout(1200, TimeUnit.MILLISECONDS).readTimeout(1200, TimeUnit.MILLISECONDS).callTimeout(1800, TimeUnit.MILLISECONDS).build()
    }
    private val wsClient: OkHttpClient by lazy { http.newBuilder().callTimeout(0, TimeUnit.MILLISECONDS).readTimeout(0, TimeUnit.MILLISECONDS).build() }

    // ------------------------------------------------------------------ public api
    fun num(path: String): Double? = values[path]?.toDoubleOrNull()
    fun bool(path: String): Boolean? = values[path]?.let { it == "true" || (it.toDoubleOrNull() ?: 0.0) > 0.5 }

    /** live G: pilot z-acceleration x -0.03108095, falling back to /accelerations/nlf */
    fun gForce(): Double? = num(FgPaths.G_PILOT_Z)?.let { FgLogic.gFromZAccel(it) } ?: num(FgPaths.G_NLF)

    fun logLine(s: String) {
        val t = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.ROOT).format(java.util.Date())
        log.add("$t  $s")
        while (log.size > 40) log.removeAt(0)
    }

    fun start(h: String, p: Int) {
        stop()
        if (h.isBlank() || p <= 0) { lastError = "no host"; return }
        host = h.trim(); port = p; running = true; conn = FgConn.Connecting; lastError = ""
        batchOk.clear(); listenerSent = emptySet()
        val g = ++gen
        logLine("connecting to $host:$port")
        Thread({ pollLoop(g) }, "fg-poll").also { it.isDaemon = true; it.start() }
        Thread({ writeLoop(g) }, "fg-write").also { it.isDaemon = true; it.start() }
    }

    fun stop() {
        running = false; gen++
        try { ws?.close(1000, "bye") } catch (_: Exception) {}
        ws = null; pending.clear(); transport = ""
        conn = FgConn.Disconnected; values.clear()
    }

    /** extra properties to read for the currently visible page (the header set is always read) */
    fun watch(paths: Collection<String>) { extra = paths.toSet() }

    /** queue a property write; only the latest value per property is kept (fast sliders never flood the sim) */
    fun set(path: String, value: Any) { if (running) pending[path] = value }

    fun neutral() { set(FgPaths.AILERON, 0.0); set(FgPaths.ELEVATOR, 0.0); set(FgPaths.RUDDER, 0.0) }

    /**
     * Pause needs BOTH /sim/freeze/master and /sim/freeze/clock. After writing we read master back: if FlightGear ignored the
     * write the problem is logged, and when Telnet is enabled in the settings `run pause` is tried as an alternative.
     */
    fun setPause(on: Boolean) {
        FgPaths.PAUSE_PROPS.forEach { set(it, on) }
        Thread({
            try { Thread.sleep(900) } catch (_: InterruptedException) { return@Thread }
            val actual = bool(FgPaths.FREEZE_MASTER)
            if (actual == null) logLine("PAUSE: cannot read ${FgPaths.FREEZE_MASTER} back from FlightGear")
            else if (actual != on) {
                logLine("PAUSE ignored by FlightGear via ${transport.ifEmpty { "HTTP" }} (wanted $on, still $actual)")
                if (Settings.fgTelnetEnabled) telnet("run pause") else logLine("Tip: start FlightGear with --telnet=${Settings.fgTelnetPort} and enable Telnet in settings")
            } else logLine("PAUSE ${if (on) "ON" else "OFF"} confirmed")
        }, "fg-pause").also { it.isDaemon = true; it.start() }
    }

    private fun tcp(h: String, p: Int): Boolean = try { Socket().use { it.connect(InetSocketAddress(h, p), 1200); true } } catch (_: Exception) { false }

    /**
     * Works out WHY FlightGear is not reachable:
     *  ok            - the address answers (then the problem is elsewhere, see the log)
     *  ip_mismatch   - the saved address is stale: the paired PC answers on its AstroPlay port at a different address
     *  port_closed   - the PC answers but FlightGear's web port does not (no --httpd=8080, wrong port, or Windows Firewall)
     *  pc_unreachable- nothing answers at this address (wrong IP, different Wi-Fi, PC asleep)
     */
    fun diagnose() {
        val h = Settings.fgHost.trim(); val p = Settings.fgPort
        diag = "running"
        Thread({
            val pair = Settings.pairing
            val pcHost = pair?.host?.takeIf { it != "127.0.0.1" }
            val r = when {
                h.isBlank() -> "pc_unreachable"
                tcp(h, p) -> "ok"
                pcHost != null && pcHost != h && tcp(pcHost, pair?.wsPort ?: 8765) -> "ip_mismatch"
                tcp(h, pair?.wsPort ?: 8765) -> "port_closed"
                else -> "pc_unreachable"
            }
            diag = r
            logLine("diagnose: $r  ($h:$p)")
        }, "fg-diag").also { it.isDaemon = true; it.start() }
    }

    fun telnet(cmd: String) {
        val h = host; val p = Settings.fgTelnetPort
        Thread({
            try {
                Socket().use { s ->
                    s.connect(InetSocketAddress(h, p), 1500)
                    s.getOutputStream().apply { write("$cmd\r\n".toByteArray()); flush() }
                    Thread.sleep(150)
                }
                logLine("telnet :$p  $cmd")
            } catch (e: Exception) { logLine("telnet :$p failed: ${e.javaClass.simpleName}") }
        }, "fg-telnet").also { it.isDaemon = true; it.start() }
    }

    // ------------------------------------------------------------------ reading
    private class Reply(val code: Int, val body: String?)

    private fun get(url: String): Reply {
        return http.newCall(Request.Builder().url(url).build()).execute().use { r: Response -> Reply(r.code, if (r.isSuccessful) r.body?.string() else null) }
    }

    /** accepts a leaf ({"path":..,"value":..}) or a parent with children (?d=1) */
    private fun parseInto(body: String, out: MutableMap<String, String>) {
        val o = JSONObject(body)
        val ch = o.optJSONArray("children")
        if (ch != null) {
            for (i in 0 until ch.length()) {
                val c = ch.optJSONObject(i) ?: continue
                if (c.has("value")) out[c.optString("path")] = c.opt("value").toString()
            }
        } else if (o.has("value")) out[o.optString("path")] = o.opt("value").toString()
    }

    private fun pollGroup(parent: String, leaves: List<String>) {
        val got = HashMap<String, String>()
        if (batchOk[parent] != false) {
            val r = get("http://$host:$port/json$parent?d=1")
            if (r.body != null) { try { parseInto(r.body, got) } catch (_: Exception) {} }
            batchOk[parent] = leaves.any { got.containsKey(it) }
        }
        for (leaf in leaves) {
            var v = got[leaf]
            if (v == null && batchOk[parent] != true) {
                val r = get("http://$host:$port/json$leaf")
                if (r.body != null) { val m = HashMap<String, String>(); try { parseInto(r.body, m) } catch (_: Exception) {}; v = m[leaf] }
            }
            if (v != null) { if (values[leaf] != v) values[leaf] = v } else values.remove(leaf)
        }
    }

    private fun pollLoop(myGen: Int) {
        var fails = 0
        var tick = 0
        var next = System.nanoTime()
        var lastWsTry = 0L
        while (running && myGen == gen) {
            val pushing = System.nanoTime() - lastPush < 1_500_000_000L
            if (!pushing || tick % 5 == 0 || conn != FgConn.Connected) {
                try {
                    val groups = (FgPaths.BASE_WATCH + extra).distinct().groupBy { FgLogic.parentOf(it) }
                    for ((parent, leaves) in groups) pollGroup(parent, leaves)
                    fails = 0
                    if (conn != FgConn.Connected) { conn = FgConn.Connected; lastError = ""; logLine("connected") }
                } catch (e: Exception) {
                    fails++
                    lastError = e.javaClass.simpleName
                    if (fails >= 3 && conn == FgConn.Connected) { conn = FgConn.Connecting; values.clear(); closeWs(); logLine("connection lost: $lastError") }
                }
            }
            if (conn == FgConn.Connected) {
                if (ws == null && System.nanoTime() - lastWsTry > 2_000_000_000L) { lastWsTry = System.nanoTime(); openWs() }
                syncListeners()
            }
            transport = if (ws != null) "WS" else if (conn == FgConn.Connected) "HTTP" else ""
            tick++
            next += 200_000_000L
            val sleepMs = (next - System.nanoTime()) / 1_000_000L
            if (sleepMs > 0) {
                try { Thread.sleep(sleepMs) } catch (_: InterruptedException) { return }
            } else {
                next = System.nanoTime()
            }
        }
    }

    // ------------------------------------------------------------------ websocket (writes + pushed values)
    private fun openWs() {
        try {
            val req = Request.Builder().url("ws://$host:$port/PropertyListener").build()
            listenerSent = emptySet()
            ws = wsClient.newWebSocket(req, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) { logLine("websocket open") }
                override fun onMessage(webSocket: WebSocket, text: String) {
                    try {
                        val m = HashMap<String, String>()
                        parseInto(text, m)
                        if (m.isNotEmpty()) { lastPush = System.nanoTime(); for ((k, v) in m) if (values[k] != v) values[k] = v }
                    } catch (_: Exception) { }
                }
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { if (webSocket === ws) { ws = null; logLine("websocket closed") } }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { if (webSocket === ws) { ws = null; logLine("websocket failed: ${t.javaClass.simpleName}") } }
            })
        } catch (_: Exception) { ws = null }
    }

    private fun syncListeners() {
        val w = ws ?: return
        val want = (FgPaths.BASE_WATCH + extra).toSet()
        val add = want - listenerSent
        if (add.isNotEmpty() && w.send(FgLogic.addListener(add))) listenerSent = listenerSent + add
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
                if (w != null) { if (!w.send(FgLogic.setBatch(snap))) lastWriteError = "websocket queue full" } else httpFallback(snap)
            } catch (_: Exception) { /* connection problems are handled by the poll loop */ }
        }
    }

    private fun httpFallback(values: Map<String, Any>) {
        for ((path, v) in values) {
            // the trailing slash matters: FlightGear's /props handler strips one character before '?'
            val url = "http://$host:$port/props$path/?value=${FgLogic.httpValue(v)}&submit=update"
            try {
                http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (!r.isSuccessful) { lastWriteError = "HTTP ${r.code} on $path"; logLine("write rejected: HTTP ${r.code} $path") }
                }
            } catch (e: Exception) { lastWriteError = e.javaClass.simpleName }
        }
    }
}
