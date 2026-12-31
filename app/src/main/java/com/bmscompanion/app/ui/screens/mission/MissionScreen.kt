package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.theme.hudGround
import com.bmscompanion.app.ui.screens.goSetup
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavHostController
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.go
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra

// The tabs and their content are in MissionTabs.kt (shared with the PC version, which has its own MissionScreen).

@Composable
fun MissionScreen(nav: NavHostController) {
    // Poll the bridge only while this screen is resumed.
    LifecycleResumeEffect(Unit) {
        MissionLink.acquire()
        onPauseOrDispose { MissionLink.release() }
    }
    val state by MissionLink.state.collectAsState()
    val info by MissionLink.info.collectAsState()
    // (the live readings, four a second, are read by the header alone: read here they recomposed the whole section)

    var tab by rememberMissionTab()
    // the screen stays on while the Mission section is shown (it is read in flight, hands on the stick). The sun
    // button that switched this off was taken out in 1.3.8: pilots took it for a day/night switch that did nothing.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val env = rememberMissionEnv(nav)
    val onTab: (MissionTab) -> Unit = { tab = it; saveMissionTab(it) }

    // The Dashboard can take the whole pane (DashFocus); every other tab always keeps its chrome.
    val focused = ((DashFocus.on || MfdFull.on) && tab == MissionTab.DASH) ||
        (com.bmscompanion.app.ui.screens.wdp.WdpFocus.on && tab == MissionTab.PLANNER && info.wdpMode)
    // Back leaves the MFDs' full page before it leaves the section (this file is Android's alone)
    androidx.activity.compose.BackHandler(enabled = MfdFull.on) { MfdFull.on = false }
    // Back walks the groups visited (Fly after Brief goes back to Brief), then leaves the section for Home
    val group = MissionGroup.of(tab)
    androidx.compose.runtime.LaunchedEffect(group) { MissionNav.noteGroup(group) }
    DisposableEffect(Unit) { onDispose { MissionNav.clearTrail() } }
    androidx.activity.compose.BackHandler(enabled = !MfdFull.on && MissionNav.canGoBack) { MissionNav.back(info.wdpMode) }
    Column(Modifier.fillMaxSize().hudGround()) {
        // one bar above every page (MissionBar.kt): group, pages, lamps, source, clock, search
        if (!focused) MissionBar(
            tab, onTab, badge = null,
            idleText = "Connect to BMS Companion on the PC to see live mission data",
            onSetup = { nav.goSetup(com.bmscompanion.app.ui.screens.SetupPage.CONNECTION) },
        )
        Box(Modifier.weight(1f).fillMaxWidth()) { MissionTabContent(tab, env, onTab) }
    }
}
