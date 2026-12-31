package com.bmscompanion.app.ui.screens

import com.bmscompanion.app.ui.components.BandedRows
import com.bmscompanion.app.ui.components.headBand
import com.bmscompanion.app.ui.theme.hudRound
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.bmscompanion.app.data.Airport
import com.bmscompanion.app.data.Platform
import com.bmscompanion.app.data.Theater
import com.bmscompanion.app.data.airfield.Airfield
import com.bmscompanion.app.data.wdp.PopupCoords
import com.bmscompanion.app.data.wdp.WdpCoords
import com.bmscompanion.app.ui.components.Fmt
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.screens.wdp.WdpProbe
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra
import kotlinx.coroutines.delay

/**
 * A field's position as the F-16's DED STPT page takes it: "N 37°01.699'" / "E 127°53.116'", and the keys that type
 * it — the hemisphere first (ICP 2 N, 8 S, 6 E, 4 W; since 4.33 nothing else is accepted, Training Manual 4.38.1
 * p. 70), then the degrees and the minutes to a thousandth as plain digits, then ENTR: "N 3701699", "E 12753116".
 * [checked] is false where the theater has no BMS grid and the projection string stands in (the Falklands).
 */
data class DedCoords(val lat: String, val lng: String, val latKeys: String, val lngKeys: String, val checked: Boolean)

/**
 * [north]/[east] theater feet as [DedCoords], through the Planner's own conversion (`WdpCoords.coordData` +
 * `PopupCoords.feetToCoordsBoth`): BMS's own latitude and longitude, the figure its AIPs print as "BMS coord" and its
 * ACMI records. Null where the theater has no projection the app can honour.
 */
fun dedCoords(c: PopupCoords.CoordData?, north: Double, east: Double): DedCoords? {
    if (c == null || !c.enableNewTerrain) return null
    val s = runCatching { PopupCoords.feetToCoordsBoth(c, north, east) }.getOrNull() ?: return null
    if (s == PopupCoords.ZERO) return null
    val (n, e) = runCatching { PopupCoords.hemispheres(s) }.getOrNull() ?: return null
    fun part(h: String): Pair<String, String>? {
        if (h.length < 2) return null
        val hemi = h[0]
        val deg = h.substring(1).substringBefore(',', "")
        val min = h.substring(1).substringAfter(',', "")
        if (deg.isEmpty() || min.length != 6 || min[2] != '.') return null
        return "$hemi $deg°$min'" to "$hemi $deg${min.replace(".", "")}"
    }
    val lat = part(n) ?: return null
    val lng = part(e) ?: return null
    return DedCoords(lat.first, lng.first, lat.second, lng.second, checked = !c.tm.appProjection)
}

/** The airfield as one more steerpoint for a divert, in BMS's own figures. Null for a carrier or no projection. */
fun divertCoords(th: Theater, a: Airport): DedCoords? =
    if (divertIsShip(a)) null else dedCoords(WdpCoords.coordData(th), a.x, a.y)

/** A ship: no fixed position to give (by name, by type, or the Falklands' "Airbase" fleet — see [airportKind]). */
fun divertIsShip(a: Airport) = airportKind(a) == "Carrier" || a.type.equals("Carrier", ignoreCase = true)

/** A radio table column: label, figure and the short note after it on one line. */
private val RADIO_COL = 200.dp
/** A runway's line at its shortest: its name, "9,004 ft", "2,745 m" (the width is left out where it does not fit) */
private val RUNWAY_COL = 190.dp
private val RADIO_GAP = 10.dp
private val PAD_H = 12.dp

/**
 * Under an airfield's ground chart: what a pilot diverting there needs, in one compact card, **Info** — first
 * the coordinates as one tight block (LAT and LNG as BMS shows them — the DED's own format — and ELEV), right under
 * them the runways, length × width in feet from BMS's own runway rectangles ([runwayFigures]), a hairline,
 * then the radios as a dense table of label, figure and band: every frequency the field has, in the order a divert
 * uses them (Approach, the TACAN, Tower, Ground, the ILS, ATIS, then Base Ops and LSO). Both tables sit on the same
 * columns (as many as the chart's column has room for, at most three, each read downwards), so every label and
 * figure lines up. No DED keys and no note: the figures alone, readable at a glance in flight. A tap on a line copies its
 * figure. A carrier has no fixed position (it steams into wind), so it says so where the coordinates would be. The
 * radios are the page's only list of the field's frequencies (they replaced the old "Radio frequencies" card).
 */
@Composable
internal fun DivertBlock(
    th: Theater, a: Airport, modifier: Modifier = Modifier,
    /** false: the tables alone, no card of their own (the Mission map's airfield card holds them) */
    framed: Boolean = true,
    /** the narrowest a column may be: the Mission map's card takes two narrower ones rather than one */
    colWidth: Dp = RADIO_COL,
    /** the width of a line's label ("APPROACH"); the Mission map's card takes a little less */
    labelWidth: Dp = 64.dp,
) {
    val ship = divertIsShip(a)
    val coords = remember(th, a.id) { divertCoords(th, a) }
    val clip = LocalClipboardManager.current
    var copied by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(copied) { if (copied != null) { delay(1500); copied = null } }
    val copy: (String, String) -> Unit = { key, text ->
        runCatching { Platform.copyText?.invoke(text) ?: clip.setText(AnnotatedString(text)) }
        copied = key
    }
    val radios = radioCells(a, ship)  // not remembered: its inks are the skin's live colours
    // the runways' length and width: BMS's own runway rectangles, which the airport record carries
    val runways = if (ship) emptyList() else runwayCells(runwayFigures(a))
    // The width is worked out here, once: both tables lay their columns on it, so the coordinates' labels and
    // figures stand exactly over the radios'. As many columns as fit (at most three), each read downwards.
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val cols = ((maxWidth - (if (framed) PAD_H * 2 else 0.dp) + RADIO_GAP) / (colWidth + RADIO_GAP)).toInt().coerceIn(1, 3)
        // a runway's line is longer (feet, then metres), so its columns may be fewer than the others' (the Mission map
        // card's narrow ones)
        val rwCols = ((maxWidth - (if (framed) PAD_H * 2 else 0.dp) + RADIO_GAP) / (RUNWAY_COL + RADIO_GAP)).toInt().coerceIn(1, cols)
        val body: @Composable ColumnScope.() -> Unit = {
            when {
                ship -> {
                    Text("Moves with the ship", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Hud.Text)
                    Text(
                        "No fixed position: it steams into wind. Home on its TACAN, then call approach.",
                        fontSize = 10.5.sp, lineHeight = 13.sp, color = Hud.TextDim,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
                coords == null -> Text(
                    "No latitude and longitude for this theater.", fontSize = 11.sp, color = Hud.TextDim,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            // the coordinates, one tight block (LAT and LNG as BMS shows them, then ELEV), then a hairline, the radios
            val position = coordCells(a, coords)
            if (position.isNotEmpty()) FieldTable(position, cols, copied, copy, labelWidth)
            // the runways, length × width in feet, on the same columns right under the position, at the tables' own
            // spacing (no rule: both are the field itself)
            if (runways.isNotEmpty()) {
                if (position.isNotEmpty()) Spacer(Modifier.height(2.dp))
                FieldTable(runways, rwCols, copied, copy, labelWidth)
            }
            Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Hud.Outline.copy(alpha = 0.55f)))
            FieldTable(radios, cols, copied, copy, labelWidth)
        }
        if (framed) CompactBox("Info", Hud.Green, Modifier.fillMaxWidth().airfieldProbe("info"), body)
        else Column(Modifier.fillMaxWidth(), content = body)
    }
}

/**
 * Where a part of the airfield page was laid out ("airfield/chart", "airfield/info"), for the
 * headless checks (`--divertrender`), through the Planner's probe; nothing is recorded unless a check turned it on.
 */
internal fun Modifier.airfieldProbe(name: String): Modifier =
    if (!WdpProbe.on) this else onGloballyPositioned { WdpProbe.rects["airfield/$name"] = Rect(it.positionInRoot(), it.size.toSize()) }

/** A small card: the app's panel, with less padding and a smaller heading than a [SectionCard]. */
@Composable
private fun CompactBox(title: String, accent: Color, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    if (Hud.onPaper) {
        SectionCard(title, modifier, accent = accent) { Column { content() } }
        return
    }
    // flat, as every section heading on screen (the review, #5 and #30): the legend in the dim ink over a hairline,
    // no panel, no tick, no hue; the rows under it ruled
    // 2 dp in, so the legend and the rules line up with the ground chart's edge above
    Column(modifier.padding(horizontal = 2.dp, vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth().headBand().padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title.uppercase(), style = com.bmscompanion.app.ui.components.headingStyle(),
                color = Hud.Head, modifier = Modifier.weight(1f), maxLines = 1,
            )
            Text("tap to copy", fontSize = 10.sp, color = Hud.TextFaint, maxLines = 1)
        }
        Spacer(Modifier.height(4.dp))
        content()
    }
}

/** LAT and LNG as BMS shows them (none for a ship or a theater without a projection), then the elevation. */
private fun coordCells(a: Airport, c: DedCoords?): List<InfoCell> = buildList {
    if (c != null) {
        add(InfoCell("lat", "LAT", c.lat, null, Hud.Green))
        add(InfoCell("lng", "LNG", c.lng, null, Hud.Green))
    }
    a.elevationFt?.let { e -> add(InfoCell("elev", "ELEV", "${Fmt.num(e)} ft", null, Hud.Green, copyText = e.toString())) }
}

/**
 * A runway as the Info box gives it: [name] as the airport record writes it ("09L/27R"), [lengthFt] and [widthFt] the
 * runway rectangle BMS authors in the field's own data (header type 8) — the figure its ground charts print in metres
 * ("2745 X 45 M" at Osan is this 9,004 × 149 ft), which the airport record carries since 1.4.1. [exact] false: the field
 * has no rectangle, and [lengthFt] is the extractor's estimate (between the threshold lights), with no width.
 */
internal data class RunwayFigure(val name: String, val lengthFt: Int, val widthFt: Int?, val exact: Boolean)

/**
 * Every runway of [a] in feet, from the airport record (BMS's runway rectangles, [Runway.lenEst] where a field has
 * none). Two single ends the record lists apart but which are one strip's two ends (the same rectangle, reciprocal
 * numbers: Capodichino's "06" and "24") are one line, "06/24". Nothing for a ship ([chart] only tells one).
 */
internal fun runwayFigures(a: Airport, chart: Airfield? = null): List<RunwayFigure> {
    if (chart?.ship != null || divertIsShip(a)) return emptyList()
    val figs = a.runways.mapNotNull { r ->
        r.lengthFt?.takeIf { it > 0 }?.let { RunwayFigure(r.name, it, r.widthFt?.takeIf { w -> w > 0 }, exact = !r.lenEst) }
    }
    fun num(name: String) = name.takeWhile { it.isDigit() }.toIntOrNull()
    val out = mutableListOf<RunwayFigure>()
    for (f in figs) {
        val n = num(f.name)
        val i = out.indexOfFirst { o ->
            val m = num(o.name)
            !o.name.contains('/') && !f.name.contains('/') && n != null && m != null && o.exact && f.exact &&
                o.lengthFt == f.lengthFt && o.widthFt == f.widthFt && kotlin.math.abs(kotlin.math.abs(n - m) - 18) <= 2
        }
        if (i < 0) out += f
        else out[i] = out[i].copy(name = listOf(out[i].name, f.name).sortedBy { num(it) }.joinToString("/"))
    }
    return out
}

/** The runways as lines of the Info box: the runway, its length, its width; a tap copies the length. */
private fun runwayCells(figs: List<RunwayFigure>): List<InfoCell> = figs.mapIndexed { i, r ->
    // the length is the figure: "9,004 ft" in the table's bold, then "2,745 m" (what BMS's ground charts print, so the
    // two can be matched), then small "· 149 ft wide", which a line too narrow for it leaves out
    val approx = if (r.exact) "" else "≈ "
    val metres = approx + Fmt.num(runwayMetres(r.lengthFt)) + " m"
    InfoCell(
        "rwy$i", r.name, approx + "${Fmt.num(r.lengthFt)} ft",
        metres + (r.widthFt?.let { " · $it ft wide" } ?: ""), Hud.Cyan, copyText = r.lengthFt.toString(),
        subShort = metres,
    )
}

/**
 * A runway figure in feet as the metres BMS's ground charts print: the theater's own metre (its grid counts 3.27998 ft
 * a metre, `MapProjection`), rounded to the metre. On seven charted runways (`--divertrender` 1b) it gives the chart's
 * figure on four and is 1 m off on three (Gunsan 2,750 for 2,749, Gumi 1,780 for 1,781, Souda 3,351 for 3,350) — the
 * charts' own rounding; 0.3048 m a foot gives it on three and is 1 m off on four.
 */
internal fun runwayMetres(ft: Int): Int = kotlin.math.round(ft / 3.27998).toInt()

/** A navaid's ident in its station name: "Songtan VORTAC (SOT) 116X" → SOT. */
private val IDENT = Regex("""\(([A-Z0-9]{2,4})\)""")

/** One line of the Info box: label, figure, a short note after it (band, ident, runway), and what a tap copies. */
private data class InfoCell(
    val key: String, val label: String, val value: String?, val sub: String?, val color: Color, val copyText: String? = null,
    /** what the note becomes where [sub] does not fit the line (a runway drops its width) */
    val subShort: String? = null,
)

/** The field's frequencies in divert order: Approach, TACAN, Tower, Ground, ILS, ATIS, Base Ops, LSO. */
private fun radioCells(a: Airport, ship: Boolean): List<InfoCell> {
    val f = a.freqs
    val ilsEnds = a.runways.flatMap { r -> r.ends.filter { it.ils != null } }
    val ilsByFreq = ilsEnds.groupBy { it.ils!! }
    val ilsFirst = ilsByFreq.keys.firstOrNull()
    val ilsSub = ilsByFreq.entries.mapIndexed { i, (fq, ends) ->
        val rw = ends.joinToString(" ") { it.designator.removePrefix("Deck ").ifBlank { "deck" } }
        if (i == 0) "RWY $rw" else "$rw $fq"
    }.joinToString(" · ").ifBlank { null }
    return buildList {
        add(InfoCell("app", "APPROACH", f?.approachUhf, "UHF", Hud.Amber))
        // the station's ident where its name carries one ("Kunsan VORTAC (KUZ)" → KUZ), else the name; then the range
        val tcnSub = a.tacan?.let { t ->
            val id = t.station?.let { s -> IDENT.find(s)?.groupValues?.get(1) ?: s }
            listOfNotNull(id, t.rangeNm?.let { "$it nm" }).joinToString(" · ")
        }
        add(InfoCell("tcn", "TACAN", a.tacan?.label, tcnSub, Hud.Green))
        // a tower on VHF alone (Israel's Egyptian, Jordanian and Syrian fields, ~30 of them) shows its VHF, not a dash
        val twrUhf = f?.towerUhf?.takeIf { it.isNotBlank() }
        val twrVhf = f?.towerVhf?.takeIf { it.isNotBlank() }
        add(InfoCell("twr", "TOWER", twrUhf ?: twrVhf, if (twrUhf != null) twrVhf?.let { "VHF $it" } ?: "UHF" else if (twrVhf != null) "VHF" else null, Hud.Amber))
        f?.groundUhf?.let { add(InfoCell("gnd", "GROUND", it, "UHF", Hud.TextDim)) }
        if (ilsFirst != null || !ship) add(InfoCell("ils", "ILS", ilsFirst, ilsSub, Hud.Cyan))
        f?.atisVhf?.takeIf { it.isNotBlank() }?.let { add(InfoCell("atis", "ATIS", it, "VHF", Hud.TextDim)) }
        // the rest of what the field publishes (the old "Radio frequencies" card listed these too)
        f?.opsUhf?.takeIf { it.isNotBlank() }?.let { add(InfoCell("ops", "BASE OPS", it, "UHF", Hud.TextDim)) }
        f?.lsoUhf?.takeIf { it.isNotBlank() }?.let { add(InfoCell("lso", "LSO", it, "UHF", Hud.TextDim)) }
    }
}

/**
 * A dense table, one line a figure, on [cols] columns (always that many, so two tables over each other line up),
 * read down each column so the order holds: with two, Approach, TACAN, Tower, Ground down the first, ILS, ATIS,
 * Base Ops, LSO down the next.
 */
@Composable
private fun FieldTable(cells: List<InfoCell>, cols: Int, copied: String?, copy: (String, String) -> Unit, labelWidth: Dp = 64.dp) {
    val rows = (cells.size + cols - 1) / cols
    // a line across the columns, every second one shaded (the columns still read downwards)
    if (!Hud.onPaper) {
        BandedRows(bleed = 0.dp, minRow = 24.dp, least = 2) {
            for (ri in 0 until rows) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RADIO_GAP)) {
                for (ci in 0 until cols) Box(Modifier.weight(1f)) {
                    cells.getOrNull(ci * rows + ri)?.let { cell -> InfoRow(cell, copied == cell.key, labelWidth) { v -> copy(cell.key, v) } }
                }
            }
        }
        return
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RADIO_GAP)) {
        for (ci in 0 until cols) {
            Column(Modifier.weight(1f)) {
                cells.drop(ci * rows).take(rows).forEach { cell -> InfoRow(cell, copied == cell.key, labelWidth) { v -> copy(cell.key, v) } }
            }
        }
    }
}

@Composable
private fun InfoRow(c: InfoCell, copied: Boolean, labelWidth: Dp, onCopy: (String) -> Unit) {
    val value = c.value?.takeIf { it.isNotBlank() }
    val copyText = c.copyText ?: value
    // on paper a hairline under each figure; on screen the table shades every second line instead ([FieldTable])
    val paper = Hud.onPaper
    val rule = Hud.Outline.copy(alpha = 0.7f)
    Row(
        Modifier.fillMaxWidth()
            .drawBehind { if (paper) drawRect(rule, androidx.compose.ui.geometry.Offset(0f, size.height - 1f), androidx.compose.ui.geometry.Size(size.width, 1f)) }
            .then(if (copyText != null) Modifier.clickable { onCopy(copyText) } else Modifier)
            .padding(horizontal = if (paper) 2.dp else 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            // one ink for every label on screen (sign-off S2: the hues said nothing the words do not); paper keeps its own
            c.label, style = LocalExtra.current.overline.copy(fontSize = 9.5.sp, letterSpacing = 0.6.sp), color = if (Hud.onPaper) c.color else Hud.Label,
            maxLines = 1, softWrap = false, modifier = Modifier.width(labelWidth),
        )
        Text(
            value ?: "none", style = LocalExtra.current.mono.copy(fontSize = 14.5.sp, lineHeight = 18.sp), fontWeight = FontWeight.Bold,
            color = if (value != null) Hud.Text else Hud.TextFaint, maxLines = 1, softWrap = false,
        )
        Spacer(Modifier.width(6.dp))
        // a figure the field does not have says "none", without its band
        // a note too long for the line takes its short form where it has one (kept per note and width)
        var short by remember(c.sub, c.subShort) { mutableStateOf(false) }
        val sub = if (copied) "copied" else (if (short && c.subShort != null) c.subShort else c.sub).takeIf { value != null }
        Text(
            sub.orEmpty(), fontSize = 10.sp, lineHeight = 12.sp, color = if (copied) Hud.Green else Hud.TextDim,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            onTextLayout = { if (!copied && !short && c.subShort != null && it.hasVisualOverflow) short = true },
        )
    }
}
