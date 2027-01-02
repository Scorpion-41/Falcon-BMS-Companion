package com.bmscompanion.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.Mono
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The world as a dot matrix (Home's banner, the overhaul): one dot per 1.5° cell of land, from Natural Earth's 1:10m
 * countries (public domain), rasterised once by a throwaway script and kept here as a bit string — 240 columns from
 * 180°W, 94 rows from 82.5°N, high bit first — so the three platforms draw it with no asset to load.
 */
object WorldDots {
    const val COLS = 240
    const val ROWS = 94
    const val STEP = 1.5f
    const val TOP = 82.5f
    private const val HEX =
        "000000000000001ffff1fdffdec60000000000010000000000000000000000000000000000ff7f9ffffffff800000680019600000780000000000000" +
        "0000000000001a3f7c7fffffffc00000fc0000000000001c0000000000000000000000e00003803ffffffff00000300000000000100d000000000000" +
        "00000000003dce1840007fffffe0000000000001e00007fff0003f000000000000000740000000003fffffc000000000000600003fffa00000000000" +
        "0000000007fec7adc0000ffffc800000000000180303fffffffc00000000c0010000023fc0c6ff8007fffec0000000000008076ffffffffcfff80001" +
        "001fffc0f23ffac127e01bffff00000007fc0000877fffffffffffffe0bcc07fffffffe5437985e003ffe00000001fffc637fbbfffffffffffffffff" +
        "ec0fffffffffffff81fe07ff800000007ffde3ffff7fffffffffffffffff187ffffffffffffd0fe407f8007e0000fc7e1fffffffffffffffffffffff" +
        "0007ffffffffffd360f803f000300003fdfffffffffffffffffffffffffe003fffffffffffc08e3001f00000100ff3fffffffffffffffffffffffff8" +
        "001ffbffffffff800fc000200000000ff3ffffffffffffffffffffff07c0000f801fffffff800fcc00000000001ff0fffffffffffffffffffe461800" +
        "00014003ffffffc007fe000000000800e8fffffffffffffffffff800780000040003fffffff817fe000000000c0663fffffffffffffffffff000f800" +
        "002000017fffffff9fff80000000320307ffffffffffffffffffc000f000000000003fffffff9fffe0000000370ffffffffffffffffffffffc00c000" +
        "000000001fffffffdfffc0000000479ffffffffffffffffffffffd008000000000001ffffffffff1000000000c7ffffffffffffffffffffffd010000" +
        "0000000007ffffffffd87000000001fffffffffffffffffffffff80000000000000007fffffffff80800000001fffffffffffffffffffffff8000000" +
        "0000000007fffffffffc0000000001fffff27f1ffffffffffffff00000000000000007ffffffffc80000000001ff3fe03e3fffffffffffffe3000000" +
        "0000000007ffffffff80000000003fc18fe00f1fffffffffffff070000000000000007fffffffe00000000003f8067e79f8ffffffffffffc00000000" +
        "0000000007fffffffe00000000003f00067fff8fffffffffff58060000000000000003fffffffc00000000003f00233fff8ffffffffffe1c04000000" +
        "0000000001fffffff800000000000c2e0017ffdfffffffffff8c1c0000000000000001fffffff800000000000dfe00c2ffffffffffffff0cfc000000" +
        "00000000007fffffe000000000001ffe0000ffffffffffffff02e000000000000000003fffffc000000000003fffc601ffffffffffffff8100000000" +
        "000000000017ffffc000000000007ffff7ffffffffffffffff800000000000000000001fff984000000000007fffffffff3fffffffffff8000000000" +
        "00000000001bfe00400000000001fffffffcff9fffffffffff8000000000000000000005fe00600000000003fffffffeff83ffffffffff0000000000" +
        "000000000004fe00000000000003fffffffe7fcc07fffffffe00000000000000000000007e00000000000007ffffffff3ffe03fffffffc8000000000" +
        "0000000000003e00100000000007ffffffffbfff03fff7ffc000000000000000000000003e0c0e0000000007ffffffff9ffe00ffc3fe000000000000" +
        "0000000000001f1c00c000000007ffffffff9ffc007f03fcc0000000000000000000000007f8000000000007ffffffffcff8007e01fe00c000000000" +
        "000000000000013f000000000007ffffffffcfe0007c007f008000000000000000000000001f800000000007fffffffff7800038007f808000000000" +
        "0000000000000003000000000007fffffffffc000038003f8000000000000000000000000001014000000007fffffffff8c000180047807000000000" +
        "0000000000000000837e00000001ffffffffffc00018000200000000000000000000000000004fff00000001ffffffffff8000140020003000000000" +
        "00000000000000000fff80000000ffffffffff800006001000100000000000000000000000000ffff80000003e0fffffff0000000118070000000000" +
        "000000000000000007fffc0000000003ffffff00000000d80c000000000000000000000000000ffffc0000000001fffffc00000000683e0400000000" +
        "00000000000000001ffffe0000000003fffff800000000347ee00000000000000000000000003fffff8000000003fffff000000000187c04a0000000" +
        "00000000000000003fffffc000000003ffffe0000000003c7d809800000000000000000000003ffffffc00000001ffffe0000000000e0c487f000000" +
        "00000000000000003fffffff00000000ffffc0000000000600000f80000000000000000000001fffffff80000000ffffc00000000003000047c00000" +
        "00000000000000001fffffff800000007fffc000000000003a200f60000000000000000000000fffffff000000007fffe00000000000002000300000" +
        "00000000000000000ffffffe000000007fffe00000000000000100000000000000000000000007fffffe000000007fffe000000000000001e1000000" +
        "000000000000000007fffffc00000000ffffe08000000000000be3000000000000000000000003fffffc00000000ffffe1c000000000001fe3800000" +
        "000000000000000000fffffc00000000ffff878000000000007ffb8000000000000000000000007ffffc00000000ffff078000000000007fffc00000" +
        "0000000000000000007ffff8000000007ffe03020000000001ffffe000000000000000000000007ffff8000000007fff07000000000007fffff00200" +
        "0000000000000000007fffc0000000003fff0700000000000ffffff800000000000000000000007fff00000000003ffe0600000000000ffffffc0000" +
        "0000000000000000007ffe00000000003ffc0000000000000ffffffc00000000000000000000007fff00000000003ffc0000000000000ffffffc0000" +
        "000000000000000000fffe00000000001ff800000000000007fffffc0000000000000000000000fffc00000000000ff000000000000007fffffc0000" +
        "000000000000000000fff800000000000fe000000000000007f87ffc0000000000000000000000fff000000000000fc000000000000007c02ff80000" +
        "000000000000000000ffc00000000000000000000000000000000ff00010000000000000000001ffc000000000000000000000000000000007f00008" +
        "000000000000000001ff800000000000000000000000000000000340000e000000000000000001fe000000000000000000000000000000000000000c" +
        "000000000000000001f80000000000000000000000000000000000e00008000000000000000001fc0000000000000000000000000000000000600030" +
        "000000000000000001f000000000000000000000000000000000000000c0000000000000000001e000000000000000000000000000000000000001c0" +
        "000000000000000003f00000000000000000000000000000000000000000000000000000000003e00000000000000000000000000000000000000000" +
        "000000000000000003c00000000000000000000000000000000000000000000000000000000001c08000000000000000000000000000000000000000" +
        "000000000000000000c00000000000000000000000000000000000000000000000000000000000780000000000000000000000000000000000000000" +
        "000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000"

    /** lon, lat of every land cell's middle, in pairs. */
    val land: FloatArray by lazy {
        val out = ArrayList<Float>(14000)
        for (i in 0 until COLS * ROWS) {
            val byte = HEX.substring((i / 8) * 2, (i / 8) * 2 + 2).toInt(16)
            if ((byte shr (7 - i % 8)) and 1 == 1) {
                out += -180f + (i % COLS + 0.5f) * STEP
                out += TOP - (i / COLS + 0.5f) * STEP
            }
        }
        out.toFloatArray()
    }
}

/** A place on the banner's network: a theater's centre. */
data class WorldNode(val id: String, val label: String, val lat: Double, val lon: Double)

/**
 * A situation display behind Home's title: the world's land as dots over a 15° graticule, the theaters as nodes, brass
 * links from the [focus] theater to the others with a pulse running along each, the focus bracketed with its
 * coordinates, a scan band crossing the screen and faint scanlines. Muted inks of the panel (never bright).
 *
 * What it costs (the owner, 12-06: "make sure it's not a battery eater"): everything that does not move — the dots,
 * the grid, the links, the nodes, the names, the scanlines — is painted once per size into one image and copied; a frame draws only the scan band, the pulses and the focus ring over them, at the screen's own rate (a
 * stepped rate stuttered on a 120 Hz tablet), and it stops while the banner is off the screen
 * (scrolled away), while the window is not the one in use (another app in front, a phone's screen off) and with
 * [animate] false (Perf.easy): then it is one still picture. And it comes to rest by itself when nobody has touched the
 * page for [REST_MS] ([touched], counted by Home): at 120 frames a second it was half a processor core of a tablet left
 * lying on Home. It rests where the scan band is off the screen, and the next touch or mouse move starts it again.
 */
@Composable
fun WorldNetBackdrop(nodes: List<WorldNode>, focus: String?, modifier: Modifier = Modifier, animate: Boolean = true, touched: IntState = mutableIntStateOf(0)) {
    val phase = remember { mutableFloatStateOf(0.36f) }
    var onScreen by remember { mutableStateOf(true) }
    val focused = LocalWindowInfo.current.isWindowFocused
    val running = animate && onScreen && focused
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (true) {
            // carry on from where it stopped: the time base is shifted so the phase does not jump
            val from = phase.floatValue
            val begun = withFrameMillis { it }
            val t0 = begun - (from * CYCLE_MS).toLong()
            var seen = touched.intValue
            var since = begun
            var now = begun
            // every frame of the screen: a stepped rate (20 a second, tried first) made the band and the pulses jump a few
            // pixels a step and read as a stutter on a 120 Hz tablet; a frame costs only one image copy and the moving marks
            while (now - since < REST_MS || phase.floatValue !in 0.86f..0.96f) {
                withFrameMillis { t -> now = t; phase.floatValue = ((t - t0) % CYCLE_MS).toFloat() / CYCLE_MS }
                if (touched.intValue != seen) { seen = touched.intValue; since = now }
            }
            snapshotFlow { touched.intValue }.first { it != seen }
        }
    }
    val measurer = rememberTextMeasurer()
    val dotInk = Hud.Cyan
    val gridInk = Hud.Outline
    val linkInk = Hud.Amber
    val nodeInk = Hud.Green
    val textInk = Hud.TextDim
    val bg = Hud.Bg
    val light = Hud.screenLight
    val olive = Hud.screenOlive
    // its own layer: without one, redrawing the banner each frame re-recorded the whole Home page above which it sits
    // (every module and line of text; 20 ms a frame on a 120 Hz tablet, "slow issue draw commands")
    Canvas0(modifier.graphicsLayer().clipToBounds().onGloballyPositioned { c -> onScreen = c.boundsInWindow().height > 1f }.drawWithCache {
        val w = size.width
        val h = size.height
        // nothing to draw before the banner has a size (a first layout pass, a window being made)
        if (w < 2f || h < 2f) return@drawWithCache onDrawBehind { }
        val f = nodes.firstOrNull { it.id == focus } ?: nodes.firstOrNull()
        // degrees to pixels: the whole width is at most 360°, the height at least 108° (82°N to 26°S at the widest)
        val s = max(w / 360f, h / 108f)
        val halfLon = w / 2f / s
        val lons = nodes.map { it.lon.toFloat() }
        val lats = nodes.map { it.lat.toFloat() }
        val spanLon = if (lons.isEmpty()) 0f else lons.max() - lons.min()
        val cLon = if (lons.isEmpty()) 30f else if (spanLon + 40f <= 2f * halfLon) (lons.max() + lons.min()) / 2f else (f?.lon?.toFloat() ?: 30f)
        val halfLat = h / 2f / s
        val spanLat = if (lats.isEmpty()) 0f else lats.max() - lats.min()
        // a little above the middle: the title sits at the banner's foot
        val cLat = (if (lats.isEmpty()) 20f else if (spanLat + 20f <= 2f * halfLat) (lats.max() + lats.min()) / 2f else (f?.lat?.toFloat() ?: 20f)) - halfLat * 0.18f
        fun wrap(d: Float): Float { var x = d; while (x < -180f) x += 360f; while (x >= 180f) x -= 360f; return x }
        fun px(lon: Float, lat: Float) = Offset(w / 2f + wrap(lon - cLon) * s, h / 2f - (lat - cLat) * s)
        val land = WorldDots.land
        val dots = ArrayList<Offset>(land.size / 2)
        var k = 0
        while (k < land.size) {
            val p = px(land[k], land[k + 1])
            if (p.x >= -2f && p.x <= w + 2f && p.y >= -2f && p.y <= h + 2f) dots += p
            k += 2
        }
        val grid = Path()
        var lon = -180f
        while (lon < 180f) { val x = px(lon, 0f).x; if (x in 0f..w) { grid.moveTo(x, 0f); grid.lineTo(x, h) }; lon += 15f }
        var lat = -75f
        while (lat <= 75f) { val y = px(cLon, lat).y; if (y in 0f..h) { grid.moveTo(0f, y); grid.lineTo(w, y) }; lat += 15f }
        val placed = nodes.map { it to px(it.lon.toFloat(), it.lat.toFloat()) }
        val hub = f?.let { px(it.lon.toFloat(), it.lat.toFloat()) }
        // each link a quadratic curve lifted by a quarter of its length
        val links = if (hub == null) emptyList() else placed.filter { it.first.id != f.id }.map { (_, p) ->
            val mid = Offset((hub.x + p.x) / 2f, (hub.y + p.y) / 2f)
            val len = sqrt((p.x - hub.x) * (p.x - hub.x) + (p.y - hub.y) * (p.y - hub.y))
            Triple(hub, Offset(mid.x, mid.y - len * 0.26f), p)
        }
        val labelStyle = TextStyle(fontFamily = Mono, fontSize = 9.5.sp, color = textInk)
        val focusStyle = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp, color = linkInk)
        val focusName = f?.let { measurer.measure(it.label.uppercase(), focusStyle) }
        val focusPos = f?.let { measurer.measure(latLon(it.lat, it.lon), labelStyle.copy(color = textInk)) }
        val gap = 20.dp.toPx()
        // the focus's two lines right of it (left where the edge is near); every other name where it meets nothing
        val taken = ArrayList<Rect>()
        val focusAt: Offset? = if (hub != null && focusName != null && focusPos != null) {
            val lw = max(focusName.size.width, focusPos.size.width).toFloat()
            val lh = (focusName.size.height + focusPos.size.height).toFloat()
            val x = if (hub.x + gap + lw < w) hub.x + gap else hub.x - gap - lw
            val y = hub.y - focusName.size.height - 2.dp.toPx()
            taken += Rect(hub.x - gap, hub.y - gap, hub.x + gap, hub.y + gap)
            taken += Rect(x, y, x + lw, y + lh)
            Offset(x, y)
        } else null
        placed.forEach { (_, p) -> taken += Rect(p.x - 6f, p.y - 6f, p.x + 6f, p.y + 6f) }
        val labels = placed.filter { it.first.id != f?.id }.mapNotNull { (n, p) ->
            val l = measurer.measure(n.label.uppercase(), labelStyle)
            val lw = l.size.width.toFloat(); val lh = l.size.height.toFloat(); val d = 8.dp.toPx()
            val tries = listOf(Offset(p.x + d, p.y - lh / 2f), Offset(p.x - d - lw, p.y - lh / 2f), Offset(p.x - lw / 2f, p.y + d), Offset(p.x - lw / 2f, p.y - d - lh))
            val at = tries.firstOrNull { o ->
                val r = Rect(o.x, o.y, o.x + lw, o.y + lh)
                r.left >= 0f && r.right <= w && r.top >= 0f && r.bottom <= h && taken.none { it.overlaps(r) }
            } ?: return@mapNotNull null
            taken += Rect(at.x, at.y, at.x + lw, at.y + lh)
            at to l
        }
        // the still picture, painted once for this size into an image: ground, grid, land, links, nodes, names, the
        // focus's words and the scanlines. An image, not a recorded layer: a recorded layer is replayed op by op, and
        // its thousands of land dots took ~19 ms a frame on a 120 Hz tablet (every frame late); an image is one copy
        val still = ImageBitmap(ceil(w).toInt(), ceil(h).toInt())
        CanvasDrawScope().draw(this, layoutDirection, Canvas(still), Size(still.width.toFloat(), still.height.toFloat())) {
            drawRect(Brush.verticalGradient(listOf(bg, if (light) Hud.Surface else if (olive) Color(0xFF29321F) else Color(0xFF131813), bg)))
            drawPath(grid, gridInk.copy(alpha = 0.6f), style = Stroke(1f))
            drawPoints(dots, PointMode.Points, dotInk.copy(alpha = 0.55f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            links.forEach { (a, c, b) ->
                drawPath(Path().apply { moveTo(a.x, a.y); quadraticTo(c.x, c.y, b.x, b.y) }, linkInk.copy(alpha = 0.32f), style = Stroke(1.2.dp.toPx()))
            }
            placed.forEach { (n, p) ->
                if (n.id == f?.id) return@forEach
                val r = 3.dp.toPx()
                drawRect(nodeInk.copy(alpha = 0.75f), Offset(p.x - r / 2f, p.y - r / 2f), Size(r, r))
                drawCircle(nodeInk.copy(alpha = 0.35f), 6.dp.toPx(), p, style = Stroke(1f))
            }
            labels.forEach { (at, l) -> drawText(l, topLeft = at) }
            if (hub != null) {
                drawCircle(linkInk, 2.6.dp.toPx(), hub)
                bracket(hub, 13.dp.toPx(), 5.dp.toPx(), linkInk.copy(alpha = 0.9f))
                if (focusName != null && focusPos != null && focusAt != null) {
                    drawText(focusName, topLeft = focusAt)
                    drawText(focusPos, topLeft = Offset(focusAt.x, focusAt.y + focusName.size.height))
                }
            }
            // the scanlines over it all
            val pitch = 3.dp.toPx()
            var y = 0f
            while (y < h) { drawLine(Color.Black.copy(alpha = if (light) 0.03f else 0.16f), Offset(0f, y), Offset(w, y), 1f); y += pitch }
        }
        val scanW = 140.dp.toPx()
        val band = Brush.horizontalGradient(listOf(Color.Transparent, dotInk.copy(alpha = 0.07f)), startX = 0f, endX = scanW)
        val edge = dotInk.copy(alpha = 0.22f)
        val pulseOuter = linkInk.copy(alpha = 0.18f)
        val pulseInner = linkInk.copy(alpha = 0.85f)
        val r5 = 5.dp.toPx(); val r18 = 1.8.dp.toPx(); val ringW = 1.2.dp.toPx()
        onDrawBehind {
            val t = phase.floatValue
            drawImage(still)
            // the scan band: a soft sweep, its leading edge a hairline
            val sx = (t * 1.25f) * (w + scanW) - scanW
            translate(left = sx) { drawRect(band, size = Size(scanW, h)) }
            drawLine(edge, Offset(sx + scanW, 0f), Offset(sx + scanW, h), 1f)
            links.forEachIndexed { i, (a, c, b) ->
                val q = quad(a, c, b, (t * 2f + i * 0.23f) % 1f)
                drawCircle(pulseOuter, r5, q)
                drawCircle(pulseInner, r18, q)
            }
            if (hub != null) {
                val ring = (t * 3f) % 1f
                drawCircle(linkInk.copy(alpha = 0.55f * (1f - ring)), (6f + 24f * ring) * density, hub, style = Stroke(ringW))
            }
        }
    })
}

/** The length of one sweep. */
private const val CYCLE_MS = 9000L

/** How long it runs after the last touch or mouse move. */
private const val REST_MS = 60_000L

/** A box for the canvas modifier (Canvas itself wants a size modifier; the banner gives one). */
@Composable
private fun Canvas0(modifier: Modifier) = androidx.compose.foundation.layout.Spacer(modifier)

private fun quad(a: Offset, c: Offset, b: Offset, u: Float): Offset {
    val v = 1f - u
    return Offset(v * v * a.x + 2f * v * u * c.x + u * u * b.x, v * v * a.y + 2f * v * u * c.y + u * u * b.y)
}

/** Four corner marks round [p], [half] from it, each [arm] long. */
private fun DrawScope.bracket(p: Offset, half: Float, arm: Float, ink: Color) {
    val st = 1.2f * density
    for (sx in listOf(-1f, 1f)) for (sy in listOf(-1f, 1f)) {
        val cx = p.x + sx * half
        val cy = p.y + sy * half
        drawLine(ink, Offset(cx, cy), Offset(cx - sx * arm, cy), st)
        drawLine(ink, Offset(cx, cy), Offset(cx, cy - sy * arm), st)
    }
}

/** "38.5N 127.5E": the banner's readout, one decimal. */
fun latLon(lat: Double, lon: Double): String {
    fun one(v: Double): String { val t = kotlin.math.round(abs(v) * 10).toLong(); return "${t / 10}.${t % 10}" }
    return one(lat) + (if (lat >= 0) "N " else "S ") + one(lon) + (if (lon >= 0) "E" else "W")
}
