package com.bmscompanion.app.data.mission

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.bmscompanion.app.data.AppVisible
import com.bmscompanion.app.data.Perf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** How often a page needs the jet's own figures and the traffic (`/api/live`, `/api/contacts`). */
enum class LiveNeed {
    /** not at all: Home, Setup, Reference, a board of print */
    NONE,
    /** once a second: a page with a clock, a fuel figure or a frequency on it */
    SLOW,
    /** four times a second: a map, an instrument, the jet on a taxiway */
    FULL,
}

/**
 * The pace of the link's readings. Every page that is shown keeps the link up (`MissionLink.acquire`), which asks the PC's
 * `/api/info` every two seconds; what it needs of the jet on top it says with [LiveWanted], and the link reads the live
 * data for the page that needs it most: four readings a second cost a phone its radio, a tablet its battery and the BMS PC a
 * part of a processor, and most pages show nothing that moves. A page that needs more than the one before it gets its
 * first reading at once. Nothing is read while nobody can see the app ([AppVisible]).
 */
object LivePace {
    private val counts = IntArray(LiveNeed.entries.size)
    private val need = MutableStateFlow(LiveNeed.NONE)
    val now: LiveNeed get() = need.value

    /** The developer checks read the live data whatever page is drawn. */
    fun always() { want(LiveNeed.FULL) }

    internal fun want(n: LiveNeed) { counts[n.ordinal]++; settle() }
    internal fun drop(n: LiveNeed) { counts[n.ordinal] = (counts[n.ordinal] - 1).coerceAtLeast(0); settle() }
    private fun settle() { need.value = LiveNeed.entries.last { it == LiveNeed.NONE || counts[it.ordinal] > 0 } }

    /** Waits [ms]; true, at once, when a page needs more than [at] before that. */
    private suspend fun rest(ms: Long, at: LiveNeed): Boolean = withTimeoutOrNull(ms) { need.first { it > at } } != null

    private var tick = 0L

    /** About two seconds of readings between two looks at `/api/info`. [fast]: contacts twice a second (the AWACS page). */
    suspend fun round(fast: () -> Boolean, live: suspend () -> Unit, contacts: suspend () -> Unit) {
        val at = need.value
        if (at == LiveNeed.NONE) { rest(2000, at); return }
        if (at == LiveNeed.SLOW) {
            live(); contacts()
            if (rest(1000, at) || !AppVisible.on) return
            live()
            rest(1000, at)
            return
        }
        repeat(Perf.livePerRound) {
            if (!AppVisible.on) return
            live()
            // one contact reading to every four live ones at full rate, every other one when the machine is being spared
            if (tick % (if (fast() || Perf.easy) 2L else 4L) == 0L) contacts()
            tick++
            delay(Perf.liveMs)
        }
    }
}

/** What the page that calls it needs of the live data while it is shown. */
@Composable
fun LiveWanted(need: LiveNeed) {
    DisposableEffect(need) {
        LivePace.want(need)
        onDispose { LivePace.drop(need) }
    }
}
