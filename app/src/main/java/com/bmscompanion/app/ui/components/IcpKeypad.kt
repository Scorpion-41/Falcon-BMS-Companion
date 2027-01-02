package com.bmscompanion.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.bmscompanion.app.data.mission.MissionLink
import kotlinx.coroutines.delay

/**
 * The pilot's ICP keypad, for a page that takes it (the wind triangle; after 1.4.4, opt-in `PcOptIns.icpKeys`): while
 * this is composed and the opt-in is on it asks the PC for the presses a few times a second (`GET /api/icpkeys`, which
 * also keeps the PC reading the keys) and hands each to [onPress] — one of `IcpKeys.KEYS`. The first answer only sets
 * where to start, so a press made before the page opened is never typed. Answers whether the keypad is on.
 */
@Composable
fun IcpKeypadListener(onPress: (String) -> Unit): Boolean {
    val info by MissionLink.info.collectAsState()
    val on = info?.optIns?.icpKeys == true
    val handler by rememberUpdatedState(onPress)
    LaunchedEffect(on) {
        if (!on) return@LaunchedEffect
        var since = -1L
        while (true) {
            com.bmscompanion.app.data.AppVisible.await()
            val v = MissionLink.icpKeys(since, watch = true).value
            if (v != null) {
                if (since >= 0) v.presses.forEach { handler(it.key) }
                since = v.last
            }
            delay(if (v == null) 2_000 else 120)
        }
    }
    return on
}
