package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.Draw
import com.bmscompanion.bms2d.Draw.aa
import com.bmscompanion.bms2d.Draw.fill
import com.bmscompanion.bms2d.Draw.mix
import com.bmscompanion.bms2d.Draw.rr
import com.bmscompanion.bms2d.Draw.stroke
import com.bmscompanion.bms2d.art.BundleWriter
import com.bmscompanion.bms2d.art.Pixels
import com.bmscompanion.bms2d.art.Script
import com.bmscompanion.bms2d.art.UiData
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import java.io.File

/**
 * The main menu as one theater folder shows it (`art\_fhd\main\main_win.scf`, the theater's own copy first): its
 * background `MAIN_SCRN`, its buttons `MAIN_*` (240 × 64, BMS's places) with a pressed/selected `_DN` and a hover
 * `_HV` picture added, its theater-name picture (the `[TILE]` of the script, 350 × 49 at 801,1029), and the script
 * itself (states 1 and 2 → `_DN`, plus `[BUTTONIMAGE] C_STATE_MOUSE <name>_HV`). Each picture is written into the
 * bundle it is in for that theater (its own, or the shared base one), so every theater keeps its own photo and name.
 */
class MainMenuPart(private val p: Plan, private val ui: UiData, private val theaterRoot: File?, private val picture: File? = null) {
    private val t = p.theme
    /** A custom layout's arrangement of the menu ([Layouts.Nav]); null = BMS's own places. */
    private val nav = Layouts.of(t.layout)?.nav

    fun addTo() {
        val scfAt = ui.locate("art\\_fhd\\main\\main_win.scf") ?: return
        val src = p.original(scfAt).readText(Charsets.ISO_8859_1)
        val lines = Script.read(p.original(scfAt))
        // background
        // (each picture only in a bundle of this folder's own: another folder's is made by that folder, in its style)
        ui.bundleOf("MAIN_SCRN")?.takeIf(p::owns)?.let { idx -> p.bundle(idx).replace["MAIN_SCRN"] = background() }
        // buttons named in this script that we know how to label
        val names = lines.filter { it.token == "[BUTTONIMAGE]" }.mapNotNull { it.args.getOrNull(1)?.uppercase() }.filter { it in LABELS }.distinct()
            .filter { n -> ui.bundleOf(n)?.let(p::owns) == true }
        for (n in names) {
            val idx = ui.bundleOf(n) ?: continue
            val e = p.bundle(idx); val label = LABELS.getValue(n); val exit = n == "MAIN_EXIT"
            val at = nav?.buttons?.get(n)
            fun pic(s: State) = if (at != null) NavButtons.draw(t, nav!!.kind, n, label, at, s.ordinal) else button(label, s, exit)
            e.replace[n] = pic(State.NORMAL)
            e.add[n + "_DN"] = BundleWriter.NewImage(n + "_DN", pic(State.DOWN))
            e.add[n + "_HV"] = BundleWriter.NewImage(n + "_HV", pic(State.HOVER))
        }
        // the theater name picture
        lines.firstOrNull { it.token == "[SETUP]" && lines.indexOf(it) > 0 && lines[lines.indexOf(it) - 1].token == "[TILE]" }?.args?.lastOrNull()?.let { tile ->
            val idx = ui.bundleOf(tile)?.takeIf(p::owns) ?: return@let
            p.bundle(idx).replace[tile] = theaterTile(theaterName(tile, idx))
        }
        if (p.owns(scfAt)) p.putFile(scfAt, script(src, names.toSet()).toByteArray(Charsets.ISO_8859_1))
    }

    /**
     * The theater's name for its picture: in the base bundle BMS's own wording ("Korean Theater of Operations"); in a
     * theater's own bundle that theater's name from its definition — add-ons reuse the picture name `KoreaKTO` for
     * their own name (Balkans does).
     */
    private fun theaterName(tile: String, idx: File): String {
        val inBase = idx.canonicalPath.startsWith(File(p.install.data, "Art").canonicalPath, ignoreCase = true)
        val own = p.install.theaters.firstOrNull { it.uiRoot != null && it.uiRoot.canonicalPath == theaterRoot?.canonicalPath }?.name
        return (if (inBase) KNOWN_NAMES[tile.uppercase()] else null) ?: own ?: KNOWN_NAMES[tile.uppercase()] ?: tile
    }

    private fun script(src: String, names: Set<String>): String {
        val nl = if (src.contains("\r\n")) "\r\n" else "\n"
        val lines = src.split(nl)
        val out = StringBuilder("# Restyled by BMS 2D Modernization Mod (${t.name}): hover and pressed pictures added; " + (if (nav != null) "buttons placed for the layout." else "places unchanged.") + nl)
        var radio = false
        // each button's picture (its first [BUTTONIMAGE]), by the line of its [SETUP]
        val picOf = HashMap<Int, String>()
        var setupAt = -1
        for ((i, line) in lines.withIndex()) {
            val tr = line.trim()
            if (tr.startsWith("[SETUP]", true)) setupAt = i
            if (tr.startsWith("[BUTTONIMAGE]", true) && setupAt >= 0 && setupAt !in picOf) tr.split(Regex("\\s+")).getOrNull(2)?.let { picOf[setupAt] = it.uppercase() }
        }
        for ((i, rawLine) in lines.withIndex()) {
            val place = picOf[i]?.let { nav?.buttons?.get(it) }
            val line = if (place != null) Regex("(-?\\d+)([\\s,]+)(-?\\d+)\\s*$").replace(rawLine) { "${place[0]}${it.groupValues[2]}${place[1]}" } else rawLine
            if (line.trim().startsWith("[SETUP]", true)) radio = line.contains("C_TYPE_RADIO", true)
            val m = Regex("^\\[BUTTONIMAGE]\\s+C_STATE_(\\w+)\\s+(\\w+)\\s*$").find(line.trim())
            val name = m?.groupValues?.get(2)?.uppercase()
            // over a button BMS switches to its F16 pointer, which the hover pictures made hard to see: the normal one stays
            if (line.trim().matches(Regex("^\\[CURSOR]\\s+CRSR_F16_ON\\s*$"))) { out.append("[CURSOR] CRSR_F16"); if (i < lines.size - 1) out.append(nl); continue }
            if (m == null || name !in names) { out.append(line); if (i < lines.size - 1) out.append(nl); continue }
            val state = m.groupValues[1]
            // a radio button's state 1 is "selected" and BMS never clears it here (each sits in a group of its own): it keeps
            // BMS's own picture, or every section visited would stay lit
            out.append(if (!radio && (state == "1" || state == "2")) "[BUTTONIMAGE] C_STATE_$state ${m.groupValues[2]}_DN" else line.trim())
            if (!lines.getOrNull(i + 1).orEmpty().trim().startsWith("[BUTTONIMAGE]")) out.append(nl).append("[BUTTONIMAGE] C_STATE_MOUSE ${m.groupValues[2]}_HV")
            if (i < lines.size - 1) out.append(nl)
        }
        return out.toString()
    }

    private enum class State { NORMAL, DOWN, HOVER }

    private fun button(label: String, s: State, exit: Boolean) = Draw.picture(240, 64, if (exit) 0 else 46, YS[label] ?: 0) { c ->
        c.clear(t.panel)
        val r = Rect.makeXYWH(0f, 8f, 240f, 48f)
        when (s) {
            State.HOVER -> c.drawRRect(rr(r.left, r.top, r.right, r.bottom, t.radius), fill(mix(t.panel, t.panel2, 0.6f)))
            State.DOWN -> { c.drawRRect(rr(r.left, r.top, r.right, r.bottom, t.radius), fill(t.panel2)); c.drawRect(Rect.makeXYWH(0f, r.top, 3f, r.height), fill(t.accent)) }
            State.NORMAL -> {}
        }
        val col = if (s == State.NORMAL) (if (exit) t.dim else mix(t.text, t.dim, 0.3f)) else t.text
        if (exit) exitIcon(c, 22f, 32f, col)
        c.drawString(label, if (exit) 46f else 20f, 39f, aa(if (s == State.DOWN) Draw.semi else Draw.medium, 21f), fill(col))
    }

    private fun exitIcon(c: Canvas, x: Float, y: Float, col: Int) {
        val pp = stroke(col, 1.8f)
        c.drawRect(Rect.makeXYWH(x - 8, y - 10, 12f, 20f), pp)
        c.drawLine(x + 2, y, x + 14, y, pp); c.drawLine(x + 10, y - 4, x + 14, y, pp); c.drawLine(x + 10, y + 4, x + 14, y, pp)
    }

    private fun theaterTile(name: String) = Draw.picture(350, 49, 801, 1029) { c ->
        c.clear(t.panel2)
        var f = aa(Draw.medium, 20f)
        while (f.measureTextWidth(name) > 330 && f.size > 12) f = aa(Draw.medium, f.size - 1)
        c.drawString(name, 175f - f.measureTextWidth(name) / 2, 31f, f, fill(t.text))
    }

    /**
     * The background: the theater's own photo (or the pilot's picture, filling the area) toned to the style, the menu
     * panel and the foot. BMS writes two lines of its own at the foot's right, right-aligned at x 1910 (UI_Main.cpp,
     * LoadMainWindow, full-HD: "Private non-commercial use only" in red at y 1041 and the version in dark grey at
     * y 1057, BANK_GOTHIC_16). Nothing is drawn there, and on a dark foot they get a light plate so the grey reads.
     */
    private fun background(): Pixels {
        val own = picture?.takeIf { it.isFile }?.let { f -> runCatching { javax.imageio.ImageIO.read(f) }.getOrNull() }
        val photo = own?.let { Draw.image(Pixels(it.width, it.height, it.getRGB(0, 0, it.width, it.height, null, 0, it.width))) }
            ?: ui.image("MAIN_SCRN")?.first?.let { Draw.image(it) }
        val area = nav?.photo?.let { Rect.makeXYWH(it[0].toFloat(), it[1].toFloat(), it[2].toFloat(), it[3].toFloat()) } ?: Rect.makeXYWH(342f, 0f, 1578f, 1024f)
        return Draw.picture(1920, 1080) { c ->
            c.clear(t.bg)
            if (photo != null) {
                val dst = area
                // the pilot's picture covers the area (centred, cut to fit); BMS's own keeps its place
                val src = if (own != null || nav != null) {
                    // (a layout's area is not BMS's: BMS's photo, the part right of its menu, is cut to it too, its middle kept)
                    val from = if (own != null) Rect.makeWH(photo.width.toFloat(), photo.height.toFloat()) else Rect.makeXYWH(342f, 0f, 1578f, 1024f)
                    val s = maxOf(dst.width / from.width, dst.height / from.height)
                    val w = dst.width / s; val h = dst.height / s
                    Rect.makeXYWH(from.left + (from.width - w) / 2, from.top + (from.height - h) / 2, w, h)
                } else Rect.makeXYWH(342f, 0f, 1578f, 1024f)
                c.drawImageRect(photo, src, dst, SamplingMode.MITCHELL, null, true)
                c.drawRect(dst, fill(t.photoTint, t.photoAlpha))
            }
            val bar = nav?.bar
            if (bar == null) {
                c.drawRect(Rect.makeXYWH(0f, 0f, 342f, 1024f), fill(t.panel))
                c.drawRect(Rect.makeXYWH(341f, 0f, 1f, 1024f), fill(t.line))
                c.drawRect(Rect.makeXYWH(24f, 922f, 294f, 1f), fill(t.line))
            } else NavButtons.bar(c, t, nav!!.kind, bar)
            c.drawRect(Rect.makeXYWH(0f, 1024f, 1920f, 56f), fill(t.panel2))
            c.drawRect(Rect.makeXYWH(0f, 1024f, 1920f, 1f), fill(t.line))
            // Benchmark Sims' logo, where BMS has it (bottom left of the foot), lifted off BMS's own picture
            // (the base interface's picture: an add-on's own carries other artwork in that corner)
            p.ui(null).image("MAIN_SCRN")?.first?.let { bmsLogo(it) }?.let { c.drawImage(it, 0f, LOGO_Y.toFloat()) }
            // BMS writes its two lines (red "Private non-commercial use only", the version in dark grey) right-aligned at
            // the foot's right end: the foot turns gradually lighter toward it, a light shade of the style's own text colour
            // under them, so both read with no box behind them
            if (isDark()) c.drawRect(Rect.makeXYWH(1180f, 1025f, 740f, 55f), org.jetbrains.skia.Paint().apply {
                shader = org.jetbrains.skia.Shader.makeLinearGradient(1180f, 0f, 1650f, 0f,
                    intArrayOf(t.panel2, mix(t.panel2, t.text, 0.78f)), null, org.jetbrains.skia.GradientStyle.DEFAULT)
            })
        }
    }

    /**
     * The "Benchmark Sims" logo of BMS's main-menu picture (x 0-[LOGO_W], y [LOGO_Y]-1080, on its slate foot) as a picture
     * of its own with transparency: each row's slate measured right of the logo, every pixel's difference from it taken
     * as cover (full from [LOGO_D] up), and the colour unmixed from the slate, so the logo, its blue script, white jet and
     * soft shadow sit on any style's foot. Null when the picture is not BMS's 1920 x 1080.
     */
    private fun bmsLogo(src: Pixels): org.jetbrains.skia.Image? {
        if (src.width != 1920 || src.height != 1080) return null
        val h = 1080 - LOGO_Y
        val bb = java.nio.ByteBuffer.allocate(LOGO_W * h * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        for (y in 0 until h) {
            val sy = LOGO_Y + y
            // the slate at this row: the mean of a strip right of the logo
            var r = 0; var g = 0; var b = 0
            for (x in LOGO_W until LOGO_W + 12) { val v = src[x, sy]; r += v shr 16 and 255; g += v shr 8 and 255; b += v and 255 }
            r /= 12; g /= 12; b /= 12
            for (x in 0 until LOGO_W) {
                val v = src[x, sy]
                val pr = v shr 16 and 255; val pg = v shr 8 and 255; val pb = v and 255
                val d = maxOf(kotlin.math.abs(pr - r), kotlin.math.abs(pg - g), kotlin.math.abs(pb - b))
                val a = (d / LOGO_D).coerceAtMost(1f)
                fun un(p: Int, q: Int) = if (a <= 0f) 0 else (q + (p - q) / a).toInt().coerceIn(0, 255)
                val px = if (a < 0.04f) 0 else ((a * 255).toInt() shl 24) or (un(pr, r) shl 16) or (un(pg, g) shl 8) or un(pb, b)
                bb.putInt((y * LOGO_W + x) * 4, px)
            }
        }
        // straight (unpremultiplied) BGRA, as the bytes were written (little-endian ARGB)
        return org.jetbrains.skia.Image.makeRaster(org.jetbrains.skia.ImageInfo(LOGO_W, h, org.jetbrains.skia.ColorType.BGRA_8888, org.jetbrains.skia.ColorAlphaType.UNPREMUL), bb.array(), LOGO_W * 4)
    }

    private fun isDark(): Boolean { val c = t.panel2; return ((c shr 16 and 255) + (c shr 8 and 255) + (c and 255)) / 3 < 128 }

    companion object {
        val LABELS = linkedMapOf(
            "MAIN_IA" to "Instant Action", "MAIN_DGFT" to "Dogfight", "MAIN_TE" to "Tactical Engagement", "MAIN_CAMP" to "Campaign",
            "MAIN_COMMS" to "Multiplayer", "MAIN_TR" to "Tactical Reference", "MAIN_LOGBOOK" to "Logbook", "MAIN_ACMI" to "ACMI",
            "MAIN_THEATER" to "Theater", "MAIN_SETUP" to "Setup", "MAIN_EXIT" to "Exit",
        )
        private val YS = mapOf("Instant Action" to 30, "Dogfight" to 114, "Tactical Engagement" to 203, "Campaign" to 292, "Multiplayer" to 380,
            "Tactical Reference" to 473, "Logbook" to 573, "ACMI" to 673, "Theater" to 757, "Setup" to 854, "Exit" to 930)
        /** The logo's area in BMS's main-menu picture (from the foot's top line down) and the difference read as full cover. */
        private const val LOGO_Y = 1025
        private const val LOGO_W = 322
        private const val LOGO_D = 70f
        private val KNOWN_NAMES =mapOf("KOREAKTO" to "Korean Theater of Operations", "KOREATVT" to "Korea Team vs Team")
    }
}
