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
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.ImportContacts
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
import androidx.compose.ui.graphics.Brush
import com.bmscompanion.app.ui.components.WorldNetBackdrop
import com.bmscompanion.app.ui.components.WorldNode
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
 * Home (the overhaul; after the owner's 12-06 look: like 1.4.5's Home, military themed). A banner — the world as a
 * situation display, the theaters linked from the one in use (WorldNetBackdrop), the title over it — then the search
 * and the reference theater, the first steps while not linked, the REFERENCE and HANDBOOK modules as 1.4.5 had them,
 * and About. No mission on Home (the owner, 12-06: no GO TO row, no mission block, no sortie list): that is the rail's.
 */
@Composable
fun HomeScreen(nav: NavHostController) {
    val index by produceState<DataIndex?>(null, com.bmscompanion.app.ui.screens.mission.ImportedTheaters.version) { value = Repo.index() }
    // the link is polled while Home shows (the first steps read it)
    DisposableEffect(Unit) {
        MissionLink.acquire()
        onDispose { MissionLink.release() }
    }
    val link by MissionLink.state.collectAsState()
    val info by MissionLink.info.collectAsState()
    val medium = isMedium()
    val go = remember(nav) { HomeGo(nav) }
    val linked = link is LinkState.Online && info != null
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        HomeHero(index, go, if (medium) 250.dp else 200.dp)
        Column(Modifier.padding(horizontal = if (medium) 16.dp else 12.dp)) {
            ContentColumn(maxWidth = 1100.dp) {
                SearchAndTheater(go, isWide())
                // the first steps while this device is not linked (the mission itself is the rail's: Plan · Brief · Fly)
                if (!linked) GetStarted(link, info, go)
                Modules(go, minTile = 170.dp)
                AboutRow(go)
                Text(
                    "Data extracted from your Falcon BMS ${AppVersion.BMS} install (Objects DB, TacRefDB, Stations+ILS, ATC, BmsRack, theater terrain) and the BMS manuals. Not affiliated with BMS.",
                    style = MaterialTheme.typography.bodySmall, color = Hud.TextFaint, modifier = Modifier.padding(top = 4.dp, bottom = 20.dp),
                )
            }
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

/**
 * The banner: the world as a situation display behind the title (WorldNetBackdrop: every theater a node, linked from
 * the reference theater), shaded to the page at its foot and its left so the words read; ZULU and the update key at
 * the top. Still when the PC asked for easy graphics ([com.bmscompanion.app.data.Perf.easy]).
 */
@Composable
private fun HomeHero(index: DataIndex?, go: HomeGo, height: androidx.compose.ui.unit.Dp) {
    val theaters = index?.theaters.orEmpty()
    val nodes = remember(theaters) {
        theaters.filter { it.listed }.mapNotNull { t ->
            val p = t.projection ?: return@mapNotNull null
            val lat = p.centerLat ?: return@mapNotNull null
            val lon = p.centerLon ?: return@mapNotNull null
            // a theater imported without a usable georeference, or a hand-edited index, is simply left off
            if (!lat.isFinite() || !lon.isFinite() || lat !in -85.0..85.0 || lon !in -180.0..180.0) return@mapNotNull null
            WorldNode(t.id, com.bmscompanion.app.data.TheaterLabels.of(t.name), lat, lon)
        }.distinctBy { it.id }
    }
    val sel = Repo.selectedTheater.value
    // an add-on theater is drawn as the terrain it flies on
    val focus = theaters.firstOrNull { it.id == sel }?.let { t -> if (t.listed) t.id else (t.mainTheater ?: t.id) } ?: sel
    val bg = Hud.Bg
    Box(Modifier.fillMaxWidth().height(height)) {
        WorldNetBackdrop(nodes, focus, Modifier.fillMaxSize(), animate = !com.bmscompanion.app.data.Perf.easy)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to bg.copy(alpha = 0.92f), 0.42f to bg.copy(alpha = 0.25f), 0.7f to Color.Transparent)))
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to bg)))
        Row(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("SITUATION", style = LocalExtra.current.overline, color = Hud.TextFaint)
            Spacer(Modifier.width(10.dp))
            ZuluNow()
            Spacer(Modifier.weight(1f))
            com.bmscompanion.app.ui.components.UpdateBadge(onClick = { go.route(Routes.ABOUT) })
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, end = 20.dp, bottom = 14.dp)) {
            Text("FALCON BMS ${index?.bmsVersion?.takeIf { it.isNotBlank() } ?: AppVersion.BMS}", style = LocalExtra.current.overline, color = Hud.Amber)
            Text("BMS COMPANION", style = MaterialTheme.typography.displaySmall, color = Hud.Text, maxLines = 1)
            Text(
                "Version ${AppVersion.NAME} · ${theaters.count { it.listed }} theaters · ${theaters.size} incl. add-ons",
                style = MaterialTheme.typography.bodyMedium, color = Hud.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** UTC as the sim keeps it, hh:mm:ssZ, ticking (no time zones needed: the browser has none). */
@Composable
private fun ZuluNow() {
    val now by produceState(System.currentTimeMillis()) { while (true) { value = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) } }
    val d = (now / 1000) % 86400
    fun two(v: Long) = v.toString().padStart(2, '0')
    Text("ZULU ${two(d / 3600)}:${two(d / 60 % 60)}:${two(d % 60)}", fontFamily = Mono, fontSize = 11.sp, color = Hud.TextDim, maxLines = 1)
}

/** A section's heading on Home: a square of its ink, the name in capitals, a hairline, and a key at the right. */
@Composable
private fun HomeHeading(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, ink: Color, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(title.uppercase(), style = LocalExtra.current.legend.copy(fontSize = 15.sp, letterSpacing = 1.6.sp), color = ink, maxLines = 1)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f).height(1.dp).background(Hud.Outline))
        if (action != null && onAction != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                action, style = LocalExtra.current.legend.copy(fontSize = 13.sp), color = ink,
                modifier = Modifier.clip(RoundedCornerShape(3.dp)).clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

/** The search, first under the banner on every size (the most used control in flight), and the reference theater. */
@Composable
private fun SearchAndTheater(go: HomeGo, wide: Boolean) {
    val follow = Repo.followBms.value
    val bms = Repo.bmsTheater.value
    val theater: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.padding(end = 10.dp)) {
                Text("Reference theater", color = Hud.Text, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                Text(
                    if (follow && bms != null) "Follows Falcon BMS" else if (follow) "Follows Falcon BMS while linked" else "Pinned",
                    color = Hud.TextDim, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                )
            }
            TwoPosition("Follow BMS", "Pinned", second = !follow) { pinned -> Repo.setFollowBms(!pinned) }
            Spacer(Modifier.width(10.dp))
            TheaterPicker(Repo.selectedTheater.value) { Repo.setTheater(it) }
        }
    }
    if (wide) Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { SearchKey(go) }
        Spacer(Modifier.width(20.dp))
        theater()
    } else {
        SearchKey(go)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Text("Reference theater", color = Hud.Text, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                Text(if (follow) "Follows Falcon BMS" else "Pinned", color = Hud.TextDim, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            TwoPosition("Follow BMS", "Pinned", second = !follow) { pinned -> Repo.setFollowBms(!pinned) }
        }
        TheaterPicker(Repo.selectedTheater.value, fill = true) { Repo.setTheater(it) }
    }
}

/** The search key: the Search screen opens on a press. */
@Composable
private fun SearchKey(go: HomeGo) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(3.dp)).background(Hud.Surface)
            .border(1.dp, Hud.OutlineStrong, RoundedCornerShape(3.dp)).clickable { go.route(Routes.search()) }.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, null, tint = Hud.Cyan)
        Spacer(Modifier.width(12.dp))
        Text("Search aircraft, SAMs, ICAO, TACAN, brevity…", color = Hud.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** This device reads Falcon BMS itself (the PC's window in its own mode), as against a device linked to a PC. */
private fun localPc(): Boolean = Repo.deviceKind == "PC" && MissionLink.host == "127.0.0.1"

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

// ---------------- theater, reference, about ----------------

@Composable
private fun Modules(go: HomeGo, minTile: androidx.compose.ui.unit.Dp) {
    HomeHeading("Reference", Icons.Default.MenuBook, Hud.Cyan, "OPEN ›") { go.route(Routes.REFERENCE) }
    TileGrid(
        listOf(
            HubTile("Airfields", "Runways · ILS · TACAN", Icons.Default.FlightLand, Hud.Cyan, Routes.REFERENCE, ReferenceTab.AIRFIELDS),
            HubTile("Threats", "SAM · AAA · fighters · ships", Icons.Default.TrackChanges, Hud.Red, Routes.REFERENCE, ReferenceTab.THREATS),
            HubTile("Arsenal", "Aircraft, stores & loadouts", Icons.Default.Inventory2, Hud.Amber, Routes.REFERENCE, ReferenceTab.ARSENAL),
            HubTile("HARM & RWR", "ALIC · RWR symbols", Icons.Default.Radar, Hud.Green, Routes.HARM),
            HubTile("Encyclopedia", "TacRef database", Icons.Default.ImportContacts, Hud.Blue, Routes.ENCY),
            HubTile("Favorites", "Your bookmarks", Icons.Default.Star, Hud.Amber, Routes.FAVORITES),
        ),
        go.nav, minTile = minTile, code = "REF",
    )
    HomeHeading("Handbook", Icons.Default.Checklist, Hud.Amber, "OPEN ›") { openAt(ReferenceTab.COCKPIT); go.route(Routes.REFERENCE) }
    TileGrid(cockpitTiles(Repo.getInt("bullseye_best", 0)), go.nav, minTile = minTile, code = "HBK")
}

@Composable
private fun AboutRow(go: HomeGo) {
    Column(Modifier.padding(top = 6.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hud.Outline))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(3.dp)).clickable { go.route(Routes.ABOUT) }.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Info, null, tint = Hud.Blue, modifier = Modifier.size(20.dp))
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
