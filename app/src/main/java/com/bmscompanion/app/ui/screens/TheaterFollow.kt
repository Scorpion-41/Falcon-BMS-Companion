package com.bmscompanion.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.screens.mission.resolveTheater

/**
 * Reference follows the theater Falcon BMS is set to (review #13). While this device is linked and the pilot has not
 * pinned a theater (`Repo.followBms`, pref `theater_follow`, this device's own), [Repo.selectedTheater] is the bundled
 * main theater of BMS's (`BmsStatus.theater`, the registry's `curTheater`), and [Repo.bmsTheater] says so for the
 * pickers' "· BMS". Without a link, or once pinned, it is the pinned one (pref `theater`). Drawn once, in `AppRoot`.
 */
@Composable
fun TheaterFollow() {
    val info by MissionLink.info.collectAsState()
    val link by MissionLink.state.collectAsState()
    val follow = Repo.followBms.value
    val name = info?.bms?.theater?.takeIf { link is LinkState.Online && it.isNotBlank() }
    LaunchedEffect(follow, name, com.bmscompanion.app.ui.screens.mission.ImportedTheaters.version) {
        val id = if (!follow || name == null) null else runCatching {
            val all = Repo.index().theaters
            resolveTheater(all, name)?.let { t -> if (t.primary) t.id else t.mainTheater ?: t.id }
        }.getOrNull()
        // a pick made meanwhile pins (follow off): never put BMS's back over it
        if (!Repo.followBms.value) return@LaunchedEffect
        Repo.bmsTheater.value = id
        val want = id ?: Repo.pinnedTheater
        if (Repo.selectedTheater.value != want) Repo.selectedTheater.value = want
    }
}
