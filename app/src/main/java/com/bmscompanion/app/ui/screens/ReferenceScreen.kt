package com.bmscompanion.app.ui.screens

import com.bmscompanion.app.ui.theme.hudGround
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import com.bmscompanion.app.ui.components.PageKey
import com.bmscompanion.app.ui.components.PageKeys
import com.bmscompanion.app.ui.go
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.ui.theme.Hud

/**
 * Airfields, the theater map, Threats and Arsenal, under one section.
 *
 * All four are the same kind of thing — the reference a pilot looks something up in, none of it live and none of
 * it about the flight in progress — and giving each its own place in the navigation rail made that rail long
 * enough to crowd out the sections that do change. One entry, four pages.
 *
 * The four are drawn as buttons, not as a quiet row of labels: pilots did not notice there was more than one page
 * here. Airfields comes first and is where the section opens. The theater map is a page of its own rather than a
 * sub-tab of Airfields (Airfields keeps Navaids and Radio), and the theater picker sits right beside the four,
 * because it decides what Airfields and the map show, and in the corner of a title bar nobody found it.
 *
 * Each page is still reachable on its own: `arsenal`, `threats` and `airports` open this section on that page, the
 * detail routes (an aircraft, a threat, an airfield) are unchanged, and [openAt] is what a link elsewhere uses to
 * land on the right page.
 */
enum class ReferenceTab(val id: String, val label: String, val icon: ImageVector) {
    AIRFIELDS("airfields", "Airfields", Icons.Default.FlightLand),
    MAP("map", "Map", Icons.Default.Map),
    THREATS("threats", "Threats", Icons.Default.TrackChanges),
    ARSENAL("arsenal", "Arsenal", Icons.Default.Inventory2),

    /** An aircraft in 3-D as Falcon BMS draws it, its loadout changed in place, with the Planner's figures (HangarPage). */
    HANGAR("hangar", "Hangar", Icons.Default.Flight),

    /** The Cockpit handbook (HOTAS, checklists, comms and brevity, HARM & RWR, Encyclopedia, tools, the trainer,
     *  favorites): a rail section of its own until the overhaul, Reference's fifth page since. */
    COCKPIT("cockpit", "Handbook", Icons.Default.MenuBook),
}

/** Which page the section opens on next time it is entered, so a deep link lands where it meant to. */
object ReferenceEntry {
    var pending: String? = null
}

/** Opens the Reference section on one of its pages. */
fun openAt(tab: ReferenceTab) { ReferenceEntry.pending = tab.id }

@Composable
fun ReferenceScreen(nav: NavHostController, initial: ReferenceTab = ReferenceTab.AIRFIELDS) {
    var tab by rememberSaveable { mutableStateOf(initial.id) }
    ReferenceEntry.pending?.let { tab = it; ReferenceEntry.pending = null }
    val current = ReferenceTab.entries.firstOrNull { it.id == tab } ?: ReferenceTab.AIRFIELDS
    // following Falcon BMS's theater (review #13) needs the PC's word on it while the section shows
    if (Repo.followBms.value) {
        androidx.compose.runtime.DisposableEffect(Unit) {
            com.bmscompanion.app.data.mission.MissionLink.acquire()
            onDispose { com.bmscompanion.app.data.mission.MissionLink.release() }
        }
    }

    Column(Modifier.fillMaxSize()) {
        ReferenceBar(
            current, Repo.selectedTheater.value, onTab = { tab = it.id }, onTheater = { Repo.setTheater(it) },
            onSearch = { nav.go(com.bmscompanion.app.ui.Routes.search()) },
        )
        Box(Modifier.weight(1f)) {
            when (current) {
                ReferenceTab.AIRFIELDS -> AirfieldsPage(nav)
                ReferenceTab.MAP -> AirfieldsMapPage(nav)
                ReferenceTab.THREATS -> ThreatsPage(nav)
                ReferenceTab.ARSENAL -> ArsenalPage(nav)
                ReferenceTab.HANGAR -> HangarPage(nav)
                ReferenceTab.COCKPIT -> CockpitPage(nav)
            }
        }
    }
}

/**
 * The six pages, the theater and search, together at the top of the section, flat over one hairline (the page keys).
 *
 * Wide enough (a tablet sideways, the PC window): one row, the five keys, the theater picker and the search key.
 * Narrower: the five share the width and the theater picker takes the line under them
 * with the search key beside it, so nothing is ever scrolled out of sight.
 */
@Composable
private fun ReferenceBar(
    current: ReferenceTab, theaterId: String, onTab: (ReferenceTab) -> Unit, onTheater: (String) -> Unit, onSearch: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().hudGround()) {
        val oneRow = maxWidth >= 900.dp
        val equal = maxWidth >= 560.dp
        val keys = ReferenceTab.entries.map { t -> PageKey(t.label, null, t == current) { onTab(t) } }
        Column(Modifier.fillMaxWidth()) {
            if (oneRow) {
                PageKeys(keys, Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 6.dp)) {
                    Spacer(Modifier.width(12.dp))
                    TheaterPicker(theaterId, prominent = true, onPick = onTheater)
                    SearchKey(onSearch)
                }
            } else {
                // six legends whole do not share a phone's width: under 560 dp the row scrolls sideways (the lit key brought into view)
                PageKeys(keys, Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 6.dp), equalWidths = equal)
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TheaterPicker(theaterId, Modifier.weight(1f), prominent = true, fill = true, onPick = onTheater)
                    SearchKey(onSearch)
                }
            }
        }
    }
}

/** Search the reference, the handbook and the airfields, as Home's search does: a framed key, the picker's height. */
@Composable
private fun SearchKey(onSearch: () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(3.dp)
    Box(
        Modifier.padding(start = 6.dp).size(if (com.bmscompanion.app.data.Platform.touchFirst) 48.dp else 40.dp).clip(shape)
            .border(1.dp, Hud.OutlineStrong, shape)
            .clickable(onClickLabel = "Search") { onSearch() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Default.Search, "Search the reference, handbook and airfields", tint = Hud.TextDim, modifier = Modifier.size(20.dp))
    }
}
