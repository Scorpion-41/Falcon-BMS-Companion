package com.bmscompanion.app.ui.screens.wdp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import com.bmscompanion.app.data.mission.BriefDesign
import com.bmscompanion.app.data.mission.KbKind
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.data.mission.PagesStatus
import com.bmscompanion.app.ui.theme.HudFonts

/*
 * How the two briefing pages look: five designs ([BriefDesign]), each on light and on dark paper, all with the same
 * content ([BriefSheets]). A page is drawn at the largest print at which it fits; past the smallest, what matters least
 * goes a step at a time ([Sheet.spare]). **Every frequency carries its radio**: a filled UHF plate or a framed VHF one
 * before the figures, and its preset as "ch 16" after them.
 */

// ==================================================================================================== the pages on screen

/** One of the two pages in Upd Kneeboard, in the design and on the paper the PC makes them in: it holds the capture until its data is in. */
@Composable
internal fun BriefSheetPage(kind: String) {
    val data = KneeboardMorePages.radioMission()
    var loaded by remember(data) { mutableStateOf(false) }
    var sheets by remember(data) { mutableStateOf<BriefSheets?>(null) }
    LaunchedEffect(data) { sheets = BriefSheets.load(data); loaded = true }
    if (!loaded) KneeboardPages.PageLoading()
    val pages = MissionLink.info.value?.pages ?: PagesStatus()
    BriefSheetDrawing(sheets, kind, pages.look, pages.darkNow)
    KneeboardExtraPages.drawn[kind] = sheets?.let { "${it.flights.size} flights, ${it.ladder.size} ladder rows, ${it.steerpoints.size} steerpoints" } ?: "no briefing"
}

/** The page itself, filling the 450 x 675 units it is given. */
@Composable
fun BriefSheetDrawing(sheets: BriefSheets?, kind: String, design: BriefDesign, dark: Boolean) {
    val tm = rememberTextMeasurer(cacheSize = 0)
    val text = HudFonts.text ?: FontFamily.Default
    val cond = HudFonts.legend ?: text
    Canvas(Modifier.fillMaxSize()) { drawBriefSheet(sheets, kind, design, dark, tm, text, cond) }
}

/** Draws [kind]'s page over the whole canvas, whose density makes it 450 x 675 units. */
internal fun DrawScope.drawBriefSheet(sheets: BriefSheets?, kind: String, design: BriefDesign, dark: Boolean, tm: TextMeasurer, font: FontFamily, cond: FontFamily) {
    val inks = design.inks(dark)
    drawRect(inks.page)
    if (sheets == null) {
        SheetPen(this, tm, font, cond, 1f, false, inks).words("No briefing yet: press PRINT on the BMS briefing screen.", 8f, 20f, 434f, 14f, 11f, inks.ink)
        return
    }
    val foot = size.height / density - FOOT
    var spare = 0
    var k = LARGEST
    while (true) {
        if (page(sheets, kind, design, SheetPen(this, tm, font, cond, k, true, inks), spare) <= foot) break
        k -= 0.02f
        if (k < SMALLEST) { if (spare == 3) { k = SMALLEST; break }; spare++; k = 0.8f }
    }
    val pen = SheetPen(this, tm, font, cond, k, false, inks)
    page(sheets, kind, design, pen, spare)
    pen.words(sheets.stamp + " · times zulu · BMS Companion", 8f, foot + 1.5f, 434f, 9f, 6.6f, inks.dim, at = 1f)
}

private const val FOOT = 12f
private const val LARGEST = 1.16f
private const val SMALLEST = 0.6f

private fun page(s: BriefSheets, kind: String, design: BriefDesign, p: SheetPen, spare: Int): Float {
    val sheet = Sheet(s, p, spare)
    val left = kind == KbKind.PACKAGE
    with(sheet) {
        when (design) {
            BriefDesign.CLASSIC -> if (left) classicLeft() else classicRight()
            BriefDesign.LINEUP -> if (left) lineupLeft() else lineupRight()
            BriefDesign.AIRFIELD -> if (left) airfieldLeft() else airfieldRight()
            BriefDesign.ROUTE -> if (left) routeLeft() else routeRight()
            BriefDesign.PLAIN -> if (left) plainLeft() else plainRight()
        }
    }
    return p.y
}

// ==================================================================================================== the inks

private fun c(rgb: Long) = Color(0xFF000000 or rgb)
private val NONE = Color.Transparent

internal fun BriefDesign.inks(dark: Boolean): SheetInks = when (this) {
    BriefDesign.CLASSIC -> if (!dark) SheetInks(
        page = c(0xFFFFFF), ink = c(0x111111), dim = c(0x4F5548), line = c(0xFFFFFF), bar = c(0x2D3327), barInk = c(0xFFFFFF), head = c(0xD9D4BE), headInk = c(0x2B2B20),
        cell = c(0xF1F0EA), band = c(0xE3E1D7), own = c(0xF3DFA4), ownInk = c(0x111111), amber = c(0x7C4D00), red = c(0xA3271B), card = c(0xFFFFFF),
        uhf = c(0x2D3327), uhfInk = c(0xFFFFFF), vhf = c(0x2D3327),
    ) else SheetInks(
        page = c(0x0B0D0A), ink = c(0xD9E0CB), dim = c(0x98A088), line = c(0x0B0D0A), bar = c(0x3B4631), barInk = c(0xEDF2E0), head = c(0x282D20), headInk = c(0xC7CFB3),
        cell = c(0x141710), band = c(0x1D2217), own = c(0x3D3413), ownInk = c(0xF6E4AE), amber = c(0xF0B64A), red = c(0xF08A7A), card = c(0x141710),
        uhf = c(0xC3CDAE), uhfInk = c(0x0B0D0A), vhf = c(0xC3CDAE),
    )
    BriefDesign.LINEUP -> if (!dark) SheetInks(
        page = c(0xFBFAF5), ink = c(0x000000), dim = c(0x3E3E38), line = c(0x55554E), bar = c(0x000000), barInk = c(0xFFFFFF), head = NONE, headInk = c(0x333330),
        cell = NONE, band = NONE, own = c(0xFFE98A), ownInk = c(0x000000), amber = c(0x000000), red = c(0x000000), card = NONE,
        uhf = c(0x000000), uhfInk = c(0xFFFFFF), vhf = c(0x000000),
    ) else SheetInks(
        page = c(0x0C0C0A), ink = c(0xE8E5D6), dim = c(0xA9A695), line = c(0x57554A), bar = c(0x47453B), barInk = c(0xF6F3E4), head = NONE, headInk = c(0xBDBAA8),
        cell = NONE, band = NONE, own = c(0x4C4212), ownInk = c(0xFFEFA6), amber = c(0xFFD866), red = c(0xFFA08F), card = NONE,
        uhf = c(0xD8D5C5), uhfInk = c(0x0C0C0A), vhf = c(0xD8D5C5),
    )
    BriefDesign.AIRFIELD -> if (!dark) SheetInks(
        page = c(0xF4F3EE), ink = c(0x14160F), dim = c(0x575C4C), line = c(0xB9BBA9), bar = c(0x3D4A2C), barInk = c(0xFFFFFF), head = NONE, headInk = c(0x575C4C),
        cell = NONE, band = NONE, own = c(0xDFE6CF), ownInk = c(0x14160F), amber = c(0x7C4D00), red = c(0x9A2B1C), card = c(0xFFFFFF),
        uhf = c(0x3D4A2C), uhfInk = c(0xFFFFFF), vhf = c(0x3D4A2C),
    ) else SheetInks(
        page = c(0x0C0F0B), ink = c(0xD9E6C8), dim = c(0x8C9A7C), line = c(0x333C2D), bar = c(0xA8C97F), barInk = c(0x0C0F0B), head = NONE, headInk = c(0x8C9A7C),
        cell = NONE, band = NONE, own = c(0x232D1B), ownInk = c(0xEAF5DA), amber = c(0xF0B64A), red = c(0xF08A7A), card = c(0x12170F),
        uhf = c(0xA8C97F), uhfInk = c(0x0C0F0B), vhf = c(0xA8C97F),
    )
    BriefDesign.ROUTE -> if (!dark) SheetInks(
        page = c(0xFFFFFF), ink = c(0x111111), dim = c(0x5A686F), line = c(0xD5DBDE), bar = c(0x20303A), barInk = c(0xFFFFFF), head = c(0xDBE4E8), headInk = c(0x20303A),
        cell = NONE, band = NONE, own = c(0xDFF0F4), ownInk = c(0x111111), amber = c(0x7C4D00), red = c(0xB3261E), card = c(0xFFFFFF),
        uhf = c(0x20303A), uhfInk = c(0xFFFFFF), vhf = c(0x20303A),
    ) else SheetInks(
        page = c(0x0B1013), ink = c(0xD8E3E8), dim = c(0x8FA1AA), line = c(0x27343B), bar = c(0x1F2F38), barInk = c(0xEAF2F5), head = c(0x18252D), headInk = c(0xB4C8D1),
        cell = NONE, band = NONE, own = c(0x16343D), ownInk = c(0xE9F6FA), amber = c(0xFFC766), red = c(0xD9483B), card = c(0x0F161A),
        uhf = c(0xB4C8D1), uhfInk = c(0x0B1013), vhf = c(0xB4C8D1),
    )
    BriefDesign.PLAIN -> if (!dark) SheetInks(
        page = c(0xFFFFFF), ink = c(0x111111), dim = c(0x555B61), line = c(0x8E9499), bar = c(0x2B2F33), barInk = c(0xFFFFFF), head = NONE, headInk = c(0x555B61),
        cell = NONE, band = c(0xF0F1F2), own = c(0xD9DCDF), ownInk = c(0x111111), amber = c(0x111111), red = c(0x111111), card = c(0xFFFFFF),
        uhf = c(0x2B2F33), uhfInk = c(0xFFFFFF), vhf = c(0x2B2F33),
    ) else SheetInks(
        page = c(0x0C0D0E), ink = c(0xDDE1E4), dim = c(0x959CA2), line = c(0x4A5055), bar = c(0x3A4046), barInk = c(0xF2F4F5), head = NONE, headInk = c(0x959CA2),
        cell = NONE, band = c(0x16181A), own = c(0x33383D), ownInk = c(0xFFFFFF), amber = c(0xDDE1E4), red = c(0xDDE1E4), card = c(0x0C0D0E),
        uhf = c(0xC6CCD1), uhfInk = c(0x0C0D0E), vhf = c(0xC6CCD1),
    )
}

// ==================================================================================================== the designs

/** What the designs share: the page's data worded for a table. [spare]: 1 leaves out notes and small lines, 2 most of the threats, 3 the support flights too. */
private class Sheet(val s: BriefSheets, val p: SheetPen, val spare: Int) {
    private val k get() = p.k
    private val z get() = p.z

    // ---------------------------------------------------------------- words

    private fun short(at: String) = at.substringBeforeLast(":").ifEmpty { at }.takeIf { at.count { c -> c == ':' } == 2 } ?: at
    private fun channel(f: BriefSheets.Flight): SheetWords = if (f.ch.isEmpty()) emptyList() else listOf(VHF_TAG) + strong("ch ${f.ch}")
    private fun seat(q: BriefSheets.Seat): SheetWords = faint(q.name) + strong(q.tacan) + say(q.pilot)
    /** The jets with something to say of them: a single ship with no A/A TACAN and nobody named has no line. */
    private fun seats(f: BriefSheets.Flight): List<SheetWords> = f.seats.filter { it.tacan.isNotEmpty() || it.pilot.isNotEmpty() }.map(::seat)
    private fun uhf(r: BriefSheets.Comm, size: Float = 1f) = radioWords(true, r.uhf, r.uhfCh, size)
    private fun vhf(r: BriefSheets.Comm, size: Float = 1f) = radioWords(false, r.vhf, r.vhfCh, size)
    private fun name(r: BriefSheets.Stpt) = r.desc
    private fun fuel(r: BriefSheets.Stpt) = strong(r.minFuel, tone = SheetTone.AMBER)
    private val threats get() = if (spare >= 2) s.threats.take(3) else s.threats.take(8)
    /** "8 of 17" where the page has no room for every threat the briefing names. */
    private val someThreats: String get() = if (threats.size < s.threats.size) "${threats.size} of ${s.threats.size}" else ""
    private val states: String get() = if (s.bingo.isEmpty()) "" else "BINGO ${s.bingo}     JOKER ${s.joker}"

    private enum class At { FLIGHT, AREA, DEP, ARR, ALT }
    private fun at(r: BriefSheets.Comm): At = when {
        r.agency.startsWith("Dep ") -> At.DEP
        r.agency.startsWith("Arr ") -> At.ARR
        r.agency.startsWith("Alt ") -> At.ALT
        r.group == "0" || r.group == "1" || r.group == "2" || Regex("^(Intra|Guard|Common|Base)", RegexOption.IGNORE_CASE).containsMatchIn(r.agency) -> At.FLIGHT
        else -> At.AREA
    }
    private fun of(a: At) = s.ladder.filter { at(it) == a }
    /** "Dep Atis" → "ATIS", "Arr Approach" → "Approach" */
    private fun job(r: BriefSheets.Comm): String = r.agency.replace(Regex("^(Dep|Arr|Alt) "), "").let { if (it.equals("atis", true)) "ATIS" else it }
    /** The airfield a group of the ladder belongs to: "Larissa ATIS", "Larissa Ground" → "Larissa". */
    private fun field(a: At): String = of(a).map { r ->
        r.callsign.trim().replace(Regex("\\s+(ATIS|Ground|Tower|Approach|Departure|Control|Clearance|Ops|LSO)$", RegexOption.IGNORE_CASE), "")
    }.filter { it.isNotEmpty() }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key.orEmpty()

    // The shared tables are drawn by the pen they are called on, never by [p]: a framed box measures its inside with a pen of its own first.

    /** The ladder as one table: every frequency behind its radio's plate, its preset beside it. */
    private fun SheetPen.ladder(rows: List<BriefSheets.Comm>, look: SheetLook, heads: Boolean, notes: Boolean = false, jobs: Boolean = false) {
        val cols = listOf(SheetCol("AGENCY", 0.6f, most = 0.3f), SheetCol("CALLSIGN", 1f, most = 0.3f), SheetCol("UHF RADIO", 0.2f, right = true), SheetCol("CHANNEL", 0.5f), SheetCol("VHF RADIO", 0.2f, right = true), SheetCol("CHANNEL", 0.5f)) +
            (if (notes) listOf(SheetCol("NOTES", 0.6f, most = 0.26f)) else emptyList())
        table(cols, rows.map { r ->
            fun f(tag: SheetBit, freq: String) = if (freq.isEmpty()) emptyList() else listOf(tag) + strong(freq)
            fun ch(n: String) = if (n.isEmpty()) emptyList() else say("ch $n", 0.92f)
            val cells = listOf(strong(if (jobs) job(r) else r.agency), say(r.callsign), f(UHF_TAG, r.uhf), ch(r.uhfCh), f(VHF_TAG, r.vhf), ch(r.vhfCh)) + (if (notes) listOf(faint(r.notes, 0.86f)) else emptyList())
            rowOf(*cells.toTypedArray())
        }, look, heads)
    }

    private fun SheetPen.weather(look: SheetLook, heads: Boolean = true) {
        val cols = listOf(SheetCol("", 0.5f)) + s.weatherHead.map { SheetCol(it.uppercase(), 1f) }
        table(cols, s.weather.map { (n, v) -> rowOf(faint(n), *v.map { say(it) }.toTypedArray()) }, look, heads)
    }

    private fun SheetPen.targets(look: SheetLook, heads: Boolean) = table(
        listOf(SheetCol("STPT"), SheetCol("NAME", 1f, most = 0.42f), SheetCol("LATITUDE", 0.2f), SheetCol("LONGITUDE", 0.2f), SheetCol("ELEV", right = true)),
        s.targets.map { rowOf(strong(it.n.toString()), say(it.name), say(it.lat), say(it.lng), say(it.elev)) }, look, heads,
    )

    private fun SheetPen.support(look: SheetLook) {
        val tcn = s.support.any { it.tacan.isNotEmpty() }
        table(
            listOf(SheetCol(), SheetCol(), SheetCol(), SheetCol(flex = 1f, most = 0.5f)) + (if (tcn) listOf(SheetCol(right = true)) else emptyList()),
            s.support.map { x ->
                val cells = listOf(strong(x.callsign), say(x.role), faint(x.aircraft), say(x.where)) + (if (tcn) listOf(if (x.tacan.isEmpty()) emptyList() else faint("TCN", 0.8f) + strong(x.tacan)) else emptyList())
                rowOf(*cells.toTypedArray())
            }, look, false,
        )
    }

    private fun SheetPen.threatRows(look: SheetLook, tone: SheetTone = SheetTone.TEXT) =
        table(listOf(SheetCol(most = 0.45f), SheetCol(flex = 1f, most = 0.6f)), threats.map { rowOf(strong(it.first, tone = tone), say(it.second)) }, look, false)

    /** The flight plan. [action]/[form]: with those columns. */
    private fun SheetPen.steerpoints(look: SheetLook, action: Boolean, form: Boolean) {
        val cols = ArrayList<SheetCol>()
        cols += SheetCol("#"); cols += SheetCol("POINT", 0.6f); cols += SheetCol("TIME", 0.2f); cols += SheetCol("DIST", right = true); cols += SheetCol("HDG", right = true)
        cols += SheetCol("CAS", right = true); cols += SheetCol("ALT", right = true)
        if (action) cols += SheetCol("ACTION", 0.5f)
        if (form) cols += SheetCol("FORM", 0.2f)
        cols += SheetCol("MIN FUEL", right = true)
        val rows = ArrayList<SheetRow>()
        for (r in s.steerpoints) {
            val cells = arrayListOf(strong(r.n.toString()), say(name(r)), strong(r.time), say(r.dist), say(r.hdg), say(r.cas), say(r.alt))
            if (action) cells += say(r.action, 0.92f)
            if (form) cells += say(r.form, 0.92f)
            cells += fuel(r)
            // a hold: when to leave it, under the time it is reached
            rows += SheetRow(cells.mapIndexed { i, w -> if (r.depart.isEmpty()) listOf(w) else when (i) { 1 -> listOf(w, faint("leave at", 0.92f)); 2 -> listOf(w, strong(r.depart)); else -> listOf(w) } }, r.target)
        }
        table(cols, rows, look)
    }

    // ================================================================ 1 Classic

    private val classic = SheetLook(gaps = true, rules = false, headFill = true)
    private fun bar(name: String, right: String = "") {
        val h = z * 1.42f
        p.fill(p.left, p.y, p.width, h, p.c.bar)
        p.words(name, p.left + z * 0.5f, p.y, p.width - z, h, z * 1.02f, p.c.barInk, true, if (right.isEmpty()) 0.5f else 0f)
        if (right.isNotEmpty()) p.words(right, p.left + p.width * 0.4f, p.y, p.width * 0.6f - z * 0.5f, h, z * 1.02f, p.c.barInk, true, 1f)
        p.y += h
    }

    fun classicLeft() {
        p.y = 9f
        bar(s.packageLine.ifEmpty { "Package" })
        p.table(
            listOf(SheetCol("CALLSIGN", 0.4f), SheetCol("FLIGHT"), SheetCol("ROLE", 0.5f), SheetCol("AIRCRAFT", 0.7f, most = 0.4f), SheetCol("INTRA-FLIGHT")),
            s.flights.map { f ->
                val under = listOf(listOf(faint("T/O") + strong(f.takeoff), faint("Push") + strong(f.push), faint("TOT") + strong(f.tot), if (f.own && landing.isNotEmpty()) faint("Land") + strong(landing) else emptyList())) +
                    (if (seats(f).isEmpty() || spare >= 1 && !f.own) emptyList() else listOf(seats(f)))
                rowOf(strong(f.callsign), say(f.number), say(f.role), say(f.aircraft), channel(f), own = f.own, under = under)
            }, classic,
        )
        p.gap(5f)
        yours(classic) { bar("Your flight · ${s.callsign}") }
        if (s.ladder.isNotEmpty()) { bar("Comm ladder"); p.ladder(s.ladder, classic, true) }
    }

    private val landing: String get() = s.times.firstOrNull { it.first == "LAND" }?.second.orEmpty()

    /** IFF, load and what the cartridge sets, under [head]. */
    private fun yours(look: SheetLook, gap: Float = 5f, head: () -> Unit) {
        val rows = s.own.filter { spare < 2 || it.first != "CARTRIDGE" }
        if (rows.isEmpty()) return
        head()
        rows.forEachIndexed { i, (n, v) -> p.fact(n, v, look, i % 2 == 1) }
        p.gap(gap)
    }

    fun classicRight() {
        p.y = 9f
        bar("Steerpoints")
        p.steerpoints(classic, action = true, form = spare < 1)
        if (states.isNotEmpty()) {
            val h = z * 1.5f
            p.fill(p.left, p.y, p.width, h, p.c.own)
            p.words(states, p.left, p.y, p.width, h, z * 1.1f, p.c.ownInk, true, 0.5f)
            p.y += h
        }
        p.gap(5f)
        if (s.targets.isNotEmpty()) { bar("Target steerpoints"); p.targets(classic, false); p.gap(5f) }
        if (s.weather.isNotEmpty()) { bar("Weather"); p.weather(classic); p.gap(5f) }
        if (s.support.isNotEmpty() && spare < 3) { bar("Support"); p.support(classic); p.gap(5f) }
        if (threats.isNotEmpty()) { bar("Threats briefed" + someThreats.let { if (it.isEmpty()) it else " · $it" }); p.threatRows(classic) }
    }

    // ================================================================ 2 Line-up card

    private val ruled = SheetLook(rules = true, posts = true, line = 1.3f)

    /** A box with its name up the left side, [brief] where the box is too low for the whole word. */
    private fun tab(name: String, brief: String = name, body: SheetPen.() -> Unit) {
        val side = z * 1.45f
        val (l, w, top) = Triple(p.left, p.width, p.y)
        p.left = l + side; p.width = w - side - 1.2f; p.y = top + 1.2f
        p.body()
        val h = maxOf(p.y - top + 1.2f, z * 1.4f)
        p.left = l; p.width = w
        p.fill(l, top, side, h, p.c.bar)
        p.frame(l, top, w, h, p.c.bar, 1.2f)
        val whole = p.widthOf(name, z * 0.7f, true, p.cond) + name.length * 0.8f <= h - 2f
        p.upward(if (whole) name else brief, l, top, side, h, z * 0.92f, p.c.barInk, 1f)
        p.y = top + h
        p.gap(3.6f)
    }

    /** Large figures in a row of cells, each under its name; [shares] of the width. */
    private fun big(cells: List<Pair<String, String>>, shares: List<Float>, size: Float, marked: Int = -1) {
        val h = z * (size + 1.15f)
        val sum = shares.sum()
        var x = p.left
        cells.forEachIndexed { i, (n, v) ->
            val w = p.width * shares[i] / sum
            if (i == marked) p.fill(x, p.y, w, h, p.c.own)
            p.words(n, x + z * 0.4f, p.y + z * 0.08f, w - z * 0.6f, z * 0.95f, z * 0.74f, if (i == marked) p.c.ownInk else p.c.dim, true, fam = p.cond, spacing = 0.8f)
            p.words(v.ifEmpty { "—" }, x + z * 0.4f, p.y + z * 0.9f, w - z * 0.7f, z * (size + 0.1f), z * size, if (i == marked) p.c.ownInk else p.c.ink, true)
            if (i > 0) p.fill(x - 0.5f, p.y, 1f, h, p.c.bar)
            x += w
        }
        p.y += h
    }

    fun lineupLeft() {
        p.y = 6f
        val f = s.mine
        tab("MISSION") {
            big(listOf("CALLSIGN" to s.callsign, "PACKAGE" to s.packageId, "MISSION" to listOf(s.role, s.area).filter { it.isNotBlank() }.joinToString(" · ")), listOf(1.15f, 0.75f, 2.1f), 1.45f)
            fill(left, y - 0.5f, width, 1f, c.bar)
            big(s.times, listOf(1f, 1f, 1f, 1f), 1.55f)
        }
        val facts = s.own.filter { spare < 2 || it.first != "CARTRIDGE" }
        if (f != null && f.seats.isNotEmpty() || facts.isNotEmpty()) tab("FLIGHT") {
            if (f != null) table(
                listOf(SheetCol("JET"), SheetCol("PILOT", 1f), SheetCol("A/A TACAN", 0.4f), SheetCol("INTRA-FLIGHT", 0.4f), SheetCol("", 0.4f)),
                f.seats.mapIndexed { i, q -> rowOf(strong(q.name), say(q.pilot.ifEmpty { "—" }), strong(q.tacan), if (i == 0) radioWords(true, f.uhf, f.ch) else emptyList(), if (i == 0) radioWords(false, f.vhf, f.ch) else emptyList()) }, ruled,
            )
            facts.forEachIndexed { i, (n, v) -> if (i == 0 && f != null) fill(left, y - 0.25f, width, 0.5f, c.line); fact(n, v, SheetLook(rules = i < facts.size - 1)) }
        }
        if (s.flights.isNotEmpty()) tab("PACKAGE") {
            table(
                listOf(SheetCol("CALLSIGN", 0.3f), SheetCol("FLT"), SheetCol("ROLE", 0.4f), SheetCol("AIRCRAFT", 0.5f, most = 0.32f), SheetCol("RADIO"), SheetCol("T/O"), SheetCol("PUSH"), SheetCol("TOT"), SheetCol("A/A TACAN")),
                s.flights.map { x -> rowOf(strong(x.callsign), say(x.number), say(x.role), say(x.aircraft), channel(x), say(short(x.takeoff)), say(x.push), strong(x.tot), say(x.seats.joinToString(" ") { it.tacan.trimEnd('Y') }.trim().let { if (it.isEmpty()) it else it + " Y" }), own = x.own) }, ruled,
            )
        }
        for ((n, brief, a) in listOf(Triple("COMM", "COM", At.FLIGHT), Triple("AREA", "AREA", At.AREA), Triple("DEPART", "DEP", At.DEP), Triple("ARRIVE", "ARR", At.ARR), Triple("ALTERN", "ALT", At.ALT))) {
            val rows = of(a)
            if (rows.isNotEmpty()) tab(n, brief) { comms(rows, a) }
        }
    }

    /** The radio boxes share one set of column places, so UHF stands under UHF from box to box. */
    private fun SheetPen.comms(rows: List<BriefSheets.Comm>, a: At) {
        val h = z * 1.36f
        val cols = floatArrayOf(0.17f, 0.22f, 0.305f, 0.305f)
        rows.forEachIndexed { i, r ->
            var x = left
            val cells = listOf(strong(if (a == At.DEP || a == At.ARR || a == At.ALT) job(r) else r.agency), say(r.callsign), uhf(r, 1.08f), vhf(r, 1.08f))
            cells.forEachIndexed { n, w ->
                val room = width * cols[n]
                line(w, x + z * 0.3f, y, room - z * 0.5f, h, z)
                x += room
                if (n < cells.size - 1) fill(x - 0.25f, y, 0.5f, h, c.line)
            }
            y += h
            if (i < rows.size - 1) fill(left, y - 0.25f, width, 0.5f, c.line)
        }
    }

    /** The line under a table that says it does not list every threat. */
    private fun SheetPen.more() {
        if (someThreats.isEmpty()) return
        words("$someThreats threats of the briefing", left + z * 0.3f, y, width - z * 0.6f, z * 1.2f, z * 0.84f, c.dim)
        y += z * 1.2f
    }

    fun lineupRight() {
        p.y = 6f
        tab("ROUTE") { steerpoints(ruled, action = true, form = spare < 1) }
        if (s.bingo.isNotEmpty()) tab("FUEL") { big(listOf("JOKER" to s.joker, "BINGO" to s.bingo), listOf(1f, 1f), 1.5f, 1) }
        if (s.targets.isNotEmpty()) tab("TARGET", "TGT") { targets(ruled, false) }
        if (s.weather.isNotEmpty()) tab("WEATHER") { weather(ruled) }
        if (s.support.isNotEmpty() && spare < 3) tab("SUPPORT", "SPT") { support(ruled) }
        if (threats.isNotEmpty()) tab("THREAT", "THR") { threatRows(ruled); more() }
    }

    // ================================================================ 3 By airfield

    private val open = SheetLook(rules = true, line = 1.36f)
    private fun head(name: String, right: SheetWords = emptyList()) {
        val h = z * 1.25f
        p.words(name, p.left, p.y, p.width * 0.6f, h, z * 0.96f, p.c.bar.let { if (it.alpha > 0f) it else p.c.ink }, true, fam = p.cond, spacing = 1.2f)
        p.line(right, p.left + p.width - p.widthOf(right, z), p.y, p.width, h, z)
        p.y += h
        p.fill(p.left, p.y - 1.2f, p.width, 1.3f, p.c.bar)
        p.y += 1f
    }

    fun airfieldLeft() {
        p.y = 5f
        val h = z * 2.1f
        p.words(s.callsign, p.left, p.y, p.width * 0.44f, h, z * 1.95f, p.c.ink, true)
        p.words(listOf(s.role, s.area, s.packageId.let { if (it.isEmpty()) "" else "Package $it" }).filter { it.isNotBlank() }.joinToString(" · "), p.left + p.width * 0.4f, p.y + z * 0.35f, p.width * 0.6f, h, z * 0.98f, p.c.dim, at = 1f)
        p.y += h + z * 0.2f
        val gap = 4.5f
        val w = (p.width - 3 * gap) / 4f
        val th = z * 2.45f
        s.times.forEachIndexed { i, (n, v) ->
            val x = p.left + i * (w + gap)
            p.plateFill(x, p.y, w, th, p.c.card, 3f)
            p.frame(x, p.y, w, th, p.c.line, 0.9f, 3f)
            p.words(when (n) { "T/O" -> "TAKE-OFF"; "TOT" -> "TARGET"; else -> n }, x + 5f, p.y + z * 0.12f, w - 8f, z * 0.85f, z * 0.74f, p.c.dim, true, fam = p.cond, spacing = 0.8f)
            p.words(v.ifEmpty { "—" }, x + 5f, p.y + z * 0.85f, w - 9f, z * 1.5f, z * 1.42f, p.c.ink, true)
        }
        p.y += th
        p.gap(6f)
        if (s.flights.isNotEmpty()) {
            head("PACKAGE")
            p.table(
                listOf(SheetCol("CALLSIGN", 0.4f), SheetCol("FLT"), SheetCol("ROLE", 0.4f), SheetCol("AIRCRAFT", 0.6f, most = 0.34f), SheetCol("INTRA-FLIGHT"), SheetCol("PUSH"), SheetCol("TARGET")),
                s.flights.map { f ->
                    val under = if (spare >= 1 && !f.own) emptyList() else listOf(listOf(faint("T/O ${short(f.takeoff)}")) + seats(f))
                    rowOf(strong(f.callsign), say(f.number), say(f.role), say(f.aircraft, 0.92f), channel(f), say(f.push), strong(f.tot), own = f.own, under = under)
                }, open, steps = 5,
            )
            p.gap(6f)
        }
        yours(open, 6f) { head("YOUR JET") }
        val air = of(At.FLIGHT) + of(At.AREA)
        if (air.isNotEmpty()) { head("IN THE AIR"); p.ladder(air, open, false); p.gap(6f) }
        airfields()
    }

    /** Departure, arrival and alternate side by side, a row per service, every frequency on a line of its own with its radio. */
    private fun airfields() {
        val at = listOf(At.DEP, At.ARR, At.ALT).filter { of(it).isNotEmpty() }
        if (at.isEmpty()) return
        head("AIRFIELDS")
        fun service(r: BriefSheets.Comm) = job(r).let { if (it.equals("Approach", true) || it.equals("Departure", true)) "App / Dep" else it }
        val names = listOf("ATIS", "Ground", "Tower", "App / Dep").let { std -> std.filter { n -> at.any { a -> of(a).any { service(it).equals(n, true) } } } + at.flatMap { a -> of(a).map(::service) }.distinct().filter { n -> std.none { it.equals(n, true) } } }
        val word = mapOf(At.DEP to "DEPARTURE", At.ARR to "ARRIVAL", At.ALT to "ALTERNATE")
        p.table(
            listOf(SheetCol("")) + at.map { a -> SheetCol(listOf(word.getValue(a), field(a).uppercase()).filter { it.isNotEmpty() }.joinToString(" · "), 1f) },
            names.map { n -> SheetRow(listOf(listOf(faint(n))) + at.map { a -> of(a).filter { service(it).equals(n, true) }.flatMap { listOf(uhf(it, 1.06f), vhf(it, 1.06f)) }.filter { it.isNotEmpty() } }) },
            SheetLook(rules = true, posts = true, line = 1.42f),
        )
    }

    fun airfieldRight() {
        p.y = 5f
        head("STEERPOINTS", if (states.isEmpty()) emptyList() else strong("BINGO ${s.bingo}", 1.08f, SheetTone.AMBER) + strong("  JOKER ${s.joker}", 1.08f, SheetTone.AMBER))
        val two = spare < 1
        p.table(
            listOf(SheetCol("#"), SheetCol("POINT", 0.8f), SheetCol("TIME", 0.3f), SheetCol("DIST", right = true), SheetCol("HDG", right = true), SheetCol("CAS", right = true), SheetCol("ALT", right = true), SheetCol("FORM", 0.2f), SheetCol("MIN FUEL", right = true)),
            s.steerpoints.map { r ->
                val note = listOf(if (r.depart.isEmpty()) "" else "leave ${r.depart}", r.action).filter { it.isNotEmpty() }.joinToString(" · ")
                val point = if (note.isEmpty() || !two && r.depart.isEmpty()) listOf(say(name(r))) else listOf(say(name(r)), if (r.depart.isEmpty()) faint(note, 0.84f) else say(note, 0.84f))
                SheetRow(listOf(listOf(strong(r.n.toString(), 1.12f)), point, listOf(strong(r.time, 1.08f)), listOf(say(r.dist)), listOf(say(r.hdg)), listOf(say(r.cas)), listOf(say(r.alt)), listOf(faint(r.form, 0.86f)), listOf(strong(r.minFuel, 1.08f, SheetTone.AMBER))), r.target)
            }, open,
        )
        p.gap(6f)
        if (s.targets.isNotEmpty()) { head("TARGETS"); p.targets(open, false); p.gap(6f) }
        if (s.weather.isNotEmpty()) { head("WEATHER"); p.weather(open); p.gap(6f) }
        if (s.support.isNotEmpty() && spare < 3) { head("SUPPORT"); p.support(open); p.gap(6f) }
        if (threats.isNotEmpty()) { head("THREATS", faint(someThreats, 0.9f)); p.threatRows(open, SheetTone.AMBER) }
    }

    // ================================================================ 4 Route line

    private val soft = SheetLook(rules = true, line = 1.36f, pad = 0.42f)

    private fun banner(title: String, right: SheetWords) {
        val h = z * 2.35f
        p.fill(0f, 0f, 450f, h, p.c.bar)
        p.words(title, 11f, 0f, 190f, h, z * 1.7f, p.c.barInk, true)
        val room = 450f - 22f - minOf(190f, p.widthOf(title, z * 1.7f, true)) - 14f
        val need = minOf(room, p.widthOf(right, z))
        p.line(right, 450f - 11f - need, 0f, need + 1f, h, z, over = p.c.barInk)
        p.y = h
        p.gap(6f)
    }

    /** A framed box with its name on a strip. */
    private fun SheetPen.box(name: String, right: String = "", body: SheetPen.() -> Unit) {
        val strip = z * 1.2f
        val top = y
        val inside = tall { this.y = 0f; body() }
        val h = strip + inside + 1f
        plateFill(left, top, width, h, c.card, 4f)
        plateFill(left, top, width, strip + 3f, c.head, 4f)
        fill(left, top + strip, width, 3f, c.card.takeIf { it.alpha > 0f } ?: c.page)
        words(name, left + z * 0.5f, top, width * (if (right.isEmpty()) 1f else 0.7f) - z, strip, z * 0.86f, c.headInk, true, fam = cond, spacing = 0.8f)
        words(right, left + width * 0.5f, top, width * 0.5f - z * 0.5f, strip, z * 0.86f, c.headInk, true, 1f, cond, 0.8f)
        y = top + strip
        body()
        y = top + h
        frame(left, top, width, h, c.bar, 0.9f, 4f)
        gap(5f)
    }

    fun routeLeft() {
        banner(s.callsign, say(listOf(s.role, s.area, s.packageId.let { if (it.isEmpty()) "" else "Package $it" }).filter { it.isNotBlank() }.joinToString(" · "), 0.96f))
        if (s.flights.isNotEmpty()) p.box("PACKAGE") {
            table(
                listOf(SheetCol("FLIGHT", 0.4f), SheetCol("AIRCRAFT", 0.8f, most = 0.42f), SheetCol("INTRA-FLIGHT"), SheetCol("PUSH", right = true), SheetCol("TARGET TIME", right = true)),
                s.flights.map { f ->
                    val tcn = f.seats.filter { it.tacan.isNotEmpty() }.joinToString("  ") { "${it.name} ${it.tacan}" }
                    if (spare >= 1 && !f.own) rowOf(strong(f.callsign), say(f.aircraft), channel(f), say(f.push), strong(f.tot))
                    else SheetRow(listOf(listOf(strong(f.callsign) + faint(f.number, 0.84f), say(f.role, 0.88f)), listOf(say(f.aircraft), faint(tcn, 0.84f)), listOf(channel(f), faint("T/O ${short(f.takeoff)}", 0.88f)), listOf(say(f.push)), listOf(strong(f.tot, 1.08f))), f.own)
                }, soft,
            )
        }
        val pilots = s.mine?.seats.orEmpty().joinToString("   ") { "${it.name} ${it.pilot.ifEmpty { "—" }}" }
        val rows = (if (pilots.isEmpty()) emptyList() else listOf("PILOTS" to pilots)) + s.own.filter { spare < 2 || it.first != "CARTRIDGE" }
        if (rows.isNotEmpty()) p.box("YOUR FLIGHT", "TAKE-OFF ${s.times.first().second}   LAND $landing") { rows.forEachIndexed { i, (n, v) -> fact(n, v, SheetLook(rules = i < rows.size - 1, line = 1.36f, pad = 0.42f)) } }
        fun SheetPen.list(a: At) = table(
            listOf(SheetCol(flex = 1f, most = 0.42f), SheetCol(most = 0.75f)),
            of(a).map { r ->
                val field = a == At.DEP || a == At.ARR || a == At.ALT
                val lines = listOf(uhf(r, 1.1f), vhf(r, 1.1f)).filter { it.isNotEmpty() }
                SheetRow(listOf(if (field || r.callsign.isEmpty()) listOf(say(job(r))) else listOf(say(r.agency), faint(r.callsign, 0.84f)), lines))
            }, soft, false,
        )
        fun SheetPen.boxOf(name: String, a: At) { if (of(a).isNotEmpty()) box((name + " " + field(a).uppercase()).trim()) { list(a) } }
        p.two(6f, {
            boxOf("1 · DEPART", At.DEP); boxOf("3 · RECOVER", At.ARR)
        }, {
            if (of(At.FLIGHT).isNotEmpty() || of(At.AREA).isNotEmpty()) box("2 · MISSION") { list(At.FLIGHT); if (of(At.FLIGHT).isNotEmpty() && of(At.AREA).isNotEmpty()) fill(left, y - 0.25f, width, 0.5f, c.line); list(At.AREA) }
            boxOf("4 · ALTERNATE", At.ALT)
        })
    }

    fun routeRight() {
        banner("Route", if (states.isEmpty()) emptyList() else strong("BINGO ${s.bingo}", 1.2f) + strong("   JOKER ${s.joker}", 1.2f))
        val step = z * 2.42f
        val x = 25f
        val r0 = z * 0.86f
        fun mid(i: Int) = p.y + step * (i + 0.5f)
        val pts = s.steerpoints
        val at = pts.indexOfFirst { it.target }
        pts.forEachIndexed { i, a ->
            val b = pts.getOrNull(i + 1) ?: return@forEachIndexed
            // the run in and out of the target heavier; the way to the alternate dashed
            val hot = at >= 0 && (i == at - 1 || i == at)
            p.stroke(x, mid(i), x, mid(i + 1), if (b.alternate) p.c.dim else p.c.headInk, if (hot) 4.4f else 2f, b.alternate)
        }
        pts.forEachIndexed { i, a ->
            val m = mid(i)
            val top = m - step / 2
            if (i > 0) p.fill(x + 18f, top - 0.25f, p.left + p.width - x - 18f, 0.5f, p.c.line)
            if (a.target) p.fill(x - r0, m - r0, 2 * r0, 2 * r0, p.c.red) else p.ring(x, m, r0, p.c.page, p.c.headInk, 1.8f)
            p.words(a.n.toString(), x - r0, m - r0, 2 * r0, 2 * r0, z * 1.02f, if (a.target) Color.White else p.c.ink, true, 0.5f)
            val sub = listOf(if (a.depart.isEmpty()) "" else "leave ${a.depart}", a.action, a.form).filter { it.isNotEmpty() }.joinToString(" · ")
            fun pair(x0: Float, w: Float, one: SheetWords, two: SheetWords, right: Boolean = false) {
                if (two.isEmpty()) p.line(one, x0, top, w, step, z, right)
                else { p.line(one, x0, top + step * 0.09f, w, step * 0.46f, z, right); p.line(two, x0, top + step * 0.51f, w, step * 0.4f, z, right) }
            }
            pair(47f, 138f, strong(name(a), 1.1f), faint(sub, 0.84f))
            pair(188f, 74f, strong(a.time, 1.2f), emptyList(), true)
            val leg = listOf(if (a.hdg.isEmpty()) "" else a.hdg + "°", if (a.dist.isEmpty()) "" else a.dist + " nm").filter { it.isNotEmpty() }.joinToString(" · ")
            val fly = listOf(if (a.cas.isEmpty()) "" else a.cas + " kt", a.alt.trimEnd('M').let { if (it.isEmpty()) "" else it + "M ft" }).filter { it.isNotEmpty() }.joinToString(" · ")
            pair(276f, 100f, say(leg), faint(fly, 0.88f))
            pair(372f, 68f, strong(a.minFuel, 1.2f, SheetTone.AMBER), if (a.bingo) faint("bingo point", 0.76f) else emptyList(), true)
        }
        p.y += step * pts.size
        p.gap(4f)
        if (s.targets.isNotEmpty()) p.box("TARGETS") { targets(soft, false) }
        if (s.weather.isNotEmpty()) p.box("WEATHER") { weather(soft) }
        val sup = s.support.isNotEmpty() && spare < 3
        fun SheetPen.sup() = box("SUPPORT") {
            table(listOf(SheetCol(flex = 1f, most = 1f)), s.support.map { x -> SheetRow(listOf(listOf(strong(x.callsign, 0.94f) + say(x.role, 0.94f) + (if (x.tacan.isEmpty()) emptyList() else faint("TCN", 0.78f) + strong(x.tacan, 0.94f)), faint(x.where, 0.86f)))) }, soft, false)
        }
        fun SheetPen.thr() = box("THREATS", someThreats.uppercase()) { threatRows(SheetLook(rules = true, line = 1.3f, pad = 0.42f), SheetTone.RED) }
        if (sup && threats.isNotEmpty()) p.two(6f, { sup() }, { thr() }) else if (sup) p.sup() else if (threats.isNotEmpty()) p.thr()
    }

    // ================================================================ 5 Plain

    private val list = SheetLook(rules = false, line = 1.36f)
    private fun strip(name: String, right: String = "") {
        val h = z * 1.3f
        p.fill(p.left, p.y, p.width, h, p.c.bar)
        p.words(name.uppercase(), p.left + z * 0.45f, p.y, p.width * 0.6f, h, z * 0.92f, p.c.barInk, true, fam = p.cond, spacing = 0.8f)
        p.words(right, p.left + p.width * 0.4f, p.y, p.width * 0.6f - z * 0.45f, h, z * 0.92f, p.c.barInk, true, 1f)
        p.y += h
    }

    fun plainLeft() {
        p.words(s.callsign, p.left, 5f, 200f, 22f, 17f, p.c.ink, true)
        val w = minOf(200f, p.widthOf(s.callsign, 17f, true))
        p.words(listOf(s.role, s.packageLine).filter { it.isNotBlank() }.joinToString(" · "), p.left + w + 12f, 6.5f, p.width - w - 12f, 22f, 10.5f, p.c.dim, at = 1f)
        p.fill(p.left, 28f, p.width, 1.4f, p.c.ink)
        p.y = 31f
        p.line(s.times.flatMap { (n, v) -> faint(n, 0.86f) + strong(v.ifEmpty { "—" }, 1.2f) + say(" ") }, p.left, p.y, p.width, z * 1.7f, z * 1.05f)
        p.y += z * 1.7f
        p.gap(3f)
        if (s.flights.isNotEmpty()) {
            strip("Package")
            p.table(
                listOf(SheetCol("CALLSIGN", 0.3f), SheetCol("FLT"), SheetCol("ROLE", 0.4f), SheetCol("AIRCRAFT", 0.6f, most = 0.34f), SheetCol("T/O"), SheetCol("PUSH"), SheetCol("TOT"), SheetCol("RADIO")),
                s.flights.map { f -> rowOf(strong(f.callsign), say(f.number), say(f.role), say(f.aircraft), say(f.takeoff), say(f.push), say(f.tot), channel(f), own = f.own, under = if (seats(f).isEmpty()) emptyList() else listOf(seats(f))) }, list,
            )
            p.gap(5f)
        }
        yours(list) { strip("Your flight") }
        if (s.ladder.isNotEmpty()) { strip("Comm ladder"); p.ladder(s.ladder, list, true, notes = spare < 1) }
    }

    fun plainRight() {
        p.y = 6f
        strip("Steerpoints", states)
        p.steerpoints(list, action = true, form = spare < 1)
        p.gap(5f)
        if (s.targets.isNotEmpty()) { strip("Target steerpoints"); p.targets(list, true); p.gap(5f) }
        if (s.weather.isNotEmpty()) { strip("Weather"); p.weather(list); p.gap(5f) }
        if (s.support.isNotEmpty() && spare < 3) { strip("Support"); p.support(list); p.gap(5f) }
        if (threats.isNotEmpty()) { strip("Ground threats briefed", someThreats); p.threatRows(list) }
    }
}
