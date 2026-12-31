package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.theme.hudRound
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.data.mission.Noteboards
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.screens.wdp.PlannerWindow
import com.bmscompanion.app.ui.screens.wdp.PlannerWindows
import com.bmscompanion.app.ui.screens.wdp.plannerProbe
import com.bmscompanion.app.ui.theme.Hud

/**
 * The Kneeboards page's way to the cockpit pages of the app's own (1.4.1), **KNEEBOARD PRINTER** (the overhaul's name):
 * **OPEN THE PRINTER** — the Planner's Upd Kneeboard window (its title and the Planner toolbar keep that name), in
 * either mode, as soon as this device is linked — and
 * **NOTEBOARD**, the Noteboard editor on its own, for a pilot who reads the notes on the VR Notes board and prints
 * nothing. Both open over this page ([MissionBoardsPane] hosts the windows).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdKneeboardCard() {
    val info by MissionLink.info.collectAsState()
    val link by MissionLink.state.collectAsState()
    val linked = link is LinkState.Online
    val wdp = info.wdpMode
    val page = info?.pages?.page ?: 1
    val why = if (linked) null else "Link this device to BMS Companion on the BMS PC first."
    SectionCard("Kneeboard printer", accent = Hud.Cyan) {
        Text(
            if (wdp) "Puts the Planner's DataCard, your Noteboard and the pages you choose on BMS's cockpit kneeboard (the Planner's Upd Kneeboard)."
            else "Adds the pages you choose beside the briefing's: your Noteboard (notes and laser codes), target pictures, " +
                "the route map, ground charts and more. Page $page is kept for the briefing pages.",
            style = MaterialTheme.typography.bodySmall, color = Hud.TextDim,
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BigButton("OPEN THE PRINTER", enabled = why == null, primary = true, probe = "Kneeboards/UpdKneeboard") {
                // the window lays the Mission set for the mode in force, and shows each page as it will be printed
                PlannerWindows.show(PlannerWindow.PRINT)
            }
            BigButton("NOTEBOARD", enabled = linked, primary = false, probe = "Kneeboards/EditNotes") {
                PlannerWindows.show(PlannerWindow.NOTES, "0")
            }
        }
        if (why != null) Text(why, color = Hud.Caution, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp).plannerProbe("Kneeboards/UpdWhy"))
        Noteboards.state?.mission?.let {
            Text("Notes kept for $it, on the BMS PC: the VR Notes board shows them too.", color = Hud.TextFaint, fontSize = 11.5.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** A key of the card ([com.bmscompanion.app.ui.components.KeyButton] when [primary], else the outlined key), probed by [probe]. */
@Composable
private fun BigButton(label: String, enabled: Boolean, primary: Boolean, probe: String, onClick: () -> Unit) {
    val m = Modifier.widthIn(min = 150.dp).heightIn(min = 44.dp).plannerProbe(probe)
    if (primary) com.bmscompanion.app.ui.components.KeyButton(onClick = onClick, enabled = enabled, modifier = m) { Text(label, maxLines = 1) }
    else com.bmscompanion.app.ui.components.KeyOutlinedButton(onClick = onClick, enabled = enabled, modifier = m) { Text(label, maxLines = 1) }
}
