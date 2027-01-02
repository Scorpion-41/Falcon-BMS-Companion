package com.bmscompanion.app.ui.screens

import com.bmscompanion.app.ui.components.rowBand
import com.bmscompanion.app.ui.components.BandedRows
import com.bmscompanion.app.ui.components.bandRow
import com.bmscompanion.app.ui.components.markBar
import com.bmscompanion.app.ui.components.ruledRow
import com.bmscompanion.app.ui.components.quietKey
import com.bmscompanion.app.ui.theme.hudRound
import androidx.compose.foundation.Canvas
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.bmscompanion.app.data.Airport
import com.bmscompanion.app.data.AirportSet
import com.bmscompanion.app.data.DataIndex
import com.bmscompanion.app.data.RadioEntry
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.RunwayEnd
import com.bmscompanion.app.data.Theater
import com.bmscompanion.app.ui.Routes
import com.bmscompanion.app.ui.components.AdaptiveSplit
import com.bmscompanion.app.ui.components.BmsTopBar
import com.bmscompanion.app.ui.components.ContentColumn
import com.bmscompanion.app.ui.components.EmptyState
import com.bmscompanion.app.ui.components.FavoriteButton
import com.bmscompanion.app.ui.components.Fmt
import com.bmscompanion.app.ui.components.KeyValueRow
import com.bmscompanion.app.ui.components.ListDetail
import com.bmscompanion.app.ui.components.AlphabetScrubber
import com.bmscompanion.app.ui.components.ListRow
import com.bmscompanion.app.ui.components.LoadingBox
import com.bmscompanion.app.ui.components.SearchField
import com.bmscompanion.app.ui.components.AirfieldChart
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.components.isMedium
import com.bmscompanion.app.ui.components.Stat
import com.bmscompanion.app.ui.components.StatGrid
import com.bmscompanion.app.ui.components.Tag
import com.bmscompanion.app.ui.components.TagFlow
import com.bmscompanion.app.ui.components.TheaterMap
import com.bmscompanion.app.ui.components.isWide
import com.bmscompanion.app.ui.components.rememberMapState
import com.bmscompanion.app.ui.go
import com.bmscompanion.app.ui.components.safeText
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.ink
import com.bmscompanion.app.ui.theme.LocalExtra
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.hypot

const val FT_PER_NM = 6076.12

/** Bearing (true) and range in nm from point a to b (theater coords: x north, y east). */
fun bearingRange(ax: Double, ay: Double, bx: Double, by: Double): Pair<Double, Double> {
    val dn = bx - ax; val de = by - ay
    val brg = (Math.toDegrees(atan2(de, dn)) + 360) % 360
    return brg to hypot(dn, de) / FT_PER_NM
}

/**
 * The theater the app is set to, and the menu that changes it. [prominent] is the Reference section's own: taller,
 * outlined in the theater colour and labelled THEATER, because it sits beside the section's four pages and has to
 * read as a control of the same weight rather than as a caption. [fill] stretches it across the width it is given.
 */
@Composable
fun TheaterPicker(current: String, modifier: Modifier = Modifier, prominent: Boolean = false, fill: Boolean = false, onPick: (String) -> Unit) {
    val index by produceState<DataIndex?>(null, com.bmscompanion.app.ui.screens.mission.ImportedTheaters.version) { value = Repo.index() }
    var open by remember { mutableStateOf(false) }
    val t = index?.theaters?.firstOrNull { it.id == current }
    // the theater shown is Falcon BMS's own while followed (review #13): said beside its name
    val bms = Repo.bmsTheater.value
    val followed = Repo.followBms.value && bms != null && bms == current
    Box(modifier) {
        if (prominent) {
            // the Panel's field: flat, a square edge, no tint (the owner wants the panel quiet), one line 40 dp tall
            val shape = RoundedCornerShape(3.dp)
            Row(
                Modifier.then(if (fill) Modifier.fillMaxWidth() else Modifier).height(if (com.bmscompanion.app.data.Platform.touchFirst) 48.dp else 40.dp).clip(shape)
                    .border(1.dp, Hud.OutlineStrong, shape)
                    .clickable { open = true }.padding(start = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Public, null, tint = Hud.TextDim, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                // stretched across the line, the name takes the room and the count and the arrow sit at the far end
                Row(Modifier.weight(1f, fill = fill), verticalAlignment = Alignment.CenterVertically) {
                    Text(com.bmscompanion.app.data.TheaterLabels.of(t?.name ?: current), color = Hud.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (followed) Text(" · BMS", color = Hud.TextDim, fontSize = 13.sp, maxLines = 1, softWrap = false)
                    if (t?.imported == true) ImportedMark(Modifier.padding(start = 6.dp))
                }
                t?.airportCount?.let { Text("$it airfields", color = Hud.TextDim, fontSize = 12.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 10.dp)) }
                Icon(Icons.Default.ArrowDropDown, "Change theater", tint = Hud.TextDim)
            }
        } else {
            Row(
                // a quiet key (the overhaul): a hairline box, no tint, the legend in the panel's ink
                Modifier.heightIn(min = 38.dp).quietKey().clickable { open = true }.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Public, null, tint = Hud.TextDim, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(com.bmscompanion.app.data.TheaterLabels.of(t?.name ?: current), color = Hud.Text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                if (followed) Text(" · BMS", color = Hud.TextDim, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                if (t?.imported == true) ImportedMark(Modifier.padding(start = 4.dp))
                Icon(Icons.Default.ArrowDropDown, null, tint = Hud.TextDim)
            }
        }
        DropdownMenu(open, { open = false }) {
            // following Falcon BMS's theater, or a theater pinned (review #13); a pick below pins it
            val bmsName = bms?.let { id -> index?.theaters?.firstOrNull { it.id == id }?.name }
            if (followed) {
                Text(
                    "Following Falcon BMS: ${com.bmscompanion.app.data.TheaterLabels.of(bmsName ?: current)}",
                    color = Hud.TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
                Text(
                    "PIN ANOTHER THEATER", color = Hud.Label, style = com.bmscompanion.app.ui.theme.LocalExtra.current.overline,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 2.dp),
                )
            } else if (!Repo.followBms.value) {
                DropdownMenuItem(
                    text = {
                        Column(Modifier.widthIn(max = 320.dp)) {
                            Text("Follow Falcon BMS")
                            Text(
                                bmsName?.let { "Show ${com.bmscompanion.app.data.TheaterLabels.of(it)}, the theater BMS is set to" }
                                    ?: "Show the theater BMS is set to while linked to the PC",
                                fontSize = 11.sp, color = Hud.TextDim,
                            )
                        }
                    },
                    onClick = { Repo.setFollowBms(true); open = false },
                )
                androidx.compose.material3.HorizontalDivider(color = Hud.Outline)
            }
            index?.theaters?.filter { it.listed }?.forEach { th ->
                DropdownMenuItem(
                    text = {
                        Column(Modifier.widthIn(max = 320.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(com.bmscompanion.app.data.TheaterLabels.of(th.name), color = if (th.id == current) Hud.Cyan else Color.Unspecified)
                                if (th.imported) ImportedMark(Modifier.padding(start = 6.dp))
                            }
                            Text("${th.airportCount} airfields", fontSize = 11.sp, color = Hud.TextDim)
                        }
                    },
                    onClick = { onPick(th.id); open = false },
                )
            }
        }
    }
}

/** The `airports` route: the Reference section, open on Airfields. */
@Composable
fun AirportsScreen(nav: NavHostController) = ReferenceScreen(nav, ReferenceTab.AIRFIELDS)

/** The theater and its airfields, loaded together, and nothing while a new theater loads: never one theater's map with another's fields. */
@Composable
private fun rememberTheaterAirports(theaterId: String): Pair<Theater, AirportSet>? {
    val data by produceState<Pair<Theater, AirportSet>?>(null, theaterId) {
        value = null
        val th = Repo.theater(theaterId)
        value = th?.let { it to Repo.airportSet(it.airportSet) }
    }
    return data?.takeIf { it.first.id == theaterId }
}

/**
 * The Airfields page of the Reference section: the airfield list (with the airfield itself beside it on a wide
 * screen), and the theater's Navaids and Radio as its own two sub-pages. The map is a page of the section now
 * ([AirfieldsMapPage]), and the theater is chosen in the section's bar.
 */
@Composable
internal fun AirfieldsPage(nav: NavHostController) {
    val theaterId = Repo.selectedTheater.value
    val data = rememberTheaterAirports(theaterId)
    var saved by rememberSaveable { mutableIntStateOf(0) }
    val tab = saved.coerceIn(0, 2)
    var selected by rememberSaveable(theaterId) { mutableStateOf<Int?>(null) }
    // wide screens: the list beside the field until one is picked, then the field alone (back arrow = the list)
    var listOpen by rememberSaveable(theaterId) { mutableStateOf(true) }
    val wide = isWide()
    val open: (Int) -> Unit = { id -> if (wide) selected = id else nav.go(Routes.airport(theaterId, id)) }

    val header: @Composable () -> Unit = {
        // sub-pages under the Reference bar's page keys (sign-off M7): option keys, one tier lighter
        com.bmscompanion.app.ui.components.SubTabs(
            listOf("Airfields", "Navaids", "Radio"), tab,
            modifier = if (wide) Modifier.widthIn(max = 520.dp) else Modifier,
        ) { saved = it }
    }

    if (wide) {
        // Tablet landscape and the PC: the list with the airfield beside it; Navaids and Radio centred.
        LaunchedEffect(data, wide) { if (selected == null) data?.second?.airports?.firstOrNull()?.let { selected = it.id } }
        Column(Modifier.fillMaxSize()) {
            header()
            val (th, s) = data ?: run { LoadingBox(); return@Column }
            when (tab) {
                // Picking a field folds the list away and gives the field the whole width; the airfield's back
                // arrow brings the list back, with the search and the scroll as they were.
                0 -> Row(Modifier.fillMaxSize()) {
                    val showList = listOpen || selected == null
                    // folded to no width rather than taken away, so the search and the scroll survive
                    Box(Modifier.width(if (showList) 400.dp else 0.dp).fillMaxHeight().clipToBounds()) { AirportList(s.airports, selected) { selected = it; listOpen = false } }
                    if (showList) Box(Modifier.width(1.dp).fillMaxHeight().background(Hud.Outline.copy(alpha = 0.5f)))
                    androidx.activity.compose.BackHandler(enabled = !showList) { listOpen = true }
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        selected?.let { id ->
                            AirportDetail(nav, theaterId, id, if (listOpen) null else ({ listOpen = true }))
                        } ?: EmptyState("Select an airfield")
                    }
                }
                1 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { Box(Modifier.widthIn(max = 900.dp)) { NavaidList(s) { nav.go(Routes.airport(th.id, it)) } } }
                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { Box(Modifier.widthIn(max = 900.dp)) { RadioList(th) } }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        header()
        val (th, s) = data ?: run { LoadingBox(); return@Column }
        when (tab) {
            0 -> AirportList(s.airports, selected, open)
            1 -> NavaidList(s, open)
            else -> RadioList(th)
        }
    }
}

/**
 * The Map page of the Reference section: the theater map with every airfield, navaid and town on it and a search
 * over all three. On a wide screen a tapped airfield opens beside the map; on a phone it opens as its own page.
 */
@Composable
internal fun AirfieldsMapPage(nav: NavHostController) {
    val theaterId = Repo.selectedTheater.value
    val data = rememberTheaterAirports(theaterId)
    var mapSelected by rememberSaveable(theaterId) { mutableStateOf<Int?>(null) }
    val wide = isWide()
    val (th, s) = data ?: run { LoadingBox(); return }
    // a new theater is a new map: its own view, its own search, nothing picked
    androidx.compose.runtime.key(theaterId) {
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight()) { AirportMap(th, s, directOpen = true, onOpen = { mapSelected = it }) }
                mapSelected?.let { id ->
                    Box(Modifier.width(1.dp).fillMaxHeight().background(Hud.Outline.copy(alpha = 0.5f)))
                    Box(Modifier.width(460.dp).fillMaxHeight()) { androidx.compose.runtime.key(id) { AirportDetail(nav, theaterId, id) { mapSelected = null } } }
                }
            }
        } else {
            AirportMap(th, s, onOpen = { nav.go(Routes.airport(theaterId, it)) })
        }
    }
}

@Composable
private fun AirportList(list: List<Airport>, selected: Int?, onOpen: (Int) -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    val types = remember(list) { list.map { airportKind(it) }.distinct().sorted() }
    val filtered = remember(list, q, type) {
        val nq = q.norm()
        list.filter { a ->
            (type == null || airportKind(a) == type) &&
                (nq.isEmpty() || a.name.norm().contains(nq) || (a.icao?.norm()?.contains(nq) == true) ||
                    (a.tacan?.label?.norm() == nq) || a.runways.any { it.ends.any { e -> e.ils?.norm() == nq } } ||
                    listOfNotNull(a.freqs?.towerUhf, a.freqs?.towerVhf, a.freqs?.approachUhf, a.freqs?.groundUhf).any { it.norm().startsWith(nq) })
        }
    }
    val rows = rememberLazyListState()
    // the search stays at the top however far the list is scrolled; the kinds and the count scroll with it
    Column(Modifier.fillMaxSize()) {
    com.bmscompanion.app.ui.components.PinnedSearchField(q, { q = it }, "Name, ICAO, TACAN (75X), ILS or frequency")
    Box(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize(), state = rows, contentPadding = PaddingValues(bottom = 24.dp, end = 20.dp)) {
        item {
            // ends where the A-Z scrubber begins (26 dp from the edge; the list keeps 20)
            com.bmscompanion.app.ui.components.ChipRow(types, type, { it }, { type = it }, modifier = Modifier.padding(end = 6.dp))
            Text("${filtered.size} airfields", style = LocalExtra.current.monoSmall, color = Hud.TextFaint, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }
        items(filtered, key = { it.id }) { a ->
            ListRow(
                title = a.name,
                subtitle = listOfNotNull(
                    a.runways.joinToString(" ") { it.name }.ifBlank { null },
                    a.freqs?.towerUhf?.let { "TWR $it" },
                ).joinToString(" · "),
                selected = selected == a.id,
                leading = {
                    Box(Modifier.width(52.dp), contentAlignment = Alignment.Center) {
                        Text(a.icao ?: "—", style = LocalExtra.current.monoSmall, color = if (a.icao != null) Hud.Amber else Hud.TextFaint, fontWeight = FontWeight.Bold)
                    }
                },
                trailing = { a.tacan?.let { Tag(it.label, Hud.Green) } },
                onClick = { onOpen(a.id) },
            )
        }
    }
    // one row above the airfields: the kinds and the count (the search is pinned above the list)
    AlphabetScrubber(filtered, rows, { it.name }, before = 1)
    }
    }
}

private val carrierName = Regex("(^|\\s)(CV|CVN|LHD|USS|TAKR|Carrier)", RegexOption.IGNORE_CASE)
/** name → is a carrier: the maps ask for every field on every frame, and compiling the pattern each time was a fifth of a pan's frame */
private val carrierNames = HashMap<String, Boolean>()

fun airportKind(a: Airport): String = when {
    synchronized(carrierNames) { carrierNames.getOrPut(a.name) { carrierName.containsMatchIn(a.name) } } -> "Carrier"
    // a ship whose name says nothing (the Falklands type their fleet "Airbase": HMS HERMES, SAO PAULO): the extractor
    // gives a field its ATC elevation or the ground under its runways, and a ship neither — nothing stands on its deck
    // and no ATC record has it (`--divertcheck` holds this against every ground chart's `ship`)
    a.elevationFt == null && a.atc == null -> "Carrier"
    // (BMS's station list calls some airstrips highway strips by another name: Kilchu, Tanchon, Hyangsan … 1.4.1)
    a.name.contains("highway", true) || a.fullName.contains("highway", true) -> "Highway strip"
    else -> a.type
}

/** One searchable thing on the theater map. */
private data class MapHit(val kind: String, val title: String, val sub: String, val x: Double, val y: Double, val airport: Airport? = null)

@Composable
/** [directOpen]: tablet mode — tapping an airfield (or an airfield search result) opens it straight away in the side panel. */
private fun AirportMap(th: Theater, set: AirportSet, directOpen: Boolean = false, onOpen: (Int) -> Unit) {
    // every label on the map is measured on every frame of a pan: the default cache of 8 laid each one out afresh
    // each frame (a quarter of a tablet's frame time); 512 holds a theater's fields and navaids
    val tm = rememberTextMeasurer(cacheSize = 512)
    val state = rememberMapState()
    var picked by remember { mutableStateOf<Airport?>(null) }
    // label settings (persisted): field labels 0=off 1=ICAO 2=name; towns, borders and map style are the shared MapLook settings
    var fieldLabels by remember { mutableIntStateOf(Repo.getInt("map_field_labels", 1)) }
    var tacanLabels by remember { mutableStateOf(Repo.getInt("map_tacan_labels", 0) == 1) }
    var navLabels by remember { mutableStateOf(Repo.getInt("map_nav_labels", 0) == 1) }
    var query by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    // The suggestions stay open from the moment the pilot types until one is picked, cleared or the map is tapped —
    // not only while the field has the keyboard: with a mouse, pressing a suggestion took the focus off the field
    // first, the list closed under the pointer, and the click landed on the map (only typing a whole name worked).
    var suggesting by remember { mutableStateOf(false) }
    var highlighted by remember { mutableIntStateOf(0) }
    var marker by remember { mutableStateOf<MapHit?>(null) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // zoom after the keyboard has closed, otherwise the view height changes under the fly-to and the target ends off-centre
    val flyAfterKeyboard: (Double, Double, Double) -> Unit = { x, y, nm -> focus.clearFocus(); scope.launch { kotlinx.coroutines.delay(350); state.flyToSpan(x, y, nm) } }

    val shadow = androidx.compose.ui.graphics.Shadow(Color.Black, blurRadius = 5f)
    val labelStyle = remember { TextStyle(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, shadow = shadow) }
    // the map's inks, not the page's: in the light look these labels still lie on the map, which is drawn as in the dark one
    val mapInks = com.bmscompanion.app.ui.theme.HudSkin.glass
    val subStyle = remember(mapInks) { TextStyle(color = mapInks.green, fontSize = 10.sp, fontWeight = FontWeight.Bold, shadow = shadow) }
    val navStyle = remember(mapInks) { TextStyle(color = mapInks.cyan, fontSize = 10.sp, fontWeight = FontWeight.Medium, shadow = shadow) }

    val index = remember(set) {
        buildList {
            set.airports.forEach { a -> add(MapHit("Airfield", a.name, listOfNotNull(a.icao, a.tacan?.label, a.freqs?.towerUhf?.let { "TWR $it" }).joinToString(" · "), a.x, a.y, a)) }
            set.navaids.forEach { n -> add(MapHit("Navaid", n.name, n.tacan?.label ?: "", n.x, n.y)) }
            set.places.forEach { p -> add(MapHit("Town", p.n, "", p.x, p.y)) }
        }
    }
    val results = remember(query, index) {
        val q = query.trim()
        if (q.length < 2) emptyList() else {
            val nq = q.norm()
            index.mapNotNull { h ->
                val nt = h.title.norm()
                val score = when {
                    h.airport?.icao?.norm() == nq -> 100
                    h.airport?.tacan?.label?.norm() == nq -> 95
                    h.kind == "Navaid" && h.sub.norm() == nq -> 95
                    nt == nq -> 90
                    nt.startsWith(nq) -> 70
                    nt.contains(nq) -> 50
                    h.sub.norm().contains(nq) -> 40
                    else -> 0
                }
                if (score == 0) null else h to score + when (h.kind) { "Airfield" -> 6; "Navaid" -> 5; else -> 0 }
            }.sortedByDescending { it.second }.take(8).map { it.first }
        }
    }
    /** A suggestion picked (click, tap, or Enter for the highlighted one): marked, and the map brought to it. */
    val pick: (MapHit) -> Unit = { h ->
        marker = h; picked = h.airport; suggesting = false
        // close enough for an airfield to be drawn as its own diagram (AirfieldDiagrams); a town and its surroundings
        flyAfterKeyboard(h.x, h.y, when (h.kind) { "Airfield" -> 6.0; "Navaid" -> 10.0; else -> 16.0 })
        if (directOpen) h.airport?.let { onOpen(it.id) }
    }

    Box(Modifier.fillMaxSize()) {
        TheaterMap(
            th.map, th.sizeFt, Modifier.fillMaxSize(), state, fillWidth = isWide(),
            onTap = { x, y, pr ->
                focus.clearFocus()
                suggesting = false
                val best = set.airports.minByOrNull { hypot(it.x - x, it.y - y) }
                picked = best?.takeIf { val p = pr.toScreen(it.x, it.y); val t = pr.toScreen(x, y); hypot((p.x - t.x).toDouble(), (p.y - t.y).toDouble()) < 60 }
                if (directOpen) picked?.let { onOpen(it.id) }
            },
        ) { pr ->
            val placed = ArrayList<androidx.compose.ui.geometry.Rect>()
            // off the screen: nothing to record (zoomed in, most of a theater's fields are)
            fun off(p: Offset) = p.x < -320f || p.y < -40f || p.x > size.width + 40f || p.y > size.height + 40f
            val navRing = Stroke(2f)
            set.navaids.forEach { n ->
                val p = pr.toScreen(n.x, n.y)
                if (off(p)) return@forEach
                drawCircle(Hud.Cyan, 5f, p, style = navRing)
                if (navLabels) placeLabel(tm, n.name + (n.tacan?.let { " " + it.label } ?: ""), p + Offset(8f, 4f), navStyle, placed)
            }
            // airfields first so their labels win over place names
            set.airports.forEach { a ->
                val p = pr.toScreen(a.x, a.y)
                if (off(p)) return@forEach
                val col = when (airportKind(a)) { "Carrier" -> Hud.Blue; "Airbase" -> Hud.Amber; else -> Hud.Green }
                val sel = picked?.id == a.id
                // close in the field is drawn as its own diagram (AirfieldDiagrams), and its symbol steps aside
                if (!com.bmscompanion.app.ui.components.AirfieldDiagrams.drawnAt(p)) {
                    drawCircle(Color.Black.copy(alpha = 0.6f), if (sel) 13f else 9f, p)
                    drawCircle(col, if (sel) 10f else 6f, p)
                }
                val text = when { fieldLabels == 2 -> a.name; fieldLabels == 1 -> a.icao ?: a.name; sel -> a.icao ?: a.name; else -> null }
                val shown = text != null && (sel || placeLabel(tm, text, p + Offset(11f, -14f), labelStyle, placed))
                if (sel && text != null) safeText(tm, text, p + Offset(11f, -14f), labelStyle)
                if (tacanLabels && a.tacan != null) placeLabel(tm, a.tacan.label, p + Offset(11f, if (shown) 6f else -8f), subStyle, placed)
            }
            // search result marker
            marker?.let { m ->
                val c = pr.toScreen(m.x, m.y)
                drawCircle(Hud.Magenta.copy(alpha = 0.25f), 26f, c)
                drawCircle(Hud.Magenta, 26f, c, style = Stroke(3f))
                drawLine(Hud.Magenta, c - Offset(34f, 0f), c - Offset(18f, 0f), 3f); drawLine(Hud.Magenta, c + Offset(18f, 0f), c + Offset(34f, 0f), 3f)
                drawLine(Hud.Magenta, c - Offset(0f, 34f), c - Offset(0f, 18f), 3f); drawLine(Hud.Magenta, c + Offset(0f, 18f), c + Offset(0f, 34f), 3f)
                if (m.airport == null) safeText(tm, m.title, c + Offset(30f, -30f), labelStyle)
            }
        }
        if (!directOpen) picked?.let { a ->
            Row(
                Modifier.align(Alignment.BottomCenter).padding(12.dp).widthIn(max = 520.dp).fillMaxWidth()
                    .clip(hudRound(14)).background(Hud.Surface.copy(alpha = 0.96f)).border(1.dp, Hud.Outline, hudRound(14))
                    .clickable { onOpen(a.id) }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(a.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(a.icao, a.runways.joinToString(" ") { it.name }.ifBlank { null }, a.freqs?.towerUhf?.let { "TWR $it" }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Hud.TextDim)
                }
                a.tacan?.let { Tag(it.label, Hud.Green) }
                Spacer(Modifier.width(8.dp))
                Text("OPEN ›", color = Hud.TextDim, style = MaterialTheme.typography.labelLarge)
            }
        }
        Column(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // slim map search
            Row(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().height(42.dp).clip(RoundedCornerShape(21.dp)).background(Hud.veil(Hud.Bg, 0.9f))
                    .border(1.dp, if (searchFocused) Hud.Cyan else Hud.Outline, RoundedCornerShape(21.dp)).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null, tint = Hud.TextDim, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Find airfield, ICAO, TACAN, navaid, town…", color = Hud.TextFaint, fontSize = 13.sp, maxLines = 1)
                    androidx.compose.foundation.text.BasicTextField(
                        value = query, onValueChange = { query = it; suggesting = true; highlighted = 0 }, singleLine = true,
                        textStyle = TextStyle(color = Hud.Text, fontSize = 14.sp),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(Hud.Cyan),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = {
                            (results.getOrNull(highlighted) ?: results.firstOrNull())?.let(pick)
                        }),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { searchFocused = it.isFocused; if (it.isFocused && query.isNotEmpty()) suggesting = true }
                            // a keyboard: ↓ and ↑ move through the suggestions, Enter picks (the first unless moved), Escape closes
                            .onPreviewKeyEvent { e ->
                                if (e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown || !suggesting || results.isEmpty()) return@onPreviewKeyEvent false
                                when (e.key) {
                                    androidx.compose.ui.input.key.Key.DirectionDown -> { highlighted = (highlighted + 1).coerceAtMost(results.size - 1); true }
                                    androidx.compose.ui.input.key.Key.DirectionUp -> { highlighted = (highlighted - 1).coerceAtLeast(0); true }
                                    androidx.compose.ui.input.key.Key.Enter, androidx.compose.ui.input.key.Key.NumPadEnter -> {
                                        (results.getOrNull(highlighted) ?: results.first()).let(pick); true
                                    }
                                    androidx.compose.ui.input.key.Key.Escape -> { suggesting = false; true }
                                    else -> false
                                }
                            },
                    )
                }
                if (query.isNotEmpty() || marker != null) {
                    Icon(Icons.Default.Clear, "Clear", tint = Hud.TextDim, modifier = Modifier.size(20.dp).clickable { query = ""; marker = null; suggesting = false })
                }
            }
            if (suggesting && results.isNotEmpty()) {
                Column(
                    Modifier.widthIn(max = 560.dp).fillMaxWidth().clip(hudRound(12)).background(Hud.Surface.copy(alpha = 0.97f)).border(1.dp, Hud.Outline, hudRound(12)),
                ) {
                    results.forEachIndexed { i, h ->
                        Row(
                            Modifier.fillMaxWidth().markBar(i == highlighted)
                                .clickable { pick(h) }.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Tag(h.kind, when (h.kind) { "Airfield" -> Hud.Amber; "Navaid" -> Hud.Cyan; "Town" -> if (Hud.screenLight) Hud.Caution else Color(0xFFFFD27A); else -> Hud.TextDim })
                            Spacer(Modifier.width(10.dp))
                            Text(h.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                            if (h.sub.isNotBlank()) Text(h.sub, fontSize = 11.sp, color = Hud.TextDim, maxLines = 1)
                        }
                    }
                }
            }
            if (!searchFocused) Row(
                Modifier.clip(hudRound(12)).background(Hud.veil(Hud.Bg, 0.82f)).horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                val names = listOf("Labels off", "ICAO", "Names")
                com.bmscompanion.app.ui.components.HudChip(names[fieldLabels], fieldLabels != 0) { fieldLabels = (fieldLabels + 1) % 3; Repo.putInt("map_field_labels", fieldLabels) }
                com.bmscompanion.app.ui.components.MapLookButton()
                com.bmscompanion.app.ui.components.HudChip("TACAN", tacanLabels) { tacanLabels = !tacanLabels; Repo.putInt("map_tacan_labels", if (tacanLabels) 1 else 0) }
                com.bmscompanion.app.ui.components.HudChip("Navaids", navLabels) { navLabels = !navLabels; Repo.putInt("map_nav_labels", if (navLabels) 1 else 0) }
            }
        }
    }
}

@Composable
private fun NavaidList(set: AirportSet, onField: (Int) -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    val nav = remember(set, q) { set.navaids.filter { q.isBlank() || it.name.norm().contains(q.norm()) || it.tacan?.label?.norm() == q.norm() }.sortedBy { it.name } }
    val tacanFields = remember(set, q) { set.airports.filter { it.tacan != null && (q.isBlank() || it.name.norm().contains(q.norm()) || it.tacan.label.norm() == q.norm()) }.sortedBy { it.tacan!!.channel } }
    Column(Modifier.fillMaxSize()) {
    com.bmscompanion.app.ui.components.PinnedSearchField(q, { q = it }, "Station name or channel")
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { com.bmscompanion.app.ui.components.GroupHeader("VOR / TACAN stations", nav.size) }
        items(nav.size) { i ->
            val n = nav[i]
            Box(Modifier.rowBand(i)) { ListRow(n.name, n.objective?.takeIf { it != n.name }, trailing = { n.tacan?.let { Tag(it.label, Hud.Green, filled = true) } }, onClick = null) }
        }
        item { com.bmscompanion.app.ui.components.GroupHeader("Airfield TACANs (by channel)", tacanFields.size) }
        items(tacanFields.size) { i ->
            val a = tacanFields[i]
            Box(Modifier.rowBand(i)) { ListRow(a.name, listOfNotNull(a.icao, a.tacan?.station, a.tacan?.rangeNm?.let { "$it nm" }).joinToString(" · "), trailing = { Tag(a.tacan!!.label, Hud.Green, filled = true) }, onClick = { onField(a.id) }) }
        }
    }
    }
}

@Composable
private fun RadioList(th: Theater) {
    val list by produceState<List<RadioEntry>?>(null, th) { value = Repo.radio(th.radioSet) }
    var q by rememberSaveable { mutableStateOf("") }
    val l = list ?: return LoadingBox()
    val filtered = remember(l, q) { l.filter { q.isBlank() || it.agency.norm().contains(q.norm()) } }
    Column(Modifier.fillMaxSize()) {
    com.bmscompanion.app.ui.components.PinnedSearchField(q, { q = it }, "Callsign (Cowboy, Magic, Texaco…)")
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Flight / agency frequencies from RadioMap.dat — UHF1 = package tactical, VHF = intra-flight, UHF2 = backup.", style = MaterialTheme.typography.bodySmall, color = Hud.TextDim)
            }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                listOf("CALLSIGN" to 1.4f, "UHF1" to 1f, "VHF" to 1f, "UHF2" to 1f).forEach { (t, w) -> Text(t, Modifier.weight(w), style = LocalExtra.current.overline, color = if (Hud.onPaper) Hud.Green else Hud.Label) }
            }
        }
        items(filtered.size) { i ->
            val r = filtered[i]
            Row(Modifier.fillMaxWidth().rowBand(i).padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text(r.agency, Modifier.weight(1.4f), fontWeight = com.bmscompanion.app.ui.components.valueWeight(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                listOf(r.uhf1, r.vhf, r.uhf2).forEach { Text(it ?: "—", Modifier.weight(1f), style = LocalExtra.current.monoSmall, color = if (it == null) Hud.TextFaint else Hud.Text) }
            }
        }
    }
    }
}

// ===================== detail =====================

@Composable
fun AirportDetailRoute(nav: NavHostController, theater: String, id: Int) = AirportDetail(nav, theater, id) { nav.popBackStack() }

@Composable
fun AirportDetail(nav: NavHostController, theaterId: String, id: Int, onBack: (() -> Unit)?) {
    val th by produceState<Theater?>(null, theaterId) { value = Repo.theater(theaterId) }
    val set by produceState<AirportSet?>(null, th) { value = th?.let { Repo.airportSet(it.airportSet) } }
    val a = set?.airports?.firstOrNull { it.id == id }
    Column(Modifier.fillMaxSize()) {
        BmsTopBar(a?.name ?: "Airfield", listOfNotNull(a?.icao, com.bmscompanion.app.data.TheaterLabels.ui(th?.name)).joinToString(" · "), onBack = onBack, actions = { FavoriteButton("ap:$theaterId:$id") })
        if (a == null || th == null) { if (set == null) LoadingBox() else EmptyState("Not found"); return@Column }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            AdaptiveSplit(left = {
                TagFlow {
                    Tag(airportKind(a), Hud.Amber, filled = true)
                    // BMS's own variation map at the field, east positive; nothing without a PC to read it from
                    com.bmscompanion.app.ui.screens.mission.MagVar.gridOf(th!!.name, a.x, a.y)?.let { v ->
                        val tenths = kotlin.math.round(kotlin.math.abs(v) * 10).toInt()
                        Tag("Mag var ${tenths / 10}.${tenths % 10}°" + if (tenths == 0) "" else if (v > 0) " E" else " W", Hud.TextFaint)
                    }
                }
                GroundChartCard(nav, theaterId, a)
                // what a divert needs, small, right under the chart in the chart's own column: the Info box
                // (DivertBlock.kt), coordinates then radios; it took the place of the TACAN / Tower / ILS tiles and the
                // Radio frequencies card, and carries their figures
                DivertBlock(th!!, a)
                AirportChartsCard(nav, th!!.airportSet, a.id, a.name)
                // no frequency card here: the Info box lists every one the field has
            }, right = {
                if (a.runways.isNotEmpty()) {
                    SectionCard("Runways", accent = Hud.Cyan) {
                        // the arresting cables come with the ground chart (BMS's "Arrestor System" objects)
                        val chart by produceState<com.bmscompanion.app.data.airfield.Airfield?>(null, th?.airfieldSet, a.id) {
                            value = th?.airfieldSet?.let { Repo.airfield(it, a.id) }
                        }
                        Row(verticalAlignment = Alignment.Top) {
                            RunwayDiagram(a, Modifier.width(130.dp).aspectRatio(1f))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                a.runways.forEach { r ->
                                    Column {
                                        Text("RWY ${r.name}", style = LocalExtra.current.mono, color = Hud.Cyan, fontWeight = FontWeight.Bold)
                                        // BMS's runway rectangle ("9,004 × 149 ft"), or where a field has none the estimate
                                        val len = r.lengthFt?.takeIf { it > 0 }?.let { l ->
                                            if (r.lenEst) "≈ ${Fmt.num(l)} ft"
                                            else "${Fmt.num(l)}" + (r.widthFt?.let { " × $it" } ?: "") + " ft (" + Fmt.num(runwayMetres(l)) + (r.widthFt?.let { " × ${runwayMetres(it)}" } ?: "") + " m)"
                                        }
                                        Text(listOfNotNull(len, r.ends.firstOrNull()?.let { "${Fmt.hdg(it.headingTrue)}T" }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Hud.TextDim)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        a.runways.flatMap { it.ends }.forEach { e ->
                            val cables = chart?.takeIf { it.ship == null }?.runways?.firstOrNull { r -> r.ends.any { it.designator == e.designator } }
                                ?.takeIf { it.cables.isNotEmpty() }?.cablesFrom(e.designator)
                            RunwayEndCard(e, cables, cablesKnown = chart?.runways?.any { it.cables.isNotEmpty() } == true)
                        }
                    }
                }
                a.atc?.let { atc ->
                    SectionCard("ATC & weather minima") {
                        StatGrid(
                            listOf(
                                Stat("IFR min vis", atc.ifrMinVisM?.let { "$it m" }), Stat("IFR min ceiling", atc.ifrMinCloudFt?.let { "$it ft" }),
                                Stat("VFR min vis", atc.vfrMinVisM?.let { "$it m" }), Stat("VFR min ceiling", atc.vfrMinCloudFt?.let { "$it ft" }),
                                Stat("Active runways", atc.activeRunways?.toString()), Stat("Pattern", if (atc.shortPattern) "Short (base mandatory)" else "Normal", mono = false),
                            ),
                        )
                    }
                }
                NearestFields(nav, theaterId, a, set!!)
                SectionCard("Location") {
                    KeyValueRow("Theater position", "N ${Fmt.num(a.x / FT_PER_NM, 1)} nm · E ${Fmt.num(a.y / FT_PER_NM, 1)} nm", mono = true)
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().height(220.dp).clip(hudRound(12))) {
                        TheaterMap(th!!.map, th!!.sizeFt, Modifier.fillMaxSize(), focus = a.x to a.y, focusScale = 5f) { pr ->
                            val p = pr.toScreen(a.x, a.y)
                            drawCircle(Hud.Amber, 9f, p); drawCircle(Color.Black, 9f, p, style = Stroke(2f))
                            drawCircle(Hud.Green.ink(0.6f), pr.pxPerNm * 10, p, style = Stroke(1.5f))
                            drawCircle(Hud.Green.copy(alpha = 0.35f), pr.pxPerNm * 20, p, style = Stroke(1.5f))
                        }
                    }
                    Text("Rings: 10 / 20 nm", style = MaterialTheme.typography.bodySmall, color = Hud.TextFaint)
                }
            })
        }
    }
}

/**
 * The field's ground chart, shown rather than described.
 *
 * It used to be a line of text and an Open button, which told a pilot nothing about the field they were looking at
 * — and it is now the only ground chart in the app, since the pictures BMS ships in its docs folder are gone. So
 * the card draws the real thing: the runways, the taxiways, the pavement and the ramp, at the size it takes to
 * recognise the place. Tapping anywhere on it opens the full page, where the chart zooms, takes a spot and gives
 * the clearance to the runway.
 *
 * The preview is deliberately inert — no panning, no tapping spots, no route — because a card that swallowed a
 * drag would fight the page it sits on for every scroll.
 */
@Composable
private fun GroundChartCard(nav: NavHostController, theaterId: String, a: Airport) {
    val th by produceState<Theater?>(null, theaterId) { value = Repo.theater(theaterId) }
    val field by produceState<com.bmscompanion.app.data.airfield.Airfield?>(null, th, a.id) {
        value = th?.airfieldSet?.let { Repo.airfield(it, a.id) }
    }
    val f = field ?: return
    val open = { nav.go(Routes.groundChart(theaterId, a.id)) }
    SectionCard(
        "Ground chart", Modifier.airfieldProbe("chart"), accent = Hud.Green,
        // a quiet link: a framed key filled the heading's band from edge to edge (the whole chart below opens it too)
        trailing = { com.bmscompanion.app.ui.screens.mission.SmallLink("Open chart ›", onClick = open) },
    ) {
        Box(
            Modifier.fillMaxWidth().height(if (isMedium()) 320.dp else 240.dp)
                .clip(hudRound(12))
                .border(1.dp, Hud.Outline.copy(alpha = 0.6f), hudRound(12))
                .clickable(onClick = open),
        ) {
            AirfieldChart(
                field = f,
                // the first route only so the ramp is drawn; no path, so no clearance line across the preview.
                // A ship has no ramp to draw: its spot numbers turn with it.
                route = if (f.ship == null) f.routes.firstOrNull() else null,
                inks = TaxiPrefs.inks,
                modifier = Modifier.fillMaxSize(),
                labelScale = 0.85f,
                // A thumbnail's job is to be recognisable, so the field is turned to whatever angle fills the
                // card — most airfields lie diagonally and north-up left two thirds of it empty. The chart draws
                // its own north arrow, and the full page opens north-up as always.
                fitRotation = true,
                interactive = false,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (f.ship != null) "The deck, the landing area and the island. Tap for the full chart."
            else "Taxiways, hold shorts and every ramp spot. Tap for the full chart, a spot and the way to the runway.",
            color = Hud.TextDim, fontSize = 12.sp,
        )
    }
}

@Composable
private fun RunwayEndCard(e: RunwayEnd, cables: List<Int>? = null, cablesKnown: Boolean = false) {
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).then(if (Hud.onPaper) Modifier.clip(hudRound(10)).background(Hud.Surface2) else Modifier.ruledRow()).padding(horizontal = 2.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("RWY ${e.designator}", style = LocalExtra.current.mono, color = Hud.Amber, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${Fmt.hdg(e.headingTrue)} T", style = LocalExtra.current.monoSmall, color = Hud.TextDim)
            Spacer(Modifier.width(10.dp))
            if (e.ils != null) Tag("ILS ${e.ils}", Hud.Cyan, filled = true) else Tag("no ILS", Hud.TextFaint)
        }
        // Where the hook catches: the distance of each cable from this end, the way it is rolled out over after landing.
        // Said for an end without one only where the field has cables elsewhere, so "none" means none on this runway.
        val cable = if (!cables.isNullOrEmpty()) com.bmscompanion.app.data.airfield.cableDistances(cables) + " from the end"
        else if (cablesKnown) "none on this runway" else null
        if (cable != null) Spacer(Modifier.height(6.dp))
        if (cable != null && (e.pattern == null || Hud.onPaper)) KeyValueRow("Arresting cables", cable, mono = true)
        e.pattern?.let { p ->
            if (cable == null || Hud.onPaper) Spacer(Modifier.height(6.dp))
            fun pt(v: com.bmscompanion.app.data.PatternPoint?) = v?.let {
                if (it.b == 0.0) "${Fmt.num(it.a, if (it.a % 1 == 0.0) 0 else 1)} nm @ ${Fmt.num(it.altFt)} ft" else "(${Fmt.num(it.a, 1)}, ${Fmt.num(it.b, 1)}) @ ${Fmt.num(it.altFt)} ft"
            }
            BandedRows {
                if (!Hud.onPaper) KeyValueRow("Arresting cables", cable, mono = true)
                KeyValueRow("Overhead break", p.overheadSide, mono = true)
                KeyValueRow("Final", pt(p.final), mono = true)
                if (p.hasBase) KeyValueRow("Base", pt(p.base), mono = true)
                KeyValueRow("Entry", pt(p.entry), mono = true)
                KeyValueRow("Holding", listOfNotNull(pt(p.holding), p.loiter?.let { "$it turns" }).joinToString(" · "), mono = true)
                if (p.hasLongFinal) KeyValueRow("Long final entry", pt(p.longEntry), mono = true)
            }
        }
    }
}

@Composable
private fun RunwayDiagram(a: Airport, modifier: Modifier) {
    val tm = rememberTextMeasurer()
    Canvas(modifier.clip(hudRound(12)).background(Hud.inset(Color(0xFF071018)))) {
        val c = center
        val r = size.minDimension / 2
        drawCircle(Hud.Outline, r * 0.95f, c, style = Stroke(1.5f))
        listOf("N" to 0f, "E" to 90f, "S" to 180f, "W" to 270f).forEach { (l, d) ->
            val rad = Math.toRadians(d.toDouble())
            val p = Offset(c.x + (r * 0.82f * Math.sin(rad)).toFloat() - 5f, c.y - (r * 0.82f * Math.cos(rad)).toFloat() - 8f)
            safeText(tm, l, p, TextStyle(color = if (l == "N") Hud.Amber else Hud.TextFaint, fontSize = 10.sp, fontWeight = FontWeight.Bold))
        }
        val runways = a.runways
        val n = runways.size
        runways.forEachIndexed { i, rw ->
            val hdg = rw.ends.firstOrNull()?.headingTrue?.toFloat() ?: return@forEachIndexed
            val offset = (i - (n - 1) / 2f) * 12f
            rotate(hdg, c) {
                drawRect(Hud.TextDim, Offset(c.x - 5f + offset, c.y - r * 0.6f), androidx.compose.ui.geometry.Size(10f, r * 1.2f))
                drawLine(Color.White, Offset(c.x + offset, c.y - r * 0.55f), Offset(c.x + offset, c.y + r * 0.55f), 1f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            }
        }
    }
}

@Composable
private fun NearestFields(nav: NavHostController, theaterId: String, a: Airport, set: AirportSet) {
    val near = remember(a, set) {
        set.airports.filter { it.id != a.id && it.runways.isNotEmpty() && airportKind(it) != "Carrier" }
            .map { it to bearingRange(a.x, a.y, it.x, it.y) }.sortedBy { it.second.second }.take(6)
    }
    if (near.isEmpty()) return
    SectionCard("Nearest diverts", accent = Hud.Green) {
        near.forEach { (o, br) ->
            Row(
                Modifier.bandRow().fillMaxWidth().clickable { nav.go(Routes.airport(theaterId, o.id)) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(o.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(o.icao, o.tacan?.label, o.runways.joinToString(" ") { it.name }).joinToString(" · "), fontSize = 12.sp, color = Hud.TextDim, maxLines = 1)
                }
                Text("${Fmt.hdg(br.first)} / ${Fmt.num(br.second, 0)} nm", style = LocalExtra.current.mono, color = Hud.Green)
            }
        }
    }
}

@Suppress("unused") private fun String.up() = uppercase(Locale.US)

/** Draws a label only if it doesn't overlap one already placed (declutters zoomed-out maps). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.placeLabel(
    tm: androidx.compose.ui.text.TextMeasurer, text: String, topLeft: Offset, style: TextStyle,
    placed: MutableList<androidx.compose.ui.geometry.Rect>,
): Boolean {
    if (topLeft.x > size.width || topLeft.y > size.height) return false
    // laid out once and kept, and the shadow drawn once into a bitmap (MapText): a pan draws them all every frame
    val l = com.bmscompanion.app.ui.components.MapText.label(this, tm, text, style)
    val r = androidx.compose.ui.geometry.Rect(topLeft.x, topLeft.y, topLeft.x + l.width, topLeft.y + l.height)
    if (r.right < 0 || r.bottom < 0) return false
    for (k in placed.indices) if (placed[k].overlaps(r)) return false
    placed += r
    com.bmscompanion.app.ui.components.MapText.draw(this, l, topLeft)
    return true
}

/**
 * The mark of a theater imported on the PC (after 1.4.4): a small green download arrow beside its name, wherever a
 * theater is named; a theater that comes with the app has none.
 */
@Composable
fun ImportedMark(modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 14.dp) {
    Icon(Icons.Default.Download, contentDescription = "Imported on the PC", tint = Hud.Green, modifier = modifier.size(size))
}
