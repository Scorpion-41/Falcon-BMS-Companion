package com.bmscompanion.app.data.hangar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.bmscompanion.app.data.MemoryCare
import com.bmscompanion.app.data.Platform
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Hangar's side of the BMS PC's routes (docs/PROTOCOL.md "The Hangar"): what the PC can show of an aircraft
 * (`/api/hangar/info`), the scene of one loadout (`/api/hangar/scene`, [HangarFormat]) and its texture atlas
 * (`/api/hangar/atlas`). Nothing is kept beyond the page that asks: no disk cache, the routes answer `no-store`.
 */
object HangarClient {
    /** How a path on the PC is fetched: the link's own ([MissionLink.fetchBytes]); `--hangarrender` puts a made-up PC here. */
    var fetch: suspend (String) -> ByteArray? = { path -> MissionLink.fetchBytes(path, timeoutMs = 60_000) }

    /** The PC's own window takes the atlas straight from the program it is part of; null everywhere else, and then it is fetched. */
    var localAtlas: ((key: String) -> ImageBitmap?)? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var open = 0

    /** why the memory is handed back after the page ([MemoryCare.after] is told) */
    const val LEFT = "the Hangar was left"

    internal fun entered() {
        open++
        MemoryCare.onTrim(MemoryCare.HANGAR) { Platform.releaseMesh?.invoke() }
    }

    /** The page is gone: its model and the texture the graphics card holds (two hundred megabytes) go with it. */
    internal fun left() {
        open = (open - 1).coerceAtLeast(0)
        scope.launch {
            delay(1_500) // the page drawn after it is on screen, and a step back into the Hangar starts nothing
            if (open == 0) MemoryCare.trim(LEFT, setOf(MemoryCare.HANGAR))
        }
    }

    /** One station's load as the routes take it: `<n>:<storeKey>:<count>`. */
    data class Load(val n: Int, val key: String, val count: Int)

    /** `n:key:count,…` for the routes and the `hangar` route's `load=`. */
    fun loadText(loads: List<Load>): String = loads.filter { it.count > 0 && it.key.isNotEmpty() }.sortedBy { it.n }
        .joinToString(",") { "${it.n}:${it.key}:${it.count}" }

    /** The other way: anything that does not read as `n:key:count` is left out. */
    fun parseLoad(text: String?): List<Load> = text.orEmpty().split(',').mapNotNull { item ->
        val p = item.trim().split(':')
        if (p.size != 3) return@mapNotNull null
        val n = p[0].toIntOrNull() ?: return@mapNotNull null
        val c = p[2].toIntOrNull() ?: return@mapNotNull null
        if (p[1].isEmpty() || c <= 0) null else Load(n, p[1], c)
    }

    fun enc(s: String): String = buildString {
        for (b in s.encodeToByteArray()) {
            val c = b.toInt() and 0xFF
            val ch = c.toChar()
            if (ch.isLetterOrDigit() && c < 128 || ch == '-' || ch == '_' || ch == '.' || ch == '~' || ch == ':' || ch == ',') append(ch)
            else { append('%'); append("0123456789ABCDEF"[c shr 4]); append("0123456789ABCDEF"[c and 15]) }
        }
    }

    fun infoPath(theater: String, aircraft: String) = "/api/hangar/info?theater=${enc(theater)}&aircraft=${enc(aircraft)}"

    fun scenePath(theater: String, aircraft: String, skin: Int, gear: Boolean, atlas: Int, load: String) =
        "/api/hangar/scene?theater=${enc(theater)}&aircraft=${enc(aircraft)}&skin=$skin&gear=${if (gear) 1 else 0}&atlas=$atlas&load=${enc(load)}"

    fun atlasPath(key: String) = "/api/hangar/atlas?key=${enc(key)}"
}

/** Why there is no 3-D view, worded for the page. */
enum class HangarMissing(val line: String) {
    NO_PC("Link to the BMS PC (Setup) to see the aircraft in 3-D, drawn from Falcon BMS's own model."),
    OLD_PC("The BMS PC runs an older BMS Companion, which has no Hangar: update it to see the aircraft in 3-D."),
    NO_MODEL("The BMS PC has no model for this aircraft."),
}

/**
 * One Hangar page's state on the device: the PC's [info] for the aircraft, the [scene] of the loadout asked last (the
 * previous one stays on show while the next comes), and the [atlas] its texture coordinates point into. Lives as long
 * as the page's composition; nothing is written anywhere.
 */
@Stable
class HangarHolder {
    var info by mutableStateOf<HangarInfo?>(null)
        internal set
    /** null while asking, or once [info] says the PC has the aircraft */
    var missing by mutableStateOf<HangarMissing?>(null)
        internal set
    /** the PC's sentence when it has no model ([HangarInfo.why]) */
    var why by mutableStateOf<String?>(null)
        internal set
    var asking by mutableStateOf(true)
        internal set
    var scene by mutableStateOf<HangarFormat.Scene?>(null)
        internal set
    var atlas by mutableStateOf<ImageBitmap?>(null)
        internal set
    var atlasKey by mutableStateOf<String?>(null)
        internal set
    /** a scene or an atlas on its way */
    var loading by mutableStateOf(false)
        internal set
    /** the last scene asked for could not be had (the one before it stays on show) */
    var error by mutableStateOf<String?>(null)
        internal set
    /** the theater and aircraft [info] is for */
    internal var infoFor: Pair<String, String>? = null
    internal fun drop() { info = null; scene = null; atlas = null; atlasKey = null }

    /** whether the 3-D view can be shown (a scene in hand) */
    val shown: Boolean get() = scene != null && missing == null
}

/**
 * The Hangar's data for [aircraft] in [theater] with [load] (`n:key:count,…`) on it, skin [skin], gear [gear], an atlas
 * of [atlasSize] pixels. A new aircraft asks the PC's info first; a change of the loadout, the skin or the gear asks
 * for a new scene 300 ms after the last change (a stepper pressed five times asks once), and the atlas only when the
 * scene names another.
 */
@Composable
fun rememberHangar(theater: String, aircraft: String, skin: Int, gear: Boolean, load: String, atlasSize: Int): HangarHolder {
    val h = remember { HangarHolder() }
    DisposableEffect(Unit) {
        HangarClient.entered()
        onDispose { h.drop(); HangarClient.left() }
    }
    // the link came (back) while the page is open: what could not be had is asked for again, what is on show stays
    val link by MissionLink.state.collectAsState()
    val online = link is LinkState.Online
    var again by remember { mutableIntStateOf(0) }
    LaunchedEffect(online) {
        if (online && !h.asking && !h.loading && (h.missing == HangarMissing.NO_PC || h.missing == HangarMissing.OLD_PC || h.error != null || h.scene != null && h.atlas == null)) again++
    }
    var redo by remember { mutableIntStateOf(0) }
    LaunchedEffect(theater, aircraft, again) {
        // the aircraft is known: only the drawing that failed is asked for again, with the last one still on show
        if (h.info != null && h.infoFor == theater to aircraft) { h.error = null; redo++; return@LaunchedEffect }
        h.info = null; h.missing = null; h.why = null; h.scene = null; h.error = null; h.asking = true
        if (aircraft.isEmpty()) { h.asking = false; return@LaunchedEffect }
        val bytes = HangarClient.fetch(HangarClient.infoPath(theater, aircraft))
        val info = bytes?.let { runCatching { Repo.json.decodeFromString(HangarInfo.serializer(), it.decodeToString()) }.getOrNull() }
        when {
            info == null -> h.missing = if (HangarClient.fetch("/api/info") != null) HangarMissing.OLD_PC else HangarMissing.NO_PC
            !info.found -> { h.missing = HangarMissing.NO_MODEL; h.why = info.why }
            else -> { h.info = info; h.infoFor = theater to aircraft }
        }
        h.asking = false
    }
    val info = h.info
    LaunchedEffect(info, skin, gear, load, atlasSize, redo) {
        if (info == null || !info.found) return@LaunchedEffect
        // the first scene of an aircraft at once; a change after it once the pilot has stopped changing things
        if (h.scene != null) delay(300)
        h.loading = true
        try {
            val skinNow = skin.coerceIn(0, (info.skins - 1).coerceAtLeast(0))
            val bytes = HangarClient.fetch(HangarClient.scenePath(theater, aircraft, skinNow, gear && info.gearDown, atlasSize, load))
            val s = bytes?.let { withContext(Dispatchers.Default) { HangarFormat.decode(it) } }
            if (s == null) { h.error = "The BMS PC could not draw this loadout."; return@LaunchedEffect }
            h.error = null
            if (s.atlasKey != h.atlasKey) {
                val local = HangarClient.localAtlas?.let { f -> withContext(Dispatchers.Default) { f(s.atlasKey) } }
                val img = local ?: HangarClient.fetch(HangarClient.atlasPath(s.atlasKey))?.let { b ->
                    withContext(Dispatchers.Default) { Platform.decodeImage?.invoke(b) }
                }
                h.atlas = img
                h.atlasKey = if (img != null) s.atlasKey else null
            }
            h.scene = s
        } finally {
            h.loading = false
        }
    }
    return h
}
