package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.components.ruledRow
import com.bmscompanion.app.ui.theme.hudRound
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.IndeterminateCheckBox
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.mission.FoundBridge
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.components.Masonry
import com.bmscompanion.app.ui.screens.SetupPage
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra
import com.bmscompanion.app.ui.theme.Mono
import kotlinx.coroutines.launch

@Composable
fun MissionSetupPane(onConnected: () -> Unit, page: SetupPage = SetupPage.CONNECTION, lead: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        Masonry(minColumn = 440.dp, maxColumns = 2) {
            // Setup's pages (the overhaul): each card on the page it answers, its heading saying whether its settings
            // are this device's or kept on the PC for every device (the review, #27)
            when (page) {
                SetupPage.CONNECTION -> {
                    Scoped(SettingScope.THIS_DEVICE) { ConnectionCard(onConnected) }
                    StatusCard()
                }
                SetupPage.BMS -> {
                    lead()
                    Scoped(SettingScope.EVERY_DEVICE) { BmsInstallsCard() }
                    com.bmscompanion.app.ui.screens.SetupAnchored(com.bmscompanion.app.ui.screens.SetupAnchor.THEATERS) { Scoped(SettingScope.EVERY_DEVICE) { TheaterImportCard() } }
                    LiveTrafficCard()
                    Scoped(SettingScope.THIS_DEVICE) { MfdSetupCard() }
                    Scoped(SettingScope.EVERY_DEVICE) { RadioLogCard() }
                }
                SetupPage.VR -> {} // the PC's only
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

/** The guides (Setup › Help). */
@Composable
private fun Guides() {
            GuideStep(1, "Run BMS Companion on the BMS PC", Hud.Amber) {
                Para("Install **BMS Companion for Windows** (BMS-Companion-PC.msi or the portable zip) from the project's GitHub Releases page on the PC that runs Falcon BMS.")
                Para("It opens on its **server page** (or the full app, if you use it there too). Either way it reads Falcon BMS and serves this device.")
                Para("When Windows asks, allow it on **private networks**, or press **Allow through Windows Firewall** on the PC. It needs TCP **47474** and UDP **47475**, local network only.")
            }
            GuideStep(2, "Connect this device", Hud.Amber) {
                Para("Put the tablet or phone on the same Wi-Fi/LAN as the PC, then tap **Find BMS PC** above.")
                Para("If nothing is found (some routers block broadcasts), type the address shown on the PC's server page, e.g. **192.168.1.20** port **47474**.")
            }
            GuideStep(3, "Export the briefing from BMS", Hud.Green) {
                Para("In the BMS Launcher open **CONFIG → General → Briefing / Debriefing**:")
                Check(true, "Briefing Output to File (enables the PRINT button)")
                Check(false, "HTML Briefings (must be off: BMS Companion and EZBoards read the text file)")
                Check(null, "Append New Briefings is optional; the app always uses the newest one")
                Para("Plan the mission, open the **Briefing** tab and press **PRINT** (top right). BMS writes User\\Briefings\\briefing.txt and the app updates within a second.")
                Code("set g_nPrintToFile 1\nset g_bBriefHTML 0")
            }
            GuideStep(4, "Save the DTC", Hud.Green) {
                Para("In the **DTC** screen set target steerpoints, PPTs and the comm plan, then press **SAVE**. That writes User\\Config\\<callsign>.ini, which gives the app steerpoint coordinates, targets, threat rings and radio presets before you enter 3D.")
            }
            GuideStep(5, "Live flight data", Hud.Cyan) {
                Para("Nothing to configure. BMS always publishes shared memory, and position, fuel, RWR, DED, bullseye and steerpoints stream as soon as you are in the 3D world.")
            }
            GuideStep(6, "Live traffic (other aircraft)", Hud.Cyan) {
                Para("Other aircraft come from BMS's built-in **Tacview real-time telemetry** server (Tacview itself is not needed). Add to **User\\Config\\Falcon BMS User.cfg**:")
                Code("set g_bTacviewRealTime 1\nset g_bTacviewAcmi 1")
                Para("The stream only runs while **ACMI recording** is on: start it in the cockpit (default key **F**) or enable recording in the Launcher.")
                Para("Multiplayer: the host must allow it (**g_bMPTacviewRtAllowedByServer 1**). If you set **g_sTacviewPassword**, enter the same password in the Falcon BMS settings on the PC.")
            }
            GuideStep(7, "EZBoards kneeboards", Hud.Magenta) {
                Para("EZBoards is a separate tool by Logic, available from the Falcon BMS forum, and needs the **.NET 8 runtime**. BMS Companion finds it in **Tools\\EZBoards**; if you keep it elsewhere, pick the folder in its settings on the PC.")
                Para("After PRINT, tap **Generate kneeboards** on Plan › Kneeboards (or its Dashboard card). The console runs hidden on the PC and you get a success or error message here. You can also turn on **Generate kneeboards automatically** on the PC.")
                Para("To see the kneeboards in the cockpit, enable the 3D pilot model (Setup → Graphics → Pilot Model).")
            }
            GuideStep(8, "VR: the app on your knee", Hud.Cyan) {
                Para("Flying in VR? BMS Companion can be your kneeboard there too — not from this tablet, but through **OpenKneeboard** (openkneeboard.com) on the BMS PC, which places the board on your knee, drags, resizes and rotates it and toggles it with your own key.")
                Bullet("Turn **Browser access** on in BMS Companion on the PC.")
                Bullet("In OpenKneeboard: **Settings → Tabs → Add a tab → Web Dashboard**.")
                Bullet("Addresses: **BMS Companion on the PC → Setup → VR boards** lists one address per board, with a copy button. Add one OpenKneeboard tab per board.")
                Para("You can try the layout without a headset: open that address in any browser and make the window small (about 800 x 800). The buttons fade a couple of seconds after the mouse stops — move it to bring them back.")
                Para("**In the headset you flip the board, you do not press it.** OpenKneeboard supports graphics tablets and nothing else — its own FAQ says \"Mice are not supported in-game\" — so bind a button (HOTAS, keyboard, StreamDeck) to OpenKneeboard's **next page** and **previous page** and it walks through BMS Companion's sections: Mission, Arsenal, Threats, Airfields, Cockpit. Nothing to aim at. A graphics tablet, if you have one, points at the board as well.")
                Para("**Print too small?** The board is drawn at a headset-friendly resolution, and **☰ → Print size** decides how large that resolution is used — Normal, Large or Very large. It is remembered per board.")
                Para("OpenKneeboard gives a web tab a landscape page and will not let you reproportion it — the page has to ask. This one asks for an upright board, and **☰ → Board shape** on the board itself offers the others (5:8 like a real kneeboard, 3:4, square, landscape). The board remembers which one it is.")
                Para("**/kneeboard** is what makes the board layout. It lays the page out for a board: the content gets all of it, a small **☰** in the corner opens the sections and the Mission tabs, each page’s own options sit behind **⋯** beside it, and both fade away when the mouse stops. The map fills the board. Left out are the things you would not use in the cockpit: the AWACS/GCI page, the Kneeboards page (the briefing has the same tables), the setup guides, Home and Media.")
            }
            GuideStep(9, "Troubleshooting", Hud.Red) {
                Bullet("**No link / timed out**: BMS Companion isn't running on the PC, the firewall blocks it, or the device is on a guest or other network.")
                Bullet("**Briefing empty**: PRINT not pressed, HTML briefings still on, or g_sBriefingsDirectory points somewhere else (it is followed while BMS runs).")
                Bullet("**No live traffic**: check g_bTacviewRealTime and that ACMI recording is running in 3D.")
                Bullet("**EZBoards fails**: open the log on Plan › Kneeboards. Common causes are a missing .NET 8 runtime or no briefing printed.")
                Bullet("**Map shows the wrong theater**: the app follows the theater BMS reports; add-on theaters use their base map.")
            }
}

@Composable
private fun ConnectionCard(onConnected: () -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val state by MissionLink.state.collectAsState()
    var host by remember { mutableStateOf(MissionLink.host ?: "") }
    var port by remember { mutableStateOf(MissionLink.port.toString()) }
    var searching by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<List<FoundBridge>?>(null) }
    var testing by remember { mutableStateOf(false) }
    var testMsg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    fun connect(h: String, p: Int) {
        focus.clearFocus()
        testing = true
        testMsg = null
        scope.launch {
            val r = MissionLink.probe(h, p)
            testing = false
            r.onSuccess { info ->
                MissionLink.setBridge(h, p)
                testMsg = true to "Connected to ${info.host} (BMS Companion ${info.version})"
                onConnected()
            }.onFailure { testMsg = false to "Could not reach $h:$p. Check that BMS Companion runs on that PC and the firewall allows it." }
        }
    }

    SectionCard("Connection to the BMS PC", accent = Hud.Amber) {
        val (dot, text) = when (val s = state) {
            is LinkState.Online -> Hud.Green to "Connected to ${s.host}:${MissionLink.port}"
            is LinkState.Offline -> Hud.Red to "Can't reach ${s.host}: ${s.reason}"
            LinkState.Connecting -> Hud.Amber to "Connecting…"
            LinkState.Idle -> Hud.TextFaint to (MissionLink.host?.let { "Saved: $it:${MissionLink.port}" } ?: "Not linked")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.bmscompanion.app.ui.components.Lamp(dot)
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Hud.Text)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ActionButton(if (searching) "Searching…" else "Find BMS PC", primary = true, enabled = !searching) {
                searching = true
                found = null
                scope.launch {
                    found = MissionLink.discover(context)
                    searching = false
                    found?.singleOrNull()?.let { f -> host = f.host; port = f.port.toString(); connect(f.host, f.port) }
                }
            }
            if (searching) { Spacer(Modifier.width(10.dp)); CircularProgressIndicator(Modifier.size(20.dp), color = Hud.Amber, strokeWidth = 2.dp) }
        }
        found?.let { list ->
            Spacer(Modifier.height(8.dp))
            if (list.isEmpty()) Text("No BMS PC answered. Enter its address manually below.", color = Hud.Amber, fontSize = 13.sp)
            list.forEach { f ->
                Row(
                    Modifier.fillMaxWidth().ruledRow().clickable { host = f.host; port = f.port.toString(); connect(f.host, f.port) }.padding(horizontal = 4.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(f.name, fontWeight = FontWeight.SemiBold)
                        Text("${f.host}:${f.port} · BMS Companion ${f.version}", style = LocalExtra.current.monoSmall, color = Hud.TextDim)
                    }
                    Text("CONNECT ›", style = LocalExtra.current.legend.copy(fontSize = 13.sp), color = Hud.Amber)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Or enter the address manually", style = LocalExtra.current.overline, color = Hud.TextFaint)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Hud.Amber, unfocusedBorderColor = Hud.Outline, cursorColor = Hud.Amber)
            OutlinedTextField(host, { host = it.trim() }, Modifier.weight(1f), singleLine = true, label = { Text("PC IP address") }, colors = colors,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            OutlinedTextField(port, { port = it.filter(Char::isDigit).take(5) }, Modifier.width(96.dp), singleLine = true, label = { Text("Port") }, colors = colors,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(if (testing) "Connecting…" else "Connect", primary = false, enabled = host.isNotBlank() && !testing) { connect(host, port.toIntOrNull() ?: 47474) }
            if (MissionLink.host != null) ActionButton("Forget", primary = false, enabled = true) { MissionLink.forget(); testMsg = null }
        }
        testMsg?.let { (ok, msg) -> Text(msg, color = if (ok) Hud.Green else Hud.Red, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
    }
}

@Composable
private fun StatusCard() {
    val info by MissionLink.info.collectAsState()
    val i = info ?: return
    SectionCard("What the PC sees", accent = Hud.Green) {
        Row2("PC", "BMS Companion ${i.version} on ${i.host}", true)
        Row2("Falcon BMS", when { i.bms.running -> "running ${i.bms.version ?: ""} · ${if (i.bms.flying) "3D" else "UI"}"; i.bms.installed -> "installed, not running"; else -> "not found" }, i.bms.running)
        Row2("Theater", com.bmscompanion.app.data.TheaterLabels.ui(i.bms.theater) ?: "—", i.bms.theater != null)
        Row2("Briefing", if (i.briefing.available) "printed ${i.briefing.generated ?: ""}" else "not printed yet", i.briefing.available)
        Row2("DTC file", if (i.briefing.dtcModified > 0) "found" else "not saved yet", i.briefing.dtcModified > 0)
        Row2("Live traffic", if (i.tacview.connected && i.tacview.objects > 0) "on · ${i.tacview.objects} objects" else if (i.tacview.enabled) "standby" else "off", i.tacview.connected && i.tacview.objects > 0)
        Row2("EZBoards", if (i.ezBoards.configured) i.ezBoards.path ?: "ok" else "folder not set", i.ezBoards.configured)
    }
}

@Composable
private fun Row2(label: String, value: String, ok: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // green when it is so, grey otherwise: nothing here is a fault of its own (the review, 2.3)
        com.bmscompanion.app.ui.components.Lamp(if (ok) Hud.Green else Hud.TextFaint, on = ok)
        Spacer(Modifier.width(8.dp))
        Text(label, Modifier.width(96.dp), fontSize = 13.sp, color = Hud.TextDim)
        // single line: status text changes every poll and must not resize the cards below
        Text(value, fontSize = 13.sp, color = Hud.Text, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

@Composable
private fun ActionButton(text: String, primary: Boolean, enabled: Boolean, onClick: () -> Unit) {
    // the Panel's keys (the overhaul): the brass-edged primary key, or a plain key
    if (primary) com.bmscompanion.app.ui.components.KeyButton(onClick = onClick, enabled = enabled) { Text(text.uppercase()) }
    else com.bmscompanion.app.ui.components.KeyOutlinedButton(onClick = onClick, enabled = enabled) { Text(text.uppercase()) }
}

@Composable
private fun GuideStep(n: Int, title: String, accent: Color, content: @Composable () -> Unit) {
    SectionCard("$n · $title", accent = accent) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

/** Paragraph with **bold** markup. */
@Composable
private fun Para(text: String) {
    Text(markup(text), style = MaterialTheme.typography.bodyMedium, color = Hud.TextDim, lineHeight = 20.sp)
}

@Composable
private fun Bullet(text: String) {
    Row { Text("•  ", color = Hud.TextDim); Para(text) }
}

@Composable
private fun Check(on: Boolean?, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        // drawn, not the ☑ ☐ ◇ glyphs: Windows drew ☑ as a violet emoji, and the three sat at different sizes
        androidx.compose.material3.Icon(
            when (on) {
                true -> androidx.compose.material.icons.Icons.Default.CheckBox
                false -> androidx.compose.material.icons.Icons.Default.CheckBoxOutlineBlank
                null -> androidx.compose.material.icons.Icons.Default.IndeterminateCheckBox
            },
            null, Modifier.size(18.dp),
            tint = when (on) { true -> Hud.Green; false -> Hud.Red; null -> Hud.TextFaint },
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Hud.Text)
    }
}

@Composable
private fun Code(text: String) {
    Text(
        text, Modifier.fillMaxWidth().clip(hudRound(8)).background(Color(0xFF05090C)).border(1.dp, Hud.Outline.copy(alpha = 0.6f), hudRound(8)).padding(10.dp),
        fontFamily = Mono, fontSize = 13.sp, color = Hud.Green,
    )
}

private fun markup(text: String) = buildAnnotatedString {
    val parts = text.split("**")
    parts.forEachIndexed { i, p -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Hud.Text)) { append(p) } else append(p) }
}
