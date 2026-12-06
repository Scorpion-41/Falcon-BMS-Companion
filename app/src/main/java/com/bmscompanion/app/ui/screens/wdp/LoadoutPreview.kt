package com.bmscompanion.app.ui.screens.wdp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.Weapon
import com.bmscompanion.app.data.wdp.PerformanceLoadout
import kotlin.math.abs
import kotlin.math.min

/**
 * **The loadout preview** (1.5.0, GitHub #14, after Mission Commander's and BMS's own loadout screens): the jet seen
 * from behind — station 1 on the left wing, as the jet is marked and as the Loadout window's cards run — with every
 * store drawn where it hangs: a shape for its kind (missile, bomb, tank, pod, rockets) in the Loadout window's kind
 * colours, as many as hang there (up to four drawn, the count written), its short name under it.
 *
 * A schematic, not BMS's 3-D model: BMS publishes no store's size, and its pylon and rack models are not read
 * (advice of 12-06: a PC-drawn model needs a slot chain the app has not verified). Shared code, so the same picture is
 * drawn on every device: the Loadout window's **Preview** ([PerfLoadoutWindow]) and the Briefing's Loadout card.
 *
 * [onStation] is a tap on a station (the window picks it); null draws a picture only.
 */
@Composable
fun LoadoutPreview(
    l: PerformanceLoadout,
    seat: Int,
    modifier: Modifier,
    inks: LoadoutInks = LoadoutInks.LIGHT,
    onStation: ((Int) -> Unit)? = null,
) {
    val measurer = rememberTextMeasurer()
    val load = l.seats.getOrNull(seat).orEmpty().toMap()
    val stations = l.stations.map { it.n }.filter { it in 1..11 }.ifEmpty { (1..9).toList() }
    Canvas(
        modifier.then(
            if (onStation == null) Modifier
            else Modifier.pointerInput(stations) {
                detectTapGestures { p ->
                    val g = Geometry(size.width.toFloat(), size.height.toFloat())
                    stations.minByOrNull { abs(g.x(it) - p.x) }?.takeIf { abs(g.x(it) - p.x) < g.span * 0.12f }?.let(onStation)
                }
            },
        ),
    ) {
        val g = Geometry(size.width, size.height)
        drawJet(g, inks)
        for (hp in stations) drawStation(g, hp, load[hp], load[hp]?.let { l.weapons[it.key] }, inks, measurer, hp % 2 == 0)
    }
}

/** The preview's inks: light in the Planner's window, dark on the app's own pages. The stores keep their kind colours. */
data class LoadoutInks(val jet: Color, val jetEdge: Color, val label: Color, val faint: Color, val storeEdge: Color) {
    companion object {
        val LIGHT = LoadoutInks(Color(0xFFC9CED4), Color(0xFF5A6068), Color(0xFF1B1B1B), Color(0xFF8A8F96), Color(0xFF2A2E33))
        val DARK = LoadoutInks(Color(0xFF3A4048), Color(0xFF8A939E), Color(0xFFE6E9ED), Color(0xFF7D8590), Color(0xFF0E1114))
    }
}

/**
 * Where everything is, from the box's size: the jet as wide as the box allows, and the whole drawing — the fin over the
 * wing, the longest store and its label under it, about 0.95 of the half span — in the middle of the box's height.
 */
private class Geometry(val w: Float, val h: Float) {
    val cx = w / 2
    val span = min(w * 0.44f, h * 1.05f)        // half the span
    val wingY = (h - span * 0.95f) / 2f + span * 0.30f
    val body = span * 0.085f                     // the fuselage's radius
    val unit = span / 4f                         // a station's room

    /** A station's x: 1 the left wing tip, 5 the centreline, 9 the right tip; 10 and 11 (5L, 5R) the intake's cheeks. */
    fun x(hp: Int): Float = when (hp) {
        10 -> cx - body * 1.6f
        11 -> cx + body * 1.6f
        else -> {
            val d = hp - 5
            val r = when (abs(d)) { 4 -> 1f; 3 -> 0.80f; 2 -> 0.60f; 1 -> 0.36f; else -> 0f }
            cx + (if (d < 0) -r else r) * span
        }
    }

    /** The wing's lower surface at [x] (its thickness tapers to the tip). */
    fun wingBottom(x: Float): Float = wingY + span * 0.035f * (1f - 0.6f * min(1f, abs(x - cx) / span))

    /** Where a station's pylon starts: under the wing, under the intake (5), on the intake's cheek (5L, 5R). */
    fun attach(hp: Int): Offset = when (hp) {
        5 -> Offset(cx, wingY + body * 2.25f)
        10, 11 -> Offset(x(hp), wingY + body * 1.45f)
        1, 9 -> Offset(x(hp), wingY + span * 0.012f)
        else -> Offset(x(hp), wingBottom(x(hp)))
    }
}

private fun DrawScope.drawJet(g: Geometry, k: LoadoutInks) {
    val edge = Stroke(1.4f)
    // the wings: thick at the root, thin at the tip
    for (side in listOf(-1f, 1f)) {
        val tip = g.cx + side * g.span
        val p = Path().apply {
            moveTo(g.cx, g.wingY - g.span * 0.03f)
            lineTo(tip, g.wingY - g.span * 0.010f)
            lineTo(tip, g.wingY + g.span * 0.012f)
            lineTo(g.cx, g.wingBottom(g.cx))
            close()
        }
        drawPath(p, k.jet); drawPath(p, k.jetEdge, style = edge)
        // the wing-tip launch rail
        drawRoundRect(k.jetEdge, Offset(tip - g.span * 0.018f, g.wingY - g.span * 0.012f), Size(g.span * 0.036f, g.span * 0.03f), CornerRadius(2f))
        // the horizontal tail, a little below the wing and drooping
        val st = Path().apply {
            moveTo(g.cx + side * g.body * 0.8f, g.wingY + g.body * 0.4f)
            lineTo(g.cx + side * g.span * 0.38f, g.wingY + g.body * 0.95f)
            lineTo(g.cx + side * g.span * 0.38f, g.wingY + g.body * 1.12f)
            lineTo(g.cx + side * g.body * 0.8f, g.wingY + g.body * 0.75f)
            close()
        }
        drawPath(st, k.jet); drawPath(st, k.jetEdge, style = edge)
    }
    // the fin
    val fin = Path().apply {
        moveTo(g.cx - g.body * 0.28f, g.wingY - g.body * 0.7f)
        lineTo(g.cx - g.body * 0.12f, g.wingY - g.span * 0.28f)
        lineTo(g.cx + g.body * 0.12f, g.wingY - g.span * 0.28f)
        lineTo(g.cx + g.body * 0.28f, g.wingY - g.body * 0.7f)
        close()
    }
    drawPath(fin, k.jet); drawPath(fin, k.jetEdge, style = edge)
    // the fuselage, the canopy over it and the intake under it
    drawRoundRect(k.jet, Offset(g.cx - g.body * 0.8f, g.wingY + g.body * 0.6f), Size(g.body * 1.6f, g.body * 1.5f), CornerRadius(g.body * 0.4f))
    drawRoundRect(k.jetEdge, Offset(g.cx - g.body * 0.8f, g.wingY + g.body * 0.6f), Size(g.body * 1.6f, g.body * 1.5f), CornerRadius(g.body * 0.4f), style = edge)
    drawCircle(k.jet, g.body, Offset(g.cx, g.wingY))
    drawCircle(k.jetEdge, g.body, Offset(g.cx, g.wingY), style = edge)
    drawCircle(k.jetEdge.copy(alpha = 0.55f), g.body * 0.5f, Offset(g.cx, g.wingY - g.body * 0.75f))
}

private fun DrawScope.drawStation(
    g: Geometry, hp: Int, load: PerformanceLoadout.Load?, w: Weapon?, k: LoadoutInks, measurer: TextMeasurer, lower: Boolean,
) {
    val a = g.attach(hp)
    val numberStyle = TextStyle(color = if (load != null) k.label else k.faint, fontSize = (g.unit * 0.17f / density).coerceIn(7f, 13f).sp, fontWeight = FontWeight.Bold)
    // the station's number over the wing (the chin stations beside the intake)
    val num = measurer.measure(PerformanceLoadout.hpName(hp), numberStyle)
    // the centreline's beside its pylon under the intake (over the wing it sat on the canopy)
    val numY = when (hp) {
        10, 11 -> a.y - num.size.height * 1.15f
        5 -> a.y - num.size.height * 0.2f
        else -> g.wingY - g.span * 0.11f
    }
    val numX = when (hp) {
        10 -> a.x - g.body * 0.55f - num.size.width
        11 -> a.x + g.body * 0.55f
        5 -> a.x + g.body * 0.35f
        else -> a.x - num.size.width / 2f
    }
    drawText(num, topLeft = Offset(numX, numY))
    if (load == null || w == null) {
        drawCircle(k.faint, 2.2f, a)
        return
    }
    val cat = w.category
    val kind = PerformanceLoadout.category(w)
    val fill = kindColor(kind, cat)
    // the pylon (none on a wing tip: the rail is the wing's)
    val pylon = if (hp == 1 || hp == 9) 0f else g.span * 0.04f
    if (pylon > 0f) drawLine(k.jetEdge, a, a + Offset(0f, pylon), strokeWidth = 3f)
    val top = a.y + pylon
    // the room a station has across the jet (the chin stations less)
    val room = if (hp == 10 || hp == 11) g.unit * 0.42f else g.unit * 0.78f
    val shape = shapeOf(cat)
    val n = load.count.coerceAtLeast(1)
    val drawn = min(n, 4)
    val one = min(shape.w * g.span, room / drawn)
    val len = shape.h * g.span * (if (hp == 10 || hp == 11) 0.75f else 1f)
    val x0 = a.x - one * drawn / 2f
    for (i in 0 until drawn) drawStore(shape, Offset(x0 + one * (i + 0.5f), top), one * 0.86f, len, fill, k.storeEdge)
    // its short name and how many, staggered on two lines so neighbours never overlap
    val labelStyle = TextStyle(color = k.label, fontSize = (g.unit * 0.15f / density).coerceIn(6.5f, 12f).sp, fontWeight = FontWeight.SemiBold)
    val text = shortName(w) + if (n > 1) " ×$n" else ""
    val t = measurer.measure(text, labelStyle, maxLines = 1)
    val labelY = top + len + 4f + if (lower) t.size.height * 1.05f else 0f
    drawText(t, topLeft = Offset((a.x - t.size.width / 2f).coerceIn(0f, size.width - t.size.width), labelY.coerceAtMost(size.height - t.size.height)))
}

/** A store's outline in the preview, as fractions of the half span: its width and length, and what it is drawn as. */
private class StoreShape(val w: Float, val h: Float, val form: Int)

private const val MISSILE = 0
private const val BOMB = 1
private const val TANK = 2
private const val POD = 3
private const val ROCKETS = 4

private fun shapeOf(cat: String): StoreShape = when (cat) {
    "AAM_IR" -> StoreShape(0.032f, 0.22f, MISSILE)
    "AAM_RADAR" -> StoreShape(0.036f, 0.27f, MISSILE)
    "AGM", "ARM", "ANTI_SHIP" -> StoreShape(0.05f, 0.30f, MISSILE)
    "FUEL_TANK" -> StoreShape(0.10f, 0.34f, TANK)
    "ROCKETS" -> StoreShape(0.07f, 0.17f, ROCKETS)
    "ECM_POD", "TARGETING_POD", "RECON_POD", "AVIONICS_POD", "CM_POD" -> StoreShape(0.055f, 0.24f, POD)
    "BOMB_GP", "BOMB_LGB", "BOMB_GUIDED", "BOMB_CLUSTER", "BOMB_INCENDIARY", "BOMB_NUCLEAR", "BOMB_SPECIAL" -> StoreShape(0.07f, 0.24f, BOMB)
    else -> StoreShape(0.055f, 0.20f, POD)
}

/** One store, hanging from [top] (its middle), [w] wide and [len] long, nose down. */
private fun DrawScope.drawStore(s: StoreShape, top: Offset, w: Float, len: Float, fill: Color, edge: Color) {
    val l = top.x - w / 2f
    val stroke = Stroke(1.1f)
    when (s.form) {
        MISSILE -> {
            val body = w * 0.55f
            val p = Path().apply {
                moveTo(top.x - body / 2, top.y)
                lineTo(top.x + body / 2, top.y)
                lineTo(top.x + body / 2, top.y + len * 0.86f)
                lineTo(top.x, top.y + len)
                lineTo(top.x - body / 2, top.y + len * 0.86f)
                close()
            }
            // the tail fins, then the canards
            val fins = Path().apply {
                moveTo(l, top.y); lineTo(top.x - body / 2, top.y + len * 0.18f); lineTo(top.x - body / 2, top.y); close()
                moveTo(l + w, top.y); lineTo(top.x + body / 2, top.y + len * 0.18f); lineTo(top.x + body / 2, top.y); close()
                moveTo(l + w * 0.1f, top.y + len * 0.62f); lineTo(top.x - body / 2, top.y + len * 0.72f); lineTo(top.x - body / 2, top.y + len * 0.56f); close()
                moveTo(l + w * 0.9f, top.y + len * 0.62f); lineTo(top.x + body / 2, top.y + len * 0.72f); lineTo(top.x + body / 2, top.y + len * 0.56f); close()
            }
            drawPath(fins, fill); drawPath(fins, edge, style = stroke)
            drawPath(p, fill); drawPath(p, edge, style = stroke)
        }
        BOMB -> {
            val body = w * 0.78f
            val fins = Path().apply {
                moveTo(l, top.y); lineTo(l + w, top.y); lineTo(top.x + body * 0.3f, top.y + len * 0.22f); lineTo(top.x - body * 0.3f, top.y + len * 0.22f); close()
            }
            drawPath(fins, fill); drawPath(fins, edge, style = stroke)
            drawRoundRect(fill, Offset(top.x - body / 2, top.y + len * 0.15f), Size(body, len * 0.85f), CornerRadius(body / 2))
            drawRoundRect(edge, Offset(top.x - body / 2, top.y + len * 0.15f), Size(body, len * 0.85f), CornerRadius(body / 2), style = stroke)
        }
        TANK -> {
            drawRoundRect(fill, Offset(l, top.y), Size(w, len), CornerRadius(w / 2))
            drawRoundRect(edge, Offset(l, top.y), Size(w, len), CornerRadius(w / 2), style = stroke)
        }
        ROCKETS -> {
            drawRoundRect(fill, Offset(l, top.y), Size(w, len), CornerRadius(w * 0.2f))
            drawRoundRect(edge, Offset(l, top.y), Size(w, len), CornerRadius(w * 0.2f), style = stroke)
            for (i in 1..2) drawCircle(edge, w * 0.13f, Offset(l + w * i / 3f, top.y + len * 0.85f), style = stroke)
        }
        else -> {
            drawRoundRect(fill, Offset(l, top.y), Size(w, len), CornerRadius(w * 0.35f))
            drawRoundRect(edge, Offset(l, top.y), Size(w, len), CornerRadius(w * 0.35f), style = stroke)
        }
    }
}

/** The Loadout window's kind colours (its `kindColor`), with a targeting pod told from an ECM pod. */
private fun kindColor(kind: Int, cat: String): Color = when {
    cat == "TARGETING_POD" || cat == "RECON_POD" || cat == "AVIONICS_POD" -> Color(0xFF66707C)
    kind == PerformanceLoadout.AA -> Color(0xFF2F6FB5)
    kind == PerformanceLoadout.AG -> Color(0xFFB4621A)
    kind == PerformanceLoadout.TANK -> Color(0xFF3C8D4A)
    kind == PerformanceLoadout.ECM -> Color(0xFF7A4DA8)
    else -> Color(0xFF66707C)
}

private val GALLONS = Regex("""(\d{3,4})\s*gal""", RegexOption.IGNORE_CASE)

/** A store's name short enough to sit under it: "AIM-120C", "GBU-12B/B", "ALQ-184", "370 gal". */
internal fun shortName(w: Weapon): String {
    if (w.category == "FUEL_TANK") return GALLONS.find(w.name)?.let { "${it.groupValues[1]} gal" } ?: "Tank"
    val first = w.name.trim().removePrefix("AN/").substringBefore(' ')
    return if (first.length <= 10) first else first.take(9) + "…"
}
