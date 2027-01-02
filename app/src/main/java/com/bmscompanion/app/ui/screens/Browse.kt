package com.bmscompanion.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ControlCamera
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.ImportContacts
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.LocalAirport
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsInputComponent
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.bmscompanion.app.data.DataIndex
import com.bmscompanion.app.data.EncyEntry
import com.bmscompanion.app.data.Labels
import androidx.compose.material.icons.filled.Info
import com.bmscompanion.app.AppVersion
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.ui.Routes
import com.bmscompanion.app.ui.components.AssetImage
import com.bmscompanion.app.ui.components.AdaptiveSplit
import com.bmscompanion.app.ui.components.BmsTopBar
import com.bmscompanion.app.ui.components.AlphabetScrubber
import com.bmscompanion.app.ui.components.ChipRow
import com.bmscompanion.app.ui.components.ContentColumn
import com.bmscompanion.app.ui.components.EmptyState
import com.bmscompanion.app.ui.components.FavoriteButton
import com.bmscompanion.app.ui.components.GroupHeader
import com.bmscompanion.app.ui.components.ListDetail
import com.bmscompanion.app.ui.components.ListRow
import com.bmscompanion.app.ui.components.LoadingBox
import com.bmscompanion.app.ui.components.SearchField
import com.bmscompanion.app.ui.components.Tag
import com.bmscompanion.app.ui.components.TagFlow
import com.bmscompanion.app.ui.components.Thumb
import com.bmscompanion.app.ui.components.isWide
import com.bmscompanion.app.ui.go
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** [at] opens the Reference section on one of its pages; null for a section that is a page of its own. */
internal data class HubTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val color: Color,
    val route: String,
    val at: ReferenceTab? = null,
)

/**
 * Places to go (the overhaul, after the owner's 12-06 look at it: like 1.4.5's Home, military): each a module of the
 * panel — a gunmetal plate in a hairline frame, corner brackets and the icon in its category's muted ink, the name
 * and one line under it, a small reference code ([code]-01…) in the corner; the frame and brackets brighten under
 * the mouse. Two columns on a phone, up to six wide.
 */
@Composable
internal fun TileGrid(tiles: List<HubTile>, nav: NavHostController, minTile: androidx.compose.ui.unit.Dp = 170.dp, code: String? = null) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cols = (maxWidth / minTile).toInt().coerceIn(2, 6)
        val tall = if (maxWidth < 600.dp) 96.dp else 108.dp
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.chunked(cols).forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEachIndexed { c, t ->
                        PanelTile(t, code?.let { k -> k + "-" + (r * cols + c + 1).toString().padStart(2, '0') }, Modifier.weight(1f).height(tall)) {
                            t.at?.let { a -> openAt(a) }; nav.go(t.route)
                        }
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun PanelTile(t: HubTile, code: String?, modifier: Modifier, onClick: () -> Unit) {
    val hover = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val lit by hover.collectIsHoveredAsState()
    val ink = t.color
    val frame = if (lit) Hud.OutlineStrong else Hud.Outline
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier.clip(shape).background(if (lit) Hud.Surface2 else Hud.Surface).border(1.dp, frame, shape)
            .hoverable(hover).clickable(onClick = onClick)
            .drawBehind {
                // corner brackets, top left and bottom right, in the category's ink
                val a = 11.dp.toPx(); val st = 1.6.dp.toPx(); val i = 1.dp.toPx()
                val c = ink.copy(alpha = if (lit) 0.95f else 0.6f)
                drawLine(c, Offset(i, i + st / 2), Offset(i + a, i + st / 2), st); drawLine(c, Offset(i + st / 2, i), Offset(i + st / 2, i + a), st)
                val r = size.width - i; val b = size.height - i
                drawLine(c, Offset(r, b - st / 2), Offset(r - a, b - st / 2), st); drawLine(c, Offset(r - st / 2, b), Offset(r - st / 2, b - a), st)
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(Modifier.fillMaxSize()) {
            Icon(t.icon, null, tint = ink, modifier = Modifier.size(24.dp))
            Spacer(Modifier.weight(1f))
            Text(t.title, style = MaterialTheme.typography.titleSmall, color = Hud.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t.subtitle, fontSize = 12.sp, color = Hud.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (code != null) Text(
            code, Modifier.align(Alignment.TopEnd), fontFamily = com.bmscompanion.app.ui.theme.Mono, fontSize = 9.5.sp,
            color = Hud.TextFaint, maxLines = 1,
        )
    }
}

internal fun cockpitTiles(best: Int) = listOf(
    HubTile("F-16 HOTAS", "Real stick & throttle", Icons.Default.ControlCamera, Hud.Green, Routes.hotas("f16")),
    HubTile("F-15C HOTAS", "Real stick & throttle", Icons.Default.ControlCamera, Hud.Green, Routes.hotas("f15c")),
    HubTile("Checklists", "Normal & emergency", Icons.Default.Checklist, Hud.Cyan, Routes.CHECKLISTS),
    HubTile("Comms & Brevity", "9-line · ATC · tanker", Icons.Default.RecordVoiceOver, Hud.Magenta, Routes.COMMS),
    HubTile("Bullseye Trainer", if (best > 0) "Best score $best" else "SA & orientation game", Icons.Default.GpsFixed, Hud.Amber, Routes.BULLSEYE),
    HubTile("Tools", "Calculators", Icons.Default.Build, Hud.Blue, Routes.TOOLS),
)

/**
 * The Handbook: Reference's fifth page (the overhaul; a rail section of its own before). Every place it leads to
 * keeps its own route and its back arrow.
 */
@Composable
fun CockpitPage(nav: NavHostController) {
    // the cards in the middle of the page's height (the owner, 12-06), scrolling when the page is shorter than they are
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = room).padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                ContentColumn(maxWidth = 1100.dp) {
                    TileGrid(cockpitTiles(Repo.getInt("bullseye_best", 0)) + listOf(
                        HubTile("HARM & RWR", "ALIC · RWR symbols", Icons.Default.Radar, Hud.Green, Routes.HARM),
                        HubTile("Encyclopedia", "TacRef database", Icons.Default.ImportContacts, Hud.Blue, Routes.ENCY),
                        HubTile("Favorites", "Your bookmarks", Icons.Default.Star, Hud.Amber, Routes.FAVORITES),
                    ), nav, code = "HBK")
                }
            }
        }
    }
}

/** The `cockpit` route (old links, a VR board's Handbook section): the same page under a top bar of its own. */
@Composable
fun CockpitHubScreen(nav: NavHostController) {
    Column(Modifier.fillMaxSize()) {
        BmsTopBar(
            "Handbook", "HOTAS · checklists · comms · training",
            onBack = if (com.bmscompanion.app.ui.Kneeboard.on) null else ({ nav.popBackStack() }),
        )
        CockpitPage(nav)
    }
}

// ============================ Encyclopedia ============================

@Composable
fun EncyclopediaScreen(nav: NavHostController) {
    val all by produceState<List<EncyEntry>?>(null) { value = Repo.encyclopedia() }
    var q by rememberSaveable { mutableStateOf("") }
    var cat by rememberSaveable { mutableStateOf<String?>(null) }
    var sub by rememberSaveable { mutableStateOf<String?>(null) }
    var theaterOnly by rememberSaveable { mutableStateOf(true) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val wide = isWide()
    LaunchedEffect(wide, all) { if (wide && selected == null) selected = all?.firstOrNull { Repo.selectedTheater.value in it.theaters }?.key }
    ListDetail(
        selected = selected != null,
        list = {
            Column(Modifier.fillMaxSize()) {
                BmsTopBar("Encyclopedia", "Tactical reference database", onBack = { nav.popBackStack() })
                val list = all ?: run { LoadingBox(); return@Column }
                val th = Repo.selectedTheater.value
                val cats = remember(list) { list.map { it.catName }.distinct() }
                val subs = remember(list, cat) { list.filter { it.catName == cat }.mapNotNull { it.subName }.distinct() }
                val filtered = remember(list, q, cat, sub, theaterOnly, th) {
                    val nq = q.norm()
                    list.filter { e ->
                        (!theaterOnly || th in e.theaters) && (cat == null || e.catName == cat) && (sub == null || e.subName == sub) &&
                            (nq.isEmpty() || e.name.norm().contains(nq))
                    }
                }
                val rows = rememberLazyListState()
                // the search stays at the top however far the list is scrolled; the filters scroll with it
                com.bmscompanion.app.ui.components.PinnedSearchField(q, { q = it }, "Search vehicles, ships, aircraft, munitions")
                Box(Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize(), state = rows, contentPadding = PaddingValues(bottom = 24.dp, end = 20.dp)) {
                    item {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                com.bmscompanion.app.ui.components.HudChip(if (theaterOnly) "Current theater only" else "All theaters", theaterOnly) { theaterOnly = !theaterOnly }
                                Spacer(Modifier.weight(1f))
                                Text("${filtered.size}", style = LocalExtra.current.monoSmall, color = Hud.TextFaint)
                            }
                        }
                        ChipRow(cats, cat, { it }, { cat = it; sub = null })
                        if (subs.isNotEmpty()) { Spacer(Modifier.height(6.dp)); ChipRow(subs, sub, { it }, { sub = it }) }
                    }
                    items(filtered, key = { it.key }) { e ->
                        ListRow(e.name, listOfNotNull(e.subName ?: e.catName, e.rwr?.let { "RWR: $it" }).joinToString(" · "), selected = selected == e.key, leading = { Thumb(e.pic) }) {
                            if (wide) selected = e.key else nav.go(Routes.ency(e.key))
                        }
                    }
                }
                AlphabetScrubber(filtered, rows, { it.name }, before = 1)
                }
            }
        },
        detail = { selected?.let { EncyDetail(nav, it, null) } },
    )
}

@Composable
fun EncyDetailRoute(nav: NavHostController, key: String) = EncyDetail(nav, key) { nav.popBackStack() }

@Composable
fun EncyDetail(nav: NavHostController, key: String, onBack: (() -> Unit)?) {
    val e by produceState<EncyEntry?>(null, key) { value = Repo.encyMap()[key] }
    val names by produceState<Map<String, String>>(emptyMap(), com.bmscompanion.app.ui.screens.mission.ImportedTheaters.version) { value = Repo.theaterNames() }
    Column(Modifier.fillMaxSize()) {
        BmsTopBar(e?.name ?: "Entry", e?.let { listOfNotNull(it.catName, it.subName).joinToString(" · ") }, onBack = onBack, actions = { FavoriteButton("en:$key") })
        val en = e ?: run { LoadingBox(); return@Column }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            AdaptiveSplit(left = {
                HeroImage(en.pic)
            }, right = {
                EncyclopediaCards(en)
                Text("In theaters: " + en.theaters.joinToString { names[it] ?: it }, style = MaterialTheme.typography.bodySmall, color = Hud.TextFaint)
            })
        }
    }
}

// ============================ Favorites ============================

@Composable
fun FavoritesScreen(nav: NavHostController) {
    val favs by Repo.favorites.collectAsState()
    val resolved by produceState<List<Triple<String, String, String>>?>(null, favs) {
        val ac = Repo.aircraftMap(); val wp = Repo.weaponMap(); val en = Repo.encyMap(); val th = Repo.threats()
        value = favs.mapNotNull { f ->
            val (type, rest) = f.substringBefore(':') to f.substringAfter(':')
            when (type) {
                "ac" -> ac[rest]?.let { Triple("Aircraft", it.name, Routes.aircraft(rest)) }
                "wp" -> wp[rest]?.let { Triple("Weapons", it.name, Routes.weapon(rest)) }
                "en" -> en[rest]?.let { Triple("Encyclopedia", it.name, Routes.ency(rest)) }
                "th" -> th.firstOrNull { it.id == rest }?.let { Triple("Threats", it.name, Routes.threat(rest)) }
                "ap" -> {
                    val theaterId = rest.substringBefore(':'); val id = rest.substringAfter(':').toIntOrNull() ?: return@mapNotNull null
                    val t = Repo.theater(theaterId) ?: return@mapNotNull null
                    Repo.airportSet(t.airportSet).airports.firstOrNull { it.id == id }?.let { Triple("Airfields", "${it.name} (${t.name})", Routes.airport(theaterId, id)) }
                }
                else -> null
            }
        }.sortedWith(compareBy({ it.first }, { it.second }))
    }
    Column(Modifier.fillMaxSize()) {
        BmsTopBar("Favorites", "Tap ☆ on any page to bookmark it", onBack = { nav.popBackStack() })
        val r = resolved ?: run { LoadingBox(); return@Column }
        if (r.isEmpty()) { EmptyState("No favorites yet"); return@Column }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            r.groupBy { it.first }.forEach { (g, items) ->
                item { GroupHeader(g, items.size) }
                items(items) { (_, name, route) -> ListRow(name, onClick = { nav.go(route) }) }
            }
        }
    }
}

// ============================ Global search ============================

private data class Hit(val group: String, val title: String, val subtitle: String, val route: String?, val score: Int)

@Composable
fun SearchScreen(nav: NavHostController, initial: String) {
    var q by rememberSaveable { mutableStateOf(initial) }
    var hits by remember { mutableStateOf<List<Hit>?>(emptyList()) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    var whole by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(q) {
        if (q.trim().length < 2) { hits = emptyList(); return@LaunchedEffect }
        delay(220)
        hits = null
        whole = emptySet()
        hits = withContext(Dispatchers.Default) { searchAll(q.trim()) }
    }
    Column(Modifier.fillMaxSize()) {
        BmsTopBar("Search", "Reference, handbook and airfields", onBack = { nav.popBackStack() })
        Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            SearchField(q, { q = it }, "Try: SA-10, RKSO, 75X, JDAM, BANDIT, TMS…", Modifier.focusRequester(focus))
        }
        val h = hits
        when {
            h == null -> LoadingBox()
            q.trim().length < 2 -> SearchHints(nav) { q = it }
            h.isEmpty() -> EmptyState("No results for “$q”")
            else -> LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                h.groupBy { it.group }.forEach { (g, list) ->
                    item(key = "g$g") { GroupHeader(g, list.size) }
                    val shown = if (g in whole) list else list.take(GROUP_MAX)
                    items(shown) { hit -> ListRow(hit.title, hit.subtitle, onClick = hit.route?.let { r -> { SearchRecent.add(q); nav.go(r) } }) }
                    if (shown.size < list.size) item(key = "more$g") { ListRow("Show all ${list.size}", "${list.size - shown.size} more", onClick = { whole = whole + g }) }
                }
            }
        }
    }
}

/** The handbook a pilot reaches for in flight (the overhaul, pilot review #15): the empty search page's six tiles. */
private val handbookTiles = listOf(
    HubTile("Checklists", "Normal & emergency", Icons.Default.Checklist, Hud.Cyan, Routes.CHECKLISTS),
    HubTile("HARM & RWR", "ALIC · RWR symbols", Icons.Default.Radar, Hud.Green, Routes.HARM),
    HubTile("Comms & Brevity", "9-line · ATC · tanker", Icons.Default.RecordVoiceOver, Hud.Magenta, Routes.COMMS),
    HubTile("Tools", "Calculators", Icons.Default.Build, Hud.Blue, Routes.TOOLS),
    HubTile("Airfields", "Charts · frequencies · runways", Icons.Default.FlightLand, Hud.Cyan, Routes.REFERENCE, ReferenceTab.AIRFIELDS),
    HubTile("Threats", "SAMs · AAA · ships · RWR", Icons.Default.TrackChanges, Hud.Red, Routes.REFERENCE, ReferenceTab.THREATS),
)

/** This device's last searches that led somewhere (MissionPrefs: `search_recent`, each device its own). */
private object SearchRecent {
    private const val KEY = "search_recent"
    private const val MAX = 8
    fun all(): List<String> = Repo.getString(KEY)?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
    fun add(q: String) {
        val t = q.trim()
        if (t.length < 2) return
        Repo.putString(KEY, (listOf(t) + all().filterNot { it.equals(t, ignoreCase = true) }).take(MAX).joinToString("\n"))
    }
}

/** Nothing typed yet: the six handbook tiles, then this device's recent searches and the quick ones, as option keys. */
@Composable
private fun SearchHints(nav: NavHostController, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TileGrid(handbookTiles, nav)
        val recent = remember { SearchRecent.all() }
        if (recent.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text("RECENT", style = LocalExtra.current.overline, color = Hud.Label)
            OptionKeys(recent, onPick)
        }
        Spacer(Modifier.height(4.dp))
        Text("QUICK SEARCHES", style = LocalExtra.current.overline, color = Hud.Label)
        OptionKeys(listOf("F-16CM-50", "SA-6", "SA-10", "MiG-29", "AIM-120", "GBU-12", "Osan", "RKTN", "75X", "BANDIT", "TMS", "DMS", "JFS", "Tanker"), onPick)
    }
}

/** Words to pick, as option keys: the legend alone, a finger's height by finger. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun OptionKeys(words: List<String>, onPick: (String) -> Unit) {
    val h = if (com.bmscompanion.app.data.Platform.touchFirst) 44.dp else 36.dp
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        words.forEach { w ->
            Box(
                Modifier.height(h).clip(RoundedCornerShape(3.dp)).clickable { onPick(w) }.padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Text(w, style = LocalExtra.current.legend.copy(fontSize = 13.sp), color = Hud.TextDim, maxLines = 1, softWrap = false) }
        }
    }
}

/** how many hits of a group the search shows before "Show all" */
private const val GROUP_MAX = 40

private suspend fun searchAll(q: String): List<Hit> {
    val nq = q.norm()
    if (nq.isEmpty()) return emptyList() // only signs typed: every name "starts with" nothing
    // a frequency as far as it is typed: 251.1 finds 251.100
    val digits = nq.length >= 3 && nq.all { it in '0'..'9' }
    fun freq(f: String?): Int { val n = f?.norm() ?: return 0; return when { n == nq -> 90; digits && n.startsWith(nq) -> 70; else -> 0 } }
    fun score(name: String): Int { val n = name.norm(); return when { n == nq -> 100; n.startsWith(nq) -> 80; n.contains(nq) -> 50; else -> 0 } }
    val out = ArrayList<Hit>()
    // the easter egg: the galley microwave, for the long flights
    if (Galley.asked(q)) out += Hit("Galley", Galley.SYSTEM, Galley.DETAIL, Routes.GALLEY, 100)
    Repo.aircraft().forEach { a -> val s = score(a.name); if (s > 0) out += Hit("Aircraft", a.name, "${a.familyTitle} · ${a.role}", Routes.aircraft(a.key), s) }
    Repo.threats().forEach { t ->
        val s = maxOf(score(t.name), t.aliases.maxOfOrNull { score(it) } ?: 0, if (t.rwr.values.any { it?.norm() == nq }) 60 else 0, if (t.harmAlic?.contains(q) == true) 60 else 0)
        if (s > 0) out += Hit("Threats", t.name, listOfNotNull(t.side, Labels.threatCategory[t.category], t.rwrSymbol()?.let { "RWR $it" }).joinToString(" · "), Routes.threat(t.id), s)
    }
    Repo.weapons().forEach { w -> val s = score(w.name); if (s > 0) out += Hit("Stores", w.name, Labels.weaponCategory[w.category] ?: w.category, Routes.weapon(w.key), s) }
    val index = Repo.index()
    val seenSets = HashSet<String>()
    for (t in index.theaters.filter { it.listed }) {
        if (!seenSets.add(t.airportSet)) continue
        val set = Repo.airportSet(t.airportSet)
        set.airports.forEach { a ->
            val s = maxOf(score(a.name), if (a.icao?.norm() == nq) 100 else 0, if (a.tacan?.label?.norm() == nq) 90 else 0,
                a.runways.maxOfOrNull { r -> r.ends.maxOfOrNull { freq(it.ils) } ?: 0 } ?: 0,
                listOf(a.freqs?.towerUhf, a.freqs?.towerVhf, a.freqs?.approachUhf, a.freqs?.groundUhf, a.freqs?.atisVhf).maxOf { freq(it) })
            if (s > 0) out += Hit("Airfields", a.name + (a.icao?.let { " ($it)" } ?: ""), "${t.name} · " + listOfNotNull(a.tacan?.label, a.freqs?.towerUhf?.let { "TWR $it" }).joinToString(" · "), Routes.airport(t.id, a.id), s)
        }
        set.navaids.forEach { n -> if (score(n.name) > 0 || n.tacan?.label?.norm() == nq) out += Hit("Navaids", n.name, "${t.name} · ${n.tacan?.label ?: ""}", null, 40) }
    }
    Repo.encyclopedia().forEach { e -> val s = score(e.name); if (s > 0) out += Hit("Encyclopedia", e.name, e.subName ?: e.catName, Routes.ency(e.key), s - 5) }
    Repo.harm()?.alicCodes?.forEach { a -> if (score(a.system) > 0 || a.alic == q) out += Hit("HARM ALIC", "${a.system} — ${a.alic}", listOfNotNull(a.category, a.radar).joinToString(" · "), Routes.HARM, 70) }
    Repo.comms()?.let { c ->
        c.brevity.forEach { b -> val s = score(b.word); if (s >= 50) out += Hit("Brevity", b.word, b.meaning, Routes.COMMS, s) }
        c.glossary.forEach { g -> if (g.term.norm() == nq) out += Hit("Glossary", g.term, g.meaning, Routes.COMMS, 60) }
    }
    listOf("f16" to "F-16", "f15c" to "F-15C").forEach { (id, label) ->
        Repo.hotas(id)?.controls?.forEach { c -> c.buttons.forEach { b -> if (score(b.name) > 0 || b.id.norm() == nq) out += Hit("HOTAS", "$label · ${b.name}", b.summary, Routes.hotas(id), 70) } }
    }
    Repo.checklists().forEach { cl -> cl.sections.forEach { s ->
        val sc = score(s.title)
        val inItems = sc == 0 && s.items.any { i -> listOf(i.text, i.title, i.action).any { it != null && it.norm().contains(nq) } }
        if (sc > 0 || inItems) out += Hit("Checklists", s.title, "${cl.title} · ${s.group}", Routes.checklist(cl.id + "|" + s.group), if (sc > 0) sc else 30)
    } }
    return out.sortedWith(compareByDescending<Hit> { groupOrder(it.group) }.thenByDescending { it.score }.thenBy { it.title })
        .let { list -> val best = list.groupBy { it.group }.mapValues { e -> e.value.maxOf { it.score } }; list.sortedWith(compareByDescending<Hit> { best[it.group] }.thenByDescending { it.score }) }
}

private fun groupOrder(g: String) = when (g) { "Aircraft" -> 9; "Threats" -> 8; "Airfields" -> 7; "Stores" -> 6; "HOTAS" -> 5; else -> 0 }
