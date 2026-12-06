package com.bmscompanion.app.data.mission

import com.bmscompanion.app.data.AirportSet
import com.bmscompanion.app.data.Freqs
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.Tacan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.time.TimeSource

// A theater's airfield radios as the PC's Falcon BMS has them now: GET /api/campaign/stations (docs/PROTOCOL.md,
// "Airfield radios from the PC"). The bundled airports carry `Stations+Ils.dat` as it was when the data was extracted;
// pilots edit that file (an approach frequency changed for playability), and WDP read it live. So while a device can
// reach the PC, every airport set the app loads (`Repo.airportSet`, all three copies) is laid over with the PC's file:
// the radios, the TACAN and each runway end's ILS. Without a PC, or with an older one (404), the bundled data stands.

/**
 * `GET /api/campaign/stations?theater=<app ids, comma separated>[&set=<airport set id>]` (added by the PC in 1.4.5):
 * every station line of the theater's `<campaigndir>\Stations+Ils.dat` whose campaign id is an objective of the theater,
 * read as the extractor reads it (`tools/extractor/src/airports.mjs`: `parseStations`, `stationFor`, `ilsEnds`).
 * [theater] is the BMS theater whose file was read (its definition's name), [theaterId] the app's id for it, [file] the
 * file relative to the BMS folder and [modified] its time.
 */
@Serializable
data class CampStations(
    val theater: String = "",
    val theaterId: String = "",
    val file: String = "",
    val modified: Long = 0,
    val stations: List<CampStation> = emptyList(),
)

/**
 * One objective's station line. [tacan] is the line's own (null when the line gives none: channel 0, or BMS's
 * placeholder channel 1 with range 0), its range as written (0 = none); [freqs] the radios as the app shows them
 * ("292.30", "251.250"); [ils] the four ILS slots as written ("108.10", null for 0). [ends] are the objective's runway
 * headers (point header type 1) with the ILS slot each one's end gets by the sim's rule (`ilsEnds`): [CampStationEnd.rwy]
 * its RunwayNumber, [CampStationEnd.hdg] its course as the bundled airport's `headingTrue` rounds it. Empty when the PC
 * could not read the objective's data — the app then keeps the bundled ILS.
 */
@Serializable
data class CampStation(
    val campId: Int = 0,
    val label: String? = null,
    val tacan: Tacan? = null,
    val freqs: Freqs = Freqs(),
    val ils: List<String?> = emptyList(),
    val ends: List<CampStationEnd> = emptyList(),
)

@Serializable
data class CampStationEnd(val rwy: Int = 0, val hdg: Double = 0.0, val ils: String? = null)

/**
 * The live overlay. [apply] is called by every `Repo.airportSet`: with an answer for that set it returns the set laid
 * over with it ([patch]); without one it starts asking the PC and waits at most [WAIT_MS] (not at all while the link is
 * known to be down), so a page never hangs on an absent PC. An answer is kept per set and asked again in the background
 * once it is [FRESH_MS] old; a refusal or no answer is asked again after [RETRY_MS]. Nothing here throws.
 */
object LiveStations {
    /** Off in the developer checks (SelfTest), which compare the bundled data with BMS's files themselves. */
    var enabled = true

    const val WAIT_MS = 1500L
    const val FRESH_MS = 30_000L
    const val RETRY_MS = 60_000L

    /** A TACAN navaid within this of a field gives the field its TACAN when the field's own line has none (the extractor's 4 nm). */
    const val NAVAID_FT = 6076.0 * 4

    private val clock = TimeSource.Monotonic.markNow()
    private fun now(): Long = clock.elapsedNow().inWholeMilliseconds
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()

    private class Entry(val host: String?, val at: Long, val answer: CampStations?, val job: Deferred<CampStations?>?)
    private val entries = HashMap<String, Entry>()
    private val patched = HashMap<String, Triple<AirportSet, CampStations, AirportSet>>()

    /** [set] (the bundled airport set [setId]) laid over with the PC's `Stations+Ils.dat`, or [set] itself. */
    suspend fun apply(setId: String, set: AirportSet): AirportSet {
        if (!enabled || setId.isEmpty() || set.airports.isEmpty()) return set
        val live = try { answerFor(setId) } catch (_: Throwable) { null } ?: return set
        return try {
            lock.withLock {
                patched[setId]?.let { (b, l, p) -> if (b === set && l === live) return@withLock p }
                patch(set, live).also { patched[setId] = Triple(set, live, it) }
            }
        } catch (_: Throwable) { set }
    }

    /** Forgets every answer (another PC, another install): the next [apply] asks again. */
    suspend fun forget() = lock.withLock { entries.clear(); patched.clear() }

    private suspend fun answerFor(setId: String): CampStations? {
        val host = MissionLink.host
        val t = now()
        val (have, job) = lock.withLock {
            val e = entries[setId]?.takeIf { it.host == host }
            val running = e?.job?.takeIf { it.isActive }
            val due = e == null || (running == null && t - e.at >= (if (e.answer != null) FRESH_MS else RETRY_MS))
            val before = e?.answer
            val j = if (due) scope.async {
                val got = try { fetch(setId) } catch (_: Throwable) { null }
                // a PC that stops answering keeps its last answer (its file as it was); a refusal with none keeps none
                lock.withLock { entries[setId] = Entry(host, now(), got ?: before, null) }
                got
            }.also { entries[setId] = Entry(host, t, before, it) } else running
            before to j
        }
        if (have != null) return have
        if (job == null) return null
        // the link known to be down: do not hold the page; the answer is taken next time
        if (MissionLink.state.value is LinkState.Offline) return null
        return withTimeoutOrNull(WAIT_MS) { job.await() }
    }

    private suspend fun fetch(setId: String): CampStations? {
        val ids = runCatching { Repo.index().theaters.filter { it.airportSet == setId }.map { it.id } }.getOrDefault(emptyList())
        val a = MissionLink.campaignStations(ids, setId)
        return a.value?.takeIf { a.ok && it.stations.isNotEmpty() }
    }

    // ---------------------------------------------------------------- the overlay itself (pure)

    private fun same(a: Double, b: Double) = abs(a - b) < 0.05

    /**
     * [set] with each airport's radios, TACAN and ILS taken from [live], as the extractor would have built them from
     * the same file: an airport with no station line has no radios and no ILS; its TACAN is its own line's, else the
     * nearest TACAN navaid of the set within 4 nm (the set's navaids, each with its own line's TACAN now). A runway
     * end takes the ILS of the header with its RunwayNumber and course (a carrier's deck: its course alone); an end
     * that matches none keeps the bundled figure. Names, positions and everything else stay the bundled data's.
     */
    fun patch(set: AirportSet, live: CampStations): AirportSet {
        val byId = live.stations.associateBy { it.campId }
        val navaids = set.navaids.mapNotNull { n ->
            val t = byId[n.campId]?.tacan ?: return@mapNotNull null
            n.copy(tacan = Tacan(t.channel, t.band, t.rangeNm, n.tacan?.station))
        }
        val navaidsOut = set.navaids.map { n -> navaids.firstOrNull { it.campId == n.campId } ?: n }
        val airports = set.airports.map { a ->
            val s = byId[a.id]
            val own = s?.tacan?.let { Tacan(it.channel, it.band, it.rangeNm?.takeIf { r -> r != 0 }) }
            val near = navaids.map { it to hypot(it.x - a.x, it.y - a.y) }.filter { it.second < NAVAID_FT }.minByOrNull { it.second }?.first
            val nearTacan = near?.tacan
            val tacan = own ?: if (near != null && nearTacan != null) Tacan(nearTacan.channel, nearTacan.band, nearTacan.rangeNm?.takeIf { it != 0 }, near.name) else null
            val deck = a.type == "Carrier"
            val runways = a.runways.map { r ->
                r.copy(ends = r.ends.map { e ->
                    if (s == null) e.copy(ils = null)
                    else {
                        val hits = s.ends.filter { h -> same(h.hdg, e.headingTrue) && (deck || h.rwy == r.dbRunway) }
                        // a deck lost its runway numbers (the extractor keeps only its ends with an ILS, as "Deck 36"),
                        // and a ship's several runways share a course: the one of that course with an ILS
                        val hit = if (deck) hits.firstOrNull { it.ils != null } ?: hits.firstOrNull() else hits.firstOrNull()
                        if (hit == null) e else e.copy(ils = hit.ils)
                    }
                })
            }
            a.copy(freqs = s?.freqs, tacan = tacan, runways = runways)
        }
        return set.copy(airports = airports, navaids = navaidsOut)
    }
}
