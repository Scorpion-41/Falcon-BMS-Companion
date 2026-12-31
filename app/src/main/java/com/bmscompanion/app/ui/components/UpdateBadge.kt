package com.bmscompanion.app.ui.components

import com.bmscompanion.app.ui.theme.hudPlate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.SystemUpdate
import com.bmscompanion.app.data.update.Updates
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.ink

/**
 * Says a newer version is out, and which one.
 *
 * The app asks GitHub once when it starts and says nothing unless there is something to say — no dialog, no
 * interruption while a pilot is getting ready to fly. When there is, this appears in the corner and on the About
 * card, and leads to the page that downloads it.
 */
@Composable
fun UpdateBadge(onClick: () -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    val state by Updates.state.collectAsState()
    val version = state.latest?.version ?: return
    Row(
        modifier
            .clip(RoundedCornerShape(3.dp))
            .border(1.dp, Hud.Amber.ink(0.8f), RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        androidx.compose.foundation.layout.Box(Modifier.size(8.dp).clip(CircleShape).background(Hud.Amber))
        Text(
            if (compact) version else "Update $version",
            color = Hud.Amber,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * The corner's small icon (1.4.5): a round amber button with the update arrow and a dot, shown on every page only while
 * a newer version is out; a press opens About, whose first card downloads it. The version is said to a screen reader.
 */
@Composable
fun UpdateIcon(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val state by Updates.state.collectAsState()
    val version = state.latest?.version ?: return
    val words = "BMS Companion $version is out: open About to update"
    androidx.compose.foundation.layout.Box(
        modifier.size(34.dp).clip(CircleShape).hudPlate()
            .border(1.5.dp, Hud.Amber, CircleShape)
            .clickable(onClickLabel = words, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(
            androidx.compose.material.icons.Icons.Default.SystemUpdate, contentDescription = words,
            tint = Hud.Amber, modifier = Modifier.size(18.dp),
        )
        androidx.compose.foundation.layout.Box(
            Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp).size(8.dp).clip(CircleShape).background(Hud.Red),
        )
    }
}

/** The same thing as a bare dot, for sitting on top of something that already has a label. */
@Composable
fun UpdateDot(modifier: Modifier = Modifier) {
    val state by Updates.state.collectAsState()
    if (!state.available) return
    androidx.compose.foundation.layout.Box(modifier.size(9.dp).clip(CircleShape).background(Hud.Amber))
}
