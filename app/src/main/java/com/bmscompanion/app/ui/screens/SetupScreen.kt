package com.bmscompanion.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.bmscompanion.app.AppVersion
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import com.bmscompanion.app.ui.Routes
import com.bmscompanion.app.ui.components.BmsTopBar
import com.bmscompanion.app.ui.go
import com.bmscompanion.app.ui.screens.mission.MissionSetupPane
import com.bmscompanion.app.ui.theme.Hud
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.bmscompanion.app.data.Repo

/**
 * Setup: where Falcon BMS runs, how this device reaches it, and the guides for getting both ready.
 *
 * It was the last tab of the Mission section, which was the wrong place twice over. It is not part of a mission —
 * it is what you do once, before any mission — and being a tab of Mission meant a pilot whose device could not
 * reach the PC had to open the very section that was empty because of it to find out why. As a section of its own
 * it sits in the rail beside the others, visible from anywhere, including from a page that has nothing to show.
 *
 * The page itself is whatever the platform's `MissionSetupPane` is: the PC's has the BMS folder, the checklist and
 * the server settings on it, a tablet's has finding the PC and the guides.
 */
@Composable
fun SetupScreen(nav: NavHostController) {
    // the version shown here and in the About page is AppVersion's; a device linked to a PC of another version says so
    val info by com.bmscompanion.app.data.mission.MissionLink.info.collectAsState()
    val pc = info?.version?.takeIf { it.isNotBlank() && it != "dev" && it != AppVersion.NAME }
    Column(Modifier.fillMaxSize().background(Hud.Bg)) {
        BmsTopBar(
            "Setup", "BMS Companion ${AppVersion.NAME}" + (pc?.let { " · the PC runs $it" } ?: " · this device and the PC that reads Falcon BMS"),
            actions = {
                // BMS config left the rail (the overhaul): opened from here while it is switched on (Setup's opt-ins).
                // Phase 6 moves this into Setup › Falcon BMS as its own entry.
                if (com.bmscompanion.app.ui.screens.mission.MissionTabPrefs.showConfig) {
                    androidx.compose.material3.TextButton(onClick = { nav.go(Routes.CONFIG) }) {
                        androidx.compose.material3.Text("BMS CONFIG ›", color = Hud.TextDim, style = com.bmscompanion.app.ui.theme.LocalExtra.current.legend)
                    }
                }
            },
        )
        // Connecting is the thing this page exists for, so when it succeeds the pilot goes where the data is.
        MissionSetupPane(onConnected = { nav.go(Routes.MISSION) })
    }
}

/** Setup's four pages (the overhaul). Persisted by name as the pref setup_page, each device its own (MissionPrefs). */
enum class SetupPage(val label: String, val icon: ImageVector) {
    CONNECTION("Connection", Icons.Default.Wifi),
    BMS("Falcon BMS", Icons.Default.Flight),
    PREFS("Preferences", Icons.Default.Tune),
    HELP("Help", Icons.Default.QuestionMark),
}

/** The Setup page on show; [open] also remembers it. Home's lamps and next step open Setup on a page through it. */
object SetupNav {
    var page by mutableStateOf(SetupPage.entries.firstOrNull { it.name == Repo.getString("setup_page") } ?: SetupPage.CONNECTION)
        private set

    fun open(p: SetupPage) {
        page = p
        Repo.putString("setup_page", p.name)
    }
}
