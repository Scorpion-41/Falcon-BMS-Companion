package com.bmscompanion.desktop.bridge

import com.bmscompanion.app.data.Freqs
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.Tacan
import com.bmscompanion.app.data.mission.CampStation
import com.bmscompanion.app.data.mission.CampStationEnd
import com.bmscompanion.app.data.mission.CampStations
import com.bmscompanion.desktop.bridge.command.ClassTablesMore
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * A theater's airfield radios read live from Falcon BMS (`GET /api/campaign/stations`, [com.bmscompanion.app.data.mission.LiveStations]
 * on the devices): `<campaigndir>\Stations+Ils.dat`, each line tied to its objective through `CampObjData.XML`, read
 * **exactly as the extractor reads it** (`tools/extractor/src/airports.mjs`): [parse] is `parseStations` (the comment
 * that labels a line, the TACAN placeholder, the frequency formats), [stationFor] its choice between two lines of one
 * campaign id, and each objective's ILS slots go to its runway headers by the sim's rule (`ilsEnds`; the Command
 * section's [com.bmscompanion.desktop.bridge.command.CampaignDbFiles.ilsSlots]): within each RunwayNumber q (at most the
 * objective class's `DataRate` runways, held to 2) the type 1 point headers in PHD order, slot 2q the last's end,
 * 2q + 1 the first's. So an unchanged file gives the bundled airports' figures to the digit (`--stationstest`).
 *
 * Read only, cached by the files' path, size and time; nothing throws — a file that cannot be read is a sentence.
 */
object AirfieldStations {
    class Result(val value: CampStations?, val reason: String?, val status: Int)

    private val cache = ConcurrentHashMap<String, CampStations>()

    /**
     * The theater to read: of [ids] (app ids or BMS names) the one BMS is set to when it is among them, else the first
     * BMS knows; with none, the theaters whose bundled airport set is [setId] (the app's `index.json`), the same way;
     * with neither, the one BMS is set to.
     */
    fun choose(set: Theaters.TheaterSet, curTheater: String?, ids: List<String>, setId: String?): Theaters.Theater? {
        var want = ids.mapNotNull { set.byName(it) }
        if (want.isEmpty() && !setId.isNullOrBlank()) {
            val fromIndex = runCatching { kotlinx.coroutines.runBlocking { Repo.index() }.theaters.filter { it.airportSet == setId }.map { it.id } }.getOrDefault(emptyList())
            want = fromIndex.mapNotNull { set.byName(it) }
            if (want.isEmpty()) return null
        }
        val current = set.current(curTheater)
        if (want.isEmpty()) return current
        return want.firstOrNull { it == current } ?: want.first()
    }

    fun read(set: Theaters.TheaterSet, t: Theaters.Theater): Result = try {
        val dir = set.campaignDir(t) ?: return Result(null, "${t.name} has no campaign folder in this Falcon BMS.", 404)
        val file = Theaters.resolveFile(dir, "Stations+Ils.dat") ?: return Result(null, "${t.name}'s campaign folder has no Stations+Ils.dat.", 404)
        val camp = Theaters.resolveFile(dir, "CampObjData.XML")
            ?: return Result(null, "${t.name}'s campaign folder has no CampObjData.XML, so its stations cannot be tied to airfields.", 404)
        val od = set.objectiveDataDir(t)
        val key = listOf(file, camp).joinToString("|") { "${it.path}|${it.length()}|${it.lastModified()}" } + "|" + (od?.path ?: "-") + "|" + t.name
        cache[key]?.let { return Result(it, null, 200) }
        val lines = parse(String(file.readBytes(), Charsets.ISO_8859_1))
        val objectives = campObjectives(camp.readText(Charsets.UTF_8))
        val stations = lines.keys.sorted().mapNotNull { id ->
            val o = objectives[id] ?: return@mapNotNull null
            val st = stationFor(lines.getValue(id), o.first)
            CampStation(
                campId = id, label = st.label, tacan = st.tacan, freqs = st.freqs, ils = st.ils,
                ends = runCatching { ends(od, o.second, st.ils) }.getOrDefault(emptyList()),
            )
        }
        val rel = runCatching { file.relativeTo(set.root).path }.getOrDefault(file.name)
        val answer = CampStations(theater = t.name, theaterId = t.appId, file = rel, modified = file.lastModified(), stations = stations)
        if (cache.size > 40) cache.clear()
        cache[key] = answer
        Result(answer, null, 200)
    } catch (e: Throwable) {
        Result(null, "Stations+Ils.dat of ${t.name} could not be read: ${(e.message ?: e.javaClass.simpleName).trimEnd('.')}.", 409)
    }

    // ---------------------------------------------------------------- the file, as airports.mjs reads it

    /** One station line: the comment above it, its TACAN, radios and ILS slots as the app shows them. */
    class Line(val label: String?, val tacan: Tacan?, val freqs: Freqs, val ils: List<String?>)

    private val SKIP_COMMENT = Regex("^(file format|<|revised|added|navaids)", RegexOption.IGNORE_CASE)
    private val RULE = Regex("^[-=]+$")
    private val BLANKS = Regex("(?U)\\s+")

    /** `parseStations`: every line of each campaign id, in file order (the last is the one a plain reading keeps). */
    fun parse(text: String): Map<Int, List<Line>> {
        val out = LinkedHashMap<Int, MutableList<Line>>()
        var lastComment: String? = null
        for (raw in text.split(Regex("\r?\n"))) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#")) {
                val c = line.trimStart('#').trim()
                if (c.isNotEmpty() && !RULE.matches(c) && !SKIP_COMMENT.containsMatchIn(c)) lastComment = c
                continue
            }
            val f = line.split(BLANKS)
            if (f.size < 12 || !f[0].all { it in '0'..'9' } || f[0].isEmpty()) continue
            val id = f[0].toIntOrNull() ?: continue
            val ch = f[1].toDoubleOrNull() ?: Double.NaN
            val range = f.getOrNull(4)?.toDoubleOrNull() ?: Double.NaN
            val tacan = if (ch > 0 && !(ch == 1.0 && range == 0.0)) Tacan(ch.toInt(), f[2], if (range.isNaN()) null else range.toInt()) else null
            val freqs = Freqs(
                towerUhf = uhf(f.getOrNull(6)), towerVhf = uhf(f.getOrNull(7)),
                opsUhf = uhf(f.getOrNull(12)), groundUhf = uhf(f.getOrNull(13)), approachUhf = uhf(f.getOrNull(14)),
                lsoUhf = uhf(f.getOrNull(15)), atisVhf = uhf(f.getOrNull(16)),
            )
            out.getOrPut(id) { ArrayList() } += Line(lastComment, tacan, freqs, (8..11).map { ils(f.getOrNull(it)) })
            lastComment = null
        }
        return out
    }

    /** `fmtUhf`: kHz → "292.30" (two decimals when the figure is a whole 100 kHz), "251.250" otherwise; 0 = none. */
    fun uhf(v: String?): String? {
        if (v.isNullOrEmpty() || v == "0") return null
        val n = v.toDoubleOrNull() ?: return null
        return String.format(Locale.ROOT, if (n % 100 != 0.0) "%.3f" else "%.2f", n / 1000)
    }

    /** `fmtIls`: tens of kHz → "108.10"; 0 = none. */
    fun ils(v: String?): String? {
        if (v.isNullOrEmpty() || v == "0") return null
        val n = v.toDoubleOrNull() ?: return null
        return String.format(Locale.ROOT, "%.2f", n / 100)
    }

    private val GENERIC = setOf("CARRIER", "AIRBASE", "AIRFIELD", "AIRPORT", "AIRSTRIP", "INTL", "INTERNATIONAL", "BASE", "USS", "THE")
    private fun words(s: String?): List<String> = (s ?: "").uppercase().split(Regex("[^A-Z]+")).filter { it.length >= 3 && it !in GENERIC }

    /** `stationFor`: of several lines for one id, the one whose comment alone names the objective, else the last. */
    fun stationFor(list: List<Line>, objectiveName: String): Line {
        if (list.size == 1) return list[0]
        val own = words(objectiveName).toSet()
        val naming = list.filter { r -> words(r.label).any { it in own } }
        return if (naming.size == 1) naming[0] else list.last()
    }

    /** `CampObjData.XML`: campaign id → (its name as written, its OCD). */
    private fun campObjectives(text: String): Map<Int, Pair<String, Int>> {
        val out = HashMap<Int, Pair<String, Int>>()
        for (m in Regex("<CampObj CampId=\"(\\d+)\">([\\s\\S]*?)</CampObj>").findAll(text)) {
            fun g(tag: String) = Regex("<$tag>([^<]*)</$tag>").find(m.groupValues[2])?.groupValues?.get(1)
            val id = m.groupValues[1].toIntOrNull() ?: continue
            out[id] = (g("CampName") ?: "").trim() to (g("OcdIndex")?.trim()?.toIntOrNull() ?: -1)
        }
        return out
    }

    /** The objective's runway headers with the ILS slot each one's end gets (`ilsEnds`); empty when its data is not there. */
    private fun ends(od: File?, ocd: Int, slots: List<String?>): List<CampStationEnd> {
        if (od == null || ocd < 0) return emptyList()
        val id = "%05d".format(ocd)
        val dir = Theaters.resolveDir(od, "OCD_$id") ?: return emptyList()
        val phd = Theaters.resolveFile(dir, "PHD_$id.XML") ?: return emptyList()
        val headers = ClassTablesMore.readTable(phd, "PHD").values.sortedBy { it.num }.filter { it.int("Type") == 1 }
        if (headers.isEmpty()) return emptyList()
        val rate = Theaters.resolveFile(dir, "OCD_$id.XML")?.let { ClassTablesMore.readTable(it, "OCD")[ocd]?.int("DataRate") } ?: 0
        val count = minOf(if (rate > 0) rate else 2, 2)
        val slotOf = HashMap<ClassTablesMore.Rec, Int>()
        for (q in 0 until count) {
            val list = headers.filter { it.int("RunwayNumber") == q }
            if (list.size < 2) continue
            slotOf[list.last()] = 2 * q
            slotOf[list.first()] = 2 * q + 1
        }
        return headers.map { h ->
            val d = h["Data"]?.trim()?.toDoubleOrNull() ?: 0.0
            val hdg = ((d % 360) + 360) % 360
            CampStationEnd(
                rwy = h.int("RunwayNumber"),
                // the bundled headingTrue: Math.round(hdg * 10) / 10 (half up, as JavaScript rounds)
                hdg = Math.floor(hdg * 10 + 0.5) / 10,
                ils = slotOf[h]?.let { slots.getOrNull(it) },
            )
        }
    }
}
