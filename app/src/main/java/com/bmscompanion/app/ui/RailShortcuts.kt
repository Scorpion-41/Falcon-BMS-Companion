package com.bmscompanion.app.ui

import com.bmscompanion.app.ui.theme.hudPlate
import com.bmscompanion.app.ui.theme.hudRound
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import com.bmscompanion.app.ui.components.ruledRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.prefState
import com.bmscompanion.app.ui.screens.mission.MissionTab
import com.bmscompanion.app.ui.screens.mission.MissionTabRequest
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.ink

/**
 * Shortcuts under the rail's sections (a forum suggestion: the home field's ground chart and the wind triangle a press
 * away in flight). The pilot picks which on Setup → Mission pages; none until then, so the rail of a pilot who never
 * asks stays as it was. Each device its own (MissionPrefs leaves `rail_shortcuts` out): a tablet's rail is not a PC's.
 * Shown on the rail only (a tablet held sideways, a PC, a browser); a phone's bottom bar has no room for them.
 */
object RailShortcuts {
    class Shortcut(val id: String, val label: String, val icon: ImageVector, val about: String, val go: (navigateTo: (String) -> Unit) -> Unit)

    private fun mission(tab: MissionTab): (navigateTo: (String) -> Unit) -> Unit = { nav -> MissionTabRequest.open(tab); nav(Routes.MISSION) }

    val ALL = listOf(
        Shortcut("taxi", "Field", Icons.Default.AltRoute, "The Taxi page: the ground chart of the field the jet is on, else the departure field", mission(MissionTab.TAXI)),
        Shortcut("map", "Map", Icons.Default.Map, "The Mission map", mission(MissionTab.MAP)),
        Shortcut("dash", "Dash", Icons.Default.Dashboard, "The Dashboard", mission(MissionTab.DASH)),
        Shortcut("brief", "Brief", Icons.Default.Description, "The Briefing page", mission(MissionTab.BRIEF)),
        Shortcut("comms", "Comms", Icons.Default.Headset, "The Comms page: presets, ladder, TACANs", mission(MissionTab.COMMS)),
        Shortcut("radio", "Radio", Icons.Default.Radio, "The radio calls BMS subtitled", mission(MissionTab.RADIO)),
        Shortcut("wx", "Wx", Icons.Default.Cloud, "The Weather page", mission(MissionTab.WEATHER)),
        Shortcut("boards", "Boards", Icons.Default.Print, "The Kneeboards page", mission(MissionTab.BOARDS)),
        Shortcut("wind", "Wind", Icons.Default.Explore, "The wind triangle and the other flight tools", { nav -> nav(Routes.TOOLS) }),
        // the overhaul (pilot review #15): a lookup from Fly in one press
        Shortcut("pages", "Pages", Icons.Default.ContentPaste, "The cockpit kneeboard pages as BMS will show them", mission(MissionTab.COCKPIT)),
        Shortcut("checklists", "Checks", Icons.Default.Checklist, "The checklists", { nav -> nav(Routes.CHECKLISTS) }),
        Shortcut("threats", "Threats", Icons.Default.TrackChanges, "The threat reference", { nav -> nav(Routes.THREATS) }),
        Shortcut("search", "Search", Icons.Default.Search, "Search the reference, the handbook and the airfields", { nav -> nav(Routes.search()) }),
        // offered only while the AWACS page is switched on (Setup → Opt-in features)
        Shortcut("awacs", "AWACS", Icons.Default.SettingsInputAntenna, "The AWACS page", mission(MissionTab.AWACS)),
    )

    private const val KEY = "rail_shortcuts"

    var chosen: List<String> by prefState(KEY) { Repo.getString(KEY)?.split(',')?.map { it.trim() }?.filter { s -> ALL.any { it.id == s } }.orEmpty() }
        private set

    fun toggle(id: String) {
        // kept in the list's own order, whatever order they were ticked in
        val on = chosen.toMutableSet().apply { if (!add(id)) remove(id) }
        chosen = ALL.map { it.id }.filter { it in on }
        Repo.putString(KEY, chosen.joinToString(","))
    }

    /** The shortcuts this device can have now: AWACS only while its page is on. */
    val offered: List<Shortcut> get() = ALL.filter { it.id != "awacs" || com.bmscompanion.app.ui.screens.mission.MissionTabPrefs.showAwacs }

    val shown: List<Shortcut> get() = chosen.mapNotNull { id -> offered.firstOrNull { it.id == id } }
}

/** The chosen shortcuts, small, under the rail's sections. */
@Composable
internal fun RailShortcutItems(navigateTo: (String) -> Unit) {
    val list = RailShortcuts.shown
    if (list.isEmpty()) return
    Spacer(Modifier.height(10.dp))
    Box(Modifier.width(40.dp).height(1.dp).background(Hud.Outline.copy(alpha = 0.6f)))
    Spacer(Modifier.height(6.dp))
    list.forEach { s ->
        Column(
            Modifier.padding(vertical = 2.dp).widthIn(min = 56.dp).clip(hudRound(8)).clickable { s.go(navigateTo) }.padding(vertical = 5.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(s.icon, s.about, tint = Hud.Cyan, modifier = Modifier.size(20.dp))
            Text(s.label, color = Hud.TextDim, fontSize = 10.5.sp, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

/** Setup's choice of shortcuts: one tick each, with what it opens. */
@Composable
fun RailShortcutsChooser() {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Shortcuts on the rail", color = Hud.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(
            "Small buttons under the sections on the left rail (a tablet held sideways, a PC, a browser), each one press to a " +
                "page you use in flight.",
            color = Hud.TextDim, fontSize = 12.sp,
        )
        Spacer(Modifier.height(6.dp))
        // flat ruled rows (the overhaul): a lamp square lit while chosen, the rail's icon, the name, what it opens
        RailShortcuts.offered.forEach { s ->
            val on = s.id in RailShortcuts.chosen
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = if (com.bmscompanion.app.data.Platform.touchFirst) 48.dp else 36.dp)
                    .ruledRow()
                    .clickable(role = androidx.compose.ui.semantics.Role.Checkbox) { RailShortcuts.toggle(s.id) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val ink = if (Hud.screenLight) (if (on) Hud.Green else Hud.TextDim) else if (on) Hud.Text else Hud.TextFaint
                Box(Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(if (on) ink else androidx.compose.ui.graphics.Color.Transparent).border(1.dp, ink, RoundedCornerShape(2.dp)))
                Spacer(Modifier.width(10.dp))
                Icon(s.icon, null, tint = if (on) Hud.Text else Hud.TextFaint, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.label, color = if (on) Hud.Text else Hud.TextDim, fontSize = 13.sp, modifier = Modifier.width(56.dp), maxLines = 1)
                Text(s.about, color = Hud.TextDim, fontSize = 12.sp)
            }
        }
    }
}

/**
 * "Making kneeboards…" over every page while the cockpit's kneeboard pages are being written: the briefing pages on the
 * PC (after a PRINT, or MAKE THE PAGES NOW from any device) or an Upd Kneeboard print from this device. A forum suggestion:
 * a pilot in another section did not know a PRINT was still making the pages BMS reads on entering the cockpit.
 */
@Composable
fun KneeboardBusyPill(modifier: Modifier = Modifier) {
    val info by com.bmscompanion.app.data.mission.MissionLink.info.collectAsState()
    val made by com.bmscompanion.app.data.mission.MissionLink.pagesRun.collectAsState()
    val pagesRunning = made.running || info?.pages?.running == true
    val upd = com.bmscompanion.app.ui.screens.wdp.KneeboardPrintSession.busy && com.bmscompanion.app.ui.screens.wdp.KneeboardPrintSession.printing != null
    if (!pagesRunning && !upd) return
    Row(
        modifier.clip(hudRound(12)).hudPlate().border(1.dp, Hud.Amber.ink(0.7f), hudRound(12))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.CircularProgressIndicator(Modifier.size(12.dp), color = Hud.Amber, strokeWidth = 2.dp)
        Spacer(Modifier.width(8.dp))
        Text(if (pagesRunning) "Making kneeboards…" else "Upd Kneeboard: printing…", color = Hud.Amber, fontSize = 12.sp, maxLines = 1)
    }
}
