package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.Mockups.Theme
import com.bmscompanion.bms2d.art.Pixels
import kotlin.math.max
import kotlin.math.min

/**
 * One style's colours applied to BMS's own interface art and to the colours its scripts give.
 *
 * Interface art keeps its shapes and sizes. Each pixel is placed on the style's ramp by its brightness — BMS's art is
 * light-on-dark, so dark is the background and light the foreground: black → background, BMS's slate panels → panel and
 * raised panel, its light greys → hairlines and dim text, white → text. Clearly coloured pixels (BMS's yellow and green
 * highlights, its cyan and blue accents) take the style's accent at their own brightness; reds stay red (they mean
 * danger or a hostile). Photos are toned the way the main menu's is. Everything ends in RGB555 with an ordered dither.
 */
class Restyler(val t: Theme) {
    enum class Kind { KEEP, PHOTO, ART }

    private fun r(c: Int) = (c shr 16) and 255
    private fun g(c: Int) = (c shr 8) and 255
    private fun b(c: Int) = c and 255

    /** Ramp stops: source brightness → style colour. */
    private val stops: List<Pair<Float, Int>> = listOf(
        0.00f to t.bg, 0.22f to t.bg, 0.38f to t.panel, 0.55f to t.panel2, 0.70f to t.line, 0.80f to t.dim, 0.93f to t.text, 1.00f to t.text,
    )
    private val red = if (isLight()) 0xFFB3261E.toInt() else 0xFFE0574F.toInt()

    fun isLight(): Boolean = (r(t.bg) + g(t.bg) + b(t.bg)) / 3 > 128

    private fun lerp(a: Int, c: Int, f: Float): Int {
        val k = f.coerceIn(0f, 1f)
        return (0xFF shl 24) or ((r(a) + (r(c) - r(a)) * k).toInt() shl 16) or ((g(a) + (g(c) - g(a)) * k).toInt() shl 8) or (b(a) + (b(c) - b(a)) * k).toInt()
    }

    private fun ramp(l: Float): Int {
        for (i in 1 until stops.size) {
            val (l1, c1) = stops[i]; val (l0, c0) = stops[i - 1]
            if (l <= l1) return lerp(c0, c1, if (l1 > l0) (l - l0) / (l1 - l0) else 1f)
        }
        return stops.last().second
    }

    /**
     * A text colour (a label, a value, a list line): kept on the text side of the style whatever BMS's grey, so it
     * reads on the panel in a light style as in a dark one. Coloured text keeps its meaning (accent, red); near-black
     * text (written over BMS's lit buttons) stays dark.
     */
    fun textColor(c: Int): Int {
        val rr = r(c) / 255f; val gg = g(c) / 255f; val bb = b(c) / 255f
        val mx = max(rr, max(gg, bb)); val mn = min(rr, min(gg, bb))
        val l = 0.2126f * rr + 0.7152f * gg + 0.0722f * bb
        val s = if (mx > 0f) (mx - mn) / mx else 0f
        if (s > 0.38f && mx > 0.28f) return readable(color(c))
        if (l < 0.2f) return ramp(l)
        return lerp(disabled(), t.text, ((l - 0.2f) / 0.6f).coerceIn(0f, 1f))
    }

    /** A colour moved toward the text colour until it stands 45 % of the way from the panel (accent text on a light panel). */
    private fun readable(c: Int): Int {
        fun lum(v: Int) = 0.2126f * r(v) + 0.7152f * g(v) + 0.0722f * b(v)
        val need = kotlin.math.abs(lum(t.text) - lum(t.panel)) * 0.45f
        var out = c; var k = 0f
        while (kotlin.math.abs(lum(out) - lum(t.panel)) < need && k < 1f) { k += 0.1f; out = lerp(c, t.text, k) }
        return out
    }

    /** The colour of disabled text: halfway from the panel to the text, readable on every panel and clearly muted. */
    fun disabled(): Int = lerp(t.panel, t.text, 0.5f)

    /** One colour: from BMS's art or a script's `R G B`, to the style's. Opaque ARGB in, opaque ARGB out. */
    fun color(c: Int): Int {
        val rr = r(c) / 255f; val gg = g(c) / 255f; val bb = b(c) / 255f
        val mx = max(rr, max(gg, bb)); val mn = min(rr, min(gg, bb))
        val l = 0.2126f * rr + 0.7152f * gg + 0.0722f * bb
        val s = if (mx > 0f) (mx - mn) / mx else 0f
        if (s > 0.38f && mx > 0.28f) {
            val hue = hueOf(rr, gg, bb, mx, mn)
            val isRed = hue < 18f || hue > 335f
            val target = if (isRed) red else t.accent
            // the coloured pixel keeps its brightness relative to the target: darker shades of a highlight stay darker
            val k = (mx / 1f).coerceIn(0.35f, 1f)
            val base = ramp(l)
            return lerp(base, target, ((s - 0.38f) / 0.35f).coerceIn(0f, 1f) * k + (1 - k) * 0f)
        }
        return ramp(l)
    }

    /**
     * A colour of a small picture: its brightness spread from the panel (black) to the text colour (white) in a straight
     * line, so a mid-grey icon on a grey button stays clearly apart from the face; a coloured pixel keeps much of its own
     * colour (a blue folder stays blue), made light enough to read. The ramp of [color] put most of an icon's greys on
     * the panel's own steps, and BMS's map tools came out nearly invisible.
     */
    private fun iconColor(c: Int): Int {
        val rr = r(c) / 255f; val gg = g(c) / 255f; val bb = b(c) / 255f
        val mx = max(rr, max(gg, bb)); val mn = min(rr, min(gg, bb))
        val l = 0.2126f * rr + 0.7152f * gg + 0.0722f * bb
        val s = if (mx > 0f) (mx - mn) / mx else 0f
        val base = lerp(t.bg, t.text, ((l - 0.08f) / 0.80f).coerceIn(0f, 1f))
        return if (s > 0.3f && mx > 0.25f) lerp(base, lerp(c or (0xFF shl 24), t.text, 0.15f), (0.45f + 0.4f * s).coerceAtMost(0.8f)) else base
    }

    private fun lum01(c: Int) = (0.2126f * r(c) + 0.7152f * g(c) + 0.0722f * b(c)) / 255f

    /** A button picture's face: the commonest colour inside its 3-px edge (null when the inside is transparent). */
    private fun faceOf(p: Pixels): Int? {
        val counts = HashMap<Int, Int>()
        for (y in 3 until p.height - 3) for (x in 3 until p.width - 3) { val v = p[x, y]; if (v ushr 24 != 0) { val k = v and 0xF8F8F8; counts[k] = (counts[k] ?: 0) + 1 } }
        return counts.maxByOrNull { it.value }?.key?.let { it or (0xFF shl 24) }
    }

    private fun hueOf(r: Float, g: Float, b: Float, mx: Float, mn: Float): Float {
        val d = mx - mn; if (d <= 0f) return 0f
        val h = when (mx) { r -> ((g - b) / d) % 6f; g -> (b - r) / d + 2f; else -> (r - g) / d + 4f } * 60f
        return if (h < 0) h + 360f else h
    }

    /** What to do with a picture: keep (its colours mean something), tone (a photo) or restyle (interface art). */
    fun classify(name: String, p: Pixels): Kind {
        val n = name.uppercase()
        if (KEEP_NAMES.any { it.containsMatchIn(n) }) return Kind.KEEP
        if (p.width * p.height < 16) return Kind.KEEP
        // a photo has many colours, interface art few: count the distinct 15-bit colours of a sample
        val seen = HashSet<Int>()
        val step = max(1, (p.width * p.height) / 40_000)
        var i = 0
        while (i < p.argb.size) { val v = p.argb[i]; if (v ushr 24 != 0) seen += ((v shr 9) and 0x7C00) or ((v shr 6) and 0x3E0) or ((v shr 3) and 0x1F); i += step }
        return if (seen.size > 1400 && p.width >= 96 && p.height >= 64) Kind.PHOTO else Kind.ART
    }

    /** Recent results (the same picture in several folders' bundles), up to 8 million pixels. */
    private val cache = object : LinkedHashMap<String, com.bmscompanion.bms2d.art.Packed>(64, 0.75f, true) {
        var px = 0L
        override fun put(key: String, value: com.bmscompanion.bms2d.art.Packed): com.bmscompanion.bms2d.art.Packed? { px += value.width.toLong() * value.height; return super.put(key, value) }
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, com.bmscompanion.bms2d.art.Packed>): Boolean {
            if (px <= 8_000_000L) return false
            px -= eldest.value.width.toLong() * eldest.value.height; return true
        }
    }

    /** A picture restyled by [kind]; [ox], [oy] phase the dither by where it sits on screen when known. Same input, same output (cached). */
    fun picture(p: Pixels, kind: Kind, ox: Int = 0, oy: Int = 0, lift: Float = 0f): Pixels {
        if (kind == Kind.KEEP) return p
        val key = "${p.width}x${p.height}:${p.argb.contentHashCode()}:$kind:$ox:$oy:$lift"
        return cache.getOrPut(key) { com.bmscompanion.bms2d.art.Packed.of(draw(p, kind, ox, oy, lift)) }.unpack()
    }

    private fun draw(p: Pixels, kind: Kind, ox: Int, oy: Int, lift: Float): Pixels {
        val out = Pixels(p.width, p.height)
        val tint = t.photoTint; val ta = t.photoAlpha / 255f
        // a small picture (an icon button: the map's filters and tools, toolbar glyphs) keeps its own contrast
        val icon = kind == Kind.ART && p.width <= 64 && p.height <= 64
        // a button's bevel (BMS's lighter top-left and darker bottom-right edge, 1-3 px) flattened to its face: mapped to a
        // dark style it showed as thin stray lines round the data cartridge's buttons and tabs. An edge clearly apart from
        // the face (a drawn frame, such as campaign select's white button frames) is kept.
        val face = if (kind == Kind.ART && !icon && p.height in 16..64 && p.width >= 32) faceOf(p) else null
        // a button cut out of a photo (campaign start's Ok): its label is BMS's text, so the whole face goes flat
        val flat = face != null && busy(p) > 0.15f
        for (y in 0 until p.height) for (x in 0 until p.width) {
            var v = p[x, y]
            if (v ushr 24 == 0) { out[x, y] = 0; continue }
            if (face != null && (flat || minOf(x, y, p.width - 1 - x, p.height - 1 - y) < 3 && kotlin.math.abs(lum01(v) - lum01(face)) < 0.32f)) v = face
            var c = if (kind == Kind.PHOTO) lerp(v or (0xFF shl 24), tint, ta) else if (icon) iconColor(v) else color(v)
            // (a flattened photo button: the style's raised face with a hairline edge, so it still reads as a button)
            if (flat) c = if (minOf(x, y, p.width - 1 - x, p.height - 1 - y) < 1) t.line else t.panel2
            if (lift > 0f) c = lerp(c, t.text, lift * liftWeight(c))
            if (lift < 0f) c = lerp(c, t.bg, -lift * liftWeight(c))
            out[x, y] = dither(c, x + ox, y + oy)
        }
        return out
    }

    /**
     * How busy a picture is: the share of pixels that differ clearly from the one to their right. Drawn interface art is
     * mostly flat (BMS's panels, frames: well under 0.2); a photo or a noise texture is not (0.4 and more).
     */
    fun busy(p: Pixels): Float {
        var n = 0; var d = 0
        val step = max(1, p.height / 200)
        for (y in 0 until p.height step step) for (x in 0 until p.width - 1) {
            val c1 = p[x, y]; val c2 = p[x + 1, y]
            if (c1 ushr 24 == 0 || c2 ushr 24 == 0) continue
            n++
            if (kotlin.math.abs(r(c1) - r(c2)) + kotlin.math.abs(g(c1) - g(c2)) + kotlin.math.abs(b(c1) - b(c2)) > 18) d++
        }
        return if (n == 0) 0f else d.toFloat() / n
    }

    /**
     * Whether a window's background picture is a photo or a texture rather than drawn art: BMS's drawn backgrounds are
     * mostly one colour (its commonest colour covers half or more), its photos (the F-16 behind Priorities, the
     * briefing, the ATO, the alert boxes …) have no colour that dominates and 40 or more of them; a noise texture (the
     * logbook) is busy. Toolbar strips (under 120 px tall) and the logbook's award pictures are not windows.
     */
    fun photoBackground(name: String, p: Pixels): Boolean {
        // (from 100 px tall: toolbar strips are under 90; campaign start's 222 x 110 photo box was left as BMS's at 120)
        if (p.width >= 1600 || p.height < 100 || name.endsWith("_TGA") || name == "AWARD") return false
        val shown = p.argb.filter { it ushr 24 != 0 }
        if (shown.isEmpty()) return false
        val counts = HashMap<Int, Int>(); for (v in shown) { val k = ((v shr 9) and 0x7C00) or ((v shr 6) and 0x3E0) or ((v shr 3) and 0x1F); counts[k] = (counts[k] ?: 0) + 1 }
        val top = counts.values.max().toFloat() / shown.size
        return (top < 0.4f && counts.size >= 40) || busy(p) > 0.3f
    }

    /**
     * A window background in place of BMS's photo: the style's panel with a one-pixel frame, the photo's transparent
     * pixels kept transparent (its shape stays BMS's).
     */
    fun panel(p: Pixels, frame: Boolean = true, title: Int = 0): Pixels {
        val out = Pixels(p.width, p.height)
        for (y in 0 until p.height) for (x in 0 until p.width) {
            if (p[x, y] ushr 24 == 0) { out[x, y] = 0; continue }
            val edge = frame && (x == 0 || y == 0 || x == p.width - 1 || y == p.height - 1)
            // the title strip a shade raised, a hairline under it
            val c = when { edge -> t.line; title > 0 && y == title + 1 -> t.line; title > 0 && y <= title -> t.panel2; else -> t.panel }
            out[x, y] = dither(c, x, y)
        }
        return out
    }

    /** A pressed picture: the face sunk toward the background, the text itself unchanged. */
    fun down(p: Pixels, kind: Kind): Pixels = picture(p, if (kind == Kind.KEEP) Kind.ART else kind, lift = -0.35f)

    /** A hover picture: the face lifted a little toward the text colour, the text itself unchanged. */
    fun hover(p: Pixels, kind: Kind): Pixels = picture(p, if (kind == Kind.KEEP) Kind.ART else kind, lift = 0.10f)

    /** Background-ish colours lift fully, text-ish ones (close to the text colour) not at all. */
    private fun liftWeight(c: Int): Float {
        val d = (kotlin.math.abs(r(c) - r(t.text)) + kotlin.math.abs(g(c) - g(t.text)) + kotlin.math.abs(b(c) - b(t.text))) / (3f * 255f)
        return (d * 2.2f).coerceIn(0f, 1f)
    }

    private fun dither(c: Int, x: Int, y: Int): Int {
        val d = (BAYER[(y and 3) * 4 + (x and 3)] - 7.5f) / 16f * 8f
        fun q(ch: Int): Int { val v = ((c shr ch) and 255) + d; val five = (v / 255f * 31f + 0.5f).toInt().coerceIn(0, 31); return (five shl 3) or (five shr 2) }
        return (0xFF shl 24) or (q(16) shl 16) or (q(8) shl 8) or q(0)
    }

    companion object {
        private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
        /** Pictures whose colours carry meaning (flags, patches, medals, ranks, pilots, team colours, map icons, reference art). */
        val KEEP_NAMES = listOf("FLAG", "FLGS", "PATCH", "MEDAL", "RIBBON", "RANK", "PILOT", "^COLOR_", "ICONS?$", "TACREF", "^SQUAD", "TEAM", "INSIGNIA",
            "^KOREA(KTO|TVT)$", "LOGO", "CAM_MAP", "TE_MAP", "^CS_MAP",
            // pictures of the 2D map (they keep its colours; the map style changes only the big map)
            "SMAP", "^MAP_SMALL", "^IA_MAP", "^JSTARS_MAP", "^PAK_",
            // the campaigns' pictures on campaign select (every theater names them CAMP_<name>_NEW): BMS's own, untouched
            "^CAMP_.*_NEW$").map { Regex(it) }
        /** A picture kept as BMS made it, known by its name alone (no pressed or hover copy is made of it either). */
        fun keepName(name: String) = name.uppercase().let { n -> KEEP_NAMES.any { it.containsMatchIn(n) } }
    }
}
