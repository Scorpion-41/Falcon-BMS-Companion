package com.bmscompanion.desktop

import com.bmscompanion.app.data.mission.LinkMode
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.desktop.bridge.ApiRequest
import com.bmscompanion.desktop.bridge.ApiResponse
import com.bmscompanion.desktop.bridge.Bridge
import com.bmscompanion.desktop.bridge.PcServerPort
import androidx.compose.foundation.layout.fillMaxSize
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.JarURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.zip.GZIPOutputStream

/** A device that used this PC recently. */
data class Device(val address: String, val kind: String, val lastSeen: Long, val requests: Long)

/**
 * The one HTTP server of BMS Companion for Windows (default port 47474, local network):
 * - `/api/...` the mission API for the Android app, browsers and client PCs: answered by [Bridge] when Falcon BMS is on this PC,
 *   or forwarded to the BMS PC when this PC is a client;
 * - `/` the browser version of the app (WebAssembly, runs on the device) with `/assets/...` (the bundled BMS data), when browser access is on.
 */
object PcServer {
    private var server: HttpServer? = null
    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error
    private val _starting = MutableStateFlow(false)
    /** A start was asked for and the port is not held yet (Setup says "Starting…" only then). */
    val starting: StateFlow<Boolean> = _starting
    var port = 0
        private set

    /** Which attempt at holding a port is the current one, so an older one gives up when the port is changed. */
    private var attempt = 0

    private val devices = ConcurrentHashMap<String, Device>()
    // gzipped copies of the app files and bundled data; bounded because /assets can serve thousands of files
    private val gzipCache = object : LinkedHashMap<String, ByteArray>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?): Boolean {
            if (size <= 16) return false
            var bytes = 0L
            for (v in values) bytes += v.size
            return bytes > 16L * 1024 * 1024
        }
    }

    /** When a page of this PC's own (a VR board in OpenKneeboard, a browser) last asked for something. */
    @Volatile private var boardAt = 0L

    /** A VR board or a browser on this PC asked within the last twenty seconds. */
    fun boardSeen(): Boolean = System.currentTimeMillis() - boardAt < 20_000

    /** Somebody besides this program's own window is being served. */
    fun serving(): Boolean = boardSeen() || recentDevices().isNotEmpty()

    /** Forgets the compressed copies of the app's files (made again when a browser asks). */
    fun forget() = synchronized(gzipCache) { gzipCache.clear() }

    /** Devices seen in the last two minutes (this PC itself excluded). */
    fun recentDevices(): List<Device> {
        val cutoff = System.currentTimeMillis() - 120_000
        devices.values.removeIf { it.lastSeen < cutoff }
        return devices.values.sortedBy { it.address }
    }

    /**
     * Starts serving on [port] — and keeps trying until it can.
     *
     * The port is part of every address a pilot has written down: the OpenKneeboard tabs, the browser on the tablet,
     * the shortcut on the laptop. So it is never quietly moved to a free one. Right after an update the old copy can
     * still be holding the port for a few seconds (Windows also keeps a closed socket for a moment), and giving up
     * there would leave the pilot with a dead address and a settings page inviting them to change the port — which
     * would break every address they have. It waits instead, and says so while it waits.
     */
    @Synchronized
    fun start(port: Int) {
        if (server != null && this.port == port) return
        stop()
        _starting.value = true
        attempt++
        val mine = attempt
        if (bind(port)) return
        // the old copy is probably still letting go; keep the port and keep trying, for as long as the page says it waits
        Thread({
            val quick = System.currentTimeMillis() + 60_000
            while (true) {
                Thread.sleep(if (System.currentTimeMillis() < quick) 1_000 else 5_000)
                synchronized(this) {
                    if (mine != attempt) return@Thread
                    if (bind(port)) return@Thread
                }
            }
        }, "port-$port").apply { isDaemon = true }.start()
    }

    /** One attempt at the port. */
    @Synchronized
    private fun bind(port: Int): Boolean = runCatching {
        val s = HttpServer.create(InetSocketAddress(port), 64)
        s.executor = Executors.newFixedThreadPool(16) { r -> Thread(r, "http").apply { isDaemon = true } }
        s.createContext("/") { ex -> handle(ex) }
        s.start()
        server = s
        this.port = port
        PcServerPort.current = port
        _running.value = true
        _starting.value = false
        _error.value = null
        true
    }.getOrElse {
        _running.value = false
        _error.value = "Port $port is in use (${it.message}). Waiting for it — if this is an older copy of BMS Companion " +
            "or the old bridge, closing it is enough; the addresses your devices use stay the same."
        false
    }

    @Synchronized
    fun stop() {
        attempt++ // a retry still waiting for the port gives up
        server?.stop(0)
        server = null
        _running.value = false
        _starting.value = false
    }

    private fun handle(ex: HttpExchange) {
        try {
            val remote = ex.remoteAddress.address.hostAddress
            val path = ex.requestURI.rawPath.let { URLDecoder.decode(it.replace("+", "%2B"), Charsets.UTF_8) }
            val query = ex.requestURI.rawQuery.orEmpty().split('&').filter { it.isNotEmpty() }.associate { kv ->
                val eq = kv.indexOf('=')
                if (eq < 0) URLDecoder.decode(kv, Charsets.UTF_8) to ""
                else URLDecoder.decode(kv.substring(0, eq), Charsets.UTF_8) to URLDecoder.decode(kv.substring(eq + 1), Charsets.UTF_8)
            }
            // no CORS headers (GitHub #1, ethanrich): the browser version and the VR boards are served from this same
            // address, the apps and a linked PC send no Origin, so only another site's page ever needed them
            if (ex.requestMethod == "OPTIONS") return send(ex, ApiResponse(204, "text/plain", ByteArray(0)), cache = false)

            val isLocal = ex.remoteAddress.address.isLoopbackAddress
            if (isLocal) { if (path.startsWith("/api/")) boardAt = System.currentTimeMillis() }
            else {
                val ua = ex.requestHeaders.getFirst("User-Agent").orEmpty()
                val kind = when {
                    ua.contains("Dalvik") || ua.contains("okhttp") -> "Android app"
                    ua.startsWith("Java") -> "BMS Companion (PC)"
                    ua.contains("Mozilla") -> "Browser"
                    else -> "Device"
                }
                devices.compute(remote) { _, d ->
                    Device(remote, if (d != null && d.kind == "Browser" && kind != "Browser") d.kind else kind, System.currentTimeMillis(), (d?.requests ?: 0) + 1)
                }
            }

            when {
                path.startsWith("/api/") -> {
                    crossSiteRefusal(ex)?.let { return send(ex, it, cache = false) }
                    if (path == "/api/assets") return send(ex, assetList(query["dir"].orEmpty()), cache = false)
                    val body = ex.requestBody.readBytes()
                    val resp = when {
                        Bridge.running -> Bridge.handle(ApiRequest(ex.requestMethod, path, query, body, remote))
                        MissionLink.mode.value == LinkMode.REMOTE && MissionLink.host != null -> proxy(ex.requestMethod, ex.requestURI.rawPath + (ex.requestURI.rawQuery?.let { "?$it" } ?: ""), body)
                        else -> ApiResponse.json("""{"error":"BMS Companion on this PC has no mission data source: choose where Falcon BMS runs in the Setup section"}""", 502)
                    }
                    // a map tile is BMS's terrain, the same until BMS is updated: a browser may keep it for a day (MapTiles)
                    val tile = path == "/api/maptile" && resp.status == 200
                    if (tile) ex.responseHeaders.add("Cache-Control", "max-age=86400")
                    send(ex, resp, cache = tile)
                }
                !PcConfig.webEnabled -> send(ex, ApiResponse(200, "text/html; charset=utf-8", statusPage().toByteArray()), cache = false)
                // /kneeboard is the same page, asked for in board layout: an address a kneeboard program cannot
                // mislay the way it can mislay "?kneeboard=1"
                // /kneeboard is the board, /kneeboard/3 is board number three: one address per OpenKneeboard tab
                path == "/" || path == "/index.html" || path == "/kneeboard" -> sendPage(ex, null)
                path.matches(Regex("/kneeboard/[0-9]{1,2}/?")) ->
                    sendPage(ex, boardTitle(path.removePrefix("/kneeboard/").trimEnd('/').toIntOrNull()))
                path == "/icon.png" -> send(ex, ApiResponse(200, "image/png", icon), cache = true)
                path == "/manifest.json" -> send(ex, ApiResponse(200, "application/manifest+json", manifest.toByteArray()), cache = false)
                path.startsWith("/assets/") -> {
                    val rel = path.removePrefix("/assets/")
                    if (".." in rel || rel.split('/').firstOrNull() !in assetRoots) return send(ex, ApiResponse.notFound(), cache = false)
                    // theaters imported on this PC (after 1.4.4): the index and the catalogue merged with them, and
                    // their own files where the app ships none; with nothing imported, exactly the bundled files
                    val merged = com.bmscompanion.desktop.importer.ImportedServe.merged(rel)
                    when {
                        merged != null -> sendBytes(ex, merged, contentType(rel), "merged:$rel")
                        PcServer::class.java.getResource("/$rel") != null -> sendResource(ex, "/$rel", contentType(rel), revalidate = false)
                        else -> com.bmscompanion.desktop.importer.ImportedTheaters.fileFor(rel)
                            ?.let { f -> sendBytes(ex, f.readBytes(), contentType(rel), null) }
                            ?: send(ex, ApiResponse.notFound(), cache = false)
                    }
                }
                ".." !in path -> sendResource(ex, "/webapp$path", contentType(path), revalidate = true)
                else -> send(ex, ApiResponse.notFound(), cache = false)
            }
        } catch (e: Exception) {
            runCatching { send(ex, ApiResponse.json("""{"error":"${e.message?.replace("\"", "'")}"}""", 500), cache = false) }
        } finally {
            ex.close()
        }
    }

    /**
     * Refuses an API call that a web page of another site makes through a browser on this PC or the network
     * (GitHub #1, after ethanrich's pull request): with no login it could read the mission and the screenshots, and
     * post — delete screenshots, write the cartridge, make the kneeboard pages. The apps and a linked PC send no `Origin`; the
     * browser version and the VR boards (OpenKneeboard loads `http://localhost:<port>/kneeboard/<n>`) are this
     * address, so their `Origin` is the `Host` they called. A `Host` that is no IP address and no local network name
     * means another site pointed a name of its own at this PC (DNS rebinding).
     */
    private fun crossSiteRefusal(ex: HttpExchange): ApiResponse? {
        val host = ex.requestHeaders.getFirst("Host").orEmpty()
        val origin = ex.requestHeaders.getFirst("Origin")
        val site = ex.requestHeaders.getFirst("Sec-Fetch-Site")?.lowercase()
        val reason = when {
            host.isNotEmpty() && !isLocalName(host) ->
                "Open BMS Companion by this PC's IP address or its network name ($host is neither)."
            origin != null && !origin.equals("http://$host", ignoreCase = true) -> "Web pages of other sites cannot use BMS Companion's API."
            site == "cross-site" || site == "same-site" -> "Web pages of other sites cannot use BMS Companion's API."
            else -> return null
        }
        return ApiResponse.json("""{"error":"${reason.replace("\"", "'")}"}""", 403)
    }

    /** An IP address or a local network name (gaming-pc, gaming-pc.local, a router's or a VPN's own names), not a web site's domain. */
    private fun isLocalName(host: String): Boolean {
        if (host.startsWith("[")) return true // an IPv6 address
        val name = host.substringBeforeLast(':').lowercase().trimEnd('.')
        return ipv4.matches(name) || '.' !in name || LOCAL_SUFFIXES.any { name.endsWith(it) }
    }

    private val ipv4 = Regex("""\d{1,3}(\.\d{1,3}){3}""")

    /** Names only a home network or a private VPN gives out: no web site can make one of them point at this PC. */
    private val LOCAL_SUFFIXES = listOf(".local", ".lan", ".home", ".home.arpa", ".internal", ".localdomain", ".fritz.box", ".ts.net")

    // fonts: the screen's faces (Barlow), fetched by the browser version before it shows the app
    private val assetRoots = setOf("data", "img", "maps", "charts", "fonts")


    private fun contentType(path: String) = when (path.substringAfterLast('.').lowercase()) {
        "html" -> "text/html; charset=utf-8"
        "js", "mjs" -> "text/javascript; charset=utf-8"
        "wasm" -> "application/wasm"
        "json" -> "application/json; charset=utf-8"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "svg" -> "image/svg+xml"
        "ttf" -> "font/ttf"
        "otf" -> "font/otf"
        "txt" -> "text/plain; charset=utf-8"
        else -> "application/octet-stream"
    }

    /**
     * The tag has to follow the bytes, not the version number. Two builds of one version serve different app files,
     * and tagging them the same told every browser that had already loaded the page that its copy was still current:
     * a rebuilt 1.3.2 went on serving the previous browser version out of cache, however often it was reloaded.
     */
    private val etags = java.util.concurrent.ConcurrentHashMap<String, String>()

    /**
     * The app's page, titled for the board it is serving.
     *
     * OpenKneeboard names a new Web Dashboard tab after the title of the page it loads, and every board is served
     * from the same app — so a stack of five tabs was five lines of "BMS Companion". The title is written into the
     * HTML here rather than by the app once it has started, because by then the tab has already been named.
     */
    private fun sendPage(ex: HttpExchange, title: String?) {
        val bytes = PcServer::class.java.getResourceAsStream("/webapp/index.html")?.use { it.readBytes() }
            ?: return send(ex, ApiResponse.notFound(), cache = false)
        val body = if (title == null) bytes else {
            val safe = title.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            String(bytes, Charsets.UTF_8).replace(Regex("<title>.*?</title>"), "<title>$safe</title>").toByteArray()
        }
        ex.responseHeaders.add("Cache-Control", "no-cache")
        send(ex, ApiResponse(200, "text/html; charset=utf-8", body), cache = false)
    }

    /** "BMS KB 2 (Live map)" — the board number a pilot sees in the address, and what that board is showing. */
    private fun boardTitle(n: Int?): String? {
        if (n == null) return null
        val slot = Bridge.settings.value.Boards?.slots?.firstOrNull { it.n == n } ?: return "BMS KB $n"
        return "BMS KB $n (${com.bmscompanion.app.ui.board.BoardKind.of(slot.kind).label})"
    }

    private fun sendResource(ex: HttpExchange, resource: String, type: String, revalidate: Boolean) {
        fun read() = PcServer::class.java.getResourceAsStream(resource)?.use { it.readBytes() }
        var bytes: ByteArray? = null
        var etag = etags[resource]
        if (etag == null) {
            bytes = read() ?: return send(ex, ApiResponse.notFound(), cache = false)
            etag = "\"${fingerprint(bytes)}\""
            etags[resource] = etag
        }
        if (ex.requestHeaders.getFirst("If-None-Match") == etag) {
            ex.responseHeaders.add("ETag", etag)
            ex.sendResponseHeaders(304, -1)
            return
        }
        val body = bytes ?: read() ?: return send(ex, ApiResponse.notFound(), cache = false)
        ex.responseHeaders.add("ETag", etag)
        // the app files are revalidated with the ETag on every load; the BMS data can be kept for a day
        ex.responseHeaders.add("Cache-Control", if (revalidate) "no-cache" else "max-age=86400")
        send(ex, ApiResponse(200, type, body), cache = true, gzipKey = resource)
    }

    /**
     * Bytes that can change while the program runs (an imported theater's files, the index merged with them): an ETag
     * of their own content, revalidated on every load, so a rebuilt theater is never served from a browser's cache.
     */
    private fun sendBytes(ex: HttpExchange, body: ByteArray, type: String, key: String?) {
        val etag = "\"${fingerprint(body)}\""
        if (ex.requestHeaders.getFirst("If-None-Match") == etag) {
            ex.responseHeaders.add("ETag", etag)
            ex.sendResponseHeaders(304, -1)
            return
        }
        ex.responseHeaders.add("ETag", etag)
        ex.responseHeaders.add("Cache-Control", "no-cache")
        send(ex, ApiResponse(200, type, body), cache = true, gzipKey = key?.let { it + "#" + etag })
    }

    /** Length plus an FNV-1a hash of the bytes: enough to change whenever a file does, and read once per file. */
    private fun fingerprint(bytes: ByteArray): String {
        var hash = -0x340d631b7bdddcdbL
        for (b in bytes) {
            hash = hash xor (b.toLong() and 0xff)
            hash *= 0x100000001b3L
        }
        return "${bytes.size.toString(16)}-${java.lang.Long.toHexString(hash)}"
    }

    private fun send(ex: HttpExchange, r: ApiResponse, cache: Boolean, gzipKey: String? = null) {
        if (!cache) ex.responseHeaders.add("Cache-Control", "no-store")
        ex.responseHeaders.add("Content-Type", r.contentType)
        if (r.status == 204 || r.status == 304) { ex.sendResponseHeaders(r.status, -1); return }
        var body = r.body
        val compressible = !r.contentType.startsWith("image/") && body.size > 1024
        // on this PC itself (the VR boards) packing and unpacking is work twice over for nothing
        if (compressible && !ex.remoteAddress.address.isLoopbackAddress && ex.requestHeaders.getFirst("Accept-Encoding")?.contains("gzip") == true) {
            body = if (gzipKey != null) synchronized(gzipCache) { gzipCache.getOrPut(gzipKey) { gzip(r.body) } } else gzip(r.body, fast = true)
            ex.responseHeaders.add("Content-Encoding", "gzip")
        }
        if (ex.requestMethod == "HEAD") { ex.sendResponseHeaders(r.status, -1); return }
        ex.sendResponseHeaders(r.status, body.size.toLong())
        ex.responseBody.use { it.write(body) }
    }

    /** [fast]: an answer made for one request and read once, several a second in flight; a kept file is packed properly. */
    private fun gzip(b: ByteArray, fast: Boolean = false): ByteArray = ByteArrayOutputStream(b.size / 3).also { out ->
        (if (fast) object : GZIPOutputStream(out, 8192) { init { def.setLevel(java.util.zip.Deflater.BEST_SPEED) } } else GZIPOutputStream(out)).use { it.write(b) }
    }.toByteArray()

    /** Forwards an API call to the BMS PC this PC is a client of. */
    private fun proxy(method: String, pathAndQuery: String, body: ByteArray): ApiResponse = runCatching {
        val c = URL("http://${MissionLink.host}:${MissionLink.port}$pathAndQuery").openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 2500
            c.readTimeout = 125_000 // (the devices have their own, shorter, limits; a page print or a weather series takes its time)
            if (method == "POST") {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body) }
            }
            val code = c.responseCode
            val bytes = (if (code in 200..299) c.inputStream else c.errorStream)?.use { it.readBytes() } ?: ByteArray(0)
            ApiResponse(code, c.contentType ?: "application/json", bytes)
        } finally {
            c.disconnect()
        }
    }.getOrElse { ApiResponse.json("""{"error":"The BMS PC is not answering: ${it.message?.replace("\"", "'")}"}""", 502) }

    /** File names directly inside a bundled data folder (for the browser version's checklist list). */
    private fun assetList(dir: String): ApiResponse {
        if (".." in dir || dir.split('/').firstOrNull() !in assetRoots) return ApiResponse.notFound()
        val names = runCatching {
            val url = PcServer::class.java.classLoader.getResource("$dir/") ?: PcServer::class.java.classLoader.getResource(dir) ?: return@runCatching emptyList()
            when (url.protocol) {
                "file" -> File(url.toURI()).list()?.toList().orEmpty()
                "jar" -> (url.openConnection() as JarURLConnection).apply { useCaches = false }.jarFile.use { jar ->
                    jar.entries().toList().map { it.name }.filter { it.startsWith("$dir/") && it.length > dir.length + 1 }.map { it.removePrefix("$dir/") }.filter { '/' !in it }
                }
                else -> emptyList()
            }
        }.getOrDefault(emptyList())
        return ApiResponse.json(names.joinToString(",", "[", "]") { "\"$it\"" })
    }

    private val manifest =
        """{"name":"BMS Companion","short_name":"BMS Companion","display":"standalone","background_color":"#0a0f14","theme_color":"#0a0f14","start_url":"/","icons":[{"src":"/icon.png","sizes":"192x192","type":"image/png"}]}"""

    private val icon: ByteArray by lazy { renderIcon(192) }

    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    private fun renderIcon(size: Int): ByteArray {
        val scene = androidx.compose.ui.ImageComposeScene(size, size, androidx.compose.ui.unit.Density(size / 108f)) {
            androidx.compose.foundation.Image(androidx.compose.ui.graphics.vector.rememberVectorPainter(AppIcon), null, androidx.compose.ui.Modifier.fillMaxSize())
        }
        return try {
            scene.render().encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)?.bytes ?: ByteArray(0)
        } finally {
            scene.close()
        }
    }

    private fun statusPage(): String {
        val i = if (Bridge.running) Bridge.info() else null
        fun esc(s: String?) = (s ?: "—").replace("&", "&amp;").replace("<", "&lt;")
        return """<!doctype html><html><head><meta name=viewport content='width=device-width'><title>BMS Companion</title>
<style>body{background:#0a0f14;color:#dfe8ef;font:15px system-ui;margin:24px}h1{color:#ffb547}td{padding:4px 12px}.k{color:#8aa}</style></head><body>
<h1>BMS Companion ${esc(AppInfo.version)}</h1><p>Browser access is switched off on this PC. Turn it on in BMS Companion to use the app in this browser.</p><table>
<tr><td class=k>Falcon BMS</td><td>${if (i == null) "not read on this PC" else if (i.bms.running) "running ${esc(i.bms.version)} · ${esc(i.bms.theater)}" else "not running"}</td></tr>
<tr><td class=k>AWACS feed</td><td>${esc(i?.tacview?.state)}</td></tr>
<tr><td class=k>Briefing</td><td>${if (i?.briefing?.available == true) esc(i.briefing.generated) else "not printed yet"}</td></tr>
</table><p class=k>API: /api/info · /api/live · /api/contacts · /api/mission</p></body></html>"""
    }
}
