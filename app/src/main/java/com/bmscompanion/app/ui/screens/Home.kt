package com.bmscompanion.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalAirport
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.Routes
import com.bmscompanion.app.ui.components.ContentColumn
import com.bmscompanion.app.ui.components.KeyButton
import com.bmscompanion.app.ui.components.KeyOutlinedButton
import com.bmscompanion.app.ui.components.Lamp
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.components.isMedium
import com.bmscompanion.app.ui.components.isWide
import com.bmscompanion.app.ui.go
import com.bmscompanion.app.ui.screens.mission.MissionGroup
import com.bmscompanion.app.ui.screens.mission.MissionNav
import com.bmscompanion.app.ui.screens.mission.MissionTab
import com.bmscompanion.app.ui.screens.mission.MissionTabRequest
import com.bmscompanion.app.ui.screens.mission.wdpMode
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra
import java.util.Locale

/**
 * Home, the ready room (the overhaul): what state the link, Falcon BMS and the mission are in, the one next step, the
 * three doors into the Mission section (Plan, Brief, Fly), and the things looked up most. Flat and quiet: headings,
 * hairlines and lamps, no tiles. Every place the old tile menu led to is still here or one press away (Reference →
 * Cockpit holds the whole handbook).
 */
@Composable
fun HomeScreen(nav: NavHostController) {
    val index by produceState<DataIndex?>(null, com.bmscompanion.app.ui.screens.mission.ImportedTheaters.version) { value = Repo.index() }
    // the link is polled while Home shows (the lamps and the next step read it)
    DisposableEffect(Unit) {
        MissionLink.acquire()
        onDispose { MissionLink.release() }
    }
    val link by MissionLink.state.collectAsState()
    val info by MissionLink.info.collectAsState()
    val wide = isWide()
    val medium = isMedium()
    val go = remember(nav) { HomeGo(nav) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (medium) 16.dp else 12.dp)) {
        ContentColumn(maxWidth = 1100.dp) {
            HomeHeader(index, go)
            StatusBoard(link, info, go, cols = if (medium) 4 else 2)
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Column(Modifier.weight(0.6f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ReadyPanel(link, info, go)
                        Doors(info, go, across = true)
                    }
                    Column(Modifier.weight(0.4f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LookUp(go)
                    }
                }
            } else {
                ReadyPanel(link, info, go)
                Doors(info, go, across = medium)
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
    fun setup(p: SetupPage) { SetupNav.open(p); nav.go(Routes.SETUP) }
}

@Composable
private fun HomeHeader(index: DataIndex?, go: HomeGo) {
    Column {
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("FALCON BMS", style = LocalExtra.current.overline, color = Hud.TextDim)
                Text("BMS COMPANION", style = MaterialTheme.typography.displaySmall, color = Hud.Text)
                Text(
                    "Version ${AppVersion.NAME} · BMS ${index?.bmsVersion ?: AppVersion.BMS} · ${index?.theaters?.count { it.primary } ?: 0} theaters · ${index?.theaters?.size ?: 0} incl. add-ons",
                    style = MaterialTheme.typography.bodySmall, color = Hud.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            com.bmscompanion.app.ui.components.UpdateBadge(onClick = { go.route(Routes.ABOUT) })
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hud.Outline))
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
        modifier.clip(RoundedCornerShape(3.dp)).clickable(onClick = c.onClick).padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        Text(c.legend.uppercase(Locale.US), style = LocalExtra.current.overline, color = Hud.TextFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Lamp(c.color, c.on)
            Spacer(Modifier.width(8.dp))
            Text(
                c.word, style = LocalExtra.current.legend, color = if (c.on) Hud.Text else Hud.TextDim,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun statusCells(link: LinkState, info: BridgeInfo?, go: HomeGo): List<Cell> {
    val toConnection = { go.setup(SetupPage.CONNECTION) }
    val toBms = { go.setup(SetupPage.BMS) }
    val pc = when (link) {
        is LinkState.Online -> Cell("PC link", if (MissionLink.host == "127.0.0.1") "THIS PC" else "LINKED", Hud.Green, true, toConnection)
        is LinkState.Offline -> Cell("PC link", "NO LINK", Hud.Red, true, toConnection)
        LinkState.Connecting -> Cell("PC link", "CONNECTING", Hud.Amber, true, toConnection)
        LinkState.Idle -> Cell("PC link", "NOT SET UP", Hud.TextFaint, false, toConnection)
    }
    val wdp = info.wdpMode
    val i = info
    if (i == null) {
        val off = Hud.TextFaint
        return listOf(
            pc,
            Cell("Falcon BMS", "—", off, false, toBms),
            Cell("Theater", "—", off, false, toBms),
            Cell("Mode", "—", off, false) { go.group(MissionGroup.PLAN, false) },
            Cell("Briefing", "—", off, false) { go.tab(MissionTab.BRIEF) },
            Cell("Cartridge", "—", off, false) { go.group(MissionGroup.PLAN, false) },
            Cell("Live feed", "—", off, false, toBms),
            Cell("Kneeboards", "—", off, false) { go.tab(MissionTab.BOARDS) },
        )
    }
    val b = i.bms
    val bms = when {
        b.flying -> Cell("Falcon BMS", "IN 3D", Hud.Green, true, toBms)
        b.running -> Cell("Falcon BMS", "RUNNING", Hud.Green, true, toBms)
        b.installed -> Cell("Falcon BMS", "NOT RUNNING", Hud.Amber, true, toBms)
        else -> Cell("Falcon BMS", "NOT FOUND", Hud.Red, true, toBms)
    }
    val theaterName = com.bmscompanion.app.data.TheaterLabels.ui(b.theater)
    val theater = Cell("Theater", theaterName?.uppercase(Locale.US) ?: "—", Hud.TextDim, theaterName != null, toBms)
    val mode = Cell("Mode", if (wdp) "WDP" else "EZBOARDS", Hud.TextDim, true) { go.group(MissionGroup.PLAN, wdp) }
    val briefing = if (wdp) {
        if (i.mission.populated != null) Cell("Briefing", "POPULATED", Hud.Green, true) { go.tab(MissionTab.BRIEF) }
        else Cell("Briefing", "NOT POPULATED", Hud.Amber, true) { go.tab(MissionTab.PLANNER) }
    } else {
        val at = i.briefing.generated?.trim()?.split(' ')?.lastOrNull { ':' in it }?.substringBeforeLast(':')
        if (i.briefing.available) Cell("Briefing", "PRINTED" + (at?.let { " $it" } ?: ""), Hud.Green, true) { go.tab(MissionTab.BRIEF) }
        else Cell("Briefing", "NOT PRINTED", Hud.Amber, true) { go.tab(MissionTab.BRIEF) }
    }
    val cartridge = if (i.briefing.dtcModified > 0) Cell("Cartridge", "SAVED", Hud.Green, true) { go.group(MissionGroup.PLAN, wdp) }
        else Cell("Cartridge", "NOT SAVED", Hud.TextFaint, false) { go.group(MissionGroup.PLAN, wdp) }
    val t = i.tacview
    val feed = when {
        t.connected -> Cell("Live feed", "ON · ${t.objects}", Hud.Green, true, toBms)
        t.enabled -> Cell("Live feed", "WAITING", Hud.Amber, true, toBms)
        else -> Cell("Live feed", "OFF", Hud.TextFaint, false, toBms)
    }
    val ez = i.ezBoards
    val last = ez.lastRun
    val toBoards = { go.tab(MissionTab.BOARDS) }
    val boards = if (ez.suspended) Cell("Kneeboards", "PAUSED", Hud.TextFaint, false, toBoards)
        else if (ez.running) Cell("Kneeboards", "MAKING…", Hud.Amber, true, toBoards)
        else if (last != null && last.ok) Cell("Kneeboards", "MADE", Hud.Green, true, toBoards)
        else if (last != null) Cell("Kneeboards", "FAILED", Hud.Red, true, toBoards)
        else if (ez.configured) Cell("Kneeboards", "READY", Hud.TextFaint, false, toBoards)
        else Cell("Kneeboards", "NOT SET UP", Hud.TextFaint, false, toBoards)
    return listOf(pc, bms, theater, mode, briefing, cartridge, feed, boards)
}

// ---------------- get started / next step ----------------

/** Not linked: the three steps of a first start. Linked: the one next step, worked out from the state. */
@Composable
private fun ReadyPanel(link: LinkState, info: BridgeInfo?, go: HomeGo) {
    if (link is LinkState.Online && info != null) NextStep(info, go) else GetStarted(link, info, go)
}

@Composable
private fun GetStarted(link: LinkState, info: BridgeInfo?, go: HomeGo) {
    val pc = Repo.deviceKind == "PC"
    val local = MissionLink.host == "127.0.0.1"
    val online = link is LinkState.Online
    SectionCard("Get started") {
        Column {
            if (pc && local) StartLine(1, "This PC reads Falcon BMS", "BMS Companion reads Falcon BMS here and serves your other devices.", Hud.Green, true)
            else StartLine(
                1, "Run BMS Companion on the PC that runs Falcon BMS",
                "The Windows program reads Falcon BMS and serves this device.", Hud.Green, online,
            )
            StartRule()
            val (color, on) = when (link) {
                is LinkState.Online -> Hud.Green to true
                is LinkState.Offline -> Hud.Red to true
                LinkState.Connecting -> Hud.Amber to true
                LinkState.Idle -> Hud.TextFaint to false
            }
            val note = when (link) {
                is LinkState.Online -> "Linked to ${link.host}."
                is LinkState.Offline -> link.reason
                LinkState.Connecting -> "Connecting to ${MissionLink.host ?: "the PC"}…"
                LinkState.Idle ->
                    if (pc) "On this PC, or a client of BMS Companion on another PC."
                    else "Same Wi-Fi or LAN as the PC; Find BMS PC finds it."
            }
            StartLine(2, if (pc) "Choose where Falcon BMS runs" else "Connect this device", note, color, on) {
                if (link != LinkState.Connecting && !online) {
                    Spacer(Modifier.height(8.dp))
                    KeyButton(onClick = { go.setup(SetupPage.CONNECTION) }) {
                        Text(if (pc) "CHOOSE WHERE BMS RUNS" else "CONNECT THIS DEVICE")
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
private fun StartRule() = Box(Modifier.fillMaxWidth().padding(vertical = 2.dp).height(1.dp).background(Hud.Outline.copy(alpha = 0.6f)))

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

@Composable
private fun NextStep(i: BridgeInfo, go: HomeGo) {
    val wdp = i.wdpMode
    // the briefed flight and its mission (game data; never the pilot's own callsign)
    val mission by MissionLink.mission.collectAsState()
    val ov = mission?.briefing?.overview
    val flight = listOfNotNull(ov?.flight?.takeIf { it.isNotBlank() }, ov?.mission?.takeIf { it.isNotBlank() }).joinToString(" · ").takeIf { it.isNotEmpty() }
    // first match wins (if-chains with the null tests apart: the Kotlin/Wasm `when` gotcha)
    var sentence: String
    var key: String? = null
    var outlined = false
    var action: () -> Unit = {}
    if (!i.bms.installed) {
        sentence = "The PC has not found Falcon BMS."
        key = "FALCON BMS SETTINGS"; action = { go.setup(SetupPage.BMS) }
    } else if (wdp && i.mission.populated == null) {
        sentence = "WDP mode: open your mission in the Planner, then Populate."
        key = "OPEN THE PLANNER"; action = { go.tab(MissionTab.PLANNER) }
    } else if (!wdp && !i.briefing.available) {
        sentence = "In Falcon BMS, open the mission's briefing and press PRINT."
        key = "HOW ›"; outlined = true; action = { go.setup(SetupPage.HELP) }
    } else if (i.bms.flying) {
        sentence = "You are in the cockpit."
        key = "OPEN THE DASHBOARD"; action = { go.tab(MissionTab.DASH) }
    } else {
        sentence = "Mission ready" + (flight?.let { ": $it" } ?: "") + ". Read the briefing, then check the kneeboards."
        key = "READ THE BRIEFING"; action = { go.tab(MissionTab.BRIEF) }
    }
    val detail = listOfNotNull(
        if (wdp) "WDP mode" else "EZBoards mode",
        if (!wdp && i.briefing.available) i.briefing.generated?.let { "printed $it" } else null,
        i.mission.line?.takeIf { wdp && it.isNotBlank() },
    ).joinToString(" · ")
    SectionCard("Next step") {
        Text(sentence, style = MaterialTheme.typography.titleMedium, color = Hud.Text)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = Hud.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        val k = key
        if (k != null) {
            Spacer(Modifier.height(10.dp))
            if (outlined) KeyOutlinedButton(onClick = action) { Text(k) } else KeyButton(onClick = action) { Text(k) }
        }
    }
}

// ---------------- the doors ----------------

@Composable
private fun Doors(info: BridgeInfo?, go: HomeGo, across: Boolean) {
    val wdp = info.wdpMode
    SectionCard("Mission") {
        if (across) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                MissionGroup.entries.forEach { g -> Door(g, wdp, go, Modifier.weight(1f)) }
            }
        } else {
            Column {
                MissionGroup.entries.forEachIndexed { n, g ->
                    if (n > 0) StartRule()
                    Door(g, wdp, go, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

private fun doorLine(g: MissionGroup) = when (g) {
    MissionGroup.PLAN -> "Prepare the sortie: the Planner and the kneeboards."
    MissionGroup.BRIEF -> "Read it: briefing, comms, weather and files."
    MissionGroup.FLY -> "In the cockpit: dashboard, map, taxi and radio."
}

@Composable
private fun Door(g: MissionGroup, wdp: Boolean, go: HomeGo, modifier: Modifier) {
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(3.dp)).clickable { go.group(g, wdp) }.padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(g.icon, null, tint = Hud.TextDim, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(g.label.uppercase(Locale.US), style = LocalExtra.current.legend, color = Hud.Text, modifier = Modifier.weight(1f))
            Text("›", color = Hud.TextDim, fontSize = 18.sp)
        }
        Text(doorLine(g), style = MaterialTheme.typography.bodySmall, color = Hud.TextDim, modifier = Modifier.padding(start = 2.dp, bottom = 4.dp))
        com.bmscompanion.app.ui.components.TagFlow {
            g.tabs.forEach { t ->
                val locked = t == MissionTab.PLANNER && !wdp
                Row(
                    Modifier.clip(RoundedCornerShape(3.dp)).clickable { go.tab(t) }.padding(horizontal = 4.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (locked) {
                        Icon(Icons.Default.Lock, null, tint = Hud.TextFaint, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(
                        t.label.uppercase(Locale.US), style = MaterialTheme.typography.labelSmall,
                        color = if (locked) Hud.TextFaint else Hud.TextDim, maxLines = 1, softWrap = false,
                    )
                }
            }
        }
    }
}

// ---------------- search, theater, reference, about ----------------

@Composable
private fun LookUp(go: HomeGo) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)).background(Hud.Surface2)
            .border(1.dp, Hud.OutlineStrong, RoundedCornerShape(3.dp)).clickable { go.route(Routes.search()) }.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, null, tint = Hud.TextDim)
        Spacer(Modifier.width(12.dp))
        Text("Search everything: aircraft, SAMs, ICAO, TACAN, brevity…", color = Hud.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Default theater", color = Hud.TextDim, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TheaterPicker(Repo.selectedTheater.value) { Repo.setTheater(it) }
    }
    SectionCard("Reference") {
        TileGrid(
            listOf(
                HubTile("Airfields", "Runways · ILS · TACAN", Icons.Default.LocalAirport, Hud.Cyan, Routes.REFERENCE, ReferenceTab.AIRFIELDS),
                HubTile("Threat Guide", "SAM · AAA · fighters · ships", Icons.Default.Radar, Hud.Red, Routes.REFERENCE, ReferenceTab.THREATS),
                HubTile("Aircraft", "Flyable types & loadouts", Icons.Default.Flight, Hud.Amber, Routes.REFERENCE, ReferenceTab.ARSENAL),
                HubTile("Checklists", "Normal & emergency", Icons.Default.Checklist, Hud.Cyan, Routes.CHECKLISTS),
                HubTile("F-16 HOTAS", "Real stick & throttle", Icons.Default.Gamepad, Hud.Green, Routes.hotas("f16")),
                HubTile("Tools", "Calculators & converters", Icons.Default.Build, Hud.Blue, Routes.TOOLS),
                HubTile("HARM & RWR", "ALIC codes · RWR symbols", Icons.Default.Warning, Hud.Green, Routes.HARM),
                HubTile("Encyclopedia", "TacRef database", Icons.Default.MenuBook, Hud.Blue, Routes.ENCY),
                HubTile("Favorites", "Your bookmarks", Icons.Default.Star, Hud.Amber, Routes.FAVORITES),
            ),
            go.nav, minTile = 200.dp,
        )
        Text(
            "The whole Cockpit handbook (both HOTAS, comms & brevity, bullseye trainer) is on Reference › Cockpit.",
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
