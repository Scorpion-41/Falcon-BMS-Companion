package com.bmscompanion.app.ui.components

import com.bmscompanion.app.ui.theme.hudPlate
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bmscompanion.app.data.mission.prefIntState
import com.bmscompanion.app.data.mission.prefState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.GeoLayers
import com.bmscompanion.app.data.GeoLine
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.ui.theme.Hud
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// The base of every theater map: the chosen map style (with tile levels while zooming in) and the landmark layers
// (country and province borders, country/region labels, towns). All styles and layers share the campaign grid of the
// theater, so switching styles never moves anything.

/** Map look, shared by every map and remembered across launches. */
object MapLook {
    /** the styles every device bundles */
    private val bundled = listOf("relief" to "Relief", "satellite" to "Satellite", "dark" to "Dark", "chart" to "Chart", "topo" to "Topographic")

    /** The styles offered: the bundled five, and BMS's own 2D chart ([BmsChart]) while the PC reports it has one. */
    val styles: List<Pair<String, String>>
        get() = (if (BmsChart.offered) bundled + (BmsChart.STYLE to BmsChart.LABEL) else bundled) + BmsMovingMap.offered

    // (each follows another device's change too: MissionSync, PrefWatch)
    var style by prefState("map_style") { Repo.getString("map_style")?.takeIf { s -> bundled.any { it.first == s } || s == BmsChart.STYLE || BmsMovingMap.isMoving(s) } ?: "relief" }
        private set

    /** [s]'s name in a menu ("BMS chart" for any of its theaters). */
    fun styleName(s: String): String = if (BmsChart.isChart(s)) BmsChart.LABEL else (bundled + BmsMovingMap.STYLES).firstOrNull { it.first == s }?.second ?: s
    var borders by prefState("map_borders") { Repo.getInt("map_borders", 1) == 1 }
        private set
    var provinces by prefState("map_provinces") { Repo.getInt("map_provinces", 1) == 1 }
        private set
    /** 0 = off, 1 = cities, 2 = cities and towns, 3 = all (smaller places appear as you zoom in), [MISSION] = only the mission's towns */
    var places by prefIntState("map_places") { Repo.getInt("map_places", MISSION) }
        private set

    fun chooseStyle(s: String) { style = s; Repo.putString("map_style", s) }
    fun showBorders(on: Boolean) { borders = on; Repo.putInt("map_borders", if (on) 1 else 0) }
    fun showProvinces(on: Boolean) { provinces = on; Repo.putInt("map_provinces", if (on) 1 else 0) }
    fun showPlaces(level: Int) { places = level.coerceIn(0, MISSION); Repo.putInt("map_places", places) }

    /** a paper-light style (Chart, Topographic): the mission's inks are drawn dark over it */
    val light get() = isLight(style)
    /** [s] is a paper-light style: Chart, Topographic or BMS's own chart */
    fun isLight(s: String?) = s == "chart" || s == "topo" || BmsChart.isChart(s) || BmsMovingMap.isMoving(s)
    /**
     * The map labels' size in per cent (100-200): place names, steerpoints, fields, a ground chart's spot, taxiway
     * and runway plates, for a small screen read at arm's length (an iPad mini on a kneeboard). This device's own
     * (MissionPrefs leaves it out); never a printed page's ([labelScale] is 1 on paper).
     */
    var labelPct by prefIntState("map_label_pct") { Repo.getInt("map_label_pct", 100).coerceIn(100, 200) }
        private set
    fun chooseLabelPct(p: Int) { labelPct = p.coerceIn(100, 200); Repo.putInt("map_label_pct", labelPct) }
    /** what a label's size is multiplied by now: 1 on paper (a kneeboard page, a board) */
    val labelScale: Float get() = if (com.bmscompanion.app.ui.theme.Hud.onPaper) 1f else labelPct / 100f
    val labelOptions = listOf(100, 125, 150, 175, 200)

    const val MISSION = 4
    /** menu order: value to label */
    val placeOptions = listOf(0 to "Off", MISSION to "Mission", 1 to "Cities", 2 to "Cities and towns", 3 to "All places")
}

/**
 * The mission on the map, for Towns → Mission: the briefing text (every town it names counts) and the positions it
 * uses (steerpoints, targets, threats, airbases: the nearest town to each counts), plus the route (cities and towns
 * right beside it count). The target town (named in [targetText], e.g. "S-60 AAA above Tirana", or nearest to a
 * [targets] point) is drawn distinctly. Set by the Mission section; [mapId] keeps it off other theaters' maps.
 */
class MapMission(
    val mapId: String?,
    val text: String,
    val points: List<Pair<Double, Double>>,
    val route: List<Pair<Double, Double>>,
    val targetText: String = "",
    val targets: List<Pair<Double, Double>> = emptyList(),
) {
    override fun equals(other: Any?) = other is MapMission && other.mapId == mapId && other.text == text && other.points == points &&
        other.route == route && other.targetText == targetText && other.targets == targets
    override fun hashCode() = text.hashCode() * 31 + points.hashCode()
}

/** [GeoPaths.relevant] values */
const val PLACE_OTHER = 0
const val PLACE_MISSION = 1
const val PLACE_TARGET = 2

object MapFocus {
    var mission by mutableStateOf<MapMission?>(null)
}

/** One theater's BMS chart as the PC reports it (`GET /api/campmap/info`): its terrain's map id, the theater, its native level. */
@kotlinx.serialization.Serializable
data class BmsChartMap(val map: String = "", val theater: String = "", val name: String = "", val nativeZ: Int = 0, val width: Int = 0)

/** `GET /api/campmap/info`: per map id the chart a map is drawn with when it names no theater, and every theater's. */
@kotlinx.serialization.Serializable
data class BmsChartList(val maps: List<BmsChartMap> = emptyList(), val theaters: List<BmsChartMap> = emptyList())

/** One terrain's cockpit moving-map pictures (`GET /api/movingmap/info`): style ("mmgnc", "mmhill", "mmdem") → its own level. */
@kotlinx.serialization.Serializable
data class MovingMapEntry(val map: String = "", val styles: Map<String, Int> = emptyMap())

@kotlinx.serialization.Serializable
data class MovingMapList(val maps: List<MovingMapEntry> = emptyList())

/**
 * Falcon BMS 4.38.2's **cockpit moving-map pictures** as map styles: the GNC aeronautical chart, the hillshade and the
 * coloured elevation the F-16's HSD moving map draws (`<art>\CkptArt\MovingMap\GNC_Map.dds`, `HILLSHADE_Map.dds`,
 * `COLOR_DEM_Map.dds`; 16,384 px, 8,192 for the elevation; Korea, and Balkans and Hellas as updated for 4.38.2). Read by
 * the PC at run time from the pilot's own install and served as `/api/maptile` tiles (desktop `MapTiles`), never
 * bundled — the GNC chart is SkyVector's, shipped by BMS — so a style is offered only while the PC says some terrain has
 * it ([offered]). Drawn like [BmsChart]: every level from the PC, the bundled style of [under] beneath until they come
 * and on a terrain without the picture.
 */
object BmsMovingMap {
    val STYLES = listOf("mmgnc" to "BMS GNC chart", "mmhill" to "BMS hillshade", "mmdem" to "BMS elevation")

    /** the bundled style drawn where the picture is not (yet): Chart under the GNC chart, Relief under the others */
    fun under(style: String) = if (style == "mmgnc") "chart" else "relief"

    var list by mutableStateOf<MovingMapList?>(null)
        private set

    fun isMoving(style: String?): Boolean {
        if (style == null) return false
        return STYLES.any { it.first == style }
    }

    /** the styles some terrain on the PC has */
    val offered: List<Pair<String, String>> get() = STYLES.filter { (s, _) -> list?.maps?.any { s in it.styles } == true }

    /** The picture's own level for map [mapId]; null where that terrain has none. */
    fun nativeZ(mapId: String, style: String): Int? = list?.maps?.firstOrNull { it.map == mapId }?.styles?.get(style)

    private var asked = -1_000_000L

    /** Asks the PC which pictures it has: once a minute until it answers, then every ten. Never throws. */
    suspend fun refresh() {
        val now = System.currentTimeMillis()
        if (now - asked < (if (offered.isNotEmpty()) 600_000L else 60_000L)) return
        asked = now
        val bytes = try {
            MapDeep.fetcher?.invoke(INFO) ?: com.bmscompanion.app.data.mission.MissionLink.fetchBytes(INFO, 8_000)
        } catch (_: Throwable) { null } ?: return
        val got = try { json.decodeFromString(MovingMapList.serializer(), bytes.decodeToString()) } catch (_: Throwable) { null }
        if (got != null) list = got
    }

    private const val INFO = "/api/movingmap/info"
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
}

/**
 * The "BMS chart" style (`bms2d`): Falcon BMS's own 2D campaign map, which the PC reads from the theater's art at run
 * time (desktop `CampMap2D`) and serves as tiles of `/api/maptile` — never bundled, so it is offered only while the PC
 * says it has one ([offered]). Every level comes from the PC; until they do, and without a PC, the bundled Chart is
 * drawn instead. A style of `bms2d@<theater id>` asks for that theater's chart (theaters on one terrain have their
 * own: KTO and Korea 2012); plain `bms2d` is the PC's choice for the map (the theater BMS is set to, when it is on it).
 */
object BmsChart {
    const val STYLE = "bms2d"
    const val LABEL = "BMS chart"

    /** what the PC last said; null before it answered */
    var list by mutableStateOf<BmsChartList?>(null)
        private set

    /** the PC has at least one chart */
    val offered: Boolean get() = list?.maps?.isNotEmpty() == true

    private var asked = -1_000_000L

    fun isChart(style: String?): Boolean {
        // (the null test kept apart from any comparison with a literal: Kotlin/Wasm's gotcha in CLAUDE.md)
        if (style == null) return false
        return style.startsWith(STYLE) && (style.length == STYLE.length || style[STYLE.length] == '@')
    }

    /** the theater a `bms2d@<id>` style names; null for plain `bms2d` */
    fun theaterOf(style: String): String? = style.substringAfter('@', "").takeIf { it.isNotEmpty() }

    /** The chart's own level for map [mapId] ([theater]'s when given); null when the PC has none for it. */
    fun nativeZ(mapId: String, theater: String?): Int? {
        val l = list ?: return null
        if (theater != null) return l.theaters.firstOrNull { it.theater == theater }?.nativeZ
        return l.maps.firstOrNull { it.map == mapId }?.nativeZ
    }

    /** Asks the PC which charts it has: once a minute until it answers, then every ten. Never throws. */
    suspend fun refresh() {
        val now = System.currentTimeMillis()
        if (now - asked < (if (offered) 600_000L else 60_000L)) return
        asked = now
        val bytes = try {
            MapDeep.fetcher?.invoke(INFO) ?: com.bmscompanion.app.data.mission.MissionLink.fetchBytes(INFO, 8_000)
        } catch (_: Throwable) { null } ?: return
        val got = try { json.decodeFromString(BmsChartList.serializer(), bytes.decodeToString()) } catch (_: Throwable) { null }
        if (got != null) list = got
    }

    private const val INFO = "/api/campmap/info"
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
}

/** "maps/korea/relief.webp" or the older "maps/korea.webp" → "korea". */
fun mapIdOf(imagePath: String?): String? = imagePath?.removePrefix("maps/")?.substringBefore('/')?.substringBefore('.')?.takeIf { it.isNotBlank() && imagePath.startsWith("maps/") }

// ------------------------------------------------------------------ tiles

private const val TILE = 512
/** Tile levels bundled with the app (tools/extractor/src/maps.mjs): z2 = 2048 px across the theater … z4 = 8192 px. */
/** tiles held in memory: one screen needs about a dozen, the rest is head-room for panning */
private const val MAX_TILES = 40
/** half-size tiles on devices with little memory (a quarter of the pixels) */
internal val tileSample get() = if (Repo.lowMemory) 2 else 1
private const val MIN_Z = 2
/** the deepest level bundled with the apps; keep equal to MAX_Z in tools/extractor/src/maps.mjs */
private const val MAX_Z = 4

/**
 * The levels past the bundled ones: drawn by the BMS PC from Falcon BMS's own terrain (`GET /api/maptile`,
 * desktop `MapTiles`) — the height map for Relief, Dark, Chart and Topographic, BMS's photoreal textures for
 * Satellite — and fetched while the map shows them. Nothing is kept on the device's disk: the decoded tiles live in
 * the map's own set ([MAX_TILES]) and the fetched bytes in a small memory cache ([BYTES]); a browser keeps them in its
 * HTTP cache for a day. Without a PC (or with one that has no BMS) the map shows the deepest bundled level enlarged.
 */
object MapDeep {
    /** the deepest level the PC draws (Korea: 0.49 m a pixel, BMS's Hires photoreal) */
    const val MAX_Z = 12
    /** the map zooms one step past the deepest level */
    private const val MAX_SIDE = (TILE.toFloat() * (1 shl (MAX_Z + 1)))
    private const val BYTES = 24 * 1024 * 1024
    private const val SUFFIX = ".pc"
    /** a failed fetch is tried again after this long (the PC may come back, or BMS be found) */
    internal const val RETRY_MS = 20_000L

    /** The deepest level bundled for [style]: the Topographic style bundles the overview, z2 and z3. */
    fun bundledMax(style: String) = if (BmsChart.isChart(style) || BmsMovingMap.isMoving(style)) -1 else if (style == "topo") 3 else BUNDLED_MAX_Z

    /** The largest zoom for a map whose square is [cover] px at scale 1: the page's own limit, or deeper on a theater map. */
    fun maxScale(imagePath: String?, cover: Float, pageMax: Float): Float =
        if (mapIdOf(imagePath) == null || cover <= 0f) pageMax else max(pageMax, MAX_SIDE / cover)

    internal fun key(id: String, style: String, z: Int, r: Int, c: Int) =
        "maps/$id/$style/$z/${r}_$c" + if (z > bundledMax(style)) SUFFIX else ".webp"

    internal fun isDeep(key: String) = key.endsWith(SUFFIX)

    /** set by a headless check that draws the PC's tiles without a link: path → bytes */
    var fetcher: (suspend (String) -> ByteArray?)? = null

    private val cache = LinkedHashMap<String, ByteArray>()
    private var cached = 0

    /** A deep tile, fetched (or from memory) and decoded; null when the PC cannot give it now. Main thread only. */
    internal suspend fun load(key: String): ImageBitmap? {
        val parts = key.removeSuffix(SUFFIX).split('/')
        if (parts.size != 5) return null
        val (r, c) = parts[4].split('_').let { (it.getOrNull(0)?.toIntOrNull() ?: return null) to (it.getOrNull(1)?.toIntOrNull() ?: return null) }
        // a BMS chart of a named theater ("bms2d@korea-2012") asks for it by name
        val styleQuery = parts[2].substringBefore('@') + (BmsChart.theaterOf(parts[2])?.let { "&theater=$it" } ?: "")
        val path = "/api/maptile?map=${parts[1]}&style=$styleQuery&z=${parts[3]}&r=$r&c=$c"
        val bytes = cache.remove(path)?.also { cache[path] = it }
            ?: (fetcher?.invoke(path) ?: com.bmscompanion.app.data.mission.MissionLink.fetchBytes(path, 12_000))?.also { b ->
                cache[path] = b
                cached += b.size
                val it = cache.entries.iterator()
                while (cached > BYTES && it.hasNext()) { val e = it.next(); cached -= e.value.size; it.remove() }
            }
            ?: return null
        return Repo.decodeBitmap(bytes, tileSample)?.asImageBitmap()
    }
}
/** [MAX_Z] where [MapDeep]'s own shadows it */
private const val BUNDLED_MAX_Z = MAX_Z

/** Loaded images of one map, and the tiles the last frame asked for. */
class MapBaseState(val mapId: String?) {
    val images = mutableStateMapOf<String, ImageBitmap>()
    internal val wanted = LinkedHashSet<String>()
    internal val loading = HashSet<String>()
    /** when each tile failed: a bundled one stays failed, a PC one is tried again after [MapDeep.RETRY_MS] */
    internal val failed = HashMap<String, Long>()
    var lastOverview: ImageBitmap? = null
    /** a frame was drawn, or a tile came: the loader looks at [wanted] again (it used to look twelve times a second) */
    internal val drawn = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
    internal fun blocked(key: String, now: Long): Boolean = failed[key]?.let { !MapDeep.isDeep(key) || now - it < MapDeep.RETRY_MS } ?: false
}

@Composable
fun rememberMapBase(imagePath: String?): MapBaseState {
    val id = mapIdOf(imagePath)
    val state = remember(id) { MapBaseState(id) }
    LaunchedEffect(state) {
        // whether the PC has BMS's own chart to offer as a style (BmsChart; asked rarely)
        launch { BmsChart.refresh() }
        launch { BmsMovingMap.refresh() }
        // load what the frames asked for, a few at a time, newest request first
        while (true) {
            // toList().asReversed(), never LinkedHashSet.reversed(): that is Java 21 (SequencedCollection), which
            // compiles against API 35 but does not exist before Android 15 (NoSuchMethodError on Android 9).
            val now = System.currentTimeMillis()
            val next = state.wanted.toList().asReversed().filter { it !in state.images && it !in state.loading && !state.blocked(it, now) }.take(4 - state.loading.size)
            for (key in next) {
                state.loading += key
                launch {
                    // the same bitmap object is shared with Repo's cache, so this costs nothing extra and avoids re-decoding;
                    // a level past the bundled ones comes from the PC (MapDeep)
                    val img = if (MapDeep.isDeep(key)) MapDeep.load(key) else Repo.bitmap(key, sample = tileSample)?.asImageBitmap()
                    state.loading -= key
                    if (img == null) state.failed[key] = System.currentTimeMillis() else { state.failed -= key; state.images[key] = img }
                    state.drawn.trySend(Unit)
                }
            }
            // keep memory bounded: drop tiles the last frame didn't need (a full view needs about a dozen)
            if (state.images.size > MAX_TILES) state.images.keys.filter { it !in state.wanted && it.count { ch -> ch == 0x2F.toChar() } > 2 }.take(state.images.size - MAX_TILES / 2).forEach { state.images.remove(it) }
            // nothing to do until the next frame is drawn or a tile comes; a tile that failed is looked at again on a slow beat
            val waiting = state.wanted.any { it !in state.images }
            withTimeoutOrNull(if (waiting) 1_000L else 30_000L) { state.drawn.receive() }
            delay(16)
        }
    }
    // a map nobody has seen for half a minute hands its tiles back; the theater's overview stays, so it is never blank
    LaunchedEffect(state) {
        com.bmscompanion.app.data.AppVisible.flow.collectLatest { seen ->
            if (seen) return@collectLatest
            delay(30_000)
            state.images.keys.filter { it.count { ch -> ch == '/' } > 2 }.forEach { state.images.remove(it) }
        }
    }
    return state
}

/**
 * Draws the style's overview image and, when zoomed in, the sharper tiles of the visible area.
 *
 * [styleOverride] is for a map that is part of a tool rather than part of the app’s own map: the weather editor
 * wants BMS's own light 2D look whatever the pilot has chosen for the mission map, and must not change it for them.
 */
fun DrawScope.drawMapBase(pr: MapProjection, base: MapBaseState, fallbackImage: ImageBitmap?, styleOverride: String? = null) {
    base.drawn.trySend(Unit) // the loader runs after this frame, when it has said what it wants
    val id = base.mapId
    val asked = styleOverride?.takeIf { s -> MapLook.styles.any { it.first == s } || BmsChart.isChart(s) } ?: MapLook.style
    // BMS's own chart where the PC has it for this map, else the bundled Chart in its place
    if (id != null && BmsChart.isChart(asked)) {
        val native = BmsChart.nativeZ(id, BmsChart.theaterOf(asked))
        if (native != null) { drawBmsChart(pr, base, id, asked, native); return }
    }
    // BMS's cockpit moving-map picture where the PC has it for this terrain, else the bundled style it is drawn over
    if (id != null && BmsMovingMap.isMoving(asked)) {
        val native = BmsMovingMap.nativeZ(id, asked)
        if (native != null) { drawBmsChart(pr, base, id, asked, native, BmsMovingMap.under(asked)); return }
    }
    val style = if (BmsChart.isChart(asked)) "chart" else if (BmsMovingMap.isMoving(asked)) BmsMovingMap.under(asked) else asked
    val overviewKey = if (id != null) "maps/$id/$style.webp" else null
    val wanted = base.wanted
    wanted.clear()
    val overview = overviewKey?.let { base.images[it] } ?: base.lastOverview ?: fallbackImage
    if (overviewKey != null && overviewKey !in base.images) wanted += overviewKey
    val tiled = id != null && pr.side >= 1300f && !(pr.left + pr.side < 0 || pr.top + pr.side < 0 || pr.left > size.width || pr.top > size.height)
    // past the bundled levels the PC draws the tiles (MapDeep); the bundled top level stays under them until they come
    val top = MapDeep.bundledMax(style)
    val target = ceil(ln(pr.side / TILE.toDouble()) / ln(2.0)).toInt().coerceIn(MIN_Z, if (id != null) MapDeep.MAX_Z else top)
    // Once the sharpest level's tiles cover the view, the coarser ones under them are never seen: drawing them anyway
    // filled the whole screen up to four times a frame, and a tablet's GPU spent most of a pan's frame on that.
    val covered = tiled && targetCovered(pr, base, id!!, style, target)
    if (!covered) overview?.let {
        drawImage(it, dstOffset = IntOffset(pr.left.roundToInt(), pr.top.roundToInt()), dstSize = IntSize(pr.side.roundToInt(), pr.side.roundToInt()))
    }
    overview?.let { if (overviewKey != null && base.images[overviewKey] != null) base.lastOverview = it }
    if (!tiled) return
    // Deep in, two more levels are kept wanted under the one asked of the PC: the bundled top level (on the device,
    // there at once, and all there is without a PC) and one three steps up (one PC tile, sharp enough while the rest come).
    val backing = if (target > top) setOfNotNull(top, (target - 3).takeIf { it > top }) else emptySet()
    for (z in (if (covered) target else MIN_Z)..target) {
        val count = 1 shl z
        val ts = pr.side / count
        val c0 = floor((-pr.left) / ts).toInt().coerceIn(0, count - 1)
        val c1 = floor((size.width - pr.left) / ts).toInt().coerceIn(0, count - 1)
        val r0 = floor((-pr.top) / ts).toInt().coerceIn(0, count - 1)
        val r1 = floor((size.height - pr.top) / ts).toInt().coerceIn(0, count - 1)
        val keep = z == target || z in backing
        for (r in r0..r1) for (c in c0..c1) {
            val key = MapDeep.key(id!!, style, z, r, c)
            val img = base.images[key]
            if (img == null) { if (keep) wanted += key; continue }
            if (keep) wanted += key // still needed: keep it cached
            val x0 = (pr.left + c * ts).roundToInt(); val x1 = (pr.left + (c + 1) * ts).roundToInt()
            val y0 = (pr.top + r * ts).roundToInt(); val y1 = (pr.top + (r + 1) * ts).roundToInt()
            drawImage(img, dstOffset = IntOffset(x0, y0), dstSize = IntSize(x1 - x0, y1 - y0))
        }
    }
}

/**
 * BMS's own chart ([BmsChart]): every level from the PC, down to the chart's own ([native]; the device enlarges it
 * past that), over the bundled Chart overview until they come. Level 0 (the whole theater in one tile) and one three
 * steps up stay wanted under the target, as [drawMapBase] keeps its backing levels.
 */
private fun DrawScope.drawBmsChart(pr: MapProjection, base: MapBaseState, id: String, style: String, native: Int, underStyle: String = "chart") {
    val wanted = base.wanted
    wanted.clear()
    val under = "maps/$id/$underStyle.webp"
    val target = ceil(ln(pr.side / TILE.toDouble()) / ln(2.0)).toInt().coerceIn(0, native.coerceIn(0, MapDeep.MAX_Z))
    fun key(z: Int, r: Int, c: Int) = "maps/$id/$style/$z/${r}_$c.pc"
    val covered = coveredBy(pr, base, target) { r, c -> key(target, r, c) }
    if (!covered) {
        val overview = base.images[under]
        if (overview == null) wanted += under
        else drawImage(overview, dstOffset = IntOffset(pr.left.roundToInt(), pr.top.roundToInt()), dstSize = IntSize(pr.side.roundToInt(), pr.side.roundToInt()))
    }
    if (pr.left + pr.side < 0 || pr.top + pr.side < 0 || pr.left > size.width || pr.top > size.height) return
    val backing = setOf(0, target - 3)
    for (z in (if (covered) target else 0)..target) {
        val count = 1 shl z
        val ts = pr.side / count
        val c0 = floor((-pr.left) / ts).toInt().coerceIn(0, count - 1)
        val c1 = floor((size.width - pr.left) / ts).toInt().coerceIn(0, count - 1)
        val r0 = floor((-pr.top) / ts).toInt().coerceIn(0, count - 1)
        val r1 = floor((size.height - pr.top) / ts).toInt().coerceIn(0, count - 1)
        val keep = z == target || z in backing
        for (r in r0..r1) for (c in c0..c1) {
            val k = key(z, r, c)
            val img = base.images[k]
            if (img == null) { if (keep) wanted += k; continue }
            if (keep) wanted += k
            val x0 = (pr.left + c * ts).roundToInt(); val x1 = (pr.left + (c + 1) * ts).roundToInt()
            val y0 = (pr.top + r * ts).roundToInt(); val y1 = (pr.top + (r + 1) * ts).roundToInt()
            drawImage(img, dstOffset = IntOffset(x0, y0), dstSize = IntSize(x1 - x0, y1 - y0))
        }
    }
}

/** True when every tile of level [z] the view shows is loaded, the tiles named by [key]. */
private fun DrawScope.coveredBy(pr: MapProjection, base: MapBaseState, z: Int, key: (Int, Int) -> String): Boolean {
    val count = 1 shl z
    val ts = pr.side / count
    if (pr.left > 0f || pr.top > 0f || pr.left + pr.side < size.width || pr.top + pr.side < size.height) return false
    val c0 = floor((-pr.left) / ts).toInt().coerceIn(0, count - 1)
    val c1 = floor((size.width - pr.left) / ts).toInt().coerceIn(0, count - 1)
    val r0 = floor((-pr.top) / ts).toInt().coerceIn(0, count - 1)
    val r1 = floor((size.height - pr.top) / ts).toInt().coerceIn(0, count - 1)
    for (r in r0..r1) for (c in c0..c1) if (base.images[key(r, c)] == null) return false
    return true
}

/** True when every tile of level [z] that the view shows is loaded. */
private fun DrawScope.targetCovered(pr: MapProjection, base: MapBaseState, id: String, style: String, z: Int): Boolean {
    val count = 1 shl z
    val ts = pr.side / count
    // the view must lie inside the theater square, or the overview's background shows round it anyway
    if (pr.left > 0f || pr.top > 0f || pr.left + pr.side < size.width || pr.top + pr.side < size.height) return false
    val c0 = floor((-pr.left) / ts).toInt().coerceIn(0, count - 1)
    val c1 = floor((size.width - pr.left) / ts).toInt().coerceIn(0, count - 1)
    val r0 = floor((-pr.top) / ts).toInt().coerceIn(0, count - 1)
    val r1 = floor((size.height - pr.top) / ts).toInt().coerceIn(0, count - 1)
    for (r in r0..r1) for (c in c0..c1) if (base.images[MapDeep.key(id, style, z, r, c)] == null) return false
    return true
}

// ------------------------------------------------------------------ landmarks

/**
 * One set of lines in unit space: [whole] for a view of most of the theater, and the same lines cut into a [GRID] x
 * [GRID] of cells for a view zoomed in, so a frame strokes — and above all dashes — only the cells it shows. Stroking
 * the whole theater's provinces dashed at a close zoom was most of a frame's cost on a tablet: Skia lays every dash of
 * every line, on screen or not.
 */
class GeoLines(val whole: Path, val cells: Array<Path?>) {
    companion object { const val GRID = 16 }
}

/** Border and province lines as paths in unit space (0..1 across the theater, y down), built once per map. */
class GeoPaths(val mapId: String?, val geo: GeoLayers, private val sizeFt: Double) {
    private fun path(lines: List<GeoLine>, hi: Boolean, filter: (GeoLine) -> Boolean = { true }): GeoLines {
        val whole = Path()
        val grid = GeoLines.GRID
        val cells = arrayOfNulls<Path>(grid * grid)
        // the number of the point each cell's path last ended on, so a run of segments in one cell stays one line
        val lastEnd = IntArray(grid * grid) { -1 }
        var n = 0
        for (l in lines) {
            if (!filter(l)) continue
            val pts = if (hi) l.hi else l.lo
            if (pts.size < 4) continue
            var pu = 0f
            var pv = 0f
            for (i in pts.indices step 2) {
                val u = (pts[i + 1] / sizeFt).toFloat()
                val v = (1 - pts[i] / sizeFt).toFloat()
                n++
                if (i == 0) whole.moveTo(u, v) else {
                    whole.lineTo(u, v)
                    // each segment goes to the cell of its middle
                    val cu = (((pu + u) / 2) * grid).toInt().coerceIn(0, grid - 1)
                    val cv = (((pv + v) / 2) * grid).toInt().coerceIn(0, grid - 1)
                    val k = cv * grid + cu
                    val p = cells[k] ?: Path().also { cells[k] = it }
                    if (lastEnd[k] != n - 1) p.moveTo(pu, pv)
                    p.lineTo(u, v)
                    lastEnd[k] = n
                }
                pu = u
                pv = v
            }
        }
        return GeoLines(whole, cells)
    }
    val bordersLo = path(geo.borders, false) { it.d == 0 }
    val bordersHi = path(geo.borders, true) { it.d == 0 }
    val disputedLo = path(geo.borders, false) { it.d != 0 }
    val disputedHi = path(geo.borders, true) { it.d != 0 }
    val provincesLo = path(geo.provinces, false)
    val provincesHi = path(geo.provinces, true)
    /** cities first, so the most important names win when labels compete for space */
    val places = geo.places.sortedBy { placeLevel(it.t) }

    private var relevantFor: MapMission? = null
    private var relevantFlags = IntArray(0)

    /** How each of [places] matters for [m] ([PLACE_OTHER], [PLACE_MISSION], [PLACE_TARGET]; index-aligned), computed once per mission update. */
    fun relevant(m: MapMission): IntArray {
        if (m === relevantFor) return relevantFlags
        val flags = IntArray(places.size)
        val nm = 6076.12
        val names = places.map { words(it.n) }
        fun named(text: String, value: Int) {
            val t = " " + words(text) + " "
            names.forEachIndexed { i, n -> if (n.length >= 4 && t.contains(" $n ")) flags[i] = max(flags[i], value) }
        }
        /** the nearest town to (x, y) within 14 nm; cities count as a little nearer, being better references */
        fun nearest(x: Double, y: Double): Int {
            var best = -1
            var bestD = 14 * nm
            places.forEachIndexed { i, p ->
                val d = hypot(p.x - x, p.y - y) * when (placeLevel(p.t)) { 1 -> 0.7; 2 -> 1.0; else -> 1.4 }
                if (d < bestD) { bestD = d; best = i }
            }
            return best
        }
        // named in the briefing ("4 nm south of Tirana", "Larissa Tower", "push towards Gjirokastra")
        named(m.text, PLACE_MISSION)
        m.points.forEach { (x, y) -> nearest(x, y).takeIf { it >= 0 }?.let { flags[it] = max(flags[it], PLACE_MISSION) } }
        // cities within 5 nm and towns within 2.5 nm of a route leg
        for (k in 0 until m.route.size - 1) {
            val (ax, ay) = m.route[k]; val (bx, by) = m.route[k + 1]
            places.forEachIndexed { i, p ->
                val limit = when (placeLevel(p.t)) { 1 -> 5 * nm; 2 -> 2.5 * nm; else -> return@forEachIndexed }
                if (flags[i] == PLACE_OTHER && segmentDistance(p.x, p.y, ax, ay, bx, by) < limit) flags[i] = PLACE_MISSION
            }
        }
        // the target town: named in the target area or task, else the nearest town to each target point
        named(m.targetText, PLACE_TARGET)
        if (flags.none { it == PLACE_TARGET }) m.targets.forEach { (x, y) -> nearest(x, y).takeIf { it >= 0 }?.let { flags[it] = PLACE_TARGET } }
        relevantFor = m
        relevantFlags = flags
        relevantOrder = places.indices.sortedByDescending { flags[it] }
        return flags
    }

    /** [places]' indices with the target towns first, then the mission's, for the flags [relevant] last answered. */
    var relevantOrder: List<Int> = emptyList()
        private set
}

private fun words(s: String) = buildString {
    var space = true
    for (ch in s) {
        if (ch.isLetterOrDigit()) { append(ch.lowercaseChar()); space = false } else if (!space) { append(' '); space = true }
    }
}.trim()

private fun segmentDistance(px: Double, py: Double, ax: Double, ay: Double, bx: Double, by: Double): Double {
    val dx = bx - ax; val dy = by - ay
    val len2 = dx * dx + dy * dy
    val t = if (len2 == 0.0) 0.0 else (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0.0, 1.0)
    return hypot(px - (ax + t * dx), py - (ay + t * dy))
}

private fun placeLevel(type: String) = when (type) { "city" -> 1; "town" -> 2; else -> 3 }

@Composable
fun rememberGeo(imagePath: String?, sizeFt: Double): GeoPaths? {
    val id = mapIdOf(imagePath)
    val geo by produceState<GeoPaths?>(null, id, sizeFt) { value = id?.let { Repo.geo(it) }?.let { GeoPaths(id, it, sizeFt) } }
    return geo
}

private val labelShadow = Shadow(Color.Black.copy(alpha = 0.85f), blurRadius = 4f)

/**
 * Borders, provinces, region names and towns.
 *
 * [mission] is false for a map that is a tool rather than the mission map — the weather editor draws a theater
 * the pilot picked, which is often not the one they are flying, and the target ring of a briefing for somewhere
 * else is worse than no landmark at all.
 */
fun DrawScope.drawLandmarks(
    pr: MapProjection, g: GeoPaths, tm: TextMeasurer, mission: Boolean = true, lineLayer: LandmarkLayer? = null,
    /** the style the map under them is drawn in, when it is not the pilot's own ([MapLook.style]): Upd Kneeboard's route map */
    styleOverride: String? = null,
    /** which towns ([MapLook.places]'s values), when not the pilot's own: the Planner's DataCard and attack maps */
    places: Int = MapLook.places,
) {
    val style = styleOverride ?: MapLook.style
    // BMS's own chart has its borders, towns and names printed in it
    val mid = g.mapId
    if (mid != null && BmsChart.isChart(style) && BmsChart.nativeZ(mid, null) != null) return
    val light = MapLook.isLight(style)
    val photo = style == "satellite" // busy imagery: a little more contrast for the faint layers
    val dp = density
    // borders and provinces: from the map's cached layer when it keeps one ([LandmarkLayer]), else stroked here
    if (lineLayer == null || !lineLayer.draw(this, pr, g)) drawLandmarkLines(pr, g, style)
    val placed = ArrayList<Rect>()
    /** Draws a label unless it would leave the view or crowd a label already placed (with some breathing room). */
    fun label(text: String, center: Offset, style: TextStyle, maxWidthPx: Int = Int.MAX_VALUE, gapDp: Float = 6f): Boolean {
        if (center.x < 0 || center.y < 0 || center.x > size.width || center.y > size.height) return false
        // laid out once and kept (MapText): a pan draws the same labels on every frame
        val l = MapText.label(this, tm, text, style, maxWidthPx.coerceAtLeast(40))
        val r = Rect(center.x - l.width / 2f, center.y - l.height / 2f, center.x + l.width / 2f, center.y + l.height / 2f)
        if (r.left < 0 || r.top < 0 || r.right > size.width || r.bottom > size.height) return false
        val gap = gapDp * dp
        val padded = Rect(r.left - gap, r.top - gap / 2, r.right + gap, r.bottom + gap / 2)
        for (k in placed.indices) if (placed[k].overlaps(padded)) return false
        placed += r
        MapText.draw(this, l, r.topLeft)
        return true
    }

    // country names: large, spaced, faint
    if (MapLook.borders) for (cn in g.geo.countries) {
        val onScreenPx = cn.r * pr.pxPerNm
        if (onScreenPx < 70f) continue
        // whole sizes and widths in steps: a zoom would otherwise lay the name out afresh on every frame (MapText)
        val sp = (onScreenPx / 22f).coerceIn(12f, 22f).roundToInt().toFloat()
        label(cn.n.uppercase(), pr.toScreen(cn.x, cn.y), TextStyle(
            color = (if (light) Color(0xFF4A3A55) else Color.White).copy(alpha = if (light) 0.5f else 0.45f),
            fontSize = sp.sp, fontWeight = FontWeight.Bold, letterSpacing = (sp / 5f).sp, textAlign = TextAlign.Center, shadow = if (light) null else labelShadow,
        ), maxWidthPx = widthStep(onScreenPx * 1.2f))
    }

    // towns: a faint dashed ring with a transparent fill, names by importance as you zoom in
    // (Mission: only the mission's towns, at every zoom; without a mission for this map it shows cities)
    val placeColor = if (light) Color(0xFF3F3122) else Color(0xFFFFE6A8)
    // one dashed stroke for every town's ring, not one made for each town on each frame
    val townRing = Stroke((if (photo) 1.3f else 1f) * dp, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * dp, 3f * dp)))
    val townRingSolid = Stroke((if (photo) 1.1f else 0.8f) * dp)
    val ringFill = placeColor.copy(alpha = if (light) 0.06f else if (photo) 0.1f else 0.07f)
    val ringInk = placeColor.copy(alpha = if (light) 0.4f else if (photo) 0.55f else 0.32f)
    // made once a frame, not once a label: the label cache (MapText) is keyed by the style
    val townStyles = Array(3) { k ->
        val level = k + 1
        TextStyle(
            color = placeColor.copy(alpha = when (level) { 1 -> 0.92f; 2 -> 0.8f; else -> 0.7f }),
            fontSize = when (level) { 1 -> 11.sp; 2 -> 10.sp; else -> 9.sp },
            fontWeight = if (level == 1) FontWeight.SemiBold else FontWeight.Normal,
            shadow = if (light) null else labelShadow,
        )
    }
    if (places > 0) {
        var labels = 0
        val maxLabels = 90
        val relevant = if (mission && places == MapLook.MISSION) MapFocus.mission?.takeIf { it.mapId == g.mapId }?.let { g.relevant(it) } else null
        val maxLevel = if (places == MapLook.MISSION) 1 else places
        val targetColor = if (light) Color(0xFFB4441A) else Hud.Amber
        // target towns first, so their names always get a place
        // (worked out with the flags, once per mission, not sorted again on every frame)
        val order: Iterable<Int> = if (relevant == null) g.places.indices else g.relevantOrder
        for (i in order) {
            val p = g.places[i]
            val level = placeLevel(p.t)
            if (relevant != null && relevant[i] == PLACE_TARGET) {
                val c = pr.toScreen(p.x, p.y)
                if (c.x < -60 || c.y < -60 || c.x > size.width + 60 || c.y > size.height + 60) continue
                val rPx = max((when (level) { 1 -> 9000.0; 2 -> 4200.0; else -> 1900.0 } / 6076.12 * pr.pxPerNm).toFloat(), 13f * dp)
                // solid amber ring with a soft fill and a small target mark
                drawCircle(targetColor.copy(alpha = 0.16f), rPx, c)
                drawCircle(Color.Black.copy(alpha = if (light) 0.25f else 0.55f), rPx, c, style = Stroke(3.6f * dp))
                drawCircle(targetColor, rPx, c, style = Stroke(2f * dp))
                val tick = min(rPx * 0.45f, 7f * dp)
                for ((dx, dy) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) {
                    drawLine(targetColor, c + Offset(dx * (rPx - tick), dy * (rPx - tick)), c + Offset(dx * (rPx + tick * 0.6f), dy * (rPx + tick * 0.6f)), strokeWidth = 2f * dp)
                }
                // name above the ring: the mission symbols (target steerpoint, contacts) sit on it and label to the right
                label(p.n.uppercase(), c - Offset(0f, rPx + 11f * dp), TextStyle(
                    color = targetColor, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp,
                    shadow = Shadow(if (light) Color.White else Color.Black, blurRadius = if (light) 3f else 5f),
                ), gapDp = 4f)
                labels++
                continue
            }
            if (relevant != null) {
                if (relevant[i] == PLACE_OTHER) continue
            } else {
                if (level > maxLevel) continue
                val minScale = when (level) { 1 -> 1f; 2 -> 1.8f; else -> 3.5f }
                if (pr.scale < minScale) continue
            }
            val c = pr.toScreen(p.x, p.y)
            if (c.x < -40 || c.y < -40 || c.x > size.width + 40 || c.y > size.height + 40) continue
            val radiusFt = when (level) { 1 -> 9000.0; 2 -> 4200.0; else -> 1900.0 }
            val rPx = (radiusFt / 6076.12 * pr.pxPerNm).toFloat()
            // a ring far larger than the page (deep in) is a dashed circle of thousands of dashes nobody sees whole
            val ring = rPx >= 5f && rPx < 3f * max(size.width, size.height)
            if (ring) {
                drawCircle(ringFill, rPx, c)
                // A dashed circle is stroked and dashed on the processor every frame (the GPU draws only a plain one
                // itself), and a small one has room for a handful of dashes anyway: under 14 dp it is drawn plain.
                drawCircle(ringInk, rPx, c, style = if (rPx < 14f * dp) townRingSolid else townRing)
            }
            if (labels < maxLabels) {
                val style = townStyles[level - 1]
                if (label(p.n, c + Offset(0f, max(rPx, 4f * dp) + 7f * dp), style, gapDp = if (ring) 4f else 10f)) {
                    labels++
                    if (!ring) drawCircle(placeColor.copy(alpha = 0.6f), (if (level == 1) 2.6f else 1.8f) * dp, c)
                }
            }
        }
    }

    // region (province, governorate) names: small, italic, only when the region is large on screen
    if (MapLook.provinces) for (r in g.geo.regions) {
        val onScreenPx = r.r * pr.pxPerNm
        if (onScreenPx < 110f || onScreenPx > 2600f) continue
        label(r.n, pr.toScreen(r.x, r.y), TextStyle(
            color = (if (light) Color(0xFF5F5066) else Color.White).copy(alpha = if (light) 0.55f else 0.42f),
            fontSize = 10.sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, shadow = if (light) null else labelShadow,
        ), maxWidthPx = widthStep(onScreenPx * 0.8f))
    }
}

/** The province and border lines of [drawLandmarks], stroked (the expensive part of a map's frame on a phone's GPU). */
internal fun DrawScope.drawLandmarkLines(pr: MapProjection, g: GeoPaths, style: String = MapLook.style) {
    val light = MapLook.isLight(style)
    val photo = style == "satellite"
    val hi = pr.side > 3200f
    val unit = 1f / pr.side
    val dp = density
    // the cells of the unit square the view shows (one cell of margin: a segment belongs to the cell of its middle)
    val grid = GeoLines.GRID
    val cu0 = (floor(-pr.left / pr.side * grid).toInt() - 1).coerceIn(0, grid - 1)
    val cu1 = (floor((size.width - pr.left) / pr.side * grid).toInt() + 1).coerceIn(0, grid - 1)
    val cv0 = (floor(-pr.top / pr.side * grid).toInt() - 1).coerceIn(0, grid - 1)
    val cv1 = (floor((size.height - pr.top) / pr.side * grid).toInt() + 1).coerceIn(0, grid - 1)
    val fewCells = (cu1 - cu0 + 1) * (cv1 - cv0 + 1) <= grid * grid / 3
    fun lines(path: GeoLines, color: Color, widthDp: Float, dash: FloatArray? = null) = withTransform({ translate(pr.left, pr.top); scale(pr.side, pr.side, Offset.Zero) }) {
        // The path is drawn in the unit square, so every length is divided by the side of the theater on screen.
        // Zoomed far enough in that divides the dash intervals to zero, and Skia answers a dash of nothing with a
        // null effect — which Compose then tries to wrap, and the window dies with "Can't wrap nullptr". A dash
        // nobody could see is not worth a crash: below that, the line is simply drawn solid.
        // Deep in (past the bundled levels) one cell of the grid holds tens of kilometres of line dashed every few
        // metres: the line is drawn solid there, which is also how a border looks at that scale.
        val effect = dash?.takeIf { pr.side < 300_000f }?.let { d ->
            val lengths = FloatArray(d.size) { d[it] * dp * unit }
            if (lengths.any { it > 0f } && lengths.all { it.isFinite() && it >= 0f }) PathEffect.dashPathEffect(lengths) else null
        }
        val stroke = Stroke(widthDp * dp * unit, pathEffect = effect)
        // zoomed in, only the cells on screen: the rest of the theater is neither stroked nor dashed
        if (fewCells) for (cv in cv0..cv1) for (cu in cu0..cu1) path.cells[cv * grid + cu]?.let { drawPath(it, color, style = stroke) }
        else drawPath(path.whole, color, style = stroke)
    }
    // provinces: thin, dashed, faint, and only once zoomed in a little
    if (MapLook.provinces && pr.side >= 1400f) {
        lines(if (hi) g.provincesHi else g.provincesLo, if (light) Color(0xFF6E5D78).copy(alpha = 0.5f) else Color.White.copy(alpha = if (photo) 0.42f else 0.28f), if (photo) 1.2f else 1f, floatArrayOf(5f, 4f))
    }
    // international borders: a casing for contrast, then a clear line; disputed lines dashed
    if (MapLook.borders) {
        val casing = if (light) Color.White.copy(alpha = 0.75f) else Color.Black.copy(alpha = 0.5f)
        val main = if (light) Color(0xFF5B3F6B) else Color(0xFFF7E7C6).copy(alpha = 0.9f)
        lines(if (hi) g.bordersHi else g.bordersLo, casing, 4.6f)
        lines(if (hi) g.bordersHi else g.bordersLo, main, 2.2f)
        lines(if (hi) g.disputedHi else g.disputedLo, casing, 3.6f, floatArrayOf(7f, 5f))
        lines(if (hi) g.disputedHi else g.disputedLo, main, 1.6f, floatArrayOf(7f, 5f))
    }
}

/**
 * The border and province lines kept as a picture on the GPU between frames ([drawLandmarkLines] recorded into an
 * offscreen [layer] a margin larger than the view). A phone's GPU strokes a long line in software — a mask the size
 * of the screen, made and uploaded again on every frame — and that was most of what was left of a pan's frame on a
 * tablet once the labels were cached. A pan now only moves the picture; it is drawn again when the view leaves it.
 * A zoom draws it scaled until the scale is a quarter off, and again at the exact scale once the zoom rests
 * ([settled], bumped by the map a moment after the last change of scale). Android only: the PC and the browser
 * (Skia) draw the lines directly.
 */
class LandmarkLayer(private val layer: androidx.compose.ui.graphics.layer.GraphicsLayer) {
    init { layer.compositingStrategy = androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen }

    /** bumped by the map when a zoom has come to rest */
    var settled = 0
    private var seenSettled = 0
    private var key: Any? = null
    private var side = 0f
    private var ox = 0f
    private var oy = 0f
    private var w = 0
    private var h = 0
    private var empty = true

    private data class Key(val g: GeoPaths, val style: String, val borders: Boolean, val provinces: Boolean, val density: Float, val provBand: Boolean, val hi: Boolean)

    /** Draws the lines for [pr]; false when it cannot (too large a view), and the caller strokes them itself. */
    fun draw(scope: DrawScope, pr: MapProjection, g: GeoPaths): Boolean = with(scope) {
        if (!MapLook.borders && !(MapLook.provinces && pr.side >= 1400f)) return true
        val k = Key(g, MapLook.style, MapLook.borders, MapLook.provinces, density, pr.side >= 1400f, pr.side > 3200f)
        val f = if (side > 0f) pr.side / side else 0f
        val rest = settled != seenSettled
        seenSettled = settled
        // the part of the theater square the view shows, in the square's pixels at the current scale
        val vx0 = max(0f, -pr.left); val vy0 = max(0f, -pr.top)
        val vx1 = min(pr.side, size.width - pr.left); val vy1 = min(pr.side, size.height - pr.top)
        val covers = if (empty) vx1 <= vx0 || vy1 <= vy0 else (f * ox <= vx0 + 0.5f && f * oy <= vy0 + 0.5f && f * (ox + w) >= vx1 - 0.5f && f * (oy + h) >= vy1 - 0.5f)
        val fresh = k == key && f in 0.8f..1.25f && covers && !(rest && f != 1f)
        if (!fresh) {
            if (!record(this, pr, g)) { key = null; return false }
            key = k
        }
        if (empty) return true
        val s = pr.side / side
        val tx = pr.left + s * ox
        val ty = pr.top + s * oy
        if (s == 1f) {
            // whole pixels, as the map's tiles are placed: a picture moved by a fraction of one is resampled, and blurs
            translate(kotlin.math.round(tx), kotlin.math.round(ty)) { drawLayer(layer) }
        } else {
            withTransform({ translate(tx, ty); scale(s, s, Offset.Zero) }) { drawLayer(layer) }
        }
        true
    }

    private fun record(scope: DrawScope, pr: MapProjection, g: GeoPaths): Boolean = with(scope) {
        val m = if (com.bmscompanion.app.data.Repo.lowMemory) 128f else 256f
        val x0 = max(0f, -pr.left - m); val y0 = max(0f, -pr.top - m)
        val x1 = min(pr.side, size.width - pr.left + m); val y1 = min(pr.side, size.height - pr.top + m)
        side = pr.side
        if (x1 <= x0 || y1 <= y0) { empty = true; return true }
        ox = floor(x0); oy = floor(y0)
        w = ceil(x1 - ox).toInt(); h = ceil(y1 - oy).toInt()
        if (w > 4096 || h > 4096) { empty = true; return false }
        empty = false
        val p0 = MapProjection(-ox, -oy, pr.side, pr.sizeFt, pr.scale)
        layer.record(androidx.compose.ui.unit.Density(density, fontScale), layoutDirection, IntSize(w, h)) { drawLandmarkLines(p0, g) }
        true
    }
}

/** A label's width allowance in steps of a sixteenth to an eighth, so a zoom reuses the label laid out a frame before (MapText). */
private fun widthStep(px: Float): Int {
    if (px >= 4096f) return Int.MAX_VALUE
    var step = 16
    while (step * 16 < px) step *= 2
    return ((px / step).toInt() + 1) * step
}

// ------------------------------------------------------------------ controls

/**
 * + and − buttons for maps (browsers and mice without pinch or wheel); [onZoom] gets the zoom factor. On a device
 * worked by finger ([com.bmscompanion.app.data.Platform.touchFirst]) the keys are a finger's size, 48 dp.
 */
@Composable
fun MapZoomButtons(onZoom: (Float) -> Unit, modifier: Modifier = Modifier) {
    // the Taxi page's outlined square keys, apart (the overhaul, S5: one zoom key everywhere)
    val finger = com.bmscompanion.app.data.Platform.touchFirst
    Column(modifier, verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(if (finger) 10.dp else 6.dp)) {
        SquareZoomKey(androidx.compose.material.icons.Icons.Default.Add, "Zoom in") { onZoom(ZoomMath.BUTTON) }
        SquareZoomKey(androidx.compose.material.icons.Icons.Default.Remove, "Zoom out") { onZoom(1f / ZoomMath.BUTTON) }
    }
}

/** A "Map" chip that opens the map style and landmark options. */
@Composable
fun MapLookButton() {
    var open by remember { mutableStateOf(false) }
    Box {
        HudChip("Map: ${MapLook.styleName(MapLook.style)} ▾", open) { open = !open }
        DropdownMenu(open, onDismissRequest = { open = false }, modifier = Modifier.hudPlate().widthIn(min = 230.dp)) { MapLookMenuItems() }
    }
}

/** The map style and landmark options on their own, for any menu that wants them (the kneeboard's ⋯, for one). */
@Composable
fun MapLookMenuItems() {
    LaunchedEffect(Unit) { BmsChart.refresh(); BmsMovingMap.refresh() }
    MenuHeader("MAP STYLE")
    MapLook.styles.forEach { (key, name) ->
        MenuRow(onClick = { MapLook.chooseStyle(key) }) {
            RadioButton(MapLook.style == key, onClick = { MapLook.chooseStyle(key) }, colors = RadioButtonDefaults.colors(selectedColor = Hud.Amber))
            Text(name, color = Hud.Text, fontSize = 14.sp)
        }
    }
    HorizontalDivider(color = Hud.Outline.copy(alpha = 0.6f))
    MenuHeader("LANDMARKS")
    MenuRow(onClick = { MapLook.showBorders(!MapLook.borders) }) {
        Checkbox(MapLook.borders, { MapLook.showBorders(it) }, colors = CheckboxDefaults.colors(checkedColor = Hud.Amber))
        Text("Country borders and names", color = Hud.Text, fontSize = 14.sp)
    }
    MenuRow(onClick = { MapLook.showProvinces(!MapLook.provinces) }) {
        Checkbox(MapLook.provinces, { MapLook.showProvinces(it) }, colors = CheckboxDefaults.colors(checkedColor = Hud.Amber))
        Text("Provinces and governorates", color = Hud.Text, fontSize = 14.sp)
    }
    MenuHeader("TOWNS")
    MapLook.placeOptions.forEach { (i, name) ->
        MenuRow(onClick = { MapLook.showPlaces(i) }) {
            RadioButton(MapLook.places == i, onClick = { MapLook.showPlaces(i) }, colors = RadioButtonDefaults.colors(selectedColor = Hud.Amber))
            Column(Modifier.padding(vertical = if (i == MapLook.MISSION) 4.dp else 0.dp)) {
                Text(name, color = Hud.Text, fontSize = 14.sp)
                if (i == MapLook.MISSION) Text(
                    if (MapFocus.mission != null) "Towns in the briefing and along the route" else "Towns of the briefing (cities until a mission is loaded)",
                    color = Hud.TextDim, fontSize = 11.sp,
                )
            }
        }
    }
    // each device its own (the review, #27)
    Row(verticalAlignment = Alignment.CenterVertically) {
        MenuHeader("LABEL SIZE")
        com.bmscompanion.app.ui.screens.mission.ScopeTag(com.bmscompanion.app.ui.screens.mission.SettingScope.THIS_DEVICE, Modifier.padding(start = 8.dp, top = 6.dp))
    }
    MapLabelSizeChips(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp))
}

/** 100 % … 200 %: the map labels' size on this device ([MapLook.labelPct]). */
@Composable
fun MapLabelSizeChips(modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
        MapLook.labelOptions.forEach { p ->
            val on = MapLook.labelPct == p
            Text(
                "$p%", color = if (on) Hud.Text else Hud.TextDim, fontSize = 12.5.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                    .border(1.dp, if (on) Hud.OutlineStrong else Hud.Outline.copy(alpha = 0.6f), androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                    .markBar(on, foot = true)
                    .clickable { MapLook.chooseLabelPct(p) }.padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun MenuHeader(text: String) = Text(text, Modifier.padding(start = 14.dp, top = 8.dp, bottom = 2.dp), fontSize = 10.sp, color = Hud.LabelFaint, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)

@Composable
private fun MenuRow(onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(Modifier.clickable(onClick = onClick).padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(2.dp))
        content()
    }
}
