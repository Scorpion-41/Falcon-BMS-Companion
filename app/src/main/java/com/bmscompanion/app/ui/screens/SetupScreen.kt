package com.bmscompanion.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.bmscompanion.app.AppVersion
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.Routes
import com.bmscompanion.app.ui.components.BmsTopBar
import com.bmscompanion.app.ui.components.KeyOutlinedButton
import com.bmscompanion.app.ui.components.PageKey
import com.bmscompanion.app.ui.components.PageKeys
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.components.isMedium
import com.bmscompanion.app.ui.go
import com.bmscompanion.app.ui.screens.mission.MissionSetupPane
import com.bmscompanion.app.ui.screens.mission.MissionTabPrefs
import com.bmscompanion.app.ui.theme.Hud

/**
 * Setup: where Falcon BMS runs, how this device reaches it, and the guides for getting both ready.
 *
 * It was the last tab of the Mission section, which was the wrong place twice over. It is not part of a mission —
 * it is what you do once, before any mission — and being a tab of Mission meant a pilot whose device could not
 * reach the PC had to open the very section that was empty because of it to find out why. As a section of its own
 * it sits in the rail beside the others, visible from anywhere, including from a page that has nothing to show.
 *
 * Four pages since the overhaul ([SetupPage]): Connection, Falcon BMS, Preferences, Help. The cards on each are
 * whatever the platform's `MissionSetupPane` puts there: the PC's has the BMS folder, the checklist and the server
 * settings, a tablet's has finding the PC and the guides. It opens on Connection while this device is not linked,
 * else on the page used last (or the one asked for, [SetupNav.open]).
 */
@Composable
fun SetupScreen(nav: NavHostController) {
    // the version shown here and in the About page is AppVersion's; a device linked to a PC of another version says so
    val info by MissionLink.info.collectAsState()
    val link by MissionLink.state.collectAsState()
    val pc = info?.version?.takeIf { it.isNotBlank() && it != "dev" && it != AppVersion.NAME }
    remember { SetupNav.entered(linked = link is LinkState.Online) }
    val page = SetupNav.page
    Column(Modifier.fillMaxSize().background(Hud.Bg)) {
        BmsTopBar(
            "Setup", "BMS Companion ${AppVersion.NAME}" + (pc?.let { " · the PC runs $it" } ?: " · this device and the PC that reads Falcon BMS"),
        )
        val phone = !isMedium()
        PageKeys(
            SetupPage.entries.map { p -> PageKey(p.label, if (phone) null else p.icon, p == page) { SetupNav.select(p) } },
            Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            equalWidths = phone,
        )
        // Connecting is the thing this page exists for, so when it succeeds the pilot goes where the data is.
        MissionSetupPane(
            onConnected = { nav.go(Routes.MISSION) },
            page = page,
            lead = {
                when (page) {
                    SetupPage.BMS -> if (MissionTabPrefs.showConfig) ConfigEntryCard(nav)
                    SetupPage.HELP -> AboutEntryCard(nav)
                    else -> {}
                }
            },
        )
    }
}

/** BMS config (Falcon BMS's own .cfg files) left the rail in the overhaul: Setup › Falcon BMS opens it while it is switched on. */
@Composable
private fun ConfigEntryCard(nav: NavHostController) {
    SectionCard("BMS config") {
        Text("Falcon BMS's own .cfg files, edited with a backup first.", style = MaterialTheme.typography.bodyMedium, color = Hud.TextDim)
        Spacer(Modifier.height(10.dp))
        KeyOutlinedButton(onClick = { nav.go(Routes.CONFIG) }) { Text("OPEN BMS CONFIG ›") }
    }
}

/** About (version, updates, credits): reached from Home and from here. */
@Composable
private fun AboutEntryCard(nav: NavHostController) {
    SectionCard("About and updates") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("BMS Companion ${AppVersion.NAME} · by ${AppVersion.AUTHOR}", style = MaterialTheme.typography.bodyMedium, color = Hud.TextDim)
            Spacer(Modifier.width(8.dp))
            com.bmscompanion.app.ui.components.UpdateDot()
        }
        Spacer(Modifier.height(10.dp))
        KeyOutlinedButton(onClick = { nav.go(Routes.ABOUT) }) { Text("ABOUT AND UPDATES ›") }
    }
}

/** Setup's four pages (the overhaul). Persisted by name as the pref setup_page, each device its own (MissionPrefs). */
enum class SetupPage(val label: String, val icon: ImageVector) {
    CONNECTION("Connection", Icons.Default.Wifi),
    BMS("Falcon BMS", Icons.Default.Memory),
    PREFS("Preferences", Icons.Default.Tune),
    HELP("Help", Icons.Default.QuestionMark),
}

/** The Setup page on show; [open] also remembers it. Home's lamps and next step open Setup on a page through it. */
object SetupNav {
    var page by mutableStateOf(SetupPage.entries.firstOrNull { it.name == Repo.getString("setup_page") } ?: SetupPage.CONNECTION)
        private set

    /** A page asked for by a press elsewhere, not yet shown: it wins over the not-linked rule when Setup opens. */
    private var asked = false

    fun open(p: SetupPage) {
        select(p)
        asked = true
    }

    /** A page key pressed on Setup itself. */
    fun select(p: SetupPage) {
        page = p
        Repo.putString("setup_page", p.name)
    }

    /** Setup is drawn: on Connection while not linked, unless a press asked for another page. */
    fun entered(linked: Boolean) {
        if (!asked && !linked) page = SetupPage.CONNECTION
        asked = false
    }
}

/** Opens Setup on [p] (a press that knows which page answers it: the link lamp → Connection, the MFD glass → Falcon BMS). */
fun NavHostController.goSetup(p: SetupPage) {
    SetupNav.open(p)
    go(Routes.SETUP)
}
