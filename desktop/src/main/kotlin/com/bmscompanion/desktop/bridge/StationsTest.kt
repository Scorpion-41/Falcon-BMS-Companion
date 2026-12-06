package com.bmscompanion.desktop.bridge

import com.bmscompanion.app.data.Airport
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.CampStations
import com.bmscompanion.app.data.mission.LiveStations
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * `--stationstest out.txt <a BMS folder>` (read only): every theater's `Stations+Ils.dat` read live as the PC serves it
 * (`/api/campaign/stations`, [AirfieldStations]), passed through the JSON contract, laid over the bundled airports by
 * the devices' own overlay ([LiveStations.patch]) and compared with the bundled airports field by field: the seven
 * radios, the TACAN (with the navaid it came from) and every runway end's ILS. On an install the data was extracted
 * from, nothing differs. Then an edited line (a made-up approach frequency) must show on its field and nowhere else.
 */
object StationsTest {
    fun run(root: File): String = buildString {
        appendLine("Airfield radios from the PC's Stations+Ils.dat against the bundled airports — ${java.time.LocalDateTime.now()}")
        appendLine("BMS folder: (given on the command line)")
        val set = Theaters.at(root)
        set.error?.let { appendLine("NOTE: $it") }
        val index = runBlocking { Repo.index() }
        var theaters = 0; var fields = 0; var compared = 0; var diffs = 0
        var korea: Triple<String, CampStations, com.bmscompanion.app.data.AirportSet>? = null
        for (th in index.theaters) {
            val bt = set.byName(th.id)
            if (bt == null) { appendLine("SKIP: ${th.name} (${th.id}) is not in this install's theater list"); continue }
            val r = AirfieldStations.read(set, bt)
            val live = r.value
            if (live == null) { appendLine("FAIL: ${th.name}: ${r.reason} (${r.status})"); continue }
            val back = runCatching { Repo.json.decodeFromString(CampStations.serializer(), Bridge.json.encodeToString(CampStations.serializer(), live)) }.getOrNull()
            if (back != live) { appendLine("FAIL: ${th.name}: the answer does not come back the same through the JSON contract"); continue }
            val bundled = runBlocking { Repo.bundledAirportSet(th.airportSet) }
            val patched = LiveStations.patch(bundled, back)
            theaters++
            val lines = ArrayList<String>()
            var n = 0
            bundled.airports.zip(patched.airports).forEach { (a, p) ->
                fields++
                val (c, d) = differences(a, p)
                compared += c; n += d.size
                d.forEach { lines += "  ${a.name} (${a.id}): $it" }
            }
            val noEnds = live.stations.count { s -> s.ends.isEmpty() && bundled.airports.any { it.id == s.campId && it.runways.isNotEmpty() } }
            diffs += n
            appendLine("${if (n == 0) "PASS" else "FAIL"}: ${th.name} (${th.airportSet}, ${live.file}): ${live.stations.size} station lines, " +
                "${bundled.airports.size} fields, $n difference(s)" + (if (noEnds > 0) "; $noEnds field(s) without readable runway headers (bundled ILS kept)" else ""))
            lines.take(40).forEach { appendLine(it) }
            if (lines.size > 40) appendLine("  … and ${lines.size - 40} more")
            if (korea == null && th.id == "korea-kto") korea = Triple(th.airportSet, live, bundled)
        }
        appendLine()
        // which theater a set id is read for (a device asks by set when it has no theater list)
        for (sid in index.theaters.map { it.airportSet }.distinct()) {
            val t = AirfieldStations.choose(set, null, emptyList(), sid)
            val users = index.theaters.filter { it.airportSet == sid }.map { it.id }
            appendLine("${if (t != null && t.appId in users) "PASS" else "FAIL"}: set $sid is read from ${t?.name ?: "nothing"} (its theaters: ${users.joinToString()})")
        }
        appendLine("${if (AirfieldStations.choose(set, null, listOf("no-such-theater"), null) == null) "PASS" else "FAIL"}: an unknown theater is refused")
        // an edited line shows on its field only
        korea?.let { (_, live, bundled) ->
            val field = bundled.airports.firstOrNull { a -> a.freqs?.approachUhf != null && live.stations.any { it.campId == a.id } }
            if (field == null) appendLine("FAIL: no Korea field with an approach frequency to edit")
            else {
                val edited = live.copy(stations = live.stations.map { s -> if (s.campId == field.id) s.copy(freqs = s.freqs.copy(approachUhf = "399.950")) else s })
                val p = LiveStations.patch(bundled, edited)
                val shown = p.airports.first { it.id == field.id }.freqs?.approachUhf
                val others = bundled.airports.zip(LiveStations.patch(bundled, live).airports).zip(p.airports)
                    .count { (ab, q) -> ab.first.id != field.id && ab.second != q }
                appendLine("${if (shown == "399.950" && others == 0) "PASS" else "FAIL"}: an edited approach frequency at ${field.name} shows there ($shown) and nowhere else ($others other field(s) changed)")
            }
        }
        appendLine()
        appendLine("Summary: $theaters theaters read, $fields fields, $compared figures compared, $diffs difference(s).")
    }

    /** How many figures were compared and what differs between the bundled airport [a] and the overlaid [p]. */
    private fun differences(a: Airport, p: Airport): Pair<Int, List<String>> {
        val out = ArrayList<String>()
        var n = 0
        fun cmp(what: String, x: Any?, y: Any?) { n++; if (x != y) out += "$what bundled $x, live $y" }
        val fa = a.freqs; val fp = p.freqs
        cmp("tower UHF", fa?.towerUhf, fp?.towerUhf); cmp("tower VHF", fa?.towerVhf, fp?.towerVhf)
        cmp("ground", fa?.groundUhf, fp?.groundUhf); cmp("approach", fa?.approachUhf, fp?.approachUhf)
        cmp("ops", fa?.opsUhf, fp?.opsUhf); cmp("LSO", fa?.lsoUhf, fp?.lsoUhf); cmp("ATIS", fa?.atisVhf, fp?.atisVhf)
        cmp("TACAN", a.tacan?.let { "${it.label} r${it.rangeNm} ${it.station ?: ""}".trim() }, p.tacan?.let { "${it.label} r${it.rangeNm} ${it.station ?: ""}".trim() })
        a.runways.zip(p.runways).forEach { (ra, rp) -> ra.ends.zip(rp.ends).forEach { (ea, ep) -> cmp("ILS ${ea.designator}", ea.ils, ep.ils) } }
        return n to out
    }
}
