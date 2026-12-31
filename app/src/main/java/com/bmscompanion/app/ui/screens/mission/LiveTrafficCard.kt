package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.theme.hudGround
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.components.Lamp
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.screens.SetupAnchor
import com.bmscompanion.app.ui.screens.SetupAnchored
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra
import com.bmscompanion.app.ui.theme.Mono

/**
 * Live traffic on Setup › Falcon BMS for a device that is not the BMS PC (the PC's own window has the checklist's step):
 * what the PC sees of BMS's ACMI stream and the things that turn it on. The map's NO LIVE TRAFFIC notice opens
 * Setup here ([SetupAnchor.LIVE_TRAFFIC]).
 */
@Composable
fun LiveTrafficCard() {
    val info by MissionLink.info.collectAsState()
    val t = info?.tacview
    SetupAnchored(SetupAnchor.LIVE_TRAFFIC) {
        SectionCard("Live traffic") {
            Text(
                "Other aircraft on the maps and the AWACS page come from BMS's ACMI stream, read by the PC.",
                style = MaterialTheme.typography.bodyMedium, color = Hud.TextDim,
            )
            Spacer(Modifier.padding(top = 6.dp))
            if (t == null) {
                TrafficLamp("Stream", "NOT LINKED", Hud.TextFaint, lit = false)
            } else {
                val cfg = t.realTime
                TrafficLamp(
                    "Telemetry in the cfg",
                    if (cfg == true) "ON" else if (cfg == false) "OFF" else "UNKNOWN",
                    if (cfg == true) Hud.Green else if (cfg == false) Hud.Caution else Hud.TextFaint,
                    lit = cfg != null,
                )
                t.launcherAcmi?.let { on ->
                    // off is no fault: F in 3D records all the same
                    TrafficLamp("ACMI Recording in the Launcher", if (on) "ON" else "OFF", if (on) Hud.Green else Hud.TextFaint, lit = on)
                }
                val state = if (!t.enabled) "OFF ON THE PC" else if (t.connected && t.objects > 0) "ON · ${t.objects} OBJECTS" else "STANDBY"
                TrafficLamp("Stream", state, if (t.connected && t.objects > 0) Hud.Green else Hud.TextFaint, lit = t.enabled && t.connected && t.objects > 0)
            }
            Spacer(Modifier.padding(top = 6.dp))
            Text(
                "1  In Falcon BMS User.cfg on the BMS PC, then restart BMS:", style = MaterialTheme.typography.bodyMedium, color = Hud.Text,
            )
            Text(
                "set g_bTacviewRealTime 1",
                Modifier.fillMaxWidth().padding(vertical = 6.dp).border(1.dp, Hud.Outline, RoundedCornerShape(2.dp)).hudGround().padding(10.dp),
                fontFamily = Mono, fontSize = 13.sp, color = Hud.Text,
            )
            Text(
                "2  Switch on ACMI Recording in the BMS Launcher (Display & Output), or press F in 3D: BMS streams traffic only while it records.",
                style = MaterialTheme.typography.bodyMedium, color = Hud.Text,
            )
        }
    }
}

@Composable
private fun TrafficLamp(label: String, state: String, ink: Color, lit: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Lamp(ink, on = lit)
        Spacer(Modifier.width(8.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = Hud.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(8.dp))
        Text(state, style = LocalExtra.current.legend.copy(fontSize = 12.5.sp), color = if (lit) Hud.Text else Hud.TextDim, maxLines = 1, softWrap = false)
    }
}
