package com.bmscompanion.desktop.ui

import com.bmscompanion.app.ui.components.bandRow
import com.bmscompanion.app.ui.theme.hudGround
import com.bmscompanion.app.ui.theme.hudRound
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.desktop.PcLog
import com.bmscompanion.app.AppVersion
import com.bmscompanion.app.data.Perf
import com.bmscompanion.app.data.mission.BridgeInfo
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.data.update.Progress
import com.bmscompanion.app.data.update.formatBytes
import com.bmscompanion.app.data.update.UpdateResult
import com.bmscompanion.app.data.update.Updates
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.components.ruledRow
import androidx.compose.foundation.layout.heightIn
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra
import com.bmscompanion.desktop.AutoStart
import com.bmscompanion.desktop.Device
import com.bmscompanion.desktop.LocalPcActions
import com.bmscompanion.desktop.PcConfig
import com.bmscompanion.desktop.PcRenderer
import com.bmscompanion.desktop.PcServer
import com.bmscompanion.desktop.PcServices
import com.bmscompanion.desktop.SystemTools
import com.bmscompanion.desktop.Prerequisites
import com.bmscompanion.desktop.serverPort
import com.bmscompanion.desktop.bridge.Bridge
import com.bmscompanion.desktop.bridge.BridgeLog
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Cards of BMS Companion for Windows itself: status, connecting devices, the setup checklist, settings and start-up.
// Shown on the server page and in the app mode's Setup section.

/** Live status of this PC, refreshed every 2 seconds while shown. */
class PcStatus(
    val info: BridgeInfo?,
    val devices: List<Device>,
    val firewallRule: Boolean,
    val cfg: Map<String, String?>,
)

@Composable
fun rememberPcStatus(): PcStatus {
    var status by remember { mutableStateOf(PcStatus(null, emptyList(), false, emptyMap())) }
    val ticks by Bridge.ticks.collectAsState()
    LaunchedEffect(Unit) {
        var fwCheckedAt = 0L
        var fw = false
        while (true) {
            status = withContext(Dispatchers.IO) {
                if (System.currentTimeMillis() - fwCheckedAt > 15_000) { fw = SystemTools.firewallRuleExists(); fwCheckedAt = System.currentTimeMillis() }
                val cfg = listOf("g_nPrintToFile", "g_bBriefHTML", "g_bTacviewRealTime", "g_bTacviewAcmi").associateWith { Bridge.install.cfgValue(it) }
                PcStatus(if (Bridge.running) Bridge.info() else null, PcServer.recentDevices(), fw, cfg)
            }
            delay(2000)
        }
    }
    @Suppress("UNUSED_EXPRESSION") ticks
    return status
}

// ------------------------------------------------------------------ small parts

@Composable
fun StatusRow(label: String, value: String, ok: Boolean, labelWidth: Int = 104) {
    Row(Modifier.bandRow().fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        // green when it is so, grey otherwise (the review, 2.3: a lamp is never brass)
        com.bmscompanion.app.ui.components.Lamp(if (ok) Hud.Green else Hud.TextFaint, on = ok)
        Spacer(Modifier.width(8.dp))
        Text(label, Modifier.width(labelWidth.dp), fontSize = 13.sp, color = Hud.Label, fontWeight = com.bmscompanion.app.ui.components.labelWeight())
        Text(value, fontSize = 13.sp, color = Hud.Text, fontWeight = com.bmscompanion.app.ui.components.valueWeight(), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun QrCode(text: String, modifier: Modifier) {
    val matrix = remember(text) { runCatching { QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 1)) }.getOrNull() }
    Canvas(modifier.clip(hudRound(8)).background(Color.White)) {
        val m = matrix ?: return@Canvas
        val cell = size.minDimension / m.width
        for (y in 0 until m.height) for (x in 0 until m.width) if (m.get(x, y)) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.6f, cell + 0.6f))
    }
}

@Composable
fun Toggle(label: String, sub: String?, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(hudRound(8)).clickable(enabled = enabled) { onChange(!on) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 14.sp, color = if (enabled) Hud.Text else Hud.TextFaint)
            if (sub != null) Text(sub, fontSize = 12.sp, color = Hud.TextDim)
        }
        com.bmscompanion.app.ui.components.PanelSwitch(on, onChange, enabled = enabled)
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier.fillMaxWidth(), password: Boolean = false) {
    OutlinedTextField(
        value, onChange, modifier, singleLine = true, label = { Text(label, fontSize = 12.sp) },
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Hud.Amber, unfocusedBorderColor = Hud.Outline, cursorColor = Hud.Amber),
    )
}

@Composable
private fun Overline(text: String) = Text(text, style = LocalExtra.current.overline, color = Hud.LabelFaint, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))

@Composable
fun FirewallButton() {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<Boolean?>(null) }
    Column {
        SmallButton(if (busy) "Waiting for Windows…" else if (done == true) "Firewall rules added ✓" else "Allow through Windows Firewall", null, primary = false) {
            if (busy) return@SmallButton
            busy = true
            done = null
            scope.launch {
                withContext(Dispatchers.IO) { SystemTools.addFirewallRules(serverPort()) }
                done = withContext(Dispatchers.IO) { SystemTools.firewallRuleExists() }
                busy = false
            }
        }
        if (done == false) Text(
            "Windows did not add the rules. Choose Yes on the administrator prompt, or add them yourself in Windows Defender Firewall (inbound TCP ${serverPort()} and UDP 47475).",
            fontSize = 11.sp, color = Hud.Red, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/**
 * What the ACMI recordings weigh, and the one button that clears them.
 *
 * The AWACS picture needs BMS recording ACMI, so anyone using this program is writing a file per flight into
 * `User\Acmi` and, going by the folders people send in, never looking at it again. The size is shown next to the
 * button because that is the part nobody knows: "2 files" invites a shrug, "14.7 GB" does not.
 *
 * The BMS folder is read only to this program with exactly this exception, and the files go to the **Recycle Bin**,
 * so a recording somebody did want can still be fetched back.
 */
@Composable
private fun AcmiRow() {
    val ticks by Bridge.ticks.collectAsState()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<String?>(null) }
    val info = remember(ticks, busy) { if (Bridge.running) Bridge.acmi.info(Bridge.acmiDir) else null }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                when {
                    info == null || !info.available -> "No ACMI folder found yet."
                    info.count == 0 -> "Nothing recorded: the folder is empty."
                    else -> "${info.count} recording${if (info.count == 1) "" else "s"} · ${formatBytes(info.bytes)}"
                },
                fontSize = 14.sp, color = if ((info?.bytes ?: 0) > 4L * 1024 * 1024 * 1024) Hud.Amber else Hud.Text,
            )
            Text(
                done ?: info?.path?.let { "$it · every flight with ACMI recording on adds one" } ?: "BMS writes them while you fly, in User\\Acmi.",
                fontSize = 12.sp, color = if (done != null) Hud.Green else Hud.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        if (info != null && info.count > 0) {
            SmallButton(if (busy) "Clearing…" else "Clear (to Recycle Bin)", null, primary = false) {
                if (!busy) {
                    busy = true
                    done = null
                    scope.launch {
                        val (gone, bytes) = withContext(Dispatchers.IO) { Bridge.acmi.clear(Bridge.acmiDir) }
                        done = if (gone == 0) "Nothing was removed." else "$gone moved to the Recycle Bin, ${formatBytes(bytes)} freed."
                        busy = false
                    }
                }
            }
        }
    }
}

/**
 * A folder picker that cannot take the program down with it.
 *
 * Under the Windows look and feel Swing's chooser walks the Windows shell (`sun.awt.shell.Win32ShellFolder2`) for the
 * places list and the folder icons, and that throws on plenty of ordinary machines — a OneDrive folder, a mapped or
 * removable drive, an entry under "This PC". The throw lands on the UI thread, which is Compose's thread here, and the
 * window goes with it. Two pilots hit exactly that, browsing for a tool kept outside `BMS\Tools`.
 *
 * So the chooser is kept off the shell, it opens where the answer probably is instead of at "This PC", and anything
 * that still goes wrong is written to the log and answered with a null — every folder here can also be typed into the
 * box in Settings.
 *
 * `useShellFolder` covers the file list, but not the "Look in" drop-down: the Windows look and feel fills that from
 * `ShellFolder.get("fileChooserComboBoxFolders")` whatever that property says, and a pilot on 1.3.3 still got a stack
 * out of it (the dialog itself carried on working, which is exactly what that failure looks like). The whole dialog is
 * therefore built under the plain cross-platform look and feel, where no Windows shell code runs at all, and the look
 * and feel is put back the moment it closes. A duller dialog that always opens beats a handsome one that throws.
 */
fun pickFolder(title: String, start: String? = null, then: (String) -> Unit) {
    val from = startFolder(start)
    com.bmscompanion.desktop.PcFileDialogs.pickFolder(title, from) { answer ->
        when (answer) {
            is com.bmscompanion.app.data.NativeAnswer.Picked -> javax.swing.SwingUtilities.invokeLater { runCatching { then(answer.path) }.onFailure { PcLog.write("folder picker (\"$title\")", it) } }
            com.bmscompanion.app.data.NativeAnswer.Cancelled -> Unit
            is com.bmscompanion.app.data.NativeAnswer.Failed -> {
                PcLog.write("folder picker (\"$title\"): Windows' folder dialog failed, ${answer.why}", null)
                // the old chooser, posted as an event of its own so its modal loop never runs inside Compose's dispatch
                javax.swing.SwingUtilities.invokeLater { swingPickFolder(title, start)?.let { p -> runCatching { then(p) } } }
            }
        }
    }
}

/** [pickFolder] for a coroutine: the folder, or null when cancelled. */
suspend fun pickFolderAwait(title: String, start: String? = null): String? {
    val done = kotlinx.coroutines.CompletableDeferred<String?>()
    val from = startFolder(start)
    com.bmscompanion.desktop.PcFileDialogs.pickFolder(title, from) { answer ->
        when (answer) {
            is com.bmscompanion.app.data.NativeAnswer.Picked -> done.complete(answer.path)
            com.bmscompanion.app.data.NativeAnswer.Cancelled -> done.complete(null)
            is com.bmscompanion.app.data.NativeAnswer.Failed -> javax.swing.SwingUtilities.invokeLater { done.complete(swingPickFolder(title, start)) }
        }
    }
    return done.await()
}

/** The fallback when Windows' dialog cannot be made: Swing's chooser, always posted, never from inside a click. */
private fun swingPickFolder(title: String, start: String? = null): String? = runCatching {
    var picked: String? = null
    val show = Runnable {
        val previous = javax.swing.UIManager.getLookAndFeel()
        runCatching { javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getCrossPlatformLookAndFeelClassName()) }
        try {
            val chooser = javax.swing.JFileChooser(startFolder(start)).apply {
                dialogTitle = title
                fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
                // keep it on plain java.io.File: no shell icons, no shell places list, nothing that can throw
                putClientProperty("FileChooser.useShellFolder", false)
            }
            if (chooser.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) picked = chooser.selectedFile?.path
        } finally {
            runCatching { javax.swing.UIManager.setLookAndFeel(previous) }
        }
    }
    if (javax.swing.SwingUtilities.isEventDispatchThread()) show.run() else javax.swing.SwingUtilities.invokeAndWait(show)
    picked
}.onFailure { PcLog.write("folder picker (\"$title\")", it) }.getOrNull()

/** Where the chooser opens: what is set now, then its parent, then the BMS folder — never the shell's own idea. */
private fun startFolder(start: String?): File? {
    val tries = listOfNotNull(start, start?.let { File(it).parent }, Bridge.install.baseDir)
    return tries.map(::File).firstOrNull { runCatching { it.isDirectory }.getOrDefault(false) }
}

/** Keeps MissionLink polling while a PC settings view is shown (status rows need live info). */
@Composable
fun KeepLinkPolling() {
    DisposableEffect(Unit) {
        MissionLink.acquire()
        onDispose { MissionLink.release() }
    }
}

// ------------------------------------------------------------------ cards

/** Where the app window's mission data comes from (app mode). */
@Composable
fun DataSourceCard(onSwitchToServer: () -> Unit) {
    SectionCard("Where does Falcon BMS run?", accent = Hud.Amber) {
        Column {
            SourceChoice(Icons.Default.Computer, "On this PC", "BMS Companion reads Falcon BMS here and also serves your phones, tablets, browsers and client PCs.", PcConfig.bmsOnThisPc) { PcConfig.useBmsOnThisPc(true) }
            SourceChoice(Icons.Default.Language, "On another PC (this PC is a client)", "For a laptop or second PC: the full app with the mission from BMS Companion on the BMS PC.", !PcConfig.bmsOnThisPc) { PcConfig.useBmsOnThisPc(false) }
        }
        Spacer(Modifier.height(10.dp))
        Text("Only serving devices from this PC? The server page uses far less memory than the full app.", fontSize = 12.sp, color = Hud.TextDim)
        Spacer(Modifier.height(6.dp))
        SmallButton("Switch to server mode", null, primary = false, onClick = onSwitchToServer)
    }
}

@Composable
private fun SourceChoice(icon: ImageVector, title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    // the overhaul (sign-off M5): a ruled row, not a plate — the one chosen has the thin brass bar down its left edge
    // and its words lit, the other is dim; no frame, no fill (selection looks the same everywhere in the app)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).ruledRow(marked = selected)
            .clickable(role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
            .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (selected) Hud.Text else Hud.TextDim, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = if (selected) Hud.Text else Hud.TextDim)
            Text(sub, fontSize = 12.sp, color = if (selected) Hud.TextDim else Hud.TextFaint, lineHeight = 16.sp)
        }
    }
}

/** Addresses, QR code and what each kind of device needs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConnectDevicesCard(status: PcStatus) {
    val running by PcServer.running.collectAsState()
    val error by PcServer.error.collectAsState()
    Bridge.settings.collectAsState()
    val port = System.getenv("BMSC_SHOW_PORT")?.toIntOrNull() ?: serverPort() // env: example port for screenshots
    val ips = remember(running) { SystemTools.lanAddresses() }
    val url = ips.firstOrNull()?.let { "http://$it:$port" }
    SectionCard("Connect your devices", accent = Hud.Cyan) {
        if (error != null) Text(error!!, color = Hud.Red, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
        // only while the server is being started (sign-off M5): with no start asked for (a check's render) it says nothing
        val starting by PcServer.starting.collectAsState()
        if (starting && !running && error == null) Text("Starting…", color = Hud.TextDim, fontSize = 13.sp)

        DeviceBlock(Icons.Default.Language, "iPhone, iPad and any browser", Hud.Cyan) {
            if (!PcConfig.webEnabled) {
                Text("Browser access is off.", fontSize = 13.sp, color = Hud.TextDim)
                SmallButton("Turn on browser access", null, primary = true) { PcConfig.setWeb(true) }
            } else if (url != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QrCode(url, Modifier.size(128.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Scan with the camera, or open:", fontSize = 12.sp, color = Hud.TextDim)
                        Text(url, style = LocalExtra.current.mono.copy(fontSize = 16.sp), color = Hud.Cyan, modifier = Modifier.clickable { SystemTools.openUrl(url) })
                        ips.drop(1).forEach { Text("http://$it:$port", style = LocalExtra.current.monoSmall, color = Hud.TextDim) }
                        Text("The app runs in the browser itself. On iPhone/iPad: Share → Add to Home Screen.", fontSize = 12.sp, color = Hud.TextFaint)
                    }
                }
            } else Text("No network connection found on this PC.", fontSize = 13.sp, color = Hud.Amber)
        }
        DeviceBlock(Icons.Default.PhoneAndroid, "Android phones and tablets", Hud.Green) {
            Text("Install BMS-Companion.apk, then open Setup and press Find BMS PC.", fontSize = 13.sp, color = Hud.TextDim)
            if (ips.isNotEmpty()) Text("Or type ${ips.joinToString(" or ")}  ·  port $port", style = LocalExtra.current.monoSmall, color = Hud.Text)
        }
        DeviceBlock(Icons.Default.ViewInAr, "VR kneeboard (OpenKneeboard)", Hud.Amber) {
            Text(
                "Each board is one OpenKneeboard tab with one thing on it — the map, the briefing, your charts. " +
                    "Set them up in Setup › VR boards, which hands you an address per board.",
                fontSize = 13.sp, color = Hud.TextDim,
            )
            // OpenKneeboard runs on this PC beside Falcon BMS: localhost, which a new LAN address (DHCP) never breaks
            Text("http://localhost:$port/kneeboard/1, /kneeboard/2 … — localhost, as OpenKneeboard runs on this PC.", style = LocalExtra.current.monoSmall, color = Hud.Cyan)
        }
        DeviceBlock(Icons.Default.Computer, "Laptop or second PC", Hud.Amber) {
            Text("Install BMS Companion there, open the full app, choose “On another PC” in Setup and press Find BMS PC.", fontSize = 13.sp, color = Hud.TextDim)
        }
        Toggle("Browser access", "Browsers on this network can open the app", PcConfig.webEnabled) { PcConfig.setWeb(it) }
        FirewallButton()
        Spacer(Modifier.height(6.dp))
        Text(
            if (status.devices.isEmpty()) "No devices connected right now." else "Connected: " + status.devices.joinToString(" · ") { "${it.kind} ${it.address}" },
            fontSize = 12.sp, color = if (status.devices.isEmpty()) Hud.TextDim else Hud.Green,
        )
        Text("Local network only (TCP $port, UDP 47475).", fontSize = 11.sp, color = Hud.TextFaint, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun DeviceBlock(icon: ImageVector, title: String, accent: Color, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        // one ink for every device (sign-off M5): the four hues said nothing the titles do not
        Icon(icon, null, tint = Hud.TextDim, modifier = Modifier.size(22.dp).padding(top = 2.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Hud.Text)
            content()
        }
    }
}

private enum class Check { OK, TODO, PROBLEM, INFO }

/** The setup steps with live checks and a fix button for each (like the earlier bridge's guide). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupChecklistCard(status: PcStatus) {
    val info = status.info
    val s = Bridge.settings.collectAsState().value
    val scope = rememberCoroutineScope()
    val install = Bridge.install
    val cfg = status.cfg

    // required: the app needs it; optional: a feature of its own (the review, #28) — an optional step left undone is grey, not a fault
    data class Step(val title: String, val state: Check, val text: String, val actions: List<Pair<String, () -> Unit>> = emptyList(), val code: String? = null, val content: (@Composable () -> Unit)? = null, val required: Boolean = true, val anchor: String? = null)
    val userCfg = install.configDir?.let { File(it, "Falcon BMS User.cfg") }
    val steps = buildList {
        add(
            if (install.baseDir != null) Step("Falcon BMS is found", Check.OK, "Found: ${install.baseDir}" + (install.registryVersion?.let { " ($it)" } ?: ""))
            else Step("Falcon BMS is found", Check.PROBLEM, "Falcon BMS was not found. Choose the BMS folder.",
                listOf("Choose BMS folder…" to { pickFolder("Select your Falcon BMS folder", s.BmsDirOverride) { p -> Bridge.update { it.copy(BmsDirOverride = p).withOverrideListed() } } }))
        )
        val seen = status.devices.isNotEmpty()
        add(
            when {
                status.firewallRule -> Step("Allowed on your network", Check.OK, "Firewall rules are in place.")
                seen -> Step("Allowed on your network", Check.OK, "A device reached this PC, so the network is fine.")
                // the button reports progress and the result, and runs the elevated command off the UI thread
                else -> Step("Allowed on your network", Check.TODO, "No firewall rule found yet. Fine if you allowed the Windows prompt; otherwise press the button (one administrator prompt).",
                    content = { FirewallButton() })
            }
        )
        val print = cfg["g_nPrintToFile"]
        val html = cfg["g_bBriefHTML"]
        add(
            when {
                html == "1" -> Step("Export the briefing", Check.PROBLEM, "HTML Briefings is ON: untick it in the Launcher (CONFIG → General).")
                print != null && print.toIntOrNull() == 0 -> Step("Export the briefing", Check.PROBLEM, "Briefing Output to File is OFF: tick it in the Launcher (CONFIG → General).")
                info?.briefing?.available == true -> Step("Export the briefing", Check.OK, "Briefing found (printed ${info.briefing.generated}). Press PRINT again after changing the mission.")
                else -> Step("Export the briefing", Check.TODO, "No briefing printed yet: press PRINT on the BMS Briefing screen.", code = "set g_nPrintToFile 1\nset g_bBriefHTML 0")
            }.let { st -> st.copy(actions = listOfNotNull(Bridge.briefingPath?.let { bp -> "Open Briefings folder" to { SystemTools.open(File(bp).parent) } })) }
        )
        add(
            when {
                (info?.briefing?.dtcModified ?: 0) > 0 -> Step("Save the DTC", Check.OK, "DTC saved ${SimpleDateFormat("d MMM HH:mm", Locale.US).format(Date(info!!.briefing.dtcModified))}.")
                install.callsign == null -> Step("Save the DTC", Check.TODO, "Pilot callsign not known yet (log into BMS once).")
                else -> Step("Save the DTC", Check.TODO, "No DTC saved yet for “${install.callsign}”: press SAVE in the DTC page.")
            }
        )
        add(
            when {
                info?.bms?.flying == true -> Step("Live flight data", Check.OK, "Receiving live data (${info.bms.aircraft ?: "aircraft"}, ${info.bms.theater}).")
                info?.bms?.running == true -> Step("Live flight data", Check.INFO, "BMS is running (in the UI). Live data starts in 3D.")
                else -> Step("Live flight data", Check.INFO, "Start Falcon BMS. Nothing to set up.")
            }.copy(required = false)
        )
        val rt = cfg["g_bTacviewRealTime"]
        val acmi = cfg["g_bTacviewAcmi"]
        val launcher = status.info?.tacview?.launcherAcmi
        val tvLamps: @Composable () -> Unit = {
            com.bmscompanion.app.ui.components.BandedRows(bleed = 0.dp) {
                StatusRow("g_bTacviewRealTime 1", if (rt == "1") "in the cfg" else "not in the cfg", rt == "1", labelWidth = 210)
                StatusRow("g_bTacviewAcmi 1", if (acmi == "1") "in the cfg" else "not in the cfg", acmi == "1", labelWidth = 210)
                StatusRow(
                    "ACMI Recording in the Launcher",
                    when (launcher) { true -> "on: records in 3D"; false -> "off: press F in 3D"; null -> "not known: press F in 3D if it is off" },
                    launcher == true, labelWidth = 210,
                )
            }
        }
        val tvActions = listOfNotNull(userCfg?.let { f -> "Edit Falcon BMS User.cfg" to { if (f.isFile) SystemTools.openInNotepad(f.path) else SystemTools.open(f.parent) } })
        add(
            when {
                !s.TacviewEnabled -> Step("Live traffic", Check.TODO, "Reading the Tacview stream is switched off (settings below).")
                info?.tacview?.connected == true -> Step("Live traffic", Check.OK, "Live traffic on (${info.tacview.objects} objects).")
                rt != "1" -> Step("Live traffic", Check.TODO, "Add these lines to Falcon BMS User.cfg, then restart BMS:", tvActions, "set g_bTacviewRealTime 1\nset g_bTacviewAcmi 1")
                acmi == "0" -> Step("Live traffic", Check.PROBLEM, "g_bTacviewAcmi is 0: set it to 1 (the real-time stream needs ACMI recording).", tvActions)
                info?.bms?.flying == true -> Step("Live traffic", Check.TODO, "Config is right. Start ACMI recording in 3D (default key F).")
                launcher == true -> Step("Live traffic", Check.OK, "All set. The feed connects when you enter 3D.")
                else -> Step("Live traffic", Check.OK, "Config is right. The feed connects in 3D while ACMI recording is on: switch on ACMI Recording in the Launcher (Display & Output), or press F in 3D.")
            }.copy(required = false, content = if (s.TacviewEnabled) tvLamps else null, anchor = com.bmscompanion.app.ui.screens.SetupAnchor.LIVE_TRAFFIC)
        )
        val kb = info?.kneeboard
        val kbPick = "Choose HTML Briefing folder…" to {
            pickFolder("Select the HTML Briefing folder (contains html_brief.exe)", s.KneeboardExporterDir ?: Bridge.kneeboard.defaultDir(install)) { p ->
                Bridge.update { it.copy(KneeboardExporterDir = p) }
            }
        }
        add(
            when {
                kb == null || !kb.configured -> Step("HTML Briefing kneeboard", Check.TODO,
                    "UOAF's HTML Briefing tool (a separate download; BMS Companion looks for it in Tools\\html_brief_win) turns a briefing into kneeboard pages. Choose its folder and its pages show in Brief › Cockpit pages, on your devices and as a VR board.", listOf(kbPick))
                !kb.available -> Step("HTML Briefing kneeboard", Check.TODO,
                    "Folder found: ${kb.path}. Nothing exported yet — export in the HTML Briefing window after printing the briefing.", listOf(kbPick))
                kb.stale -> Step("HTML Briefing kneeboard", Check.INFO,
                    "${kb.pages} pages from ${kb.path}, but the briefing has been printed since.", listOf(kbPick))
                else -> Step("HTML Briefing kneeboard", Check.OK, "${kb.pages} pages, ready: ${kb.path}", listOf(kbPick))
            }.copy(required = false)
        )
        val last = info?.pages?.lastRun
        add(
            when {
                last != null && !last.ok -> Step("Briefing kneeboards", Check.PROBLEM, "The last pages were not made: ${last.message}")
                else -> Step("Briefing kneeboards", Check.OK, if (s.PagesOnPrint) "Made by BMS Companion when you press PRINT. Their look is chosen on Plan › Kneeboards." else "Made from Plan › Kneeboards (not at PRINT: switched off).")
            }.copy(required = false)
        )
    }
    // the count is of what the app needs: an optional feature left off is not a step missed
    val counted = steps.filter { it.required && it.state != Check.INFO }
    val done = counted.count { it.state == Check.OK }

    SectionCard(
        "Setup checklist", accent = Hud.Green,
        trailing = { Text("$done of ${counted.size} required done", fontSize = 12.sp, color = if (done == counted.size) Hud.Green else Hud.TextDim, fontWeight = FontWeight.Bold) },
    ) {
        if (info == null) {
            Text("Falcon BMS is not read on this PC (it is a client). The checklist applies to the BMS PC.", fontSize = 13.sp, color = Hud.TextDim)
            return@SectionCard
        }
        steps.forEachIndexed { i, st ->
          val row: @Composable () -> Unit = {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                // a lamp per step (the review, 2.3): green done, red a fault, caution a required step to do, grey the rest
                val (color, lit) = when (st.state) {
                    Check.OK -> Hud.Green to true
                    Check.PROBLEM -> Hud.Red to true
                    Check.TODO -> if (st.required) Hud.Caution to true else Hud.TextFaint to false
                    Check.INFO -> Hud.TextFaint to false
                }
                com.bmscompanion.app.ui.components.Lamp(color, on = lit, modifier = Modifier.padding(top = 3.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}. ${st.title}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Hud.Text, modifier = Modifier.weight(1f, fill = false))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (st.required) "REQUIRED" else "OPTIONAL",
                            Modifier.border(1.dp, Hud.Outline, RoundedCornerShape(2.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
                            style = LocalExtra.current.legend.copy(fontSize = 10.5.sp, lineHeight = 13.sp), color = if (st.required) Hud.Text else Hud.TextDim, maxLines = 1,
                        )
                    }
                    Text(st.text, fontSize = 12.sp, color = if (st.state == Check.PROBLEM) Hud.Red else Hud.TextDim, lineHeight = 16.sp)
                    st.code?.let {
                        Text(it, Modifier.border(1.dp, Hud.Outline, RoundedCornerShape(2.dp)).hudGround().padding(horizontal = 8.dp, vertical = 5.dp),
                            style = LocalExtra.current.monoSmall, color = Hud.Text)
                    }
                    if (st.actions.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        st.actions.forEach { (label, action) -> SmallButton(label, null, primary = false) { scope.launch { action() } } }
                    }
                    st.content?.invoke()
                }
            }
          }
            val a = st.anchor
            if (a != null) com.bmscompanion.app.ui.screens.SetupAnchored(a) { row() } else row()
        }
    }
}

/** The PC cards' keys (the overhaul): the Panel's keys through [SetupKey], in the call shape the cards had. */
@Composable
private fun SmallButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, primary: Boolean, onClick: () -> Unit) =
    com.bmscompanion.app.ui.screens.mission.SetupKey(text, icon, primary = primary, onClick = onClick)

/**
 * What else this PC needs for the parts of BMS Companion that lean on something Windows may not have.
 *
 * The program itself brings its own Java runtime and needs nothing. One thing it does is different:
 * a board in a headset is drawn by OpenKneeboard inside a WebView2 window. Without those, the failure is silent and
 * baffling — a kneeboard tab that stays white — so they are
 * checked here, named, and each one links to the page its own makers publish it on. Nothing is downloaded or
 * installed by BMS Companion.
 *
 * The card shows itself the first time a version runs, and after that only while something is missing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrerequisitesCard() {
    var dismissed by remember { mutableStateOf(false) }
    val needs = remember(dismissed) { Prerequisites.check() }
    val missing = needs.filter { !it.installed }
    val firstRun = remember { Prerequisites.firstRunOfThisVersion() }
    if (dismissed || (missing.isEmpty() && !firstRun)) return
    SectionCard("What this PC needs", accent = if (missing.isEmpty()) Hud.Green else Hud.Amber) {
        Text(
            if (missing.isEmpty()) "Everything optional is already installed. BMS Companion itself needs nothing else."
            else "BMS Companion runs without these; each one is needed for the part of it named beside it.",
            fontSize = 12.sp, color = Hud.TextDim,
        )
        Spacer(Modifier.height(6.dp))
        needs.forEach { need ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (need.installed) "✓" else "•", color = if (need.installed) Hud.Green else Hud.Amber, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(need.name, color = Hud.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (need.installed) "Installed · for ${need.forWhat}" else "Not found · needed for ${need.forWhat}",
                        color = Hud.TextFaint, fontSize = 11.sp,
                    )
                }
                if (!need.installed) SmallButton("Get it", null, primary = false) { SystemTools.openUrl(need.url) }
            }
        }
        Spacer(Modifier.height(4.dp))
        SmallButton("Done", null, primary = false) { Prerequisites.markSeen(); dismissed = true }
    }
}

/** Settings of the part that reads Falcon BMS: folders, live traffic, kneeboards, port. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BmsSettingsCard() {
    val s by Bridge.settings.collectAsState()
    var exporter by remember(s.KneeboardExporterDir) { mutableStateOf(s.KneeboardExporterDir.orEmpty()) }
    var bmsDir by remember(s.BmsDirOverride) { mutableStateOf(s.BmsDirOverride.orEmpty()) }
    var picsDir by remember(s.PicturesDirOverride) { mutableStateOf(s.PicturesDirOverride.orEmpty()) }
    var tvHost by remember(s.TacviewHost) { mutableStateOf(s.TacviewHost) }
    var tvPort by remember(s.TacviewPort) { mutableStateOf(s.TacviewPort.toString()) }
    var tvPass by remember(s.TacviewPassword) { mutableStateOf(s.TacviewPassword) }
    var port by remember(s.Port) { mutableStateOf(s.Port.toString()) }

    SectionCard("Falcon BMS settings", accent = Hud.Green) {
        Overline("KNEEBOARDS")
        Toggle("Make the kneeboard pages when the briefing is printed", null, s.PagesOnPrint) { on -> Bridge.update { it.copy(PagesOnPrint = on) } }

        Overline("LIVE TRAFFIC (BMS'S ACMI STREAM)")
        Toggle("Read other aircraft from BMS's Tacview stream", "Needs set g_bTacviewRealTime 1 and ACMI recording in 3D", s.TacviewEnabled) { on -> Bridge.update { it.copy(TacviewEnabled = on) } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Host", tvHost, { tvHost = it }, Modifier.weight(1f))
            Field("Port", tvPort, { tvPort = it.filter(Char::isDigit).take(5) }, Modifier.width(100.dp))
            Field("Password", tvPass, { tvPass = it }, Modifier.weight(1f), password = true)
        }
        if (tvHost != s.TacviewHost || tvPort != s.TacviewPort.toString() || tvPass != s.TacviewPassword) {
            SmallButton("Save Tacview settings", null, primary = true) {
                Bridge.update { it.copy(TacviewHost = tvHost.trim().ifEmpty { "127.0.0.1" }, TacviewPort = tvPort.toIntOrNull()?.coerceIn(1, 65535) ?: 42674, TacviewPassword = tvPass) }
            }
        }

        Overline("HTML BRIEFING TOOL (UOAF HTML_BRIEF)")
        Text(
            "Where the tool itself lives. You run it and export as you always have; BMS Companion only reads the " +
                "pages it last wrote. Run it from Plan › Kneeboards › HTML Briefing.",
            color = Hud.TextDim, fontSize = 12.sp,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("HTML Briefing folder (contains html_brief.exe)", exporter, { exporter = it }, Modifier.weight(1f))
            SmallButton("Browse…", null, primary = false) {
                pickFolder("Select the HTML Briefing folder (contains html_brief.exe)", exporter.ifBlank { null } ?: Bridge.kneeboard.defaultDir(Bridge.install)) { p ->
                    Bridge.update { it.copy(KneeboardExporterDir = p) }
                }
            }
        }
        if (exporter != s.KneeboardExporterDir.orEmpty()) {
            SmallButton("Save HTML Briefing folder", null, primary = true) { Bridge.update { it.copy(KneeboardExporterDir = exporter.trim().ifEmpty { null }) } }
        }
        KeepLinkPolling() // on the server page nothing else keeps the link reading
        val kbInfo by MissionLink.info.collectAsState() // the link's own reading: asking the disk at every drawing was work for nothing
        val kb = if (Bridge.running) kbInfo?.kneeboard else null
        // An empty box does not mean nothing was found: BMS ships the tool, and it is used from where BMS put it
        // until somebody says otherwise. Say which folder that is, or the box looks broken.
        if (exporter.isBlank()) kb?.path?.let { Text("Found in your BMS install: $it", color = Hud.TextFaint, fontSize = 12.sp) }
        Text(
            when {
                kb == null || !kb.configured -> "Not set. UOAF's HTML Briefing tool is a separate download; BMS Companion looks for it in Tools\\html_brief_win — choose its folder and its exported pages show in Brief › Cockpit pages, on your devices and as a VR board."
                !kb.available -> "Folder found: ${kb.path}. Nothing exported yet — print the briefing in BMS, then export in the HTML Briefing window."
                kb.stale -> "${kb.pages} pages exported, but the briefing has been printed since. Export again to bring them up to date."
                else -> "${kb.pages} pages, ready under Brief › Cockpit pages › HTML Briefing, and as a board of its own."
            },
            color = if (kb?.stale == true) Hud.Amber else Hud.TextDim, fontSize = 12.sp,
        )

        com.bmscompanion.app.ui.screens.SetupAnchored(com.bmscompanion.app.ui.screens.SetupAnchor.ACMI) {
            Column {
                Overline("ACMI RECORDINGS")
                AcmiRow()
            }
        }

        Overline("FOLDERS AND ADVANCED")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("BMS folder in use (empty: the registry's; Falcon BMS installs switches)", bmsDir, { bmsDir = it }, Modifier.weight(1f))
            SmallButton("Browse…", null, primary = false) { pickFolder("Select the Falcon BMS folder", s.BmsDirOverride) { p -> Bridge.update { it.copy(BmsDirOverride = p).withOverrideListed() } } }
        }
        if (bmsDir != s.BmsDirOverride.orEmpty()) SmallButton("Save BMS folder", null, primary = true) { Bridge.update { it.copy(BmsDirOverride = bmsDir.trim().ifEmpty { null }).withOverrideListed() } }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Screenshots folder (only if not the BMS one)", picsDir, { picsDir = it }, Modifier.weight(1f))
            SmallButton("Browse…", null, primary = false) { pickFolder("Select the folder with your BMS screenshots", s.PicturesDirOverride) { p -> Bridge.update { it.copy(PicturesDirOverride = p) } } }
        }
        if (picsDir != s.PicturesDirOverride.orEmpty()) SmallButton("Save screenshots folder", null, primary = true) { Bridge.update { it.copy(PicturesDirOverride = picsDir.trim().ifEmpty { null }) } }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Network port", port, { port = it.filter(Char::isDigit).take(5) }, Modifier.width(140.dp))
            if (port.toIntOrNull()?.let { it in 1024..65535 && it != s.Port } == true) SmallButton("Apply port", null, primary = true) {
                Bridge.update { it.copy(Port = port.toInt()) }
                PcServices.restartServer()
            }
            Text("Devices use this port; UDP 47475 finds the PC.", fontSize = 12.sp, color = Hud.TextFaint)
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Bridge.install.configDir?.let { dir -> SmallButton("Edit Falcon BMS User.cfg", null, primary = false) { File(dir, "Falcon BMS User.cfg").let { if (it.isFile) SystemTools.openInNotepad(it.path) else SystemTools.open(dir) } } }
            Bridge.picturesDir?.let { d -> SmallButton("Open screenshots folder", null, primary = false) { SystemTools.open(d) } }
            // somewhere to look when something went wrong and the window was gone before it could say so
            if (PcLog.file.isFile) SmallButton("Open the error log", null, primary = false) { SystemTools.openInNotepad(PcLog.file.path) }
        }
    }
}

/** What happened recently: connected devices and the log. */
@Composable
fun ActivityCard(status: PcStatus) {
    var expanded by remember { mutableStateOf(false) }
    val lines = remember(status) { BridgeLog.snapshot() }
    SectionCard("Activity", accent = Hud.TextDim, trailing = { Text(if (expanded) "Less" else "More", color = Hud.Amber, fontSize = 12.sp, modifier = Modifier.clickable { expanded = !expanded }) }) {
        if (status.devices.isEmpty()) Text("No devices in the last two minutes.", fontSize = 13.sp, color = Hud.TextDim)
        status.devices.forEach { d -> StatusRow(d.kind, "${d.address} · ${d.requests} requests", true, labelWidth = 150) }
        Spacer(Modifier.height(6.dp))
        (if (expanded) lines.takeLast(60) else lines.takeLast(6)).forEach {
            Text(it, style = LocalExtra.current.monoSmall, color = if (" WARN " in it) Hud.Amber else Hud.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun StartupCard() {
    val exe = AutoStart.exe
    // the registry is the record (Task Manager → Startup apps can turn it off too), read again whenever the card shows
    var withWindows by remember { mutableStateOf<AutoStart.State?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { withWindows = withContext(Dispatchers.IO) { AutoStart.state() } }
    SectionCard("Start-up and closing", accent = Hud.TextDim) {
        Toggle("Keep running in the tray when the window is closed", "Phones, tablets and browsers stay connected. Exit is below, and in the tray icon's menu.", PcConfig.closeToTray) { PcConfig.keepInTray(it) }
        Toggle(
            "Start with Windows",
            when {
                exe == null -> "Only the installed or unzipped program can do this, not one started from source."
                withWindows?.disabledInWindows == true -> "Turned off in Task Manager's Startup apps. Switch it on here to turn it back on."
                else -> "BMS Companion starts when you sign in to Windows, so your devices find it."
            },
            withWindows?.on == true, enabled = exe != null && withWindows != null,
        ) { on ->
            scope.launch {
                problem = withContext(Dispatchers.IO) { AutoStart.set(on) }
                withWindows = withContext(Dispatchers.IO) { AutoStart.state() }
            }
        }
        Toggle(
            "Start minimized",
            "The window opens minimized on the taskbar, every time BMS Companion starts. It serves your devices all the same.",
            PcConfig.startMinimized,
        ) { PcConfig.setStartMinimized(it) }
        problem?.let { Text(it, fontSize = 12.sp, color = Hud.Red) }
        Toggle(
            "Close when I enter 3D",
            if (PcConfig.readsBms) "For flying with the printed kneeboards alone: the program closes ten seconds after you enter the cockpit and frees its memory. It stays open while a tablet, phone, browser or VR board is connected, or the Planner has changes not saved."
            else "Only on the PC that runs Falcon BMS.",
            PcConfig.closeIn3D && PcConfig.readsBms, enabled = PcConfig.readsBms,
        ) { PcConfig.closeWhenIn3D(it) }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Exit BMS Companion", fontSize = 14.sp, color = Hud.Text)
                Text("Stops the program and its server. Phones, tablets and VR boards lose this PC until it is started again.", fontSize = 12.sp, color = Hud.TextDim)
            }
            Spacer(Modifier.width(12.dp))
            SmallButton("Exit", Icons.Default.PowerSettingsNew, primary = false, onClick = LocalPcActions.current.exit)
        }
    }
}

/** The edits of the Command section an exit now would lose, in a line; null for none. */
fun editsLost(): String? = com.bmscompanion.desktop.ui.command.CommandSession.doc?.takeIf { it.editing?.unsaved == true }
    ?.let { "${it.file.name} has edits in the Command section that are not saved: they are lost." }

/** What an exit now would cost, in a line to ask with; null when nobody would notice. */
suspend fun exitCosts(): String? = withContext(Dispatchers.IO) {
    val devices = PcServer.recentDevices().size
    val bms = Bridge.running && Bridge.info().bms.running
    val now = listOfNotNull(
        if (devices == 1) "1 device is connected" else if (devices > 1) "$devices devices are connected" else null,
        if (bms) "Falcon BMS is running" else null,
    )
    listOfNotNull(
        editsLost(),
        if (now.isEmpty()) null else now.joinToString(" and ") + ". Tablets, browsers and VR boards lose this PC until BMS Companion is started again.",
    ).joinToString("\n\n").ifEmpty { null }
}

@Composable
fun ExitDialog(costs: String, onExit: () -> Unit, onCancel: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onCancel,
        confirmButton = { SmallButton("Exit", null, primary = true, onClick = onExit) },
        dismissButton = { SmallButton("Cancel", null, primary = false, onClick = onCancel) },
        title = { Text("Exit BMS Companion?", color = Hud.Text, fontSize = 16.sp) },
        text = { Text(costs, color = Hud.TextDim, fontSize = 13.sp, lineHeight = 18.sp) },
        containerColor = Hud.Surface,
    )
}

/**
 * What to do when the window is slow.
 *
 * Two levers, in the order worth trying them. The renderer is the one that turns a slide show back into a window on
 * an older graphics chip, and it costs a restart because Skia builds its context with the first window. Sparing the
 * machine costs nothing and takes effect at once, so it is offered underneath rather than instead.
 */
@Composable
fun GraphicsCard() {
    var chosen by remember { mutableStateOf(PcConfig.renderer) }
    SectionCard("Graphics", accent = Hud.TextDim) {
        Text(
            "If the window is slow, jerky or a slide show, this is the setting to change — an older graphics chip " +
                "often has no Direct3D 12 driver, and then every frame is drawn on the processor instead.",
            fontSize = 12.sp, color = Hud.TextDim,
        )
        Spacer(Modifier.height(8.dp))
        for (r in PcRenderer.entries) {
            Row(
                Modifier.fillMaxWidth().clip(hudRound(8))
                    .clickable { chosen = r; PcConfig.useRenderer(r) }.padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(chosen == r, { chosen = r; PcConfig.useRenderer(r) }, colors = RadioButtonDefaults.colors(selectedColor = Hud.Amber))
                Column(Modifier.weight(1f)) {
                    Text(r.label, fontSize = 14.sp, color = Hud.Text)
                    Text(r.note, fontSize = 12.sp, color = Hud.TextDim)
                }
            }
        }
        if (chosen != PcConfig.rendererInUse) {
            Text(
                "Close and start BMS Companion again for this to take effect.",
                fontSize = 12.sp, color = Hud.Amber, modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        Toggle(
            "Go easy on this machine",
            "Reads the jet once a second instead of four times. Everything still works; the map just redraws less often.",
            Perf.easy,
        ) { Perf.goEasy(it) }
    }
}

/** Connection status in one glance (app mode Setup). */
@Composable
fun PcStatusCard(status: PcStatus) {
    val state by MissionLink.state.collectAsState()
    SectionCard("Status", accent = Hud.Green) {
        StatusRow(
            "Data",
            when (val st = state) {
                is LinkState.Online -> if (PcConfig.readsBms) "reading Falcon BMS on this PC" else "connected to ${st.host}"
                is LinkState.Offline -> st.reason
                LinkState.Connecting -> "connecting…"
                LinkState.Idle -> if (PcConfig.readsBms) "starting…" else "choose the BMS PC below"
            },
            state is LinkState.Online,
        )
        MissionLink.info.collectAsState().value?.let { i ->
            StatusRow("Falcon BMS", when { i.bms.running -> "running ${i.bms.version ?: ""} · ${if (i.bms.flying) "3D" else "UI"}"; i.bms.installed -> "installed, not running"; else -> "not found" } +
                (i.bms.install?.takeIf { i.bms.installs > 1 }?.let { " · $it" } ?: ""), i.bms.running)
            StatusRow("Briefing", if (i.briefing.available) "printed ${i.briefing.generated ?: ""}" else "not printed yet", i.briefing.available)
            StatusRow("Live traffic", if (i.tacview.connected && i.tacview.objects > 0) "on · ${i.tacview.objects} objects" else if (i.tacview.enabled) "standby" else "off", i.tacview.connected && i.tacview.objects > 0)
        }
        StatusRow("Devices", if (status.devices.isEmpty()) "none connected" else status.devices.joinToString { "${it.kind} ${it.address}" }, status.devices.isNotEmpty())
    }
}

/** How the last update ended, one quiet line. */
@Composable
private fun LastUpdate(r: UpdateResult) {
    Text(r.text, fontSize = 13.sp, color = if (r.ok) Hud.TextDim else Hud.Caution)
}

/**
 * Whether a newer BMS Companion is out, on the server page.
 *
 * The server page is where a PC that only serves devices spends its life, and it is the one page that pilot will
 * see for months. The full About page has the release notes and does the installing; this says there is something
 * to read, and gets out of the way when there is not.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdateCard(onOpenAbout: (() -> Unit)? = null) {
    val state by Updates.state.collectAsState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { Updates.check() }
    val latest = state.latest
    val last = state.last
    if (latest == null) {
        if (last != null) SectionCard("Updates", accent = if (last.ok) Hud.Green else Hud.Caution) { LastUpdate(last) }
        return
    }
    val progress = state.progress
    val busy = progress != null && progress.stage in setOf(Progress.Stage.DOWNLOADING, Progress.Stage.VERIFYING, Progress.Stage.INSTALLING)

    SectionCard("BMS Companion ${latest.version} is available", accent = Hud.Green) {
        Text(
            "You are running ${AppVersion.NAME}" +
                (if (state.newer.size > 1) ", ${state.newer.size} releases behind" else "") +
                (latest.date.takeIf { it.isNotBlank() }?.let { " · released $it" } ?: "") + ".",
            fontSize = 13.sp, color = Hud.Text,
        )
        progress?.let {
            Spacer(Modifier.height(6.dp))
            // how much, how fast, how long: the bar without the numbers tells a pilot nothing useful
            it.fraction?.let { f ->
                Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Hud.Surface3)) {
                    Box(Modifier.fillMaxWidth(f.coerceIn(0f, 1f)).height(5.dp).background(Hud.Cyan))
                }
                Spacer(Modifier.height(4.dp))
            }
            Text(it.text, fontSize = 12.sp, color = if (it.stage == Progress.Stage.FAILED) Hud.Red else Hud.Cyan)
        }
        last?.let { Spacer(Modifier.height(6.dp)); LastUpdate(it) }
        val byHand = Updates.byHand(latest)
        Updates.installer?.how?.let { Spacer(Modifier.height(6.dp)); Text(it, fontSize = 12.sp, color = Hud.TextDim) }
        if (byHand != null && state.latestDownloaded && progress == null) { Spacer(Modifier.height(6.dp)); Text("Downloaded. $byHand", fontSize = 12.sp, color = Hud.TextDim) }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!busy && !(byHand != null && state.latestDownloaded))
                SmallButton(if (byHand == null) "Download and install" else "Download", null, primary = true) { Updates.startUpdate(latest) }
            if (!busy && state.latestDownloaded && (byHand != null || progress?.stage == Progress.Stage.FAILED))
                SmallButton("Open folder", null, primary = byHand != null) { Updates.showFile(latest) }
            if (onOpenAbout != null) SmallButton("What's new", null, primary = false, onClick = onOpenAbout)
            SmallButton("Release page", null, primary = false) { SystemTools.openUrl(AppVersion.RELEASES) }
        }
    }
}
