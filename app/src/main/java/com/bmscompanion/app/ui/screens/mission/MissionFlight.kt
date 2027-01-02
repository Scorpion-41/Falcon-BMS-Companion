package com.bmscompanion.app.ui.screens.mission

import com.bmscompanion.app.ui.components.BandedRows
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.mission.Live
import com.bmscompanion.app.data.mission.MfdKey
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.components.Masonry
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.components.safeText
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.LocalExtra
import com.bmscompanion.app.ui.theme.Mono
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.runtime.rememberCoroutineScope
import com.bmscompanion.app.ui.components.RttView
import com.bmscompanion.app.ui.components.rememberRttState
import com.bmscompanion.app.ui.components.isMedium
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput

/*
 * There is no Flight pane any more. Ownship, the RWR scope, the DED and the picture were each a Dashboard card as
 * well as a panel here, so the tab was a second copy of a screen the pilot had already arranged for himself. What it
 * drew lives on below, and the "In flight" layout puts those four out the way the tab did.
 */

@Composable
fun FlightTiles(live: Live?, bull: Pair<Double, Double>?, compact: Boolean) {
    val l = live?.takeIf { it.flying }
    // out of 3D a quiet heading row, not a heading over a dash (LiveCardIdle); paper keeps its words
    if (l == null && !Hud.onPaper) { LiveCardIdle("Ownship"); return }
    SectionCard("Ownship", accent = Hud.Amber, trailing = { l?.aircraft?.let { Text(it, fontSize = 11.sp, color = Hud.TextDim) } }) {
        if (l == null) {
            NotIn3DText()
            return@SectionCard
        }
        val fuelLow = l.bingo > 0 && l.fuelTotal <= l.bingo
        val groups = buildList {
            add(
                "FLIGHT" to listOfNotNull(
                    FlightRow("Altitude", "%,d".format(Locale.US, l.altFt.toInt()), "ft"),
                    FlightRow("Airspeed", "${l.kias.toInt()}", "KIAS"),
                    FlightRow("Mach", "%.2f".format(Locale.US, l.mach), null),
                    FlightRow("Heading", "%03d°".format(Locale.US, l.hdgMag.toInt()), "mag"),
                    FlightRow("Ground speed", "${l.gsKts.toInt()}", "kt"),
                    if (!compact) FlightRow("Vertical speed", "%+,d".format(Locale.US, l.vviFpm.toInt()), "fpm") else null,
                    if (!compact) FlightRow("G / AOA", "%.1f".format(Locale.US, l.gLoad), "%.1f°".format(Locale.US, l.aoa)) else null,
                ),
            )
            add(
                "FUEL & COUNTERMEASURES" to listOfNotNull(
                    FlightRow("Fuel total", "%,d".format(Locale.US, l.fuelTotal.toInt()), "lb", if (fuelLow) Hud.Red else Hud.Text),
                    if (l.bingo > 0) FlightRow("Bingo", "%,d".format(Locale.US, l.bingo.toInt()), "lb", Hud.TextDim) else null,
                    if (!compact) FlightRow("Internal / ext", "%,d / %,d".format(Locale.US, l.fuelInternal.toInt(), l.fuelExternal.toInt()), "lb") else null,
                    FlightRow("Fuel flow", "%,d".format(Locale.US, l.fuelFlow.toInt()), "pph"),
                    FlightRow("Chaff", "${l.chaff}", null, if (l.chaff <= 10) Hud.Amber else Hud.Text),
                    FlightRow("Flares", "${l.flares}", null, if (l.flares <= 5) Hud.Amber else Hud.Text),
                ),
            )
            add(
                "NAV & RADIO" to listOfNotNull(
                    bull?.let { FlightRow("Bullseye", bra(it.first, it.second, l.x, l.y), "you", Hud.Cyan) },
                    l.tacan?.let { FlightRow("TACAN", it, l.beaconNm?.takeIf { d -> d > 0 }?.let { d -> "%03d° %.0fnm".format(Locale.US, (l.beaconBrg ?: 0.0).toInt(), d) }) },
                    // the other source (UFC/DED or AUX COMM panel) when it holds a different channel, e.g. the home base
                    listOfNotNull(l.tacanUfc?.let { "UFC" to it }, l.tacanAux?.let { "AUX" to it }).firstOrNull { it.second != l.tacan }
                        ?.let { (src, ch) -> FlightRow("TACAN $src", ch, null, Hud.TextDim) },
                    if (l.uhfFreq > 0) FlightRow("UHF", "%.3f".format(Locale.US, l.uhfFreq / 1000.0), "ch ${l.uhfPreset}") else null,
                    if (!compact && l.timeSec > 0) FlightRow("Time", zulu(l.timeSec), null) else null,
                ),
            )
        }.filter { it.second.isNotEmpty() }

        if (compact) {
            // map side panel: one dense two-column table so the picture and steerpoints stay visible
            CompactFlightTable(groups.flatMap { it.second }.filter { it.label != "Mach" })
        } else BoxWithConstraints {
            // side-by-side groups when there is room, stacked otherwise
            val cols = when { maxWidth >= 760.dp -> 3; maxWidth >= 520.dp -> 2; else -> 1 }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                groups.chunkedInto(cols).forEach { colGroups ->
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        colGroups.forEach { (title, rows) -> FlightTable(title, rows) }
                    }
                }
            }
        }
        if (l.fuelTotal > 0) {
            Spacer(Modifier.height(10.dp))
            val maxFuel = maxOf(l.fuelTotal, 7200.0 + l.fuelExternal)
            LinearProgressIndicator(
                progress = { (l.fuelTotal / maxFuel).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = if (fuelLow) Hud.Red else Hud.Green, trackColor = Hud.Surface3,
            )
        }
    }
}

private data class FlightRow(val label: String, val value: String, val unit: String?, val color: Color = Hud.Text)

/** Splits groups into [n] columns while keeping their order. */
private fun <T> List<T>.chunkedInto(n: Int): List<List<T>> = if (n <= 1) listOf(this) else List(n) { i -> filterIndexed { idx, _ -> idx % n == i } }.filter { it.isNotEmpty() }

@Composable
private fun CompactFlightTable(rows: List<FlightRow>) {
    // paper keeps its tinted box; on screen the app's one row shade, no box (the owner, 12-31)
    val paper = Hud.onPaper
    val body = @Composable {
        rows.chunked(2).forEachIndexed { i, pair ->
            Row(Modifier.fillMaxWidth().background(if (paper && i % 2 == 0) Hud.Surface2 else Color.Transparent).padding(horizontal = if (paper) 8.dp else 4.dp, vertical = 5.dp)) {
                pair.forEach { r ->
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(r.label.uppercase(Locale.US), fontSize = 10.sp, color = Hud.Label, fontWeight = com.bmscompanion.app.ui.components.labelWeight(), maxLines = 1, modifier = Modifier.weight(1f))
                        Text(r.value, style = LocalExtra.current.monoSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = r.color, maxLines = 1, modifier = Modifier.padding(end = 8.dp))
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    if (paper) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(1.dp, Hud.Outline.copy(alpha = 0.5f), RoundedCornerShape(8.dp))) { body() }
    else BandedRows { body() }
}

/** Instrument-style table: label left, value right-aligned, unit in a narrow column. */
@Composable
private fun FlightTable(title: String, rows: List<FlightRow>) {
    Column {
        Text(title, style = LocalExtra.current.overline, color = Hud.LabelFaint, modifier = Modifier.padding(bottom = 4.dp))
        val paper = Hud.onPaper
        val body = @Composable {
            rows.forEachIndexed { i, r ->
                Row(
                    Modifier.fillMaxWidth().background(if (paper && i % 2 == 0) Hud.Surface2 else Color.Transparent).padding(horizontal = if (paper) 10.dp else 4.dp, vertical = if (paper) 6.dp else 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(r.label, fontSize = 13.sp, color = Hud.Label, fontWeight = com.bmscompanion.app.ui.components.labelWeight(), modifier = Modifier.weight(1f), maxLines = 1)
                    Text(r.value, style = LocalExtra.current.mono.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold), color = r.color, maxLines = 1)
                    Text(r.unit ?: "", fontSize = 11.sp, color = Hud.TextFaint, maxLines = 1, modifier = Modifier.padding(start = 6.dp).widthIn(min = 38.dp))
                }
            }
        }
        if (paper) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(1.dp, Hud.Outline.copy(alpha = 0.5f), RoundedCornerShape(8.dp))) { body() }
        else BandedRows { body() }
    }
}

/** ALR-56M style threat display. Symbols sit at their bearing relative to the nose; radius follows BMS lethality. */
@Composable
fun RwrScope(l: Live, modifier: Modifier) {
    val tm = rememberTextMeasurer()
    var flash by remember { mutableStateOf(false) }
    // the scope is redrawn twice a second only while something on it flashes: a new emitter or a launch
    val flashes = l.rwr.any { it.new || it.launch }
    LaunchedEffect(flashes) { flash = false; while (flashes) { delay(250); com.bmscompanion.app.data.AppVisible.await(); flash = !flash } }
    val green = Color(0xFF6CFF8E)
    Canvas(modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF020805))) {
        val c = center
        val r = size.minDimension / 2 * 0.94f
        drawCircle(green.copy(alpha = 0.35f), r, c, style = Stroke(2f))
        drawCircle(green.copy(alpha = 0.25f), r * 0.5f, c, style = Stroke(1.5f))
        drawCircle(green.copy(alpha = 0.18f), r * 0.2f, c, style = Stroke(1.5f))
        for (a in 0 until 360 step 30) {
            val rad = Math.toRadians(a.toDouble())
            val inner = if (a % 90 == 0) r * 0.9f else r * 0.95f
            drawLine(green.copy(alpha = 0.4f), c + Offset((sin(rad) * inner).toFloat(), (-cos(rad) * inner).toFloat()), c + Offset((sin(rad) * r).toFloat(), (-cos(rad) * r).toFloat()), 2f)
        }
        // own aircraft cross
        drawLine(green.copy(alpha = 0.5f), c - Offset(0f, 10f), c + Offset(0f, 10f), 2f)
        drawLine(green.copy(alpha = 0.5f), c - Offset(8f, 2f), c + Offset(8f, -2f), 2f)
        val base = TextStyle(color = green, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = (r / 11 / density).sp)
        l.rwr.forEach { e ->
            val rel = Math.toRadians(e.brg - l.hdgTrue)
            val rr = r * e.lethality.toFloat().coerceIn(0.25f, 0.8f) / 0.8f * 0.85f
            val p = c + Offset((sin(rel) * rr).toFloat(), (-cos(rel) * rr).toFloat())
            val col = if (e.launch || e.lock) Color(0xFFFF6B6B) else green
            val big = e.new && flash
            val style = base.copy(color = col, fontSize = base.fontSize * if (big) 1.35f else 1f)
            when (rwrGlyph(e.sym)) {
                "adv", "basic" -> {
                    val s = r / 14 * if (big) 1.35f else 1f
                    val hat = Path().apply { moveTo(p.x - s, p.y + s * 0.3f); lineTo(p.x, p.y - s * 0.7f); lineTo(p.x + s, p.y + s * 0.3f) }
                    drawPath(hat, col, style = Stroke(3f, cap = StrokeCap.Round))
                    if (e.sym == 2) drawLine(col, Offset(p.x, p.y - s * 0.7f), Offset(p.x, p.y + s * 0.6f), 3f)
                }
                "naval" -> {
                    val s = r / 16
                    drawRect(col, p - Offset(s, s * 0.5f), androidx.compose.ui.geometry.Size(s * 2, s), style = Stroke(3f))
                }
                else -> {
                    val txt = rwrText(e.sym) ?: "U"
                    val layout = tm.measure(txt, style)
                    safeText(tm, txt, p - Offset(layout.size.width / 2f, layout.size.height / 2f), style)
                }
            }
            val ring = r / 11
            if (e.selected) {
                val d = Path().apply { moveTo(p.x, p.y - ring * 1.4f); lineTo(p.x + ring * 1.4f, p.y); lineTo(p.x, p.y + ring * 1.4f); lineTo(p.x - ring * 1.4f, p.y); close() }
                drawPath(d, col, style = Stroke(2.5f))
            }
            if (e.launch && flash) drawCircle(col, ring * 1.5f, p, style = Stroke(3f))
            else if (e.lock) drawCircle(col, ring * 1.5f, p, style = Stroke(2.5f))
        }
    }
}

@Composable
fun RwrList(l: Live) {
    if (l.rwr.isEmpty()) {
        Text("Scope clean", color = Hud.Green, style = LocalExtra.current.monoSmall, modifier = Modifier.padding(top = 8.dp))
        return
    }
    val rows = @Composable {
        l.rwr.sortedByDescending { it.lethality }.take(8).forEach { e ->
            val rel = ((e.brg - l.hdgTrue) % 360 + 360) % 360
            val clock = ((rel + 15) / 30).toInt().let { if (it == 0) 12 else it }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text((rwrText(e.sym) ?: "^").padEnd(3), style = LocalExtra.current.monoSmall, color = Hud.Green)
                Text(rwrName(e.sym), fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text("$clock o'clock", style = LocalExtra.current.monoSmall, color = Hud.TextDim)
                val state = when { e.launch -> "LAUNCH"; e.lock -> "LOCK"; e.new -> "NEW"; else -> null }
                if (state != null) Text("  $state", style = LocalExtra.current.monoSmall, color = if (e.new && !e.lock && !e.launch) Hud.Amber else Hud.Red)
            }
        }
    }
    if (Hud.onPaper) Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) { rows() }
    else BandedRows(Modifier.padding(top = 8.dp), minRow = 24.dp) { rows() }
}

@Composable
fun DedPanel(l: Live) {
    val lines = l.ded.takeIf { it.any { s -> s.isNotBlank() } }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF030A04)).border(1.dp, com.bmscompanion.app.ui.theme.Glass.Green.copy(alpha = 0.3f), RoundedCornerShape(8.dp)).padding(10.dp),
    ) {
        (lines ?: listOf("", "   DED NOT AVAILABLE", "")).forEachIndexed { i, s ->
            Text(dedLine(s, if (lines != null) l.dedInvert.getOrNull(i) else null), fontFamily = Mono, fontSize = 15.sp, color = DedInk, maxLines = 1, softWrap = false)
        }
        // the Pilot Fault List, only while it shows something (BMS leaves it blank with no fault)
        val pfl = l.pfl.takeIf { it.any { s -> s.isNotBlank() } }
        if (pfl != null) {
            Text("PFL", fontSize = 10.sp, color = com.bmscompanion.app.ui.theme.Glass.TextFaint, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
            pfl.forEachIndexed { i, s ->
                Text(dedLine(s, l.pflInvert.getOrNull(i)), fontFamily = Mono, fontSize = 15.sp, color = DedInk, maxLines = 1, softWrap = false)
            }
        }
    }
}

private val DedInk = Color(0xFF7CFF9A)
private val DedGround = Color(0xFF030A04)

/**
 * One DED line with its highlighted cells drawn as the jet draws them: inverse video, a block of the display's green
 * with the glyph in the dark of the glass. [invert] is `Live.dedInvert`'s line (`#` = highlighted); the text is padded
 * to it so a highlighted run of spaces (an empty scratchpad) still shows as a block.
 */
internal fun dedLine(text: String, invert: String?): androidx.compose.ui.text.AnnotatedString {
    val inv = invert.orEmpty()
    val s = text.padEnd(inv.length).ifEmpty { " " }
    return androidx.compose.ui.text.buildAnnotatedString {
        append(s)
        var k = 0
        while (k < inv.length && k < s.length) {
            if (inv[k] != '#') { k++; continue }
            val start = k
            while (k < inv.length && k < s.length && inv[k] == '#') k++
            addStyle(androidx.compose.ui.text.SpanStyle(color = DedGround, background = DedInk), start, k)
        }
    }
}


// The MFD bezels and their card live in MissionMfd.kt.

@Composable
private fun NotFlyingHere() = NotIn3DText()
