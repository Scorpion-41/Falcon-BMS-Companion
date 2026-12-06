package com.bmscompanion.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ControlCamera
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.bmscompanion.app.AppVersion
import com.bmscompanion.app.data.DataIndex
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.BridgeInfo
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionData
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.data.mission.ownFlight
import com.bmscompanion.app.ui.Routes
import com.bmscompanion.app.ui.components.ContentColumn
import com.bmscompanion.app.ui.components.KeyButton
import com.bmscompanion.app.ui.components.KeyOutlinedButton
import com.bmscompanion.app.ui.components.Lamp
import com.bmscompanion.app.ui.components.OptionKey
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.components.TwoPosition
import com.bmscompanion.app.ui.components.isMedium
import com.bmscompanion.app.ui.components.isWide
import com.bmscompanion.app.ui.components.ruledRow
import com.bmscompanion.app.ui.go
import com.bmscompanion.app.ui.screens.mission.MissionGroup
import com.bmscompanion.app.ui.screens.mission.MissionNav
import com.bmscompanion.app.ui.screens.mission.MissionTab
import com.bmscompanion.app.ui.screens.mission.MissionTabRequest
import com.bmscompanion.app.ui.screens.mission.SetupKey
import com.bmscompanion.app.ui.screens.mission.airbases
import com.bmscompanion.app.ui.screens.mission.missionTabs
import com.bmscompanion.app.ui.screens.mission.vrBoardsPane
import com.bmscompanion.app.ui.screens.mission.wdpMode
import com.bmscompanion.app.ui.screens.wdp.PlannerSteps
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra
import com.bmscompanion.app.ui.theme.Mono
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Home, the ready room (the overhaul): the search first, the flight briefed, what state the link, Falcon BMS and the
 * mission are in (the lamps), the sortie list — the evening in order, the line you are on carrying the one key — and the
 * things looked up most. Flat and quiet: headings, hairlines and lamps. The Mission section's groups are the rail's;
 * below 840 dp, where there is no rail, one GO TO row of page keys stands in for it.
 *
 * Lamps (the review, 2.3): green = ready, grey = idle or optional, [Hud.Caution] = you must act, red = failed. Never brass.
 */
@Composable
fun HomeScreen(nav: NavHostController) {
    val index by produceState<DataIndex?>(null, com.bmscompanion.app.ui.screens.mission.ImportedTheaters.version) { value = Repo.index() }
    // the link is polled while Home shows (the lamps and the sortie list read it)
    DisposableEffect(Unit) {
        MissionLink.acquire()
        onDispose { MissionLink.release() }
    }
    remember { SortieWatch.start(); 0 }
    val link by MissionLink.state.collectAsState()
    val info by MissionLink.info.collectAsState()
    val mission by MissionLink.mission.collectAsState()
    val wide = isWide()
    val medium = isMedium()
    val go = remember(nav) { HomeGo(nav) }
    val i = info
    val linked = link is LinkState.Online && i != null
    // never linked (no PC saved) on a phone: the first start's three steps come before the lamps (the review, 2.3)
    val firstStart = !medium && !linked && MissionLink.host == null
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (medium) 16.dp else 12.dp)) {
        ContentColumn(maxWidth = 1100.dp) {
            HomeHeader(index, go)
            SearchKey(go)
            if (firstStart) GetStarted(link, i, go)
            // the rail carries Plan, Brief and Fly from 840 dp; below it one row of page keys
            if (!wide) GoToRow(i.wdpMode, go)
            // the flight is shown once the link is up (a strip of last night's flight over grey lamps read as live)
            if (linked) FlightStrip(mission, go)
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Column(Modifier.weight(0.6f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatusBoard(link, i, go, cols = 4)
                        if (linked && i != null) Sortie(i, mission, go) else GetStarted(link, i, go)
                    }
                    Column(Modifier.weight(0.4f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LookUp(go)
                    }
                }
            } else {
                StatusBoard(link, i, go, cols = if (medium) 4 else 2)
                if (linked && i != null) Sortie(i, mission, go) else if (!firstStart) GetStarted(link, i, go)
                LookUp(go)
            }
            Text(
                "Data extracted from your Falcon BMS ${AppVersion.BMS} install (Objects DB, TacRefDB, Stations+ILS, ATC, BmsRack, theater terrain) and the BMS manuals. Not affiliated with BMS.",
                style = MaterialTheme.typography.bodySmall, color = Hud.TextFaint, modifier = Modifier.padding(top = 4.dp, bottom = 20.dp),
            )
        }
    }
}

/** Where Home's presses lead: the Mission section on a group or a page, Setup on a page, any other route. */
private class HomeGo(val nav: NavHostController) {
    fun route(r: String) = nav.go(r)
    fun group(g: MissionGroup, wdp: Boolean) { MissionNav.openGroup(g, wdp); nav.go(Routes.MISSION) }
    fun tab(t: MissionTab) { MissionTabRequest.open(t); nav.go(Routes.MISSION) }
    fun setup(p: SetupPage, anchor: String? = null) { SetupNav.open(p, anchor); nav.go(Routes.SETUP) }
}

/** "HOME", and at the right the version and the Falcon BMS it was made for (no theater counts: the review, 2.3). */
@Composable
private fun HomeHeader(index: DataIndex?, go: HomeGo) {
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("HOME", style = MaterialTheme.typography.titleLarge, color = Hud.Text, modifier = Modifier.weight(1f))
            Text(
                "${AppVersion.NAME} · for Falcon BMS ${index?.bmsVersion ?: AppVersion.BMS}",
                style = MaterialTheme.typography.labelMedium, color = Hud.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            com.bmscompanion.app.ui.components.UpdateBadge(onClick = { go.route(Routes.ABOUT) }, modifier = Modifier.padding(start = 10.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hud.Outline))
    }
}

/** The search, first under the header on every size: the page's most used control in flight. */
@Composable
private fun SearchKey(go: HomeGo) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(3.dp))
            .border(1.dp, Hud.OutlineStrong, RoundedCornerShape(3.dp)).clickable { go.route(Routes.search()) }.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, null, tint = Hud.TextDim)
        Spacer(Modifier.width(12.dp))
        Text("Search aircraft, SAMs, ICAO, TACAN…", color = Hud.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Below 840 dp, where the rail is not there: every Mission page as a key, by group (Plan · Brief · Fly). */
@Composable
private fun GoToRow(wdp: Boolean, go: HomeGo) {
    val rule = Hud.Outline
    Row(
        Modifier.fillMaxWidth()
            .drawBehind { drawRect(rule, topLeft = Offset(0f, size.height - 1.dp.toPx()), size = size.copy(height = 1.dp.toPx())) }
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("GO TO", style = LocalExtra.current.legend.copy(fontSize = 12.sp), color = Hud.TextFaint, modifier = Modifier.padding(end = 6.dp))
        MissionGroup.entries.forEachIndexed { n, g ->
            if (n > 0) Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(18.dp).background(Hud.Outline))
            g.tabs.forEach { t ->
                // the Planner works in Planner mode only: in BMS briefing mode its key opens Plan, which says so
                OptionKey(t.short, selected = false) {
                    if (t == MissionTab.PLANNER && !wdp) go.group(MissionGroup.PLAN, false) else go.tab(t)
                }
            }
        }
    }
}

/**
 * The flight briefed, one strip (the review, 2.3): callsign, task, aircraft, T/O, PUSH, TOT, home plate, from the
 * briefing the Mission section shows. A press opens the briefing. Nothing until there is a briefing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlightStrip(mission: MissionData?, go: HomeGo) {
    val b = mission?.briefing ?: return
    val own = b.ownFlight()
    val ov = b.overview
    val callsign = own?.callsign?.takeIf { it.isNotBlank() } ?: ov.flight?.takeIf { it.isNotBlank() } ?: return
    val count = own?.count
    val type = own?.aircraft?.takeIf { it.isNotBlank() }
    val aircraft = if (type != null && count != null && count > 0) "$count × $type" else type
    val home = airbases(null, b).departure
    val task = (own?.task ?: ov.mission)?.takeIf { it.isNotBlank() }
    val facts = listOf(
        "AIRCRAFT" to aircraft,
        "T/O" to own?.takeoff,
        "PUSH" to own?.push,
        "TOT" to ov.tot,
        "HOME" to home,
    ).filter { !it.second.isNullOrBlank() }
    FlowRow(
        Modifier.fillMaxWidth().ruledRow().clickable { go.tab(MissionTab.BRIEF) }.padding(horizontal = 2.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StripFact("FLIGHT", callsign, strong = true)
        facts.forEach { (k, v) -> StripFact(k, v.orEmpty()) }
        // TASK last, taking what its line has left and wrapping to a second line (the review: it was cut at 260 dp
        // with room to spare); on a phone it starts a line of its own
        task?.let { StripFact("TASK", it, lines = 2, modifier = Modifier.weight(1f).widthIn(min = 200.dp)) }
    }
}

@Composable
private fun StripFact(label: String, value: String, strong: Boolean = false, lines: Int = 1, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = LocalExtra.current.overline, color = Hud.TextFaint, maxLines = 1)
        Text(
            value, color = Hud.Text, maxLines = lines, overflow = TextOverflow.Ellipsis,
            modifier = if (lines == 1) Modifier.widthIn(max = 260.dp) else Modifier,
            style = if (strong) LocalExtra.current.legend.copy(fontSize = 16.sp) else MaterialTheme.typography.bodyMedium.copy(fontFamily = Mono),
        )
    }
}

// ---------------- status board ----------------

/** One lamp of the status board: [legend] over the lamp and its [word]; [on] false draws the lamp unlit. */
private class Cell(val legend: String, val word: String, val color: Color, val on: Boolean, val onClick: () -> Unit)

@Composable
private fun StatusBoard(link: LinkState, info: BridgeInfo?, go: HomeGo, cols: Int) {
    val cells = statusCells(link, info, go)
    SectionCard("Status") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            cells.chunked(cols).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { c -> StatusCell(c, Modifier.weight(1f)) }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun StatusCell(c: Cell, modifier: Modifier) {
    Column(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(3.dp)).clickable(onClick = c.onClick).padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        Text(c.legend.uppercase(), style = LocalExtra.current.overline, color = Hud.TextFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Top) {
            Lamp(c.color, c.on, Modifier.padding(top = 2.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                c.word, style = LocalExtra.current.legend, color = if (c.on) Hud.Text else Hud.TextDim,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** hh:mm of a time in ms (the PC's file times), or null for none. */
private fun hhmm(ms: Long): String? = if (ms <= 0) null else java.text.SimpleDateFormat("HH:mm", Locale.US).format(java.util.Date(ms))

/** This device reads Falcon BMS itself (the PC's window in its own mode), as against a device linked to a PC. */
private fun localPc(): Boolean = Repo.deviceKind == "PC" && MissionLink.host == "127.0.0.1"

@Composable
private fun statusCells(link: LinkState, info: BridgeInfo?, go: HomeGo): List<Cell> {
    val toConnection = { go.setup(SetupPage.CONNECTION) }
    val toBms = { go.setup(SetupPage.BMS) }
    val toTraffic = { go.setup(SetupPage.BMS, SetupAnchor.LIVE_TRAFFIC) }
    val off = Hud.TextFaint
    // the PC's own window says THIS PC whatever the link's state: it is not a link to set up (the review's NOT SET UP fault)
    val pc = if (localPc()) {
        if (link is LinkState.Online) Cell("PC link", "THIS PC", Hud.Green, true, toConnection)
        else Cell("PC link", "THIS PC · STARTING", off, false, toConnection)
    } else if (link is LinkState.Online) Cell("PC link", "LINKED", Hud.Green, true, toConnection)
    else if (link is LinkState.Offline) Cell("PC link", "NOT LINKED", Hud.Red, true, toConnection)
    else if (link == LinkState.Connecting) Cell("PC link", "LINKING…", Hud.TextDim, true, toConnection)
    else Cell("PC link", "NOT LINKED", off, false, toConnection)
    val i = info
    if (i == null) {
        return listOf(
            pc,
            Cell("Falcon BMS", "—", off, false, toBms),
            Cell("Theater", "—", off, false, toBms),
            Cell("Source", "—", off, false) { go.group(MissionGroup.PLAN, false) },
            Cell("Cartridge", "—", off, false) { go.group(MissionGroup.PLAN, false) },
            Cell("Briefing", "—", off, false) { go.tab(MissionTab.BRIEF) },
            Cell("Kneeboards", "—", off, false) { go.tab(MissionTab.BOARDS) },
            Cell("Live traffic", "—", off, false, toTraffic),
        )
    }
    val wdp = i.wdpMode
    val b = i.bms
    val running = b.running
    val bms = if (b.flying) Cell("Falcon BMS", "IN 3D", Hud.Green, true, toBms)
        else if (running) Cell("Falcon BMS", "RUNNING", Hud.Green, true, toBms)
        else if (b.installed) Cell("Falcon BMS", "OFF", off, false, toBms)
        else Cell("Falcon BMS", "NOT FOUND", Hud.Red, true, toBms)
    val theaterName = com.bmscompanion.app.data.TheaterLabels.ui(b.theater)
    val theater = Cell("Theater", theaterName?.uppercase() ?: "—", Hud.TextDim, theaterName != null, toBms)
    val source = Cell("Source", if (wdp) "PLANNER" else "BMS BRIEFING", Hud.TextDim, true) { go.group(MissionGroup.PLAN, wdp) }
    val dtcAt = hhmm(i.briefing.dtcModified)
    val cartridge = if (dtcAt != null) Cell("Cartridge", "SAVED $dtcAt", Hud.Green, true) { go.group(MissionGroup.PLAN, wdp) }
        else Cell("Cartridge", "NOT SAVED", off, false) { go.group(MissionGroup.PLAN, wdp) }
    // not printed (not populated) is a thing to do only while BMS runs; otherwise it is simply not yet (the review, 2.3)
    val act = if (running) Hud.Caution else off
    val briefing = if (wdp) {
        if (i.mission.populated != null) Cell("Briefing", "POPULATED", Hud.Green, true) { go.tab(MissionTab.BRIEF) }
        else Cell("Briefing", "NOT POPULATED", act, running) { go.group(MissionGroup.PLAN, true) }
    } else {
        val at = hhmm(i.briefing.modified)
        if (i.briefing.available) Cell("Briefing", "PRINTED" + (if (at != null) " $at" else ""), Hud.Green, true) { go.tab(MissionTab.BRIEF) }
        else Cell("Briefing", "NOT PRINTED", act, running) { go.tab(MissionTab.BRIEF) }
    }
    val ez = i.ezBoards
    val last = ez.lastRun
    val toBoards = { go.tab(MissionTab.BOARDS) }
    val boards = if (ez.suspended) Cell("Kneeboards", "PAUSED", off, false, toBoards)
        else if (ez.running) Cell("Kneeboards", "MAKING…", Hud.TextDim, true, toBoards)
        else if (last != null && last.ok) Cell("Kneeboards", "MADE" + (hhmm(last.time)?.let { " $it" } ?: ""), Hud.Green, true, toBoards)
        else if (last != null) Cell("Kneeboards", "FAILED", Hud.Red, true, toBoards)
        else if (ez.configured) Cell("Kneeboards", "READY", off, false, toBoards)
        else Cell("Kneeboards", "NONE · OPTIONAL", off, false, toBoards)
    val t = i.tacview
    val feed = if (t.connected && t.objects > 0) Cell("Live traffic", "ON · ${t.objects}", Hud.Green, true, toTraffic)
        else if (t.enabled) Cell("Live traffic", "STANDBY", off, false, toTraffic)
        else Cell("Live traffic", "OFF", off, false, toTraffic)
    val cells = mutableListOf(pc, bms, theater, source, cartridge, briefing, boards, feed)
    // the PC's own window adds its VR boards and whether hostile contacts are passed on (the review, 2.3)
    if (localPc() && vrBoardsPane != null) {
        val slots by produceState<Int?>(null, i.version) { value = MissionLink.boards()?.slots?.size }
        val n = slots
        val set = n != null && n > 0
        cells += Cell("VR boards", if (n == null) "—" else if (n == 0) "NONE" else "$n SET UP", if (set) Hud.Green else off, set) { go.setup(SetupPage.VR) }
        cells += Cell("Hostiles", if (t.hostiles) "SHOWN" else "HIDDEN", Hud.TextDim, t.hostiles) { go.setup(SetupPage.PREFS) }
    }
    return cells
}

// ---------------- get started ----------------

/** Not linked: the three steps of a first start. On the PC's own window it says what the PC is doing, never "set up". */
@Composable
private fun GetStarted(link: LinkState, info: BridgeInfo?, go: HomeGo) {
    val pc = Repo.deviceKind == "PC"
    val online = link is LinkState.Online
    SectionCard("Get started") {
        Column {
            if (localPc()) {
                StartLine(
                    1, "This PC reads Falcon BMS",
                    if (online) "BMS Companion reads Falcon BMS here and serves your other devices." else "Starting the part that reads Falcon BMS…",
                    Hud.Green, online,
                )
                StartRule()
                val found = info?.bms?.installed
                val foundNote = if (found == true) (info.bms.install ?: "Found.")
                    else if (found == false) "Not found: choose the Falcon BMS folder."
                    else "Waiting for the first reading."
                StartLine(2, "Falcon BMS is found", foundNote, if (found == false) Hud.Red else Hud.Green, found != null) {
                    if (found == false) {
                        Spacer(Modifier.height(8.dp))
                        KeyButton(onClick = { go.setup(SetupPage.BMS) }) { Text("FALCON BMS SETTINGS") }
                    }
                }
            } else {
                StartLine(
                    1, "Run BMS Companion on the PC that runs Falcon BMS",
                    "The Windows program reads Falcon BMS and serves this device.", Hud.Green, online,
                )
                StartRule()
                val color = if (link is LinkState.Offline) Hud.Red else if (online) Hud.Green else Hud.TextFaint
                val on = link is LinkState.Offline || online
                val note = if (link is LinkState.Online) "Linked to ${link.host}."
                    else if (link is LinkState.Offline) link.reason
                    else if (link == LinkState.Connecting) "Linking to ${MissionLink.host ?: "the PC"}…"
                    else if (pc) "Here, or as a client of BMS Companion on another PC."
                    else "Same Wi-Fi or LAN as the PC; Find BMS PC finds it."
                StartLine(2, if (pc) "Choose where Falcon BMS runs" else "Link this device", note, color, on) {
                    if (link != LinkState.Connecting && !online) {
                        Spacer(Modifier.height(8.dp))
                        KeyButton(onClick = { go.setup(SetupPage.CONNECTION) }) {
                            Text(if (pc) "CHOOSE WHERE BMS RUNS" else "LINK THIS DEVICE")
                        }
                    }
                }
            }
            StartRule()
            val printed = info?.briefing?.available == true
            StartLine(3, "In Falcon BMS, open the briefing and press PRINT", "The app follows the printed briefing within a second.", Hud.Green, printed)
        }
    }
}

@Composable
private fun StartRule() = Box(Modifier.fillMaxWidth().padding(vertical = 2.dp).height(1.dp).background(Hud.Outline))

@Composable
private fun StartLine(n: Int, title: String, note: String, color: Color, on: Boolean, extra: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
        Text("$n", style = LocalExtra.current.legend, color = Hud.TextDim, modifier = Modifier.width(18.dp))
        Lamp(color, on, Modifier.padding(top = 3.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Hud.Text)
            Text(note, style = MaterialTheme.typography.bodySmall, color = Hud.TextDim, maxLines = 3, overflow = TextOverflow.Ellipsis)
            extra()
        }
    }
}

// ---------------- the sortie list ----------------

/**
 * Whether the jet was in 3D under the briefing now (the briefing's time stamp it flew under): "After the flight" is the
 * line to act on once BMS has left 3D. Watched for the whole run from Home's first showing, not only while Home shows:
 * the pilot flies with the Dashboard up.
 */
private object SortieWatch {
    var flewUnder by mutableStateOf(-1L)
        private set
    private var started = false

    fun start() {
        if (started) return
        started = true
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            MissionLink.info.collect { i -> if (i != null && i.bms.flying) flewUnder = i.briefing.modified }
        }
    }
}

/** One line of the sortie list: its lamp, its words, its state, and the key when it is the line you are on. */
private class SortieLine(
    val title: String,
    val state: String?,
    val color: Color,
    val lit: Boolean,
    val where: String? = null,
    val note: String? = null,
    val key: String? = null,
    val primary: Boolean = true,
    val action: (() -> Unit)? = null,
)

/**
 * The sortie list (the review, 2.2, #14), in place of the one-sentence next step. Lines the app can see are worked out;
 * lines only BMS knows are instructions and are never ticked. BMS briefing mode: weather, DTC, PRINT, kneeboards, read
 * the briefing, TAKEOFF. Planner mode: the Planner's ten steps as its Steps panel works them out ([PlannerSteps]),
 * read only; the line you are on opens the Planner on that step. Both end with After the flight.
 */
@Composable
private fun Sortie(i: BridgeInfo, mission: MissionData?, go: HomeGo) {
    val wdp = i.wdpMode
    val flying = i.bms.flying
    val flew = SortieWatch.flewUnder
    val after = !flying && flew >= 0 && flew == i.briefing.modified
    val lines = if (wdp) plannerLines(i, mission, go, flying, after) else briefingLines(i, go, flying, after)
    SectionCard("Sortie", trailing = {
        Text(if (wdp) "PLANNER" else "BMS BRIEFING", style = LocalExtra.current.legend.copy(fontSize = 12.sp), color = Hud.TextDim)
    }) {
        Column {
            lines.forEach { SortieRow(it) }
            AfterFlight(after, go)
        }
    }
}

@Composable
private fun SortieRow(l: SortieLine) {
    val k = l.key
    val a = l.action
    val current = k != null && a != null
    Column(Modifier.fillMaxWidth().ruledRow(marked = current).padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Lamp(l.color, l.lit, Modifier.padding(top = 3.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(l.title, style = MaterialTheme.typography.bodyMedium, color = if (current || l.lit) Hud.Text else Hud.TextDim, modifier = Modifier.weight(1f, fill = false))
                    val w = l.where
                    if (w != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(w, style = LocalExtra.current.legend.copy(fontSize = 10.5.sp), color = Hud.TextFaint, maxLines = 1, softWrap = false)
                    }
                }
                val n = l.note
                if (n != null) Text(n, style = MaterialTheme.typography.bodySmall, color = Hud.TextFaint)
            }
            val s = l.state
            if (s != null) {
                Spacer(Modifier.width(10.dp))
                Text(s, style = LocalExtra.current.legend.copy(fontSize = 12.5.sp), color = if (l.lit) Hud.Text else Hud.TextDim, maxLines = 2, modifier = Modifier.widthIn(max = 220.dp))
            }
        }
        if (current) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.padding(start = 22.dp)) {
                if (l.primary) KeyButton(onClick = a!!) { Text(k!!) } else KeyOutlinedButton(onClick = a!!) { Text(k!!) }
            }
        }
    }
}

/** BMS briefing (EZBoards) mode: the review's seven lines, the one to act on carrying its key. */
private fun briefingLines(i: BridgeInfo, go: HomeGo, flying: Boolean, after: Boolean): List<SortieLine> {
    val off = Hud.TextFaint
    val running = i.bms.running
    val out = mutableListOf<SortieLine>()
    // the line to act on is the first that needs the pilot; After the flight wins once BMS has left 3D
    var keyed = after
    fun claim(): Boolean { if (keyed) return false; keyed = true; return true }
    if (!i.bms.installed) {
        val mine = claim()
        out += SortieLine("Falcon BMS is found", "NOT FOUND", Hud.Red, true, key = if (mine) "FALCON BMS SETTINGS" else null, action = { go.setup(SetupPage.BMS) })
    }
    out += SortieLine("Weather chosen and saved", "IN BMS", off, false, note = "Your own weather? Pick it and save it in BMS before PRINT.")
    val dtcAt = hhmm(i.briefing.dtcModified)
    out += if (dtcAt != null) SortieLine("DTC saved", "SAVED $dtcAt", Hud.Green, true)
        else SortieLine("DTC saved", "NOT SAVED · IN BMS", if (running) Hud.Caution else off, running, note = "Open the DTC in BMS, set it up, SAVE.")
    val printed = i.briefing.available
    val printAt = hhmm(i.briefing.modified)
    if (printed) {
        out += SortieLine("Briefing printed", "PRINTED" + (if (printAt != null) " $printAt" else ""), Hud.Green, true)
    } else {
        val mine = claim()
        out += SortieLine(
            "Briefing printed", "PRESS PRINT", if (running) Hud.Caution else off, running,
            key = if (mine) "HOW" else null, primary = false, action = { go.setup(SetupPage.HELP) },
        )
    }
    val ez = i.ezBoards
    // the cartridge saved after the PRINT: the kneeboards were made from the one before
    if (printed && ez.configured && !ez.suspended && i.briefing.modified > 0 && i.briefing.dtcModified > i.briefing.modified) {
        val mine = claim()
        out += SortieLine(
            "DTC saved after PRINT", "CARTRIDGE CHANGED · RUN EZBOARDS AGAIN", Hud.Caution, true,
            key = if (mine) "KNEEBOARDS" else null, action = { go.tab(MissionTab.BOARDS) },
        )
    }
    val last = ez.lastRun
    val madeNow = last != null && last.ok && (i.briefing.modified <= 0 || last.time >= i.briefing.modified)
    if (ez.suspended) out += SortieLine("Kneeboards", "PAUSED", off, false)
    else if (ez.running) out += SortieLine("Kneeboards", "MAKING…", Hud.TextDim, true)
    else if (madeNow && last != null) out += SortieLine("Kneeboards", "MADE" + (hhmm(last.time)?.let { " $it" } ?: ""), Hud.Green, true)
    else if (last != null && !last.ok) {
        val mine = claim()
        out += SortieLine(
            "Kneeboards", "FAILED", Hud.Red, true, note = last.message.takeIf { it.isNotBlank() },
            key = if (mine) "KNEEBOARDS" else null, action = { go.tab(MissionTab.BOARDS) },
        )
    } else if (ez.configured) out += SortieLine("Kneeboards", if (printed) "NOT MADE · OPTIONAL" else "OPTIONAL", off, false)
    else out += SortieLine("Kneeboards", "EZBOARDS: NOT INSTALLED · OPTIONAL", off, false)
    if (flying) {
        out += SortieLine("Read the briefing", null, off, false)
        val mine = claim()
        out += SortieLine("TAKEOFF", "IN 3D", Hud.Green, true, key = if (mine) "OPEN THE DASHBOARD" else null, action = { go.tab(MissionTab.DASH) })
    } else {
        val mine = printed && claim()
        out += SortieLine(
            "Read the briefing", null, if (mine) Hud.Caution else off, mine,
            key = if (mine) "READ THE BRIEFING" else null, action = { go.tab(MissionTab.BRIEF) },
        )
        out += SortieLine("TAKEOFF", "IN BMS", off, false)
    }
    return out
}

/** Planner (WDP) mode: [PlannerSteps.STEPS] as the Steps panel works them out, read only. */
@Composable
private fun plannerLines(i: BridgeInfo, mission: MissionData?, go: HomeGo, flying: Boolean, after: Boolean): List<SortieLine> {
    val f = PlannerSteps.factsNow(i.mission, mission?.briefingModified ?: 0L)
    val current = if (flying || after) null else PlannerSteps.current(f)
    val off = Hud.TextFaint
    val out = mutableListOf<SortieLine>()
    out += SortieLine("Weather of your own", "IN BMS", off, false, note = "Optional, before 1: pick it and save it in BMS first.")
    PlannerSteps.STEPS.forEach { s ->
        val where = if (s.where == PlannerSteps.Where.BMS) "IN BMS" else "PLANNER"
        if (s.n == 10 && flying) {
            out += SortieLine(
                "${s.n}  ${s.text}", "IN 3D", Hud.Green, true, where = where,
                key = if (after) null else "OPEN THE DASHBOARD", action = { go.tab(MissionTab.DASH) },
            )
        } else {
            val done = PlannerSteps.done(s.n, f)
            val here = s.n == current
            val probe = s.toolbar
            out += SortieLine(
                "${s.n}  ${s.text}", if (done) "DONE" else null,
                if (done) Hud.Green else if (here) Hud.Caution else off, done || here, where = where,
                note = if (here) s.note else null,
                key = if (here) "OPEN THE PLANNER" else null,
                action = {
                    if (probe != null) PlannerSteps.flashOn(probe)
                    go.tab(MissionTab.PLANNER)
                },
            )
        }
    }
    return out
}

/** The last line of both lists: what is left after landing, one key each (the review, 1.12). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AfterFlight(now: Boolean, go: HomeGo) {
    val tabs = missionTabs
    Column(Modifier.fillMaxWidth().ruledRow(marked = now).padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Lamp(if (now) Hud.Caution else Hud.TextFaint, now)
            Spacer(Modifier.width(10.dp))
            Text("After the flight", style = MaterialTheme.typography.bodyMedium, color = if (now) Hud.Text else Hud.TextDim, modifier = Modifier.weight(1f))
            if (now) Text("BMS LEFT 3D", style = LocalExtra.current.legend.copy(fontSize = 12.5.sp), color = Hud.Text)
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(Modifier.padding(start = 22.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SetupKey("Screenshots") { go.route(Routes.MEDIA) }
            if (MissionTab.RADIO in tabs) SetupKey("Radio log") { go.tab(MissionTab.RADIO) }
            if (MissionTab.FILES in tabs) SetupKey("Files") { go.tab(MissionTab.FILES) }
            // ACMI recordings are the BMS PC's folder: cleared from its own window
            if (localPc()) SetupKey("ACMI") { go.setup(SetupPage.BMS, SetupAnchor.ACMI) }
        }
    }
}

// ---------------- theater, reference, about ----------------

@Composable
private fun LookUp(go: HomeGo) {
    // Reference follows Falcon BMS's theater while linked, unless the pilot pins another (the review, #13)
    val follow = Repo.followBms.value
    val bms = Repo.bmsTheater.value
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Reference theater", color = Hud.Text, style = MaterialTheme.typography.bodyMedium)
                Text(
                    if (follow && bms != null) "Follows Falcon BMS" else if (follow) "Follows Falcon BMS while linked" else "Pinned",
                    color = Hud.TextDim, style = MaterialTheme.typography.bodySmall,
                )
            }
            TwoPosition("Follow BMS", "Pinned", second = !follow) { pinned -> Repo.setFollowBms(!pinned) }
        }
        Spacer(Modifier.height(6.dp))
        TheaterPicker(Repo.selectedTheater.value, fill = true) { Repo.setTheater(it) }
    }
    SectionCard("Reference") {
        TileGrid(
            listOf(
                HubTile("Airfields", "Runways · ILS · TACAN", Icons.Default.FlightLand, Hud.Cyan, Routes.REFERENCE, ReferenceTab.AIRFIELDS),
                HubTile("Threats", "SAM · AAA · fighters · ships", Icons.Default.TrackChanges, Hud.Red, Routes.REFERENCE, ReferenceTab.THREATS),
                HubTile("Arsenal", "Aircraft, stores & loadouts", Icons.Default.Inventory2, Hud.Amber, Routes.REFERENCE, ReferenceTab.ARSENAL),
                HubTile("Checklists", "Normal & emergency", Icons.Default.Checklist, Hud.Cyan, Routes.CHECKLISTS),
                HubTile("F-16 HOTAS", "Real stick & throttle", Icons.Default.ControlCamera, Hud.Green, Routes.hotas("f16")),
                HubTile("Tools", "Calculators", Icons.Default.Build, Hud.Blue, Routes.TOOLS),
                HubTile("HARM & RWR", "ALIC · RWR symbols", Icons.Default.Radar, Hud.Green, Routes.HARM),
                HubTile("Encyclopedia", "TacRef database", Icons.Default.MenuBook, Hud.Blue, Routes.ENCY),
                HubTile("Favorites", "Your bookmarks", Icons.Default.Star, Hud.Amber, Routes.FAVORITES),
            ),
            go.nav, minTile = 200.dp,
        )
        Text(
            "The whole Cockpit handbook (both HOTAS, comms & brevity, bullseye trainer) is on Reference › Handbook.",
            style = MaterialTheme.typography.bodySmall, color = Hud.TextDim, modifier = Modifier.padding(top = 8.dp),
        )
    }
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(3.dp)).clickable { go.route(Routes.ABOUT) }.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Info, null, tint = Hud.TextDim, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("About BMS Companion", style = MaterialTheme.typography.titleSmall, color = Hud.Text)
                    Spacer(Modifier.width(8.dp))
                    com.bmscompanion.app.ui.components.UpdateDot()
                }
                Text("Version ${AppVersion.NAME} · by ${AppVersion.AUTHOR} · check for updates", style = MaterialTheme.typography.bodySmall, color = Hud.TextDim)
            }
            Text("›", color = Hud.TextDim, fontSize = 18.sp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hud.Outline))
    }
}
