package com.bmscompanion.app.ui.screens

import com.bmscompanion.app.ui.theme.hudGround
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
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
import androidx.compose.material.icons.filled.Contrast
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
import com.bmscompanion.app.ui.screens.mission.vrBoardsPane
import com.bmscompanion.app.ui.theme.Hud

/**
 * Setup: where Falcon BMS runs, how this device reaches it, and the guides for getting both ready.
 *
 * It was the last tab of the Mission section, which was the wrong place twice over. It is not part of a mission —
 * it is what you do once, before any mission — and being a tab of Mission meant a pilot whose device could not
 * reach the PC had to open the very section that was empty because of it to find out why. As a section of its own
 * it sits in the rail beside the others, visible from anywhere, including from a page that has nothing to show.
 *
 * Its pages ([SetupPage]): Connection, Falcon BMS, Display, Preferences, Help, and on the PC a sixth, VR
 * boards (the OpenKneeboard addresses: set up once, so they left Plan › Kneeboards). The cards on each are
 * whatever the platform's `MissionSetupPane` puts there: the PC's has the BMS folder, the checklist and the server
 * settings, a tablet's has finding the PC and the guides. It opens on Connection while this device is not linked,
 * else on the page used last (or the one asked for, [SetupNav.open]).
 */
@Composable
fun SetupScreen(nav: NavHostController) {
    // the link is polled while Setup shows: its lamps and the PC's settings are read from it (opened first, nothing else asks)
    DisposableEffect(Unit) {
        MissionLink.acquire()
        onDispose { MissionLink.release() }
    }
    // the version shown here and in the About page is AppVersion's; a device linked to a PC of another version says so
    val info by MissionLink.info.collectAsState()
    val link by MissionLink.state.collectAsState()
    val pc = info?.version?.takeIf { it.isNotBlank() && it != "dev" && it != AppVersion.NAME }
    remember { SetupNav.entered(linked = link is LinkState.Online) }
    val vr = vrBoardsPane
    // a page this platform does not have (VR boards away from the PC) falls back on Connection
    val page = SetupNav.page.let { if (it == SetupPage.VR && vr == null) SetupPage.CONNECTION else it }
    // Android's Back: a Setup page other than the first goes to the first, and from there leaves Setup (no-op elsewhere)
    androidx.activity.compose.BackHandler(enabled = page != SetupPage.CONNECTION) { SetupNav.select(SetupPage.CONNECTION) }
    Column(Modifier.fillMaxSize().hudGround()) {
        // no subtitle (the review, 2.5): the version is About's; only a PC of another version is worth a line
        BmsTopBar("Setup", pc?.let { "The PC runs BMS Companion $it" })
        val phone = !isMedium()
        PageKeys(
            SetupPage.entries.filter { it != SetupPage.VR || vr != null }
                .map { p -> PageKey(if (phone) p.short else p.label, if (phone) null else p.icon, p == page) { SetupNav.select(p) } },
            Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            equalWidths = phone,
        )
        if (page == SetupPage.VR && vr != null) {
            // the PC's VR boards pane (MissionVrBoards.kt), which does not scroll itself
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) { vr() }
            return@Column
        }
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
        KeyOutlinedButton(onClick = { nav.go(Routes.ABOUT) }) { Text("ABOUT AND UPDATES") }
    }
}

/**
 * Setup's pages (the overhaul). Persisted by name as the pref setup_page, each device its own (MissionPrefs). [VR] is
 * shown only where the platform sets [vrBoardsPane] (the PC); every platform's `MissionSetupPane` draws nothing for it.
 */
enum class SetupPage(val label: String, val icon: ImageVector, val short: String) {
    CONNECTION("Connection", Icons.Default.Wifi, "Link"),
    BMS("Falcon BMS", Icons.Default.Memory, "BMS"),
    VR("VR boards", Icons.Default.ViewInAr, "VR"),
    /** the look and the text size (1.5.1): a page of their own, or they are missed among the preferences */
    DISPLAY("Display", Icons.Default.Contrast, "Display"),
    PREFS("Preferences", Icons.Default.Tune, "Prefs"),
    HELP("Help", Icons.Default.QuestionMark, "Help"),
}

/** Places on a Setup page a press elsewhere can scroll to ([SetupNav.open], [SetupAnchored]). */
object SetupAnchor {
    /** Live traffic (BMS's ACMI stream): the PC checklist's step, or [com.bmscompanion.app.ui.screens.mission.LiveTrafficCard] */
    const val LIVE_TRAFFIC = "live-traffic"
    /** the ACMI recordings' folder (the PC's BMS settings) */
    const val ACMI = "acmi"
    /** the Theaters section (import a theater), Falcon BMS page: the theater pickers' "Import a theater" line */
    const val THEATERS = "theaters"
}

/**
 * Marks a place on a Setup page [SetupNav.open] can be asked to show: when it is the anchor asked for it is scrolled
 * into view and a brass bar stands at its left edge for a moment, so the eye finds the line it was sent to.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SetupAnchored(name: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val wanted = SetupNav.anchor == name
    val req = remember { BringIntoViewRequester() }
    var marked by remember { mutableStateOf(false) }
    LaunchedEffect(wanted) {
        if (!wanted) return@LaunchedEffect
        delay(200) // the page lays out first
        req.bringIntoView()
        SetupNav.anchorShown()
        marked = true
        delay(2600)
        marked = false
    }
    Box(modifier.bringIntoViewRequester(req)) {
        content()
        if (marked) Box(Modifier.matchParentSize()) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(Hud.Amber))
        }
    }
}

/** The Setup page on show; [open] also remembers it. Home's lamps and sortie list open Setup on a page through it. */
object SetupNav {
    var page by mutableStateOf(SetupPage.entries.firstOrNull { it.name == Repo.getString("setup_page") } ?: SetupPage.CONNECTION)
        private set

    /** A page asked for by a press elsewhere, not yet shown: it wins over the not-linked rule when Setup opens. */
    private var asked = false

    /** A place on the page to scroll to once it shows ([SetupAnchor], [SetupAnchored]); cleared once shown. */
    var anchor by mutableStateOf<String?>(null)
        private set

    fun open(p: SetupPage, anchor: String? = null) {
        select(p)
        asked = true
        this.anchor = anchor
    }

    fun anchorShown() { anchor = null }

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
fun NavHostController.goSetup(p: SetupPage, anchor: String? = null) {
    SetupNav.open(p, anchor)
    go(Routes.SETUP)
}
