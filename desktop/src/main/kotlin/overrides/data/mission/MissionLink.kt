package com.bmscompanion.app.data.mission

import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.serialization.builtins.ListSerializer
import com.bmscompanion.app.data.Repo
import com.bmscompanion.desktop.PcServices
import com.bmscompanion.desktop.bridge.ApiRequest
import com.bmscompanion.desktop.bridge.Bridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.decodeFromString
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.net.URL

/** Connection state shown in the Mission header. */
sealed interface LinkState {
    data object Idle : LinkState
    data object Connecting : LinkState
    data class Online(val host: String) : LinkState
    data class Offline(val host: String, val reason: String) : LinkState
}

data class FoundBridge(val host: String, val port: Int, val name: String, val version: String)

/** PC only: where the bridge runs. */
enum class LinkMode { LOCAL, REMOTE }

/**
 * PC version of the Android MissionLink (same API and polling). Two modes:
 * - [LinkMode.LOCAL] "This PC": Falcon BMS runs on this PC; data comes straight from the built-in [Bridge] (no network).
 * - [LinkMode.REMOTE] "Another PC": connects over the LAN to BMS Companion on the BMS PC, like the Android app.
 */
object MissionLink {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var users = 0

    private val _state = MutableStateFlow<LinkState>(LinkState.Idle)
    val state: StateFlow<LinkState> = _state
    private val _info = MutableStateFlow<BridgeInfo?>(null)
    val info: StateFlow<BridgeInfo?> = _info
    private val _live = MutableStateFlow<Live?>(null)
    val live: StateFlow<Live?> = _live
    private val _contacts = MutableStateFlow<Contacts?>(null)
    val contacts: StateFlow<Contacts?> = _contacts
    private val _mission = MutableStateFlow<MissionData?>(null)
    val mission: StateFlow<MissionData?> = _mission
    private val _bmsFiles = MutableStateFlow<MissionData?>(null)
    /**
     * Falcon BMS's own files as they are now (the printed briefing, the cartridge, BMS's believed route),
     * whatever mode the Mission section is in: what the **Planner** plans from. In BMS briefing mode it is [mission] itself;
     * in Planner mode, where [mission] is the snapshot Populate from Planner took, it is fetched on its own
     * (`/api/mission?source=bms`) whenever those files change.
     */
    val bmsFiles: StateFlow<MissionData?> = _bmsFiles
    private val _pagesRun = MutableStateFlow<PagesUi>(PagesUi())
    val pagesRun: StateFlow<PagesUi> = _pagesRun
    private val _mode = MutableStateFlow(Repo.getString("link_mode")?.let { runCatching { LinkMode.valueOf(it) }.getOrNull() })
    val mode: StateFlow<LinkMode?> = _mode

    data class PagesUi(val running: Boolean = false, val result: PagesRun? = null)

    val host: String? get() = when (_mode.value) {
        LinkMode.LOCAL -> "127.0.0.1"
        LinkMode.REMOTE -> Repo.getString("bridge_host")
        null -> null
    }
    // the port this PC is actually serving on, not the one in the settings: they differ while BMSC_PORT is set,
    // and an address built from the setting then points at nothing (the HTML briefing came up blank that way)
    val port: Int get() = if (_mode.value == LinkMode.LOCAL) com.bmscompanion.desktop.serverPort() else Repo.getInt("bridge_port", 47474)
    private fun base() = host?.let { "http://$it:$port" }

    /** "This PC": read Falcon BMS on this computer (the built-in bridge). */
    fun useThisPc() {
        setMode(LinkMode.LOCAL)
        clearData()
        restart()
    }

    fun setBridge(host: String, port: Int) {
        Repo.putString("bridge_host", host.trim())
        Repo.putInt("bridge_port", port)
        setMode(LinkMode.REMOTE)
        clearData()
        restart()
    }

    fun forget() {
        Repo.putString("bridge_host", null)
        setMode(null)
        stop()
        _state.value = LinkState.Idle
        clearData()
    }

    private fun setMode(m: LinkMode?) {
        Repo.putString("link_mode", m?.name)
        _mode.value = m
    }

    private fun clearData() {
        _mission.value = null; _info.value = null; _live.value = null; _contacts.value = null; _bmsFiles.value = null
    }

    @Volatile private var fastUsers = 0

    /** The AWACS page wants contacts twice a second instead of once. */
    @Synchronized fun fastContacts(on: Boolean) { fastUsers = (fastUsers + if (on) 1 else -1).coerceAtLeast(0) }

    @Synchronized fun acquire() { users++; if (job == null) restart() }
    @Synchronized fun release() { users = (users - 1).coerceAtLeast(0); if (users == 0) stop() }

    @Synchronized private fun stop() { job?.cancel(); job = null }

    @Synchronized private fun restart() {
        job?.cancel()
        job = null
        if (users == 0 || host == null) return
        job = scope.launch { pollLoop() }
    }

    private suspend fun pollLoop() {
        val h = host ?: return
        val local = _mode.value == LinkMode.LOCAL
        _state.value = LinkState.Connecting
        var failures = 0
        var missionVersion = ""
        var bmsVersion = ""
        while (scope.isActive) {
            // nobody can see the app: nothing is asked for until somebody can
            com.bmscompanion.app.data.AppVisible.await()
            val info = runCatching { if (local && Bridge.running) Bridge.info() else get<BridgeInfo>("/api/info") }
            // a poll that was stopped (the page closed) is no lost link: its cancellation must not become the state's reason
            currentCoroutineContext().ensureActive()
            if (info.isFailure) {
                failures++
                var reason = reasonOf(info.exceptionOrNull())
                if (local) {
                    if (!Bridge.running) PcServices.apply()
                    reason = "starting to read Falcon BMS on this PC…"
                }
                if (failures >= 2 || _state.value is LinkState.Connecting) _state.value = LinkState.Offline(h, reason)
                delay(if (local) 1000 else if (failures < 5) 1500 else 4000)
                continue
            }
            failures = 0
            val i = info.getOrThrow()
            _info.value = i
            _state.value = LinkState.Online(h)
            // the plan and BMS's mission-file route are part of the mission too (MissionData.plan / .route), and so is
            // the mode the Mission section is in (1.3.8): a switch, a Populate or "changed since" fetches it again
            val files = "${i.briefing.modified}-${i.briefing.dtcModified}-${i.pages.lastRun?.time ?: 0}-${i.briefing.routeModified}"
            val want = "$files-${i.briefing.planModified}-${modeKey(i)}"
            // a mission of the other mode (a fetch that crossed a switch, or one that failed after it) is never kept
            if (want != missionVersion || _mission.value == null || (_mission.value?.mode == MissionMode.WDP) != i.mission.wdp) {
                runCatching { get<MissionData>("/api/mission") }.onSuccess { _mission.value = it; missionVersion = want }
            }
            // what the Planner plans from: BMS's own files, whatever the mode (in BMS briefing mode that is the mission itself,
            // but never a Planner-mode snapshot still held from before a switch: docs/DATA-STORES.md, "Switching modes")
            if (!i.mission.wdp) {
                val m = _mission.value
                if (m != null && m.mode != MissionMode.WDP && _bmsFiles.value !== m) _bmsFiles.value = m
                bmsVersion = ""
            } else if (files != bmsVersion || _bmsFiles.value == null) {
                runCatching { get<MissionData>("/api/mission?source=bms") }.onSuccess { _bmsFiles.value = it; bmsVersion = files }
            }
            // about two seconds of live data and contacts, as often as the page shown needs them (LivePace); the info call
            // above doubles as the heartbeat
            LivePace.round(
                fast = { fastUsers > 0 },
                live = { runCatching { if (local && Bridge.running) Bridge.liveNow() else get<Live>("/api/live") }.onSuccess { _live.value = it } },
                contacts = { runCatching { if (local && Bridge.running) Bridge.contactsNow() else get<Contacts>("/api/contacts") }.onSuccess { _contacts.value = HostileContacts.filter(it, HostileContacts.on(_info.value)) } },
            )
        }
    }

    private fun reasonOf(e: Throwable?): String = when (e) {
        is SocketTimeoutException -> "timed out: is BMS Companion running on the BMS PC and allowed through the Windows firewall?"
        is java.net.ConnectException -> "connection refused: start BMS Companion on the BMS PC"
        is java.net.UnknownHostException -> "unknown host"
        is IOException -> e.message ?: "network error"
        else -> e?.message ?: "error"
    }

    private suspend inline fun <reified T> get(path: String): T = withContext(Dispatchers.IO) {
        val text = request("GET", path, timeoutMs = 2500)
        Repo.json.decodeFromString<T>(text)
    }

    private fun request(method: String, path: String, timeoutMs: Int, body: ByteArray = ByteArray(0)): String {
        if (_mode.value == LinkMode.LOCAL) {
            val q = path.substringAfter('?', "").split('&').filter { it.contains('=') }
                .associate { java.net.URLDecoder.decode(it.substringBefore('='), Charsets.UTF_8) to java.net.URLDecoder.decode(it.substringAfter('='), Charsets.UTF_8) }
            val r = Bridge.handle(ApiRequest(method, path.substringBefore('?'), q, body))
            val text = r.body.toString(Charsets.UTF_8)
            if (r.status !in 200..299 && r.status != 409) throw IOException(Regex("\"error\"\\s*:\\s*\"([^\"]*)").find(text)?.groupValues?.get(1) ?: "HTTP ${r.status}")
            return text
        }
        val b = base() ?: throw IOException("no BMS PC set")
        val c = URL(b + path).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = timeoutMs
            c.readTimeout = timeoutMs
            c.useCaches = false
            if (method == "POST") {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.setFixedLengthStreamingMode(body.size)
                c.outputStream.use { it.write(body) }
            }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream ?: throw IOException("HTTP $code")
            // Reading to the end and closing (without disconnect) lets HttpURLConnection reuse the keep-alive socket.
            val text = stream.use { it.readBytes().decodeToString() }
            // a refusal is no answer: read as one it gave an empty mission or a PC without Falcon BMS (409 says why in its own shape)
            if (code !in 200..299 && code != 409) throw IOException(Regex("\"error\"\\s*:\\s*\"([^\"]*)").find(text)?.groupValues?.get(1) ?: "HTTP $code")
            return text
        } catch (e: IOException) {
            c.disconnect()
            throw e
        }
    }

    /**
     * What each VR board shows. Read by the boards themselves and by the VR board page on the PC; written only by
     * that page. Null means the PC could not be reached — an empty configuration is a real answer, not a failure.
     */
    /**
     * Opens the kneeboard exporter on the BMS PC and answers with what it said.
     *
     * A shortcut, not an export: html_brief has no headless mode, so this puts its window up where the pilot can
     * press export. From a tablet it is the same window, on the PC across the room.
     */
    suspend fun openKneeboardExporter(): String = withContext(Dispatchers.IO) {
        runCatching {
            val text = request("POST", "/api/kneeboard/open", timeoutMs = 10_000)
            Regex("\"message\"\\s*:\\s*\"(.*?)\"").find(text)?.groupValues?.get(1)?.replace("\\\\", "\\")
                ?: "The exporter was asked to open."
        }.getOrElse { "Could not reach the PC: ${reasonOf(it)}" }
    }

    suspend fun taxiSelection(): TaxiSelection? = runCatching { get<TaxiSelection>("/api/taxi") }.getOrNull()

    /** The radio calls BMS's debug log holds after [since] (`GET /api/radio`); null when the PC cannot be reached. */
    suspend fun radio(since: Long): RadioLog? = runCatching { get<RadioLog>("/api/radio?since=$since") }.getOrNull()

    /** Deleting BMS's old debug logs: the settings (`query` "?on=1&keep=5&days=0"), or `now` to run it (`POST /api/radio/cleanup…`); its answer is shown at once. */
    suspend fun radioCleanup(query: String, now: Boolean = false): PcAnswer<RadioLogStatus> {
        val a = answer("POST", "/api/radio/cleanup" + (if (now) "/now" else query), RadioLogStatus.serializer(), timeoutMs = 30_000)
        a.value?.let { st -> _info.value = _info.value?.copy(radio = st) }
        return a
    }

    /**
     * What the Taxi page is showing, so a VR board can show the same field, runway and spot.
     *
     * The page and the board are different programs, so the choice is kept on the PC and the board asks for it.
     * Nothing is sent unless it has actually changed — the page publishes on every recomposition otherwise.
     */
    private var lastTaxi: String? = null

    fun publishTaxi(airportId: Int, runway: String, outbound: Boolean, spot: Int?) {
        // per mission: the PC forgets a choice made for another mission (Bridge, /api/taxi), so the same one is sent again
        val key = "${_mission.value?.missionKey}/$airportId/$runway/$outbound/$spot"
        if (key == lastTaxi) return
        lastTaxi = key
        val body = Repo.json.encodeToString(
            TaxiSelection.serializer(),
            TaxiSelection(airportId, runway, outbound, spot, System.currentTimeMillis()),
        )
        scope.launch { withContext(Dispatchers.IO) { runCatching { request("POST", "/api/taxi", timeoutMs = 4000, body = body.encodeToByteArray()) } } }
    }

    /** The attack the Planner last worked out, as the PC holds it for the VR boards; null when it cannot be reached. */
    suspend fun attack(): AttackOverlay? = runCatching { get<AttackOverlay>("/api/attack") }.getOrNull()

    /**
     * The Planner's attack, to the PC, where a VR board asks for it — the board is a browser tab of its own and cannot
     * see the Planner. Answers whether the PC took it, so a caller that found it unreachable can try again later.
     */
    suspend fun publishAttack(attack: AttackOverlay): Boolean = withContext(Dispatchers.IO) {
        val body = Repo.json.encodeToString(AttackOverlay.serializer(), attack)
        runCatching { request("POST", "/api/attack", timeoutMs = 4000, body = body.encodeToByteArray()) }.isSuccess
    }

    suspend fun boards(): BoardConfig? = runCatching { get<BoardConfig>("/api/boards") }.getOrNull()

    /** Saves it, and answers with what was stored. */
    suspend fun saveBoards(config: BoardConfig): BoardConfig? = withContext(Dispatchers.IO) {
        runCatching {
            val body = Repo.json.encodeToString(BoardConfig.serializer(), config)
            Repo.json.decodeFromString<BoardConfig>(request("POST", "/api/boards", timeoutMs = 8000, body = body.encodeToByteArray()))
        }.getOrNull()
    }

    /**
     * Turn "make the briefing pages when the briefing is printed" on or off.
     *
     * The setting lives on the BMS PC, but the page that explains it is read on a tablet as often as on the PC, so
     * it can be set from either.
     */
    fun setPagesOnPrint(on: Boolean) {
        scope.launch {
            runCatching { request("POST", "/api/pages/auto?on=" + (if (on) "1" else "0"), timeoutMs = 8_000) }
            runCatching { get<BridgeInfo>("/api/info") }.onSuccess { _info.value = it }
        }
    }

    /** How the briefing pages look and where they go, on the PC for every device: only what is given changes (1.5.1). */
    fun setPagesLook(design: String? = null, dark: Boolean? = null, nightAuto: Boolean? = null, page: Int? = null) {
        val q = listOfNotNull(design?.let { "design=$it" }, dark?.let { "dark=" + if (it) "1" else "0" }, nightAuto?.let { "nightAuto=" + if (it) "1" else "0" }, page?.let { "page=$it" }).joinToString("&")
        // shown at once; the PC's answer follows
        _info.value?.let { i ->
            _info.value = i.copy(pages = i.pages.copy(design = design ?: i.pages.design, dark = dark ?: i.pages.dark, nightAuto = nightAuto ?: i.pages.nightAuto, page = page ?: i.pages.page))
        }
        scope.launch {
            runCatching { request("POST", "/api/pages/look?$q", timeoutMs = 8_000) }
            runCatching { get<BridgeInfo>("/api/info") }.onSuccess { _info.value = it }
        }
    }

    /** Hostile contacts from the live feed on or off, on the PC for every device ([HostileContacts]). */
    fun setHostiles(on: Boolean) {
        scope.launch {
            runCatching { request("POST", "/api/contacts/hostiles?on=" + (if (on) "1" else "0"), timeoutMs = 8_000) }
            runCatching { get<BridgeInfo>("/api/info") }.onSuccess { _info.value = it }
            _contacts.value?.let { c -> _contacts.value = HostileContacts.filter(c, HostileContacts.on(_info.value)) }
        }
    }

    /** Asks the PC to make the briefing pages of the cockpit kneeboard now ([PagesRun]). */
    fun makePages() {
        if (_pagesRun.value.running) return
        _pagesRun.value = PagesUi(running = true, result = _pagesRun.value.result)
        scope.launch {
            val r = runCatching {
                val text = request("POST", "/api/pages/generate", timeoutMs = 95_000)
                Repo.json.decodeFromString<PagesRun>(text)
            }.getOrElse { PagesRun(time = System.currentTimeMillis(), ok = false, message = "Could not reach the BMS PC: ${reasonOf(it)}") }
            _pagesRun.value = PagesUi(running = false, result = r)
            runCatching { get<MissionData>("/api/mission") }.onSuccess { _mission.value = it }
        }
    }


    // ---------- Falcon BMS's own config files ----------

    /**
     * The Config section, which edits Falcon BMS's settings files on the PC.
     *
     * Everything here is read and written on the BMS PC, so a setting can be changed from a tablet for the flight
     * about to start. Nothing is offered until the backup button has been pressed; null means the PC could not be
     * reached, which the page says rather than showing an empty list.
     */

    // ---- Falcon BMS's own weather maps ----

    /**
     * Which theaters have weather this program can read, and — for [theater] only — what each of its four maps
     * currently holds. Only one theater's maps are read, because reading all of them is tens of megabytes.
     */
    suspend fun weatherState(theater: String? = null, withMap: Boolean = false): WeatherState? {
        val q = listOfNotNull(
            theater?.let { "theater=" + it },
            if (withMap) "map=1" else null,
        ).joinToString("&")
        return runCatching { get<WeatherState>("/api/weather" + (if (q.isEmpty()) "" else "?" + q)) }.getOrNull()
    }

    /** Writes a whole painted map — the palette and which entry each cell of the theater holds. */
    suspend fun weatherSetMap(theater: String, model: String, grid: WxMap): WeatherState? =
        postWeatherMap("/api/weather/setmap?theater=" + theater + "&model=" + model, grid)

    /** Copies one theater's four shipped maps aside, once. Nothing may be written until this has been done. */
    suspend fun weatherBackUp(theater: String): WeatherState? = postWeather("/api/weather/backup?theater=" + theater, null)

    /** Writes one weather into one of BMS's four ready-made maps, starting from the untouched original every time (the route `set`, no longer called). */
    suspend fun weatherSet(theater: String, model: String, wx: Wx): WeatherState? =
        postWeather("/api/weather/set?theater=" + theater + "&model=" + model, wx)

    /** Puts one model — or, with an empty model, all four — back exactly as Falcon BMS shipped them. */
    suspend fun weatherRestore(theater: String, model: String = ""): WeatherState? =
        postWeather("/api/weather/restore?theater=" + theater + (if (model.isEmpty()) "" else "&model=" + model), null)

    /**
     * Takes a new copy of the ready-made maps that differ from their copy although this program did not write them (a
     * BMS update), the earlier copy kept in the backup's `Older copies`; with an empty [model], every such map.
     */
    suspend fun weatherRefreshBackup(theater: String, model: String = ""): WeatherState? =
        postWeather("/api/weather/refreshbackup?theater=" + enc(theater) + (if (model.isEmpty()) "" else "&model=" + enc(model)), null)

    // Generated weather: the PC is sent the generator's parameters, never the grid, and runs the same shared model
    // to build the files. Times go as BMS names its update maps, DHHMM.

    /** One generated weather as a map of its own, `Campaign/BMSC <name>.fmap`. */
    suspend fun weatherGenerate(theater: String, name: String, params: com.bmscompanion.app.data.weather.WxGenParams): WeatherState? =
        postWeatherParams("/api/weather/generate?theater=" + enc(theater) + "&name=" + enc(name), params)

    /** A series for Maps Auto Update: the first map as `BMSC <name>.fmap`, then one update map every [stepMin] minutes. */
    suspend fun weatherSeries(
        theater: String,
        name: String,
        params: com.bmscompanion.app.data.weather.WxGenParams,
        from: com.bmscompanion.app.data.weather.CampaignTime,
        to: com.bmscompanion.app.data.weather.CampaignTime,
        stepMin: Int,
    ): WeatherState? = postWeatherParams(
        "/api/weather/series?theater=" + enc(theater) + "&name=" + enc(name) +
            "&from=" + from.fmapName.removeSuffix(".fmap") + "&to=" + to.fmapName.removeSuffix(".fmap") + "&step=" + stepMin,
        params,
    )

    /** Deletes a generated map this program added. */
    suspend fun weatherRemoveGenerated(theater: String, name: String): WeatherState? =
        postWeather("/api/weather/remove?theater=" + enc(theater) + "&name=" + enc(name), null)

    /** Puts back every update map a series wrote over, and deletes the ones that had no original. */
    suspend fun weatherRestoreSeries(theater: String): WeatherState? =
        postWeather("/api/weather/restoreseries?theater=" + enc(theater), null)

    // ---- the pilot's data cartridge, for the Planner's DTC page ----

    /** The cartridge of [callsign] (or of the pilot BMS has selected), whole. */
    suspend fun cartridge(callsign: String? = null): CartridgeState? =
        runCatching { get<CartridgeState>("/api/cartridge" + (callsign?.let { "?callsign=" + enc(it) } ?: "")) }.getOrNull()


    /**
     * Writes the keys the pilot changed into the cartridge as it is on disk now. With [te] (a Tactical Engagement the
     * Planner has open), the steerpoint keys among them also go into that TE's own mission file, which BMS loads over
     * the cartridge in a TE; [CartridgeState.mission] says what happened to it.
     */
    suspend fun cartridgeSave(callsign: String?, edits: List<CartridgeEdit>, te: CampRef? = null, mission: LedgerMission? = null): CartridgeState? =
        postCartridge(
            "/api/cartridge/save" + query(
                callsign?.let { "callsign=" + enc(it) }, te?.let { "te=" + enc(it.theater + "|" + it.file) },
                mission?.let { "for=" + enc(Repo.json.encodeToString(LedgerMission.serializer(), it)) },
            ),
            Repo.json.encodeToString(ListSerializer(CartridgeEdit.serializer()), edits),
        )

    /** The Planner here opened [mission]: in Planner mode another flight is a new mission (`POST /api/mission/opened`). */
    suspend fun missionOpened(mission: LedgerMission, clean: Boolean = false): PcAnswer<MissionSourceInfo> =
        answer(
            "POST", "/api/mission/opened?for=" + enc(Repo.json.encodeToString(LedgerMission.serializer(), mission)) + (if (clean) "&clean=1" else ""),
            MissionSourceInfo.serializer(), timeoutMs = 30_000,
        ).alsoRefreshAll()

    private suspend fun postCartridge(path: String, body: String?): CartridgeState? = withContext(Dispatchers.IO) {
        runCatching {
            Repo.json.decodeFromString<CartridgeState>(request("POST", path, timeoutMs = 15_000, body = body?.encodeToByteArray() ?: ByteArray(0)))
        }.getOrNull()
    }

    // ---- the Planner's integration: campaign files, Upd Kneeboard (docs/PROTOCOL.md) ----
    //
    // (Send to Mission and its /api/plan… calls are gone since 1.3.8: Planner mode's Populate from Planner fills the Mission
    // section instead. The PC still answers those routes for older devices.)
    //
    // Every one of these needs the PC, and each answers a PcAnswer: the value, or the sentence the PC refused with
    // (or why it could not be reached), for the page to show. On "This PC" they call the built-in bridge in-process.

    /** Which kind of device this is, as a plan names the one that sent it. Never a name. */
    val platform: String get() = "PC"

    /** Every theater's campaign folder and its saves; [all] also lists the campaign starts and templates. */
    suspend fun campaignFiles(all: Boolean = false): PcAnswer<CampFiles> =
        answer("GET", "/api/campaign/files" + (if (all) "?all=1" else ""), CampFiles.serializer(), timeoutMs = 30_000)

    /** One save's whole air tasking order, for the flight picker. [theater] is a [CampTheater.name], [file] a [CampFile.name]. */
    suspend fun campaignAto(theater: String, file: String): PcAnswer<CampAto> =
        answer("GET", "/api/campaign/ato?theater=" + enc(theater) + "&file=" + enc(file), CampAto.serializer(), timeoutMs = 30_000)

    /**
     * WDP's ATO Target List of a save: what the flights of [team]'s side are tasked to attack ([CampAtoTargets]);
     * [team] null = the pilot's own team as the PC takes it.
     */
    suspend fun campaignAtoTargets(theater: String, file: String, team: Int? = null): PcAnswer<CampAtoTargets> =
        answer(
            "GET", "/api/campaign/atotargets?theater=" + enc(theater) + "&file=" + enc(file) + (team?.let { "&team=$it" } ?: ""),
            CampAtoTargets.serializer(), timeoutMs = 30_000,
        )

    /** One flight of a save, with its route, loadout and the [Briefing] the PC made of it. [flight] is "num/creator". */
    suspend fun campaignFlight(theater: String, file: String, flight: String): PcAnswer<CampFlight> =
        answer(
            "GET", "/api/campaign/flight?theater=" + enc(theater) + "&file=" + enc(file) + "&flight=" + enc(flight),
            CampFlight.serializer(), timeoutMs = 30_000,
        )

    suspend fun campaignFlight(ref: CampRef): PcAnswer<CampFlight> = campaignFlight(ref.theater, ref.file, ref.flight)

    /** A save's objectives (the start file's), for the DataCard's target list: WDP's Target Selection window. */
    suspend fun campaignObjectives(theater: String, file: String): PcAnswer<CampObjectives> =
        answer("GET", "/api/campaign/objectives?theater=" + enc(theater) + "&file=" + enc(file), CampObjectives.serializer(), timeoutMs = 30_000)

    /** One objective's buildings ([CampObjective.id]), with where each is and the terrain there. */
    suspend fun campaignFeatures(theater: String, file: String, objective: String): PcAnswer<CampFeatures> =
        answer(
            "GET", "/api/campaign/features?theater=" + enc(theater) + "&file=" + enc(file) + "&objective=" + enc(objective),
            CampFeatures.serializer(), timeoutMs = 30_000,
        )

    /**
     * The ground under [points] (north, east feet) in [theater] — a theater-definition name or the app's id; null for the
     * one BMS is set to — from BMS's own height map: the attack pages' target elevation, as WDP's Pop-up reads it.
     */
    suspend fun campaignGround(theater: String?, points: List<Pair<Double, Double>>): PcAnswer<CampGround> {
        // positions to the thousandth of a foot, written out by hand: the browser's number printing is not the JVM's
        fun ft(v: Double): String {
            val m = kotlin.math.round(kotlin.math.abs(v) * 1000.0).toLong()
            return (if (v < 0) "-" else "") + (m / 1000) + "." + (m % 1000).toString().padStart(3, '0')
        }
        val at = points.joinToString(";") { ft(it.first) + "," + ft(it.second) }
        return answer("GET", "/api/campaign/ground?" + (theater?.let { "theater=" + enc(it) + "&" } ?: "") + "at=" + enc(at), CampGround.serializer(), timeoutMs = 15_000)
    }

    /**
     * The Planner Map page's intelligence of a save ([CampMapIntel]: units, search radars, airfield owners, JSTARS), said
     * from [flight]'s side ([team] overrides it). [file] null = the save and flight BMS briefed, in [theater] (else the
     * theater BMS is set to). A 404 is an older PC, or no such save: the page falls back on [CampFlight.airDefences].
     */
    suspend fun campaignMapIntel(theater: String?, file: String?, flight: String?, team: Int? = null): PcAnswer<CampMapIntel> {
        val q = listOfNotNull(
            theater?.let { "theater=" + enc(it) }, file?.let { "file=" + enc(it) }, flight?.let { "flight=" + enc(it) }, team?.let { "team=$it" },
        ).joinToString("&")
        return answer("GET", "/api/campaign/mapintel" + (if (q.isEmpty()) "" else "?$q"), CampMapIntel.serializer(), timeoutMs = 30_000)
    }

    /** Falcon BMS's magnetic variation map of [theater] (null = the one BMS is set to); 404 when the theater has none. */
    suspend fun campaignMagVar(theater: String?): PcAnswer<CampMagVar> =
        answer("GET", "/api/campaign/magvar" + (theater?.let { "?theater=" + enc(it) } ?: ""), CampMagVar.serializer(), timeoutMs = 15_000)

    /**
     * The airfield radios of the theater whose `Stations+Ils.dat` the PC reads for these [theaters] (app ids; BMS's own
     * theater first when it is one of them) or, with none, for airport set [set] ([LiveStations]); 404 from an older PC.
     */
    suspend fun campaignStations(theaters: List<String>, set: String?): PcAnswer<CampStations> {
        val q = listOfNotNull(
            theaters.takeIf { it.isNotEmpty() }?.let { "theater=" + enc(it.joinToString(",")) }, set?.let { "set=" + enc(it) },
        ).joinToString("&")
        return answer("GET", "/api/campaign/stations" + (if (q.isEmpty()) "" else "?$q"), CampStations.serializer(), timeoutMs = 15_000)
    }

    // ---- the Mission section's source: BMS briefing mode or Planner mode (docs/PROTOCOL.md, "Mission source") ----

    /** The mode and Planner mode's snapshot as the PC has them now; [info] carries the same (`BridgeInfo.mission`) on every poll. */
    suspend fun missionSource(): PcAnswer<MissionSourceInfo> =
        answer("GET", "/api/mission/source", MissionSourceInfo.serializer(), timeoutMs = 8_000)

    /**
     * Switches the Mission section to [mode] ([MissionMode.BRIEFING] or [MissionMode.WDP]) on every device at once. It
     * asks nothing; the PC resets what the other mode left from an earlier flight than the current one ([planner]: the
     * flight this device's Planner has open, if any) and says what in `reset`. [info] and [mission] follow at once.
     */
    suspend fun setMissionMode(mode: String, planner: LedgerMission? = null): PcAnswer<MissionSourceInfo> =
        answer(
            "POST", "/api/mission/source" + query("mode=" + enc(MissionMode.wire(mode)), planner?.let { "for=" + enc(Repo.json.encodeToString(LedgerMission.serializer(), it)) }),
            MissionSourceInfo.serializer(), timeoutMs = 30_000,
        ).alsoRefreshAll()

    /** Undo of the cartridge keys the switch at [at] cleared (`SwitchReset.at`); the summary comes back updated. */
    suspend fun undoSwitchReset(at: Long): PcAnswer<MissionSourceInfo> =
        answer("POST", "/api/mission/source/undo?at=$at", MissionSourceInfo.serializer(), timeoutMs = 15_000).alsoRefreshAll()

    /**
     * **Populate from Planner** (Planner mode): the flight the Planner has open ([PopulateSend.ref] and seat) and its attack;
     * the PC takes the cartridge as **saved** — a page with unsaved edits asks first. [PopulateSend.from] is filled in with
     * [platform] when empty. Refused in words ([PcAnswer.error]) in BMS briefing mode, with no flight open, or when the save
     * cannot be read; the snapshot on the PC is then as it was. [info] and [mission] follow at once.
     */
    suspend fun populateFromPlanner(send: PopulateSend): PcAnswer<MissionSourceInfo> {
        val body = Repo.json.encodeToString(PopulateSend.serializer(), if (send.from == null) send.copy(from = platform) else send)
        return answer("POST", "/api/mission/populate", MissionSourceInfo.serializer(), body, timeoutMs = 60_000).alsoRefreshAll()
    }

    /** The part of the poll's key that moves with the mode and Planner mode's snapshot. */
    private fun modeKey(i: BridgeInfo): String =
        "${i.mission.mode}-${i.mission.populated?.at ?: 0}-${i.mission.populated?.changed?.joinToString(",").orEmpty()}"

    /** The mode or the snapshot changed: the info and the mission now, rather than at the next poll. */
    private suspend fun <T> PcAnswer<T>.alsoRefreshAll(): PcAnswer<T> {
        if (reached) {
            runCatching { get<BridgeInfo>("/api/info") }.onSuccess { _info.value = it }
            runCatching { get<MissionData>("/api/mission") }.onSuccess { _mission.value = it }
        }
        return this
    }

    /** The kneeboard pages of the theater BMS is set to, and who made each half now. */
    suspend fun kbState(ac: String = KbAircraft.F16): PcAnswer<KbPrintState> =
        answer("GET", "/api/kbprint/state" + KbAircraft.query(ac).let { if (it.isEmpty()) "" else "?$it" }, KbPrintState.serializer(), timeoutMs = 20_000)

    /** Where a picture of what one half page holds now is fetched from ([fetchBytes]); [side] `L` or `R`, [width] 0 for the PC's default; [ac] whose pages (KbAircraft). */
    fun kbThumbPath(n: Int, side: Char, width: Int = 0, ac: String = KbAircraft.F16) = "/api/kbprint/thumb?n=$n&side=$side" + (if (width > 0) "&w=$width" else "") +
        KbAircraft.query(ac).let { if (it.isEmpty()) "" else "&$it" }

    /** Prints one page file: each half drawn on this device as a 1024x1536 PNG, or left as it is when null. */
    suspend fun kbPrintFile(send: KbFileSend): PcAnswer<KbFileResult> =
        answer("POST", "/api/kbprint/file", KbFileResult.serializer(), Repo.json.encodeToString(KbFileSend.serializer(), send), timeoutMs = 90_000)

    /** Puts BMS's own shipped page back into page file [n], or into every page when [n] is null. */
    suspend fun kbShipped(n: Int? = null, ac: String = KbAircraft.F16): PcAnswer<List<KbFileResult>> =
        answer("POST", "/api/kbprint/shipped?n=" + (n?.toString() ?: "all") + KbAircraft.query(ac).let { if (it.isEmpty()) "" else "&$it" }, ListSerializer(KbFileResult.serializer()), timeoutMs = 90_000)
    // ---- files on the BMS PC, for the Planner's file windows (docs/PROTOCOL.md, "Files on the BMS PC") ----

    /** The Planner's folders on the PC that exist there (the BMS folder, User\Config, the campaign folders, WDP's…) and its drives. */
    suspend fun filesPlaces(): PcAnswer<PcPlaces> = answer("GET", "/api/files/places", PcPlaces.serializer(), timeoutMs = 15_000)

    /**
     * One folder of the PC: its folders, and its files of [types] (extensions without the dot, lower case; every file
     * when empty). [path] is a Windows path or a place (`@bms`, `@config`, `@campaign`, `@datacampaign`, `@wdp`,
     * `@documents`, `@desktop`, `@downloads`, optionally followed by `\sub\folder`); a folder that does not exist is
     * answered with the nearest one above it, and [PcFolder.note] says so.
     */
    suspend fun filesList(path: String, types: List<String> = emptyList()): PcAnswer<PcFolder> =
        answer(
            "GET", "/api/files/list" + query("path=" + enc(path), types.takeIf { it.isNotEmpty() }?.let { "ext=" + enc(it.joinToString(",")) }),
            PcFolder.serializer(), timeoutMs = 25_000,
        )

    /** One file of the PC as it is now, or [PcFileEntry.exists] false for a name that is not there yet. */
    suspend fun filesStat(path: String): PcAnswer<PcFileEntry> =
        answer("GET", "/api/files/stat?path=" + enc(path), PcFileEntry.serializer(), timeoutMs = 15_000)

    /** One file's bytes (base64 in [PcFileData.data]); refused in words for a type the Planner does not use. */
    suspend fun filesRead(path: String): PcAnswer<PcFileData> =
        answer("GET", "/api/files/read?path=" + enc(path), PcFileData.serializer(), timeoutMs = 60_000)

    /**
     * Writes one file on the PC ([base64] its new content): through a temporary file beside it and one move, so a
     * failed write leaves the old file as it was. With [overwrite] false a file that is there already is refused (409).
     */
    suspend fun filesWrite(path: String, base64: String, overwrite: Boolean): PcAnswer<PcFileEntry> =
        answer(
            "POST", "/api/files/write?path=" + enc(path) + "&overwrite=" + (if (overwrite) "1" else "0"), PcFileEntry.serializer(),
            Repo.json.encodeToString(PcFileWrite.serializer(), PcFileWrite(base64)), timeoutMs = 60_000,
        )

    /**
     * Makes a folder on the PC, and any folder above it that is missing, as WDP makes its `DataCards\…` and `Files\…`
     * folders before it opens a file window there. A folder that is there already is answered as it is.
     */
    suspend fun filesMkdir(path: String): PcAnswer<PcFileEntry> =
        answer("POST", "/api/files/mkdir?path=" + enc(path), PcFileEntry.serializer(), timeoutMs = 15_000)

    /**
     * A weather file (an `.fmap` or a `.twx`) read for the Planner's Reload WX: a map's cells, or a campaign's weather
     * settings and the map it flies with at [clock] (campaign milliseconds), see [PcWeather]. [save] names the save
     * beside a `.twx` whose own weather it is asked as (the Planner's card): the PC then says when it is another's.
     */
    suspend fun filesWeather(path: String, clock: Long? = null, save: String? = null): PcAnswer<PcWeather> =
        answer(
            "GET", "/api/files/weather?path=" + enc(path) + (clock?.let { "&clock=$it" } ?: "") + (save?.let { "&save=" + enc(it) } ?: ""),
            PcWeather.serializer(), timeoutMs = 30_000,
        )

    /**
     * A picture file on the PC (`.jpg`, `.png`, `.bmp` or `.dds`) as a PNG this device can decode, scaled down to fit
     * [max] pixels a side: Upd Kneeboard's Browse picture… ([PcPicture]). Refused in words for a file that is not
     * there, not a picture, or a picture the PC cannot read.
     */
    suspend fun filesPicture(path: String, max: Int = PcPicture.MAX): PcAnswer<PcPicture> =
        answer("GET", "/api/files/picture?path=" + enc(path) + "&max=$max", PcPicture.serializer(), timeoutMs = 60_000)

    /** A file of the PC opened in the Files tab ([PcFileView]): its kind, and a text's or HTML page's text. */
    suspend fun filesView(path: String): PcAnswer<PcFileView> =
        answer("GET", "/api/files/view?path=" + enc(path), PcFileView.serializer(), timeoutMs = 60_000)

    /** The weather the mission flies (the Weather tab's Mission weather page, [MissionWeather]; 1.4.0); [query]
     *  `?theater=&save=&flight=` for a flight the Planner has open, `?printed=1` to fall back on the printed briefing. */
    suspend fun missionWeather(query: String = ""): PcAnswer<MissionWeather> =
        answer("GET", "/api/weather/mission" + query, MissionWeather.serializer(), timeoutMs = 30_000)

    /** One of [MissionWeather.frames]' maps, cell by cell ([MissionWxMap]). */
    suspend fun missionWeatherMap(frame: String, query: String = ""): PcAnswer<MissionWxMap> =
        answer("GET", "/api/weather/mission/map?frame=" + enc(frame) + query.removePrefix("?").let { if (it.isEmpty()) "" else "&$it" }, MissionWxMap.serializer(), timeoutMs = 30_000)

    /** Page [page] (0 = the first) of a PDF on the PC, drawn at most [max] px a side. */
    suspend fun filesPdfPage(path: String, page: Int, max: Int = 1600): PcAnswer<PcPicture> =
        answer("GET", "/api/files/pdfpage?path=" + enc(path) + "&page=$page&max=$max", PcPicture.serializer(), timeoutMs = 60_000)

    /**
     * The Planner's own folders on the PC ([PcPlannerFolders]): its folder in the BMS install
     * (`User\BMS Companion Planner`, where the DTC's backups, the saved maps and the DataCards go) and the DataCards
     * folder in use, with the default and whether the pilot chose another.
     */
    suspend fun filesPlanner(): PcAnswer<PcPlannerFolders> =
        answer("GET", "/api/files/planner", PcPlannerFolders.serializer(), timeoutMs = 15_000)

    /**
     * Sets the DataCards folder, as WDP's Settings sets its DataCard directory: [path] a full path on the PC (or a
     * place such as `@documents\Cards`), null or blank for the default. Refused in words for a path the PC will not take.
     */
    suspend fun filesSetDataCards(path: String?): PcAnswer<PcPlannerFolders> =
        answer("POST", "/api/files/planner?datacards=" + enc(path?.trim().orEmpty()), PcPlannerFolders.serializer(), timeoutMs = 15_000)

    /** The Planner's settings the PC keeps because it acts on them (`GET /api/planner/settings`; an older PC: 404). */
    suspend fun plannerSettings(): PcAnswer<PlannerPcSettings> =
        answer("GET", "/api/planner/settings", PlannerPcSettings.serializer(), timeoutMs = 8_000)

    /** The Falcon BMS installs on the PC and the active one (1.4.1, `GET /api/bms/installs`; an older PC: 404). */
    suspend fun bmsInstalls(refresh: Boolean = false): PcAnswer<BmsInstallList> =
        answer("GET", "/api/bms/installs" + (if (refresh) "?refresh=1" else ""), BmsInstallList.serializer(), timeoutMs = 10_000)

    /** A change of the installs: [op] `active`/`add`/`remove`/`label` with [args] (`id`, `path`, `label`); `/api/info` is read again after it. */
    suspend fun bmsInstallsChange(op: String, args: Map<String, String>): PcAnswer<BmsInstallList> {
        val q = args.entries.joinToString("&") { it.key + "=" + enc(it.value) }
        val a = answer("POST", "/api/bms/installs/$op" + (if (q.isEmpty()) "" else "?$q"), BmsInstallList.serializer(), timeoutMs = 30_000)
        runCatching { get<BridgeInfo>("/api/info") }.onSuccess { _info.value = it }
        return a
    }

    /** Start each opened mission with clean lines, PPTs and Open 1/2 steerpoints on or off (`POST /api/planner/settings?cleanOpened=1|0`). */
    suspend fun setCleanOpened(on: Boolean): PcAnswer<PlannerPcSettings> =
        answer("POST", "/api/planner/settings?cleanOpened=" + (if (on) "1" else "0"), PlannerPcSettings.serializer(), timeoutMs = 8_000)

    /** The pilot's noteboards for the mission now (`GET /api/notes`, 1.4.1; an older PC: 404). */
    suspend fun notes(): PcAnswer<NotesState> = answer("GET", "/api/notes", NotesState.serializer(), timeoutMs = 8_000)

    /** Keeps the noteboards on the PC for the mission they name (`POST /api/notes`); answers the mission now's. */
    suspend fun saveNotes(doc: NotesDoc): PcAnswer<NotesState> =
        answer("POST", "/api/notes", NotesState.serializer(), Repo.json.encodeToString(NotesDoc.serializer(), doc), timeoutMs = 8_000)

    /** An opt-in feature the PC keeps for every device (after 1.4.4): [name] `vrPen` or `icpKeys`; `/api/info` is read again after it. */
    suspend fun setOptIn(name: String, on: Boolean): PcAnswer<PcOptIns> {
        val a = answer("POST", "/api/optins?$name=" + (if (on) "1" else "0"), PcOptIns.serializer(), timeoutMs = 8_000)
        runCatching { get<BridgeInfo>("/api/info") }.onSuccess { _info.value = it }
        return a
    }

    // ---------- importing a theater (after 1.4.4, Setup → Theaters; docs/PROTOCOL.md "Importing a theater") ----------

    /** Every theater of the PC's Falcon BMS with what the app has for it, and the import running now. */
    suspend fun theaterImports(): PcAnswer<TheaterImportState> =
        answer("GET", "/api/theaters/import", TheaterImportState.serializer(), timeoutMs = 10_000)

    /** Starts importing theater [name] (as Falcon BMS names it) on the PC. */
    suspend fun startImport(name: String): PcAnswer<PcDone> =
        answer("POST", "/api/theaters/import?name=" + enc(name), PcDone.serializer(), timeoutMs = 10_000)

    suspend fun cancelImport(): PcAnswer<PcDone> = answer("POST", "/api/theaters/import/cancel", PcDone.serializer(), timeoutMs = 10_000)

    /** Removes the imported theater [id] from the PC (only the importer's own folder); `/api/info` is read again after it. */
    suspend fun removeImport(id: String): PcAnswer<PcDone> {
        val a = answer("POST", "/api/theaters/remove?id=" + enc(id), PcDone.serializer(), timeoutMs = 30_000)
        runCatching { get<BridgeInfo>("/api/info") }.onSuccess { _info.value = it }
        return a
    }

    /** Writes the last import log of theater [id] (a zip) to [path] on the PC (chosen with `PcFiles.save`, which asked before replacing a file). */
    suspend fun saveImportLog(id: String, path: String): PcAnswer<PcDone> =
        answer("POST", "/api/theaters/savelog?id=" + enc(id) + "&path=" + enc(path) + "&overwrite=1", PcDone.serializer(), timeoutMs = 30_000)

    /** The ICP keypad's presses after [since] (-1: none, only `last`); [watch] keeps the PC reading the keys ([IcpKeysState]). */
    suspend fun icpKeys(since: Long, watch: Boolean): PcAnswer<IcpKeysState> =
        answer("GET", "/api/icpkeys?since=$since" + (if (watch) "&watch=1" else ""), IcpKeysState.serializer(), timeoutMs = 4_000)

    /** Waits (up to 10 s on the PC) for the input that becomes ICP key [key]'s. */
    suspend fun icpLearn(key: String): PcAnswer<IcpKeysState> =
        answer("POST", "/api/icpkeys/learn?key=$key", IcpKeysState.serializer(), timeoutMs = 15_000)

    /** Takes [key]'s input away (`all`: every key's). */
    suspend fun icpClear(key: String): PcAnswer<IcpKeysState> =
        answer("POST", "/api/icpkeys/clear?key=$key", IcpKeysState.serializer(), timeoutMs = 8_000)

    /** The planning the PC keeps for every device (`GET /api/planner/state`, 1.4.2; [PlannerSync]). */
    suspend fun plannerState(): PcAnswer<PlannerStateAll> = answer("GET", "/api/planner/state", PlannerStateAll.serializer(), timeoutMs = 8_000)

    /** The Mission section's values changed after [since] on the PC (`GET /api/sync`, 1.4.2; [MissionSync]). */
    suspend fun syncGet(since: Long, prefix: String? = null): PcAnswer<SyncAnswer> =
        answer("GET", "/api/sync?since=$since" + (prefix?.let { "&prefix=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: ""), SyncAnswer.serializer(), timeoutMs = 8_000)

    /** This device's changes of the Mission section, posted (`POST /api/sync`). */
    suspend fun syncPost(p: SyncPost): PcAnswer<SyncAnswer> =
        answer("POST", "/api/sync", SyncAnswer.serializer(), Repo.json.encodeToString(SyncPost.serializer(), p), timeoutMs = 8_000)

    /** One change of the planning, posted (`POST /api/planner/state`); answers whether the PC kept it, else the PC's. */
    suspend fun postPlannerState(p: PlannerStatePost): PcAnswer<PlannerStateAll> =
        answer("POST", "/api/planner/state", PlannerStateAll.serializer(), Repo.json.encodeToString(PlannerStatePost.serializer(), p), timeoutMs = 8_000)

    /** The opened mission's leftovers: ask, clean or keep (`POST /api/planner/settings?openedLeftovers=…`, 1.4.1; `PlannerPcSettings.ASK`…). */
    suspend fun setOpenedLeftovers(choice: String): PcAnswer<PlannerPcSettings> =
        answer("POST", "/api/planner/settings?openedLeftovers=$choice", PlannerPcSettings.serializer(), timeoutMs = 8_000)


    private suspend fun <T> answer(method: String, path: String, serializer: KSerializer<T>, body: String? = null, timeoutMs: Int = 20_000): PcAnswer<T> =
        withContext(Dispatchers.IO) {
            runCatching { exchange(method, path, timeoutMs, body?.encodeToByteArray() ?: ByteArray(0)) }.fold(
                onSuccess = { (status, text) -> PcAnswer.read(status, text) { Repo.json.decodeFromString(serializer, it) } },
                onFailure = {
                    PcAnswer.unreachable(
                        if (_mode.value == LinkMode.LOCAL) "BMS Companion could not do that: ${it.message ?: it::class.simpleName}"
                        else "Could not reach the BMS PC: ${reasonOf(it)}",
                    )
                },
            )
        }

    /**
     * One request whose status and body are both kept, whatever the status: the Planner's routes refuse in words.
     * On "This PC" it is the built-in bridge, called in-process like [request] does.
     */
    private fun exchange(method: String, path: String, timeoutMs: Int, body: ByteArray = ByteArray(0)): Pair<Int, String> {
        if (_mode.value == LinkMode.LOCAL) {
            val q = path.substringAfter('?', "").split('&').filter { it.contains('=') }
                .associate { java.net.URLDecoder.decode(it.substringBefore('='), Charsets.UTF_8) to java.net.URLDecoder.decode(it.substringAfter('='), Charsets.UTF_8) }
            val r = Bridge.handle(ApiRequest(method, path.substringBefore('?'), q, body))
            return r.status to r.body.toString(Charsets.UTF_8)
        }
        val b = base() ?: throw IOException("no BMS PC set")
        val c = URL(b + path).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = timeoutMs.coerceAtMost(5_000)
            c.readTimeout = timeoutMs
            c.useCaches = false
            if (method == "POST") {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.setFixedLengthStreamingMode(body.size)
                c.outputStream.use { it.write(body) }
            }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            return code to (stream?.use { it.readBytes().decodeToString() } ?: "")
        } catch (e: IOException) {
            c.disconnect()
            throw e
        }
    }

    /** "?a=1&b=2" from the parts that are there, or nothing. */
    private fun query(vararg parts: String?): String = parts.filterNotNull().joinToString("&").let { if (it.isEmpty()) "" else "?$it" }

    /** The one-line answer a POST route gives back: {"message":"..."}. */
    private fun messageOf(text: String): String? =
        Regex("\"message\"\\s*:\\s*\"(.*?)\"").find(text)?.groupValues?.get(1)

    /**
     * Presses one multi-function display button in the cockpit: side `L` or `R`, button 1-20.
     *
     * The press is injected on the BMS PC and only while Falcon BMS is the window in front, so the answer is
     * worth showing: a tap that did nothing because BMS was behind a browser has to say so, or a pilot will go
     * on tapping a dead button.
     */
    suspend fun pressOsb(side: Char, n: Int): String = withContext(Dispatchers.IO) {
        runCatching {
            val text = request("POST", "/api/mfd/osb?side=$side&n=$n", timeoutMs = 4_000)
            messageOf(text) ?: "Pressed."
        }.getOrElse { "Could not reach the PC." }
    }
    /** Whether Falcon BMS is exporting the cockpit displays, and which ones this cockpit has. */
    suspend fun rttState(): RttState? = runCatching { get<RttState>("/api/rtt") }.getOrNull()

    /** What the MFD rockers are bound to in the pilot's key file; null from a PC that does not say. */
    suspend fun mfdBindings(): MfdBindings? = runCatching { get<MfdBindings>("/api/mfd/keys") }.getOrNull()

    /** Switches the display export on in Falcon BMS's own config, through the backed-up Config path. */
    suspend fun setRtt(on: Boolean): CfgState? = postState("/api/rtt/enable?on=" + (if (on) "1" else "0"))

    /** Where one display's current picture is fetched from. [width] 0 leaves it at the size BMS exports. */
    fun rttImagePath(display: String, width: Int = 0) = "/api/rtt/img?d=" + display + (if (width > 0) "&w=" + width else "")

    /**
     * One display's next picture, or `RttFrame(since, null)` when it has not changed since [since].
     *
     * On this PC it is never encoded at all: the reader hands over the bytes BMS wrote and Skia wraps them as they
     * are, so the window costs a copy of two small rectangles and nothing else. Reading another PC goes over the
     * network like a phone does.
     */
    suspend fun rttFrame(display: String, width: Int, since: Long): RttFrame? = withContext(Dispatchers.IO) {
        if (_mode.value != LinkMode.LOCAL) return@withContext rttFrameOverHttp(display, width, since) { fetchBytes(it, timeoutMs = 4000) }
        runCatching {
            val d = com.bmscompanion.desktop.bridge.RttTextures.Display.of(display) ?: return@runCatching null
            val f = com.bmscompanion.desktop.bridge.RttTextures.frame(d) ?: return@runCatching null
            if (f.tag == since) RttFrame(since, null)
            else RttFrame(f.tag, android.graphics.Bitmap(com.bmscompanion.desktop.bridge.RttTextures.image(f).toComposeImageBitmap()))
        }.getOrNull()
    }

    /** Rocks one of an MFD's corner switches (`brt` or `gain`); SYM and CON have no key in Falcon BMS. */
    suspend fun pressRocker(side: Char, which: String, up: Boolean): String = withContext(Dispatchers.IO) {
        runCatching {
            val text = request("POST", "/api/mfd/rocker?side=$side&which=$which&dir=" + (if (up) "up" else "down"), timeoutMs = 4_000)
            messageOf(text) ?: "Pressed."
        }.getOrElse { "Could not reach the PC." }
    }

    /** Presses ([start]) or lets go of one MFD rocker half for as long as it is held (BMS 4.38.2's press-and-hold rockers). */
    suspend fun holdRocker(side: Char, which: String, up: Boolean, start: Boolean): String = withContext(Dispatchers.IO) {
        runCatching {
            val text = request("POST", "/api/mfd/rocker?side=$side&which=$which&dir=" + (if (up) "up" else "down") + "&hold=" + (if (start) "start" else "end"), timeoutMs = 12_000)
            messageOf(text).orEmpty()
        }.getOrElse { "Could not reach the PC." }
    }

    suspend fun cfgState(): CfgState? = runCatching { get<CfgState>("/api/cfg") }.getOrNull()

    /** Every line a profile actually holds. These are the settings the page lists first. */
    suspend fun cfgLines(kind: String, profile: Int): CfgFile? =
        runCatching { get<CfgFile>("/api/cfg/lines?kind=$kind&profile=$profile") }.getOrNull()

    /** Takes the copy that unlocks the page, and lays down the three profiles. */
    suspend fun cfgBackUp(): CfgState? = postState("/api/cfg/backup")

    /** Makes a profile the one BMS reads. */
    suspend fun cfgSelect(kind: String, profile: Int): CfgState? = postState("/api/cfg/select?kind=$kind&profile=$profile")

    /** Sets one setting, or clears it back to BMS's default with a null [value]. */
    suspend fun cfgSet(kind: String, profile: Int, key: String, value: String?): CfgFile? =
        postFile("/api/cfg/set?kind=$kind&profile=$profile&key=$key", value)

    /** Copies one profile's settings onto another, as a starting point rather than a blank sheet. */
    suspend fun cfgCopy(kind: String, from: Int, to: Int): CfgFile? = postFile("/api/cfg/copy?kind=$kind&from=$from&to=$to")

    /** Puts a profile back to the file that was there before any of this. */
    suspend fun cfgRestore(kind: String, profile: Int): CfgFile? = postFile("/api/cfg/restore?kind=$kind&profile=$profile")

    private suspend fun postState(path: String): CfgState? = withContext(Dispatchers.IO) {
        runCatching { Repo.json.decodeFromString<CfgState>(request("POST", path, timeoutMs = 10_000)) }.getOrNull()
    }

    /** A weather call: the state comes back whatever happens, so the page always has something to show. */
    private fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")

    private suspend fun postWeatherMap(path: String, grid: WxMap): WeatherState? = withContext(Dispatchers.IO) {
        val body = Repo.json.encodeToString(WxMap.serializer(), grid)
        runCatching {
            Repo.json.decodeFromString<WeatherState>(request("POST", path, timeoutMs = 20_000, body = body.encodeToByteArray()))
        }.getOrNull()
    }

    private suspend fun postWeatherParams(path: String, p: com.bmscompanion.app.data.weather.WxGenParams): WeatherState? = withContext(Dispatchers.IO) {
        val body = Repo.json.encodeToString(com.bmscompanion.app.data.weather.WxGenParams.serializer(), p)
        runCatching {
            Repo.json.decodeFromString<WeatherState>(request("POST", path, timeoutMs = 120_000, body = body.encodeToByteArray()))
        }.getOrNull()
    }

    private suspend fun postWeather(path: String, wx: Wx?): WeatherState? = withContext(Dispatchers.IO) {
        val body = wx?.let { Repo.json.encodeToString(Wx.serializer(), it) }
        runCatching {
            Repo.json.decodeFromString<WeatherState>(request("POST", path, timeoutMs = 15_000, body = body?.encodeToByteArray() ?: ByteArray(0)))
        }.getOrNull()
    }

    private suspend fun postFile(path: String, body: String? = null): CfgFile? = withContext(Dispatchers.IO) {
        runCatching {
            Repo.json.decodeFromString<CfgFile>(request("POST", path, timeoutMs = 10_000, body = body?.encodeToByteArray() ?: ByteArray(0)))
        }.getOrNull()
    }
    // ---------- screenshots on the BMS PC ----------

    suspend fun mediaList(): MediaList? = withContext(Dispatchers.IO) { runCatching { get<MediaList>("/api/media") }.getOrNull() }

    /** Raw bytes of a bridge resource (screenshot thumbnail, preview or original), or null. */
    suspend fun fetchBytes(path: String, timeoutMs: Int = 15_000): ByteArray? = withContext(Dispatchers.IO) {
        if (_mode.value == LinkMode.LOCAL) return@withContext runCatching {
            val q = path.substringAfter('?', "").split('&').filter { it.contains('=') }
                .associate { java.net.URLDecoder.decode(it.substringBefore('='), Charsets.UTF_8) to java.net.URLDecoder.decode(it.substringAfter('='), Charsets.UTF_8) }
            Bridge.handle(ApiRequest("GET", path.substringBefore('?'), q)).takeIf { it.status in 200..299 }?.body
        }.getOrNull()
        runCatching {
            val b = base() ?: throw IOException("no BMS PC set")
            val c = URL(b + path).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 2500; c.readTimeout = timeoutMs
                if (c.responseCode !in 200..299) null else c.inputStream.use { it.readBytes() }
            } finally { c.disconnect() }
        }.getOrNull()
    }

    /** Moves screenshots on the BMS PC to its Recycle Bin. Returns how many were deleted, or null when the bridge is unreachable. */
    suspend fun deleteMedia(names: List<String>): Int? = withContext(Dispatchers.IO) {
        if (_mode.value == LinkMode.LOCAL) return@withContext runCatching {
            val body = Repo.json.encodeToString(kotlinx.serialization.builtins.ListSerializer(String.serializer()), names).toByteArray()
            val text = request("POST", "/api/media/delete", 15_000, body)
            Regex("\"deleted\"\\s*:\\s*(\\d+)").find(text)?.groupValues?.get(1)?.toInt() ?: 0
        }.getOrNull()
        runCatching {
            val b = base() ?: throw IOException("no BMS PC set")
            val c = URL("$b/api/media/delete").openConnection() as HttpURLConnection
            try {
                val body = Repo.json.encodeToString(kotlinx.serialization.builtins.ListSerializer(String.serializer()), names).toByteArray()
                c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 2500; c.readTimeout = 15_000
                c.setFixedLengthStreamingMode(body.size)
                c.outputStream.use { it.write(body) }
                val text = c.inputStream.use { it.readBytes().decodeToString() }
                Regex("\"deleted\"\\s*:\\s*(\\d+)").find(text)?.groupValues?.get(1)?.toInt() ?: 0
            } finally { c.disconnect() }
        }.getOrNull()
    }

    fun mediaPath(kind: String, name: String, max: Int? = null) =
        "/api/media/$kind?name=" + java.net.URLEncoder.encode(name, "UTF-8").replace("+", "%20") + (max?.let { "&max=$it" } ?: "")

    /** One-off connection test used by the setup screen. */
    suspend fun probe(host: String, port: Int): Result<BridgeInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL("http://$host:$port/api/info").openConnection() as HttpURLConnection
            c.connectTimeout = 2500; c.readTimeout = 2500
            try { Repo.json.decodeFromString<BridgeInfo>(c.inputStream.use { it.readBytes().decodeToString() }) } finally { c.disconnect() }
        }
    }

    /** Broadcasts a discovery probe on the local network and collects bridge replies for [timeoutMs]. */
    suspend fun discover(timeoutMs: Int = 1800): List<FoundBridge> = withContext(Dispatchers.IO) {
        val found = LinkedHashMap<String, FoundBridge>()
        runCatching {
            DatagramSocket().use { sock ->
                sock.broadcast = true
                sock.soTimeout = 300
                val probe = "BMSC_DISCOVER".toByteArray()
                val targets = broadcastAddresses() + InetAddress.getByName("255.255.255.255")
                val end = System.currentTimeMillis() + timeoutMs
                var nextSend = 0L
                val buf = ByteArray(2048)
                while (System.currentTimeMillis() < end) {
                    if (System.currentTimeMillis() >= nextSend) {
                        targets.forEach { t -> runCatching { sock.send(DatagramPacket(probe, probe.size, t, 47475)) } }
                        nextSend = System.currentTimeMillis() + 600
                    }
                    try {
                        val p = DatagramPacket(buf, buf.size)
                        sock.receive(p)
                        val reply = runCatching { Repo.json.decodeFromString<DiscoveryReply>(String(p.data, 0, p.length)) }.getOrNull()
                        if (reply?.service == "bms-companion") {
                            val h = p.address.hostAddress ?: continue
                            found[h] = FoundBridge(h, reply.port, reply.name, reply.version)
                        }
                    } catch (_: SocketTimeoutException) { }
                }
            }
        }
        found.values.toList()
    }

    private fun broadcastAddresses(): List<InetAddress> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }
            .flatMap { it.interfaceAddresses }.filter { it.address is Inet4Address }.mapNotNull { it.broadcast }
    }.getOrDefault(emptyList())
}
