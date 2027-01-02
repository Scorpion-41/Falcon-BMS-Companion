package com.bmscompanion.app.ui.screens.wdp

import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.FuelPlan
import com.bmscompanion.app.data.mission.KbKind
import com.bmscompanion.app.data.mission.Live
import com.bmscompanion.app.data.mission.MissionData
import com.bmscompanion.app.data.mission.MissionPicture
import com.bmscompanion.app.data.mission.PlanMerge
import com.bmscompanion.app.data.mission.ownFlight
import com.bmscompanion.app.data.wdp.WdpCoords
import com.bmscompanion.app.ui.screens.dedCoords
import com.bmscompanion.app.ui.screens.mission.FuelPrefs
import com.bmscompanion.app.ui.screens.mission.fuelLoad
import com.bmscompanion.app.ui.screens.mission.fuelPlanOf
import com.bmscompanion.app.ui.screens.mission.missionTheaterId
import com.bmscompanion.app.ui.screens.mission.supportAssets
import kotlin.math.abs
import kotlin.math.ceil

/**
 * The app's own two briefing pages for the cockpit kneeboard (1.5.1), made at every PRINT:
 * - **Package & comms** ([KbKind.PACKAGE], the left knee): the flight's times, the package with its frequencies, the
 *   own flight (pilots, A/A TACAN, IFF, loadout, what the cartridge sets) and the comm ladder;
 * - **Steerpoints & weather** ([KbKind.ROUTE_SHEET], the right knee): the flight plan with the minimum fuel at every
 *   steerpoint, the cartridge's target steerpoints, the weather and the support aircraft.
 *
 * [BriefSheets.load] is the data, worked out once from what the Mission section holds; the drawing is one function over
 * a canvas in the pages' own 450 x 675 units, so a device printing through Upd Kneeboard and the PC making them by itself
 * at PRINT (`PageMaker`) draw the same page. How it looks is `BriefDesigns.kt`.
 */
class BriefSheets internal constructor(
    val callsign: String,
    val role: String,
    val packageLine: String,
    /** "2321" and "Offensive Counter Air", the two halves of [packageLine] */
    val packageId: String,
    val packageName: String,
    /** the briefing's target or station area ("4 nm south of Tirana") */
    val area: String,
    val times: List<Pair<String, String>>,
    val flights: List<Flight>,
    val own: List<Pair<String, String>>,
    val ladder: List<Comm>,
    val steerpoints: List<Stpt>,
    /** "6,600" and "7,600", empty where the fuel plan cannot be worked out */
    val bingo: String,
    val joker: String,
    val targets: List<Target>,
    val weatherHead: List<String>,
    val weather: List<Pair<String, List<String>>>,
    val support: List<Support>,
    /** the ground threats the briefing's Threat Analysis names: the system and where */
    val threats: List<Pair<String, String>>,
    val stamp: String,
) {
    /** [seats] are the flight's jets, each with the pilot (empty = nobody assigned) and its A/A TACAN; [ch] the preset both radios carry it on. */
    class Flight(
        val callsign: String, val number: String, val role: String, val aircraft: String, val takeoff: String, val push: String, val tot: String,
        val ch: String, val uhf: String, val vhf: String, val seats: List<Seat>, val own: Boolean,
    )
    class Seat(val name: String, val pilot: String, val tacan: String)
    class Comm(val agency: String, val callsign: String, val uhf: String, val uhfCh: String, val vhf: String, val vhfCh: String, val notes: String, val group: String)
    class Stpt(
        val n: Int, val desc: String, val time: String, val dist: String, val hdg: String, val cas: String, val alt: String, val action: String, val form: String,
        val minFuel: String, val target: Boolean, val bingo: Boolean, val depart: String, val alternate: Boolean,
    )
    class Target(val n: Int, val name: String, val lat: String, val lng: String, val elev: String)
    class Support(val callsign: String, val role: String, val aircraft: String, val where: String, val tacan: String)

    /** The own flight of the package, when the package lists it. */
    val mine: Flight? get() = flights.firstOrNull { it.own }
    fun ownLine(name: String): String = own.firstOrNull { it.first == name }?.second.orEmpty()

    /** Everything printed, as text: what a change is judged by, and what the checks read. */
    fun text(): String = buildString {
        fun row(vararg of: Any?) = appendLine(of.joinToString(" | "))
        row(callsign, role, packageLine, area, times.joinToString { "${it.first} ${it.second}" })
        flights.forEach { f ->
            row(f.callsign, f.number, f.role, f.aircraft, f.takeoff, f.push, f.tot, "ch ${f.ch}", "UHF ${f.uhf}", "VHF ${f.vhf}", if (f.own) "own" else "")
            row("  " + f.seats.joinToString("   ") { "${it.name} ${it.pilot.ifEmpty { "—" }} ${it.tacan}" })
        }
        own.forEach { appendLine("${it.first}: ${it.second}") }
        ladder.forEach { row(it.group, it.agency, it.callsign, "UHF ${it.uhf}", "ch ${it.uhfCh}", "VHF ${it.vhf}", "ch ${it.vhfCh}", it.notes) }
        steerpoints.forEach { row(it.n, it.desc, it.time, it.dist, it.hdg, it.cas, it.alt, it.action, it.form, it.minFuel, if (it.target) "target" else "", if (it.bingo) "bingo" else "", it.depart) }
        row("Bingo $bingo", "Joker $joker")
        targets.forEach { row(it.n, it.name, it.lat, it.lng, it.elev) }
        appendLine(weatherHead.joinToString(" | "))
        weather.forEach { appendLine(it.first + " | " + it.second.joinToString(" | ")) }
        support.forEach { row(it.callsign, it.role, it.aircraft, it.where, it.tacan) }
        threats.forEach { appendLine("${it.first} | ${it.second}") }
    }

    companion object {
        /**
         * The pages of [data] (null without a briefing). [theaterId]: the app's id of its theater; [live] the jet, when in 3D;
         * [fuelSettings] the pilot's fuel plan settings (the PC passes the ones the devices share, `PageMaker`).
         */
        suspend fun load(data: MissionData?, live: Live? = null, theaterId: String? = null, fuelSettings: com.bmscompanion.app.data.mission.FuelPlan.Settings = FuelPrefs.settings): BriefSheets? {
            val merged = try { PlanMerge.merge(data, null) } catch (e: Exception) { return null }
            val b = merged.briefing ?: return null
            val id = theaterId ?: missionTheaterId()
            val theater = Repo.index().theaters.firstOrNull { it.id == id }
            val set = theater?.let { t -> runCatching { Repo.airportSet(t.airportSet) }.getOrNull() }
            val load = runCatching { fuelLoad(b, null, id) }.getOrNull()
            val fuel = runCatching { fuelPlanOf(merged, live, load, set, fuelSettings) }.getOrNull()
            val coords = theater?.let { runCatching { WdpCoords.coordData(it) }.getOrNull() }

            val own = b.ownFlight()
            val me = own?.callsign ?: b.overview.flight.orEmpty()
            fun same(a: String?, c: String?) = a != null && c != null && a.replace(" ", "").equals(c.replace(" ", ""), ignoreCase = true)
            val uhf = merged.presets.filter { it.band == "UHF" }.associate { it.ch to it.freq }
            val vhf = merged.presets.filter { it.band == "VHF" }.associate { it.ch to it.freq }
            // BMS tunes the package's flights to presets 15, 16, 17 … of both radios, in the package's order
            fun preset(i: Int) = (15 + i).takeIf { i < 4 }
            // the A/A TACAN plan squadrons brief: element leads 63 channels apart from 1's, wingmen 10 up
            fun tacans(i: Int, count: Int) = if (i in 0..4 && count > 1) listOf(12, 22, 75, 85).take(count).map { "${it + i}Y" } else emptyList()
            val flights = b.`package`.mapIndexed { i, f ->
                val names = b.roster.firstOrNull { same(it.callsign, f.callsign) }?.pilots.orEmpty()
                val count = (f.count ?: names.size).coerceIn(0, 4)
                val number = f.callsign.takeLastWhile { it.isDigit() }
                val tcn = tacans(i, count)
                Flight(
                    spaced(f.callsign), f.flightId.orEmpty(), f.role.orEmpty(), listOfNotNull(f.count?.toString(), f.aircraft).joinToString(" "),
                    clock(f.takeoff), clock(f.push), clock(f.target),
                    preset(i)?.toString().orEmpty(), preset(i)?.let { uhf[it] }.orEmpty(), preset(i)?.let { vhf[it] }.orEmpty(),
                    (0 until count).map { j -> Seat("$number${j + 1}", names.getOrNull(j)?.takeIf(::assigned).orEmpty(), tcn.getOrElse(j) { "" }) },
                    same(f.callsign, me),
                )
            }

            val lines = ArrayList<Pair<String, String>>()
            own?.iff?.takeIf { it.isNotBlank() }?.let { lines += "IFF" to it }
            val stores = b.ordnance.firstOrNull { same(it.flight, me) }?.aircraft?.firstOrNull()?.stores.orEmpty()
            if (stores.isNotEmpty()) lines += "LOADOUT" to stores.joinToString(", ") { "${it.qty} ${it.name}" }
            val d = merged.dtc
            val sets = listOfNotNull(
                d?.comm?.tacan?.takeIf { it.isNotBlank() }?.let { "TCN $it" },
                d?.comm?.ils?.takeIf { it.isNotBlank() }?.let { "ILS $it" },
                d?.laserTgp?.takeIf { it > 0 }?.let { "Laser $it" },
                d?.bingoLbs?.takeIf { it > 0 }?.let { "Bingo ${thousands(it)}" },
                d?.alowFt?.takeIf { it > 0 }?.let { "ALOW ${thousands(it)}" },
            )
            if (sets.isNotEmpty()) lines += "CARTRIDGE" to sets.joinToString("   ")

            fun word(s: String?) = s?.trim()?.takeUnless { it.isEmpty() || it == "--" || it.equals("None", ignoreCase = true) }.orEmpty()
            val ladder = b.comms.filter { it.agency.isNotBlank() }.map {
                Comm(it.agency, word(it.callsign).let(::spaced), word(it.uhf), chan(it.uhfCh), word(it.vhf), chan(it.vhfCh), word(it.notes), it.group.orEmpty())
            }.filter { it.uhf.isNotEmpty() || it.vhf.isNotEmpty() }

            val stpts = b.steerpoints.map { s ->
                val row = fuel?.rowAt(s.n)
                val hold = Regex("Departure:\\s*([0-9:]+)").find(s.comments.orEmpty())?.groupValues?.get(1).orEmpty()
                val alternate = s.comments.orEmpty().contains("Alternate", ignoreCase = true)
                Stpt(
                    s.n, (word(s.desc).ifEmpty { "Nav" }) + (if (alternate) " (alt.)" else ""), clock(s.time), word(s.dist), word(s.heading).let { h -> if (h.isEmpty()) h else h.padStart(3, '0') },
                    word(s.cas), word(s.alt), word(s.action).replace("immediate", "imm.").replace("delayed", "del."),
                    word(s.formation).replace("ArrowHead", "Arrow"),
                    if (row == null || alternate) "" else thousands((ceil(row.minLb / 100.0 - 1e-6) * 100).toInt()),
                    row?.kind == FuelPlan.Kind.TARGET, fuel != null && fuel.bingoAt == s.n, hold, alternate,
                )
            }
            val land = b.steerpoints.firstOrNull { word(it.desc).startsWith("Land", ignoreCase = true) && !it.time.isNullOrBlank() && it.comments?.contains("Alternate", true) != true }
            val times = listOf("T/O" to clock(own?.takeoff ?: b.steerpoints.firstOrNull()?.time), "PUSH" to clock(own?.push), "TOT" to clock(own?.target ?: b.overview.tot), "LAND" to clock(land?.time))

            val targets = merged.targets.filter { !it.weapon && (it.x != 0.0 || it.y != 0.0) }.sortedBy { it.n }.map { t ->
                val c = coords?.let { runCatching { dedCoords(it, t.x, t.y) }.getOrNull() }
                Target(t.n, t.name?.takeIf { it.isNotBlank() && it != "Not set" } ?: t.desc.orEmpty(), c?.lat.orEmpty(), c?.lng.orEmpty(), thousands(abs(t.altFt).toInt()) + " ft")
            }
            val wx = b.weather
            val assets = runCatching { supportAssets(b, live, emptyList(), emptyList(), null) }.getOrDefault(emptyList())
            val support = b.support.map { s ->
                Support(
                    spaced(s.callsign), s.role.orEmpty(), s.aircraft.orEmpty().replace(Regex("^\\d+\\s+"), ""), station(s.notes.orEmpty()),
                    assets.firstOrNull { same(it.callsign, s.callsign) }?.let { it.tieOn ?: it.tacan }.orEmpty(),
                )
            }
            return BriefSheets(
                callsign = spaced(me), role = own?.role ?: b.overview.mission.orEmpty(),
                packageLine = listOfNotNull(b.overview.packageId?.let { "Package $it" }, b.overview.packageType).joinToString(" · "),
                packageId = b.overview.packageId.orEmpty(), packageName = b.overview.packageType.orEmpty(), area = b.overview.targetArea.orEmpty(),
                times = times, flights = flights, own = lines, ladder = ladder, steerpoints = stpts,
                bingo = fuel?.let { thousands(it.bingoLb) }.orEmpty(), joker = fuel?.let { thousands(it.jokerLb) }.orEmpty(),
                targets = targets, weatherHead = wx?.columns.orEmpty(),
                weather = wx?.rows.orEmpty().map { r -> r.label to r.values.map(::weatherWord) },
                support = support,
                threats = MissionPicture.briefedThreats(b).map { it.system to it.where },
                stamp = b.generated?.let { "Briefing printed $it" } ?: "From the campaign save",
            )
        }

        /** BMS's station sentence made short: "Friendly tanker aircraft will be orbiting 20 nm northeast of Larissa. …" → "20 nm northeast of Larissa". */
        internal fun station(notes: String): String =
            Regex("(?:orbiting|operating|holding|stationed|located|on station)\\s+(?:at\\s+|over\\s+|near\\s+)?(.+?)(?:\\.\\s|\\.$|$)", RegexOption.IGNORE_CASE).find(notes)?.groupValues?.get(1)
                ?: notes.substringBefore(". ").trimEnd('.')

        private fun assigned(p: String) = p.isNotBlank() && !p.equals("Unassigned", ignoreCase = true)
        private fun chan(n: Int?) = n?.takeIf { it > 0 }?.toString().orEmpty()
        /** "07:24:00z" → "07:24:00" */
        private fun clock(s: String?) = s?.trim()?.trimEnd('z', 'Z')?.takeUnless { it == "--" }.orEmpty()
        /** "Jaguar4" → "Jaguar 4" */
        internal fun spaced(s: String) = Regex("^([A-Za-z][A-Za-z ]*?)(\\d+)$").find(s.trim())?.let { "${it.groupValues[1].trim()} ${it.groupValues[2]}" } ?: s
        internal fun thousands(n: Int): String {
            val s = abs(n).toString()
            val t = s.reversed().chunked(3).joinToString(",").reversed()
            return if (n < 0) "-$t" else t
        }
        /** BMS's weather words made short: "26deg@ 15kts." → "026° / 15 kt", "115km" → "115 km", "5,000 ft MSL base" → "5,000 ft" */
        internal fun weatherWord(s: String): String {
            val t = s.trim()
            Regex("^(\\d+)\\s*deg\\s*@\\s*(\\d+)\\s*kts?\\.?$").find(t)?.let { return "${it.groupValues[1].padStart(3, '0')}° / ${it.groupValues[2]} kt" }
            Regex("^(-?\\d+)\\s*deg C\\.?$").find(t)?.let { return "${it.groupValues[1]} °C" }
            Regex("^(\\d+)\\s*km$").find(t)?.let { return "${it.groupValues[1]} km" }
            return t.removeSuffix(" MSL base").removeSuffix(" base")
        }
    }
}

