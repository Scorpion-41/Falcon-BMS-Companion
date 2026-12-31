package com.bmscompanion.app.data.wdp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.bmscompanion.app.data.Aircraft
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.Weapon
import com.bmscompanion.app.data.mission.MissionLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.TimeSource

// What the pilot's own Falcon BMS says its jets carry: GET /api/stores (docs/PROTOCOL.md, "Stores from the PC's Falcon
// BMS"). The bundled aircraft, stores and racks are BMS's as it ships; a pilot who added a weapon, changed what a
// station takes or what a store weighs flies those, and the Loadout window, the Performance page, the Hangar and the
// Briefing's drag figures now say the same. The PC sends only what differs from the bundled data, so an untouched
// install gives exactly the bundled figures; without a PC, or with an older one, the bundled data stands.

/**
 * `GET /api/stores?theater=<app theater id>` (1.5.1). Read from the class tables BMS flies the theater on, as the
 * extractor reads them. [aircraft] the jets the bundled list lacks or whose variant in this theater differs (each with
 * only this theater's variants); [weapons] the stores the bundled list lacks; [figures] `[lb, drag, strength]` of every
 * store whose figures here are not the bundled store's own; [racks] this theater's pylons, racks and conformal tanks,
 * only when they differ from the bundled ones.
 */
@Serializable
class LiveStoresAnswer(
    val theaterId: String = "",
    val theater: String = "",
    val aircraft: List<Aircraft> = emptyList(),
    val weapons: List<Weapon> = emptyList(),
    val figures: Map<String, List<Double>> = emptyMap(),
    val racks: PerformanceLoadout.Racks? = null,
) {
    /** The pilot's files hold jets, stores or racks the app does not ship ([figures] alone are BMS's own theater differences). */
    val changed: Boolean get() = aircraft.isNotEmpty() || weapons.isNotEmpty() || racks != null
}

/** The aircraft, stores and racks a loadout is worked out from; [fromBms] when the PC's Falcon BMS answered for the theater. */
class StoreTables(val aircraft: List<Aircraft>, val weapons: Map<String, Weapon>, val racks: PerformanceLoadout.Racks, val fromBms: Boolean, val added: Int = 0) {
    /** The one line the pages show: where the stores come from. */
    val source: String get() = when {
        !fromBms -> "Built-in list (no link to the BMS PC)"
        added > 0 -> "From your BMS · $added ${if (added == 1) "store" else "stores"} the app does not ship"
        else -> "From your BMS"
    }
}

object LiveStores {
    /** Off in the developer checks (SelfTest), which hold the bundled data against WDP and BMS themselves. */
    var enabled = true

    /** Bumped when an answer that changes the tables arrives: a page keyed on it loads them again. */
    var version by mutableIntStateOf(0)
        private set

    private const val FRESH_MS = 60_000L
    private const val RETRY_MS = 60_000L
    private val clock = TimeSource.Monotonic.markNow()
    private fun now(): Long = clock.elapsedNow().inWholeMilliseconds
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    private class Entry(val host: String?, val at: Long, val text: String?, val answer: LiveStoresAnswer?, val job: Deferred<LiveStoresAnswer?>?)
    private val entries = HashMap<String, Entry>()

    /**
     * The tables of [theaterId]: the bundled ones with the PC's answer laid over them. Waits at most [waitMs] for the
     * PC's first answer; a later one bumps [version]. Never throws.
     */
    suspend fun tables(theaterId: String?, waitMs: Long = 1500): StoreTables {
        val live = if (!enabled || theaterId.isNullOrEmpty()) null else try { answerFor(theaterId, waitMs) } catch (e: kotlin.coroutines.cancellation.CancellationException) { throw e } catch (_: Throwable) { null }
        return merge(Repo.aircraft(), Repo.weaponMap(), PerformanceLoadout.loadRacks(), live)
    }

    /** Pure: the bundled tables with [live] over them. */
    fun merge(aircraft: List<Aircraft>, weapons: Map<String, Weapon>, racks: PerformanceLoadout.Racks, live: LiveStoresAnswer?): StoreTables {
        if (live == null) return StoreTables(aircraft, weapons, racks, false)
        val t = live.theaterId
        val over = live.aircraft.associateBy { it.key }
        val known = aircraft.map { it.key }.toSet()
        val ac = if (over.isEmpty()) aircraft else aircraft.map { a ->
            val l = over[a.key] ?: return@map a
            // this theater's variants are the pilot's; the other theaters keep the bundled ones
            a.copy(variants = l.variants + a.variants.mapNotNull { v ->
                if (t !in v.theaters) v else v.copy(theaters = v.theaters - t).takeIf { it.theaters.isNotEmpty() }
            })
        } + live.aircraft.filter { it.key !in known }
        val w = if (live.weapons.isEmpty()) weapons else weapons + live.weapons.associateBy { it.key }
        val figures = live.figures.mapNotNull { (k, v) -> if (v.size >= 3) k to PerformanceLoadout.Figures(v[0], v[1], v[2]) else null }.toMap()
        return StoreTables(ac, w, racks.withLive(t, live.racks, figures), true, live.weapons.count { it.key !in weapons })
    }

    private suspend fun answerFor(theaterId: String, waitMs: Long): LiveStoresAnswer? {
        val host = MissionLink.host
        val t = now()
        val (have, job) = lock.withLock {
            val e = entries[theaterId]?.takeIf { it.host == host }
            val running = e?.job?.takeIf { it.isActive }
            val due = e == null || (running == null && t - e.at >= (if (e.answer != null) FRESH_MS else RETRY_MS))
            val j = if (due) scope.async { ask(theaterId, host, e) }.also { entries[theaterId] = Entry(host, t, e?.text, e?.answer, it) } else running
            e?.answer to j
        }
        if (have != null) return have
        return withTimeoutOrNull(waitMs) { job?.await() }
    }

    private suspend fun ask(theaterId: String, host: String?, before: Entry?): LiveStoresAnswer? {
        val text = try { MissionLink.fetchBytes("/api/stores?theater=$theaterId", timeoutMs = 60_000)?.decodeToString() } catch (_: Throwable) { null }
        val same = text != null && text == before?.text
        val got = if (same) before?.answer else try { text?.let { json.decodeFromString(LiveStoresAnswer.serializer(), it) }?.takeIf { it.theaterId == theaterId } } catch (_: Throwable) { null }
        lock.withLock { entries[theaterId] = Entry(host, now(), if (got != null) text else before?.text, got ?: before?.answer, null) }
        if (got != null && !same) version++
        return got
    }
}
