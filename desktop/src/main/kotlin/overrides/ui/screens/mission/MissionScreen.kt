package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.screens.goSetup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import com.bmscompanion.app.data.mission.LinkMode
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.go
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.desktop.WindowControls

// PC version of app/.../ui/screens/mission/MissionScreen.kt (tabs and content are shared in MissionTabs.kt). Differences:
// - polls while the Mission screen is shown, even when the window is behind BMS (Android: only while resumed);
// - the bar's link lamp says whether the link is "THIS PC" or "LAN";
// - the bar ends with "keep window on top" (full screen and the server page are on the rail only, the overhaul).

@Composable
fun MissionScreen(nav: NavHostController) {
    // On a PC the window often sits behind (or next to) BMS without focus: keep polling while this screen exists.
    DisposableEffect(Unit) {
        MissionLink.acquire()
        onDispose { MissionLink.release() }
    }
    val state by MissionLink.state.collectAsState()
    val info by MissionLink.info.collectAsState()
    val mode by MissionLink.mode.collectAsState()

    var tab by rememberMissionTab()
    val env = rememberMissionEnv(nav)
    val onTab: (MissionTab) -> Unit = { tab = it; saveMissionTab(it) }

    // The Dashboard can take the whole pane (DashFocus); every other tab always keeps its chrome.
    val focused = ((DashFocus.on || MfdFull.on) && tab == MissionTab.DASH) ||
        (com.bmscompanion.app.ui.screens.wdp.WdpFocus.on && tab == MissionTab.PLANNER && info.wdpMode)
    Column(Modifier.fillMaxSize().background(Hud.Bg)) {
        // one bar above every page (MissionBar.kt). Full screen and the server page are on the rail (Main.kt);
        // TODO(overhaul, rail stream): the pin belongs on the rail too (railTop), then this key goes.
        if (!focused) MissionBar(
            tab, onTab,
            badge = mode?.let { if (it == LinkMode.LOCAL) "THIS PC" else "LAN" },
            idleText = "Choose where Falcon BMS runs in Setup to see live mission data",
            onSetup = { nav.goSetup(com.bmscompanion.app.ui.screens.SetupPage.CONNECTION) },
        ) {
            val onTop = WindowControls.alwaysOnTop
            IconButton(onClick = { WindowControls.toggleOnTop() }) {
                Icon(if (onTop) Icons.Filled.PushPin else Icons.Outlined.PushPin, "Keep window on top", tint = if (onTop) Hud.Text else Hud.TextDim)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { MissionTabContent(tab, env, onTab) }
    }
}
