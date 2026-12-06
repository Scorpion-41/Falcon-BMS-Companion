package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.components.quietKey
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.mission.HostileContacts
import com.bmscompanion.app.data.mission.IcpKeys
import com.bmscompanion.app.data.mission.IcpKeysState
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra
import kotlinx.coroutines.launch

/**
 * **Opt-in features** (after 1.4.4), on all three Setup pages: every switch that turns on something the app does not do
 * until asked, in one place. Two are this device's own (the AWACS page, the Config section; prefs, carried by
 * MissionSync like the rest), three are kept on the PC for every device and VR board (hostile contacts from the live
 * feed, the pen on the VR boards, the ICP keys for the wind triangle — `PcOptIns`, `TacviewStatus.hostiles`), and greyed
 * with a line while no PC is linked. Each row says which.
 */
@Composable
fun OptInCard() {
    val info by MissionLink.info.collectAsState()
    val link by MissionLink.state.collectAsState()
    val linked = link is LinkState.Online && info != null
    val scope = rememberCoroutineScope()
    var said by remember { mutableStateOf<String?>(null) }
    var assigning by remember { mutableStateOf(false) }
    SectionCard("Opt-in features", accent = Hud.Amber) {
        Text(
            "Off until you turn them on.",
            color = Hud.TextDim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 10.dp),
        )
        OptInRow(
            "Show the AWACS page", THIS_DEVICE,
            "A GCI station: the whole picture, ranges and bearings between contacts, and the calls to read out. " +
                "The Dashboard's Picture card covers the everyday need.",
            MissionTabPrefs.showAwacs,
        ) { MissionTabPrefs.showAwacs = it }
        OptRule()
        OptInRow(
            "Show the Config section", THIS_DEVICE,
            "Falcon BMS's own settings files, with what every line does and three profiles to switch between. " +
                "It writes into the BMS folder, and copies your file before it changes anything.",
            MissionTabPrefs.showConfig,
        ) { MissionTabPrefs.showConfig = it }
        OptRule()
        OptInRow(HostileContacts.TITLE, EVERY_DEVICE, HostileContacts.LINE, HostileContacts.on(info), linked) {
            MissionLink.setHostiles(it)
        }
        OptRule()
        OptInRow(
            "Pen on the VR boards (experimental)", EVERY_DEVICE,
            "A pen button at each VR board's bottom left switches OpenKneeboard to drawing on the board with your VR " +
                "cursor or tablet pen. One page turn hands the board back and turns the page. The drawings are " +
                "OpenKneeboard's and stay with its pages until the board lays out new ones (a new mission, a page " +
                "count that changes). OpenKneeboard 1.9 or later.",
            info?.optIns?.vrPen == true, linked,
        ) { on -> scope.launch { said = MissionLink.setOptIn("vrPen", on).error } }
        OptRule()
        val icpOn = info?.optIns?.icpKeys == true
        OptInRow(IcpKeys.TITLE, EVERY_DEVICE, IcpKeys.LINE, icpOn, linked) { on ->
            scope.launch { said = MissionLink.setOptIn("icpKeys", on).error }
        }
        if (icpOn) {
            Text(IcpKeys.BMS_SEES, color = Hud.Amber, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            Text(
                "Assign keys…",
                Modifier.padding(top = 8.dp).quietKey()
                    .clickable(enabled = linked) { assigning = true }.padding(horizontal = 12.dp, vertical = 6.dp),
                color = if (linked) Hud.Text else Hud.TextDim, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
            )
        }
        if (!linked) Text(
            "Connect to BMS Companion on the PC to change the switches marked every device: they are kept there.",
            color = Hud.Amber, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp),
        )
        said?.let { Text(it, color = Hud.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
    }
    if (assigning) IcpAssignDialog { assigning = false }
}

private const val THIS_DEVICE = "this device"
private const val EVERY_DEVICE = "every device"

@Composable
private fun OptInRow(title: String, scope: String, line: String, on: Boolean, enabled: Boolean = true, set: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Hud.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                Text(
                    scope.uppercase(),
                    Modifier.clip(RoundedCornerShape(4.dp)).background(Hud.Surface2).padding(horizontal = 5.dp, vertical = 1.dp),
                    color = Hud.TextDim, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                )
            }
            Text(line, color = Hud.TextDim, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        com.bmscompanion.app.ui.components.PanelSwitch(checked = on, onCheckedChange = set, enabled = enabled)
    }
}

@Composable
private fun OptRule() {
    Spacer(Modifier.height(12.dp))
    Box(Modifier.fillMaxWidth().height(1.dp).background(Hud.Outline.copy(alpha = 0.5f)))
    Spacer(Modifier.height(12.dp))
}

/**
 * The ICP keys and what presses each: Assign waits on the PC for the next key or joystick button (Escape on the PC's
 * keyboard cancels), ✕ takes one away. Kept on the PC (`BridgeSettings.IcpBindings`).
 */
@Composable
fun IcpAssignDialog(onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<IcpKeysState?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var learning by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        val a = MissionLink.icpKeys(-1, false)
        state = a.value
        error = a.error
    }
    AlertDialog(
        onDismissRequest = { if (learning == null) onClose() },
        title = { Text("ICP keys") },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Assign, then press the key or joystick button on the PC. Escape on the PC's keyboard cancels.",
                    color = Hud.TextDim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp),
                )
                for (k in IcpKeys.KEYS) {
                    val b = state?.bindings?.firstOrNull { it.key == k }
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(IcpKeys.name(k), Modifier.width(78.dp), color = Hud.Text, style = LocalExtra.current.mono, fontWeight = FontWeight.Bold)
                        Text(
                            when {
                                learning == k -> "Press it now…"
                                b != null -> b.label
                                else -> "—"
                            },
                            Modifier.weight(1f), color = if (learning == k) Hud.Amber else if (b != null) Hud.Text else Hud.TextDim,
                            fontSize = 13.sp, maxLines = 1,
                        )
                        TextButton(enabled = learning == null && state != null, onClick = {
                            learning = k
                            scope.launch {
                                val a = MissionLink.icpLearn(k)
                                a.value?.let { state = it }
                                error = a.error ?: a.value?.let { v -> v.note.takeIf { v.learned == null } }
                                learning = null
                            }
                        }) { Text("Assign") }
                        if (b != null) TextButton(enabled = learning == null, onClick = {
                            scope.launch { MissionLink.icpClear(k).let { a -> a.value?.let { state = it }; error = a.error } }
                        }) { Text("✕") }
                    }
                }
                state?.note?.let { Text(it, color = Hud.Amber, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
                error?.let { Text(it, color = Hud.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
                Text(IcpKeys.BMS_SEES, color = Hud.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { TextButton(enabled = learning == null, onClick = onClose) { Text("Done") } },
        dismissButton = {
            TextButton(enabled = learning == null && state?.bindings?.isNotEmpty() == true, onClick = {
                scope.launch { MissionLink.icpClear("all").let { a -> a.value?.let { state = it }; error = a.error } }
            }) { Text("Clear all") }
        },
    )
}
