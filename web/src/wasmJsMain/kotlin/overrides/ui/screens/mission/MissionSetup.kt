package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.theme.hudRound
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.components.Masonry
import com.bmscompanion.app.ui.screens.SetupPage
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.Mono

// Browser version of app/.../ui/screens/mission/MissionSetup.kt: the page always gets its data from the PC program that
// served it, so there is nothing to connect. It shows what that PC sees, and the BMS-side setup.

@Composable
fun MissionSetupPane(onConnected: () -> Unit, page: SetupPage = SetupPage.CONNECTION, lead: @Composable () -> Unit = {}) {
    val state by MissionLink.state.collectAsState()
    val info by MissionLink.info.collectAsState()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        Masonry(minColumn = 440.dp, maxColumns = 2) {
            // Setup's pages (the overhaul): each card on the page it answers, its heading saying whether its settings
            // are this browser's or kept on the PC for every device (the review, #27)
            when (page) {
                SetupPage.CONNECTION -> BrowserCard(state, info)
                SetupPage.BMS -> {
                    lead()
                    Scoped(SettingScope.EVERY_DEVICE) { BmsInstallsCard() }
                    com.bmscompanion.app.ui.screens.SetupAnchored(com.bmscompanion.app.ui.screens.SetupAnchor.THEATERS) { Scoped(SettingScope.EVERY_DEVICE) { TheaterImportCard() } }
                    LiveTrafficCard()
                    Scoped(SettingScope.THIS_DEVICE) { MfdSetupCard() }
                    Scoped(SettingScope.EVERY_DEVICE) { RadioLogCard() }
                }
                SetupPage.VR -> {} // the PC's only
                SetupPage.DISPLAY -> DisplaySettings()
                SetupPage.PREFS -> {
                    Scoped(SettingScope.EVERY_DEVICE) { MissionSourceCard() }
                    Scoped(SettingScope.THIS_DEVICE) { TabsCard() }
                    OptInCard()
                }
                SetupPage.HELP -> {
                    lead()
                    Guides()
                }
            }
        }
    }
}

@Composable
private fun BrowserCard(state: LinkState, info: com.bmscompanion.app.data.mission.BridgeInfo?) {
            SectionCard("Connected through a browser", accent = Hud.Cyan) {
                StatusRow(
                    "PC",
                    when (val s = state) {
                        is LinkState.Online -> "connected to ${s.host}"
                        is LinkState.Offline -> s.reason
                        LinkState.Connecting -> "connecting…"
                        LinkState.Idle -> "idle"
                    },
                    state is LinkState.Online,
                )
                info?.let { i ->
                    StatusRow("Falcon BMS", when { i.bms.running -> "running · ${if (i.bms.flying) "3D" else "UI"}"; i.bms.installed -> "installed, not running"; else -> "not found" }, i.bms.running)
                    StatusRow("Theater", i.bms.theater ?: "—", i.bms.theater != null)
                    StatusRow("Briefing", if (i.briefing.available) "printed ${i.briefing.generated ?: ""}" else "not printed yet", i.briefing.available)
                    StatusRow("DTC", if (i.briefing.dtcModified > 0) "saved" else "not saved yet", i.briefing.dtcModified > 0)
                    StatusRow("Live traffic", if (i.tacview.connected && i.tacview.objects > 0) "on · ${i.tacview.objects} objects" else if (i.tacview.enabled) "standby" else "off", i.tacview.connected && i.tacview.objects > 0)
                }
                Spacer(Modifier.padding(4.dp))
                Para("The whole app runs in this browser; BMS Companion on the PC provides the data. Settings (BMS folders, live traffic) are changed on the PC.")
            }
}

/** The guides (Setup › Help). */
@Composable
private fun Guides() {
            GuideStep(1, "Use it like an app", Hud.Amber) {
                Para("**iPhone/iPad (Safari):** Share → **Add to Home Screen**. It opens full screen with its own icon.")
                Para("**Android (Chrome):** menu ⋮ → **Add to Home screen** or **Install app**.")
                Para("Your layouts, favorites and theater choice are saved in this browser, separately from other devices.")
            }
            GuideStep(2, "Export the briefing from BMS", Hud.Green) {
                Para("In the BMS Launcher open **CONFIG → General → Briefing / Debriefing**: tick **Briefing Output to File**, untick **HTML Briefings**.")
                Para("Plan the mission, open the **Briefing** tab and press **PRINT**. Save the DTC for steerpoints, targets and presets before 3D.")
                Code("set g_nPrintToFile 1\nset g_bBriefHTML 0")
            }
            GuideStep(3, "Live traffic (other aircraft)", Hud.Cyan) {
                Para("Add to **User\\Config\\Falcon BMS User.cfg** on the BMS PC, then switch on **ACMI Recording** in the BMS Launcher (Display & Output) or press **F** in 3D:")
                Code("set g_bTacviewRealTime 1\nset g_bTacviewAcmi 1")
            }
            GuideStep(4, "VR: this page as a kneeboard", Hud.Cyan) {
                Para("In VR, let **OpenKneeboard** (openkneeboard.com) show this page: it places the board on your knee, drags, resizes and rotates it, toggles it with your own key and passes the mouse through.")
                Bullet("In OpenKneeboard: **Settings → Tabs → Add a tab → Web Dashboard**.")
                Bullet("Addresses: **BMS Companion on the PC → Setup → VR boards** lists one address per board, with a copy button. Add one OpenKneeboard tab per board.")
                Para("You can try the layout without a headset: open that address in any browser and make the window small (about 800 x 800). The buttons fade a couple of seconds after the mouse stops — move it to bring them back.")
                Para("**In the headset you flip the board, you do not press it.** OpenKneeboard supports graphics tablets and nothing else — its own FAQ says \"Mice are not supported in-game\" — so bind a button (HOTAS, keyboard, StreamDeck) to OpenKneeboard's **next page** and **previous page** and it walks through BMS Companion's sections: Mission, Arsenal, Threats, Airfields, Cockpit. Nothing to aim at. A graphics tablet, if you have one, points at the board as well.")
                Para("**Print too small?** The board is drawn at a headset-friendly resolution, and **☰ → Print size** decides how large that resolution is used — Normal, Large or Very large. It is remembered per board.")
                Para("OpenKneeboard gives a web tab a landscape page and will not let you reproportion it — the page has to ask. This one asks for an upright board, and **☰ → Board shape** on the board itself offers the others (5:8 like a real kneeboard, 3:4, square, landscape). The board remembers which one it is.")
                Para("**/kneeboard** is what makes the board layout. It lays the page out for a board: the content gets all of it, a small **☰** in the corner opens the sections and the Mission tabs, each page’s own options sit behind **⋯** beside it, and both fade away when the mouse stops. The map fills the board. Left out are the things you would not use in the cockpit: the AWACS/GCI page, the Boards tab (the briefing has the same tables), the setup guides, Home and Media.")
            }
            GuideStep(5, "Troubleshooting", Hud.Red) {
                Bullet("**Page doesn't load**: same Wi-Fi as the PC (guest networks isolate devices), BMS Companion running with **Browser access** on, and its firewall button pressed.")
                Bullet("**Blank page or an update message**: the browser version needs Safari 18.2 (iOS 18.2) or newer, or a current Chrome, Edge or Firefox.")
                Bullet("**No live data**: check the status above; the PC decides where the data comes from.")
            }
}

@Composable
private fun StatusRow(label: String, value: String, ok: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // green when it is so, grey otherwise: nothing here is a fault of its own (the review, 2.3)
        com.bmscompanion.app.ui.components.Lamp(if (ok) Hud.Green else Hud.TextFaint, on = ok)
        Spacer(Modifier.width(8.dp))
        Text(label, Modifier.width(96.dp), fontSize = 13.sp, color = Hud.Label, fontWeight = com.bmscompanion.app.ui.components.labelWeight())
        Text(value, fontSize = 13.sp, color = Hud.Text, fontWeight = com.bmscompanion.app.ui.components.valueWeight(), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun GuideStep(n: Int, title: String, accent: Color, content: @Composable () -> Unit) {
    SectionCard("$n · $title", accent = accent) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun Para(text: String) {
    Text(markup(text), style = MaterialTheme.typography.bodyMedium, color = Hud.TextDim, lineHeight = 20.sp)
}

@Composable
private fun Bullet(text: String) {
    Row { Text("•  ", color = Hud.TextDim); Para(text) }
}

@Composable
private fun Code(text: String) {
    Text(
        text, Modifier.fillMaxWidth().clip(hudRound(8)).background(Hud.inset(Color(0xFF05090C))).border(1.dp, Hud.Outline.copy(alpha = 0.6f), hudRound(8)).padding(10.dp),
        fontFamily = Mono, fontSize = 13.sp, color = Hud.Green,
    )
}

private fun markup(text: String) = buildAnnotatedString {
    text.split("**").forEachIndexed { i, p -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Hud.Text)) { append(p) } else append(p) }
}
