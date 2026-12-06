package com.bmscompanion.app.ui.screens.mission

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.MissionLink

/**
 * The theaters imported on the BMS PC (after 1.4.4, Setup → Theaters) as this device sees them: [version] changes
 * after the device's data took a new import or a removal, so the screens listing theaters read the index again
 * (`produceState(…, ImportedTheaters.version)`).
 */
object ImportedTheaters {
    var version by mutableIntStateOf(0)
        private set

    internal fun changed() { version++ }
}

/** Watches the PC's import stamp (`BridgeInfo.importedTheaters`) and brings this device's data up to it. In `AppRoot`. */
@Composable
fun ImportedTheatersWatcher() {
    val info by MissionLink.info.collectAsState()
    val stamp = info?.importedTheaters
    LaunchedEffect(stamp) {
        if (stamp == null) return@LaunchedEffect
        Repo.importedStamp(stamp)
        ImportedTheaters.changed()
    }
}
