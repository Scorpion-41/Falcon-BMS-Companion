package com.bmscompanion.app.ui.screens.mission

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.mission.HostileContacts
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.theme.Hud

/**
 * Whether the PC sends hostile contacts from the live feed ([HostileContacts]; off by default). Every page that shows
 * the enemy from the feed asks this, and says [HostileContacts.OFF] rather than "none" while it is off.
 */
@Composable
fun rememberHostilesOn(): Boolean {
    val info by MissionLink.info.collectAsState()
    return HostileContacts.on(info)
}
