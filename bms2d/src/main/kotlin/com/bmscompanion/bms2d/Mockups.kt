package com.bmscompanion.bms2d

import com.bmscompanion.bms2d.art.Pixels
import com.bmscompanion.bms2d.art.Script
import com.bmscompanion.bms2d.art.UiData
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.Data
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontEdging
import org.jetbrains.skia.FontHinting
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.Path
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Surface
import org.jetbrains.skia.Typeface
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Style mock-ups: two real BMS screens (the main menu and the campaign screen, at the positions BMS's own scripts
 * give) drawn in each candidate style, then reduced to what BMS's 2D engine shows — RGB555 with ordered dithering.
 * Text BMS draws at run time (lists, the right-click menu) is drawn one bit a pixel, as the `.bft` fonts will be;
 * text painted into pictures (buttons, tabs, headings) is anti-aliased, as it will be in the pictures.
 */
object Mockups {
    data class Theme(
        val id: String, val name: String,
        val bg: Int, val panel: Int, val panel2: Int, val line: Int, val text: Int, val dim: Int,
        val accent: Int, val onAccent: Int, val map: String, val mapDim: Float, val photoTint: Int, val photoAlpha: Int,
        /** corner radius of the drawn buttons and plates, px at 1080 (3 = BMS-like square, 10 = rounded) */
        val radius: Float = 3f,
        /** A custom layout's id ([com.bmscompanion.bms2d.engine.Layouts]); null = BMS's own layout. */
        val layout: String? = null,
    )

    /** A style with a light background (dark text). */
    fun isLightTheme(t: Theme) = ((t.bg shr 16 and 255) + (t.bg shr 8 and 255) + (t.bg and 255)) / 3 > 128

    val THEMES = listOf(
        Theme("1-carbon", "Carbon", 0xFF111316.toInt(), 0xFF171A1E.toInt(), 0xFF1F2329.toInt(), 0xFF2C3139.toInt(), 0xFFE8EAED.toInt(), 0xFF969DA6.toInt(),
            0xFFD9A441.toInt(), 0xFF14110A.toInt(), "dark", 0f, 0xFF0C0D10.toInt(), 150, radius = 0f),
        Theme("2-gunmetal", "Gunmetal", 0xFF131A21.toInt(), 0xFF19212A.toInt(), 0xFF212B35.toInt(), 0xFF2F3C49.toInt(), 0xFFE2E9EF.toInt(), 0xFF8B9BAA.toInt(),
            0xFF62A8D6.toInt(), 0xFF0B1620.toInt(), "relief", 0.35f, 0xFF0F151B.toInt(), 120, radius = 0f),
        Theme("3-slate", "Slate", 0xFF2A2F35.toInt(), 0xFF323840.toInt(), 0xFF3C434B.toInt(), 0xFF505962.toInt(), 0xFFF2F4F6.toInt(), 0xFFB0B8C0.toInt(),
            0xFFE2B85C.toInt(), 0xFF22262A.toInt(), "relief", 0.15f, 0xFF262B30.toInt(), 90, radius = 0f),
        // the lightest style BMS allows: its program paints some texts (the ATO, the frag order, lists) in fixed white,
        // which vanished on the light Daylight this replaces (id kept, so a pilot's choice carries over); white text on
        // every one of these colours stays above 4.5 : 1
        Theme("4-daylight", "Overcast", 0xFF4A545E.toInt(), 0xFF535E69.toInt(), 0xFF5E6A76.toInt(), 0xFF7A8794.toInt(), 0xFFF7F9FA.toInt(), 0xFFD0D7DD.toInt(),
            0xFFF0C878.toInt(), 0xFF2A3036.toInt(), "topo", 0f, 0xFF4A545E.toInt(), 80, radius = 0f),
    )

    /**
     * The custom layouts: BMS's screens rearranged ([com.bmscompanion.bms2d.engine.Layouts]), each with colours of its
     * own. Kept apart from [THEMES] (BMS's layout) in the program.
     */
    val CUSTOM = listOf(
        // a deep blue-grey, cyan accent: a slim toolbar along the foot and the map given the room it frees
        Theme("c1-command", "Command", 0xFF0C141E.toInt(), 0xFF111B27.toInt(), 0xFF172333.toInt(), 0xFF233246.toInt(), 0xFFE6EEF6.toInt(), 0xFF8CA0B6.toInt(),
            0xFF40B8D4.toInt(), 0xFF06121A.toInt(), "dark", 0f, 0xFF0B1117.toInt(), 140, radius = 0f, layout = "command"),
        // graphite with an aviation orange: the toolbar becomes a rail down the right edge, the map takes the full height
        Theme("c2-horizon", "Horizon", 0xFF141517.toInt(), 0xFF1B1C1F.toInt(), 0xFF232528.toInt(), 0xFF33363B.toInt(), 0xFFEDEEF0.toInt(), 0xFF9EA1A8.toInt(),
            0xFFF08A3C.toInt(), 0xFF1A0F06.toInt(), "dark", 0f, 0xFF121316.toInt(), 140, radius = 0f, layout = "horizon"),
        // charcoal with a green cast and a brass accent: the main menu a dock along the foot, the campaign's toolbar along the top
        Theme("c3-deck", "Deck", 0xFF111513.toInt(), 0xFF171C19.toInt(), 0xFF1F2521.toInt(), 0xFF2D3530.toInt(), 0xFFE8ECE9.toInt(), 0xFF97A29B.toInt(),
            0xFFCDAA5E.toInt(), 0xFF15130C.toInt(), "dark", 0f, 0xFF0E110F.toInt(), 140, radius = 0f, layout = "deck"),
    )

    /** Every style, BMS's layout first. */
    val ALL get() = THEMES + CUSTOM

    private lateinit var regular: Typeface
    private lateinit var medium: Typeface
    private lateinit var semi: Typeface
    private lateinit var cond: Typeface
    private lateinit var condMedium: Typeface

    fun run(bms: File, out: File) {
        fun tf(n: String) = Draw.tf(n)
        regular = tf("Barlow-Regular.ttf"); medium = tf("Barlow-Medium.ttf"); semi = tf("Barlow-SemiBold.ttf")
        cond = tf("BarlowSemiCondensed-Regular.ttf"); condMedium = tf("BarlowSemiCondensed-Medium.ttf")
        val ui = UiData(bms)
        val photo = ui.image("MAIN_SCRN")?.first?.let { skImage(it) }
        val popup = popupItems(ui)
        out.mkdirs()
        for (t in THEMES) {
            save(draw { mainMenu(it, t, photo) }, File(out, "${t.id}-main.png"))
            save(draw { campaign(it, t, popup) }, File(out, "${t.id}-campaign.png"))
            println("${t.name} done")
        }
    }

    // ---------- the main menu, at Main_Win.scf's own places: the buttons at x 46, y 30 … 854 (each about 60 high),
    // the group bars down the left edge, Exit at 0,930, the theater at 801,1029, the picture on the right
    private fun mainMenu(c: Canvas, t: Theme, photo: Image?) {
        c.clear(t.bg)
        val navW = 342f
        if (photo != null) {
            val dst = Rect.makeXYWH(navW, 0f, 1920f - navW, 1024f)
            val src = Rect.makeXYWH(342f, 0f, (photo.width - 342).toFloat(), 1024f)
            c.drawImageRect(photo, src, dst, SamplingMode.MITCHELL, null, true)
            c.drawRect(dst, fill(t.photoTint, t.photoAlpha))
        }
        c.drawRect(Rect.makeXYWH(0f, 0f, navW, 1024f), fill(t.panel))
        c.drawRect(Rect.makeXYWH(navW - 1, 0f, 1f, 1024f), fill(t.line))
        val items = listOf(30 to "Instant Action", 114 to "Dogfight", 203 to "Tactical Engagement", 292 to "Campaign", 380 to "Multiplayer",
            473 to "Tactical Reference", 573 to "Logbook", 673 to "ACMI", 757 to "Theater", 854 to "Setup")
        // the group bars BMS draws down the left edge (FLY NOW 30-440, INTEL 455-548, PILOT 560-640, ACMI 655-750, SETTINGS 765-902)
        val groups = listOf(Triple("FLY NOW", 30f, 440f), Triple("INTEL", 455f, 548f), Triple("PILOT", 560f, 640f), Triple("ACMI", 655f, 750f), Triple("SETTINGS", 765f, 902f))
        for ((g, top, bot) in groups) {
            c.drawRect(Rect.makeXYWH(22f, top, 2f, bot - top), fill(t.line))
            c.save(); c.translate(15f, (top + bot) / 2 + aa(semi, 11f).measureTextWidth(g) / 2); c.rotate(-90f)
            c.drawString(g, 0f, 0f, aa(semi, 11f), fill(t.dim)); c.restore()
        }
        for ((y, s) in items) {
            val sel = s == "Campaign"; val hover = s == "Tactical Engagement"
            val r = Rect.makeXYWH(36f, y.toFloat() + 6f, navW - 60f, 48f)
            if (hover) c.drawRRect(rrxy(r.left, r.top, r.right, r.bottom, 3f, 3f), fill(mix(t.panel, t.panel2, 0.6f)))
            if (sel) { c.drawRRect(rrxy(r.left, r.top, r.right, r.bottom, 3f, 3f), fill(t.panel2)); c.drawRect(Rect.makeXYWH(36f, r.top, 3f, r.height), fill(t.accent)) }
            c.drawString(s, 56f, y + 38f, aa(if (sel) semi else medium, 21f), fill(if (sel || hover) t.text else mix(t.text, t.dim, 0.3f)))
        }
        // exit, where BMS has it (0,930)
        c.drawRect(Rect.makeXYWH(36f, 925f, navW - 60f, 1f), fill(t.line))
        exitIcon(c, 46f, 961f, t.dim)
        c.drawString("Exit", 72f, 968f, aa(medium, 20f), fill(t.dim))
        // the foot: theater name centred where BMS centres it (801-1151), the maker's name at the left
        c.drawRect(Rect.makeXYWH(0f, 1024f, 1920f, 56f), fill(t.panel2))
        c.drawRect(Rect.makeXYWH(0f, 1024f, 1920f, 1f), fill(t.line))
        c.drawString("FALCON BMS 4.38.2", 24f, 1059f, aa(semi, 15f), fill(t.dim))
        val th = "Korean Theater of Operations"; val f = aa(medium, 20f)
        c.drawString(th, 976f - f.measureTextWidth(th) / 2, 1060f, f, fill(t.text))
    }

    private fun exitIcon(c: Canvas, x: Float, y: Float, col: Int) {
        val p = stroke(col, 1.8f)
        c.drawRect(Rect.makeXYWH(x - 8, y - 10, 12f, 20f), p)
        c.drawLine(x + 2, y, x + 14, y, p); c.drawLine(x + 10, y - 4, x + 14, y, p); c.drawLine(x + 10, y + 4, x + 14, y, p)
    }

    // ---------- the campaign screen at BMS's own places: tabs (Cp_Main, y 4), the situation panel (Cp_Sua, 0,55,
    // 407 x 300), the Mission Schedule list (Cp_Miss, 0,300, 408 x 780 less the bar), the map right of it, and the
    // toolbar (Cp_Tool, 0,993): MENU at 429, OOB 470, ATO 650, Briefing 830, Loadout 1010, Flight plan 1190,
    // Data cartridge 1370, Help 1550, TAKEOFF 1740 (each 180 x 87)
    private fun campaign(c: Canvas, t: Theme, popup: List<Pair<String, Boolean>>) {
        c.clear(t.bg)
        val mapR = Rect.makeXYWH(408f, 48f, 1512f, 945f)
        mapPicture(t)?.let { img ->
            val src = Rect.makeXYWH(img.width * 0.30f, img.height * 0.20f, img.width * 0.40f, img.width * 0.40f * 945f / 1512f)
            c.drawImageRect(img, src, mapR, SamplingMode.MITCHELL, null, true)
            if (t.mapDim > 0) c.drawRect(mapR, fill(0xFF000000.toInt(), (t.mapDim * 255).toInt()))
        }
        c.save(); c.clipRect(mapR); c.translate(-100f, 0f); mapSymbols(c, t); c.restore()
        // tabs
        c.drawRect(Rect.makeXYWH(0f, 0f, 1920f, 48f), fill(t.panel))
        c.drawRect(Rect.makeXYWH(0f, 47f, 1920f, 1f), fill(t.line))
        val tabs = listOf(25 to 270 to "Mission Schedule", 295 to 130 to "Intel", 425 to 130 to "Save", 555 to 155 to "Logbook", 710 to 130 to "ACMI",
            840 to 270 to "Tactical Reference", 1110 to 130 to "Comms", 1240 to 130 to "Setup")
        for ((xw, label) in tabs) {
            val (x, w) = xw; val sel = label == "Mission Schedule"; val hover = label == "Intel"
            val f = aa(if (sel) semi else medium, 18f); val tw = f.measureTextWidth(label)
            if (hover) c.drawRRect(rrxy(x + 4f, 6f, x + w - 4f, 42f, 3f, 3f), fill(mix(t.panel, t.panel2, 0.7f)))
            c.drawString(label, x + (w - tw) / 2f, 31f, f, fill(if (sel || hover) t.text else t.dim))
            if (sel) c.drawRect(Rect.makeXYWH(x + (w - tw) / 2f, 44f, tw, 3f), fill(t.accent))
        }
        val cx = 1880f; c.drawLine(cx - 8, 16f, cx + 8, 32f, stroke(t.dim, 2f)); c.drawLine(cx + 8, 16f, cx - 8, 32f, stroke(t.dim, 2f))
        // left column: situation panel and the mission schedule
        c.drawRect(Rect.makeXYWH(0f, 48f, 408f, 945f), fill(t.panel))
        c.drawRect(Rect.makeXYWH(407f, 48f, 1f, 945f), fill(t.line))
        situation(c, t)
        schedule(c, t, 0f, 300f)
        // toolbar
        val fy = 993f
        c.drawRect(Rect.makeXYWH(0f, fy, 1920f, 87f), fill(t.panel2))
        c.drawRect(Rect.makeXYWH(0f, fy, 1920f, 1f), fill(t.line))
        val tools = listOf(470 to "OOB", 650 to "ATO", 830 to "Briefing", 1010 to "Loadout", 1190 to "Flight Plan", 1370 to "Data Cartridge", 1550 to "Help")
        for ((x, s) in tools) toolButton(c, t, x.toFloat(), fy, s, hover = s == "Briefing", pressed = s == "Loadout")
        // MENU (a narrow vertical tab in BMS at 429)
        c.drawRect(Rect.makeXYWH(429f, fy + 8f, 1f, 71f), fill(t.line))
        c.save(); c.translate(452f, fy + 66f); c.rotate(-90f); c.drawString("MENU", 0f, 0f, aa(semi, 13f), fill(t.dim)); c.restore()
        // TAKEOFF, bottom right as in BMS (1740)
        val tr = Rect.makeXYWH(1748f, fy + 12f, 160f, 63f)
        c.drawRRect(rrxy(tr.left, tr.top, tr.right, tr.bottom, 4f, 4f), fill(t.accent))
        jetIcon(c, tr.left + 34f, tr.top + 32f, t.onAccent)
        c.drawString("TAKEOFF", tr.left + 58f, tr.top + 39f, aa(semi, 19f), fill(t.onAccent))
        popupMenu(c, t, 1260f, 420f, popup)
    }

    private fun situation(c: Canvas, t: Theme) {
        // mini-map (170 x 170 at 0,55 in BMS) and the clock and compression beside it
        mapPicture(t)?.let { img -> c.drawImageRect(img, Rect.makeXYWH(0f, 0f, img.width.toFloat(), img.height.toFloat()), Rect.makeXYWH(12f, 62f, 156f, 156f), SamplingMode.MITCHELL, null, true) }
        c.drawRect(Rect.makeXYWH(12f, 62f, 156f, 156f), stroke(t.line, 1f))
        c.drawRect(Rect.makeXYWH(70f, 110f, 46f, 36f), stroke(t.accent, 1.5f))
        c.drawString("DAY 2", 186f, 82f, aa(semi, 12f), fill(t.dim))
        c.drawString("06:42:15", 186f, 116f, bit(cond, 30f), fill(t.text))
        c.drawString("TIME COMPRESSION", 186f, 150f, aa(semi, 12f), fill(t.dim))
        val r = Rect.makeXYWH(186f, 160f, 200f, 32f)
        c.drawRRect(rrxy(r.left, r.top, r.right, r.bottom, 3f, 3f), fill(t.panel2)); c.drawRRect(rrxy(r.left, r.top, r.right, r.bottom, 3f, 3f), stroke(t.line, 1f))
        c.drawString("×1  Real time", 198f, 182f, bit(cond, 18f), fill(t.text))
        val p = Path().moveTo(r.right - 22, r.top + 13).lineTo(r.right - 15, r.top + 20).lineTo(r.right - 8, r.top + 13); c.drawPath(p, stroke(t.dim, 1.8f))
        c.drawString("Package 2991 · OCA Strike", 12f, 250f, aa(semi, 15f), fill(t.text))
        c.drawString("TOT 07:41   Target: Sunan Airbase", 12f, 274f, bit(cond, 17f), fill(t.dim))
        c.drawRect(Rect.makeXYWH(0f, 296f, 408f, 1f), fill(t.line))
    }

    private fun schedule(c: Canvas, t: Theme, x: Float, y: Float) {
        c.drawString("MISSION SCHEDULE", x + 12f, y + 28f, aa(semi, 13f), fill(t.dim))
        val cols = listOf("TIME" to 12f, "FLIGHT" to 74f, "MISSION" to 200f, "STATUS" to 318f)
        cols.forEach { (s, cx) -> c.drawString(s, x + cx, y + 56f, aa(semi, 11f), fill(t.dim)) }
        c.drawRect(Rect.makeXYWH(x, y + 64f, 407f, 1f), fill(t.line))
        val rows = listOf(listOf("06:51", "Viper 1", "OCA Strike", "Briefing"), listOf("06:53", "Cobra 3", "SEAD Escort", "Briefing"),
            listOf("06:58", "Eagle 2", "Sweep", "Taxi"), listOf("07:04", "Texaco 1", "Tanker", "Airborne"), listOf("07:10", "Hog 4", "CAS", "Planned"),
            listOf("07:15", "Magic 1", "AWACS", "Airborne"), listOf("07:22", "Python 2", "BAI", "Planned"), listOf("07:30", "Lion 1", "DCA", "Planned"),
            listOf("07:41", "Snake 2", "Recon", "Planned"), listOf("07:52", "Falcon 4", "Interdiction", "Planned"))
        var ry = y + 68f
        rows.forEachIndexed { i, r ->
            val sel = i == 0
            if (sel) { c.drawRect(Rect.makeXYWH(x, ry, 407f, 32f), fill(t.panel2)); c.drawRect(Rect.makeXYWH(x, ry, 3f, 32f), fill(t.accent)) }
            r.forEachIndexed { k, s -> c.drawString(s, x + cols[k].second, ry + 22f, bit(cond, 18f), fill(if (k == 3 && s == "Airborne") t.accent else if (sel || k == 1) t.text else mix(t.text, t.dim, 0.35f))) }
            ry += 34f
            c.drawRect(Rect.makeXYWH(x + 12, ry - 2, 383f, 1f), fill(mix(t.panel, t.line, 0.5f)))
        }
    }

    /** A toolbar button of BMS's 180 x 87: a line icon over its name; hover lifts the face, pressed sinks it. */
    private fun toolButton(c: Canvas, t: Theme, x: Float, y: Float, s: String, hover: Boolean, pressed: Boolean) {
        val r = Rect.makeXYWH(x + 6f, y + 8f, 168f, 71f)
        if (hover) c.drawRRect(rrxy(r.left, r.top, r.right, r.bottom, 4f, 4f), fill(mix(t.panel2, t.text, 0.08f)))
        if (pressed) { c.drawRRect(rrxy(r.left, r.top, r.right, r.bottom, 4f, 4f), fill(mix(t.panel2, t.bg, 0.6f))); c.drawRect(Rect.makeXYWH(r.left + 50, r.bottom - 3, r.width - 100, 2f), fill(t.accent)) }
        val col = if (pressed) t.accent else if (hover) t.text else mix(t.text, t.dim, 0.3f)
        val icx = x + 90f; val icy = y + 30f + if (pressed) 1f else 0f
        toolIcon(c, s, icx, icy, col)
        val f = aa(medium, 15f)
        c.drawString(s, x + 90f - f.measureTextWidth(s) / 2, y + 68f + if (pressed) 1f else 0f, f, fill(col))
    }

    /** Monoline icons, 28 px, drawn for the style (no BMS art). */
    private fun toolIcon(c: Canvas, s: String, x: Float, y: Float, col: Int) {
        val p = stroke(col, 1.8f)
        when (s) {
            "OOB" -> { c.drawRect(Rect.makeXYWH(x - 5, y - 13, 10f, 7f), p); c.drawLine(x, y - 6, x, y - 1, p); c.drawLine(x - 11, y - 1, x + 11, y - 1, p)
                for (dx in listOf(-11f, 0f, 11f)) { c.drawLine(x + dx, y - 1, x + dx, y + 4, p); c.drawRect(Rect.makeXYWH(x + dx - 4, y + 4, 8f, 7f), p) } }
            "ATO" -> { c.drawRRect(rrxy(x - 10, y - 13, x + 10, y + 13, 2f, 2f), p); for (k in 0..3) c.drawLine(x - 6, y - 7 + k * 5f, x + 6, y - 7 + k * 5f, p) }
            "Briefing" -> { val q = Path().moveTo(x - 10, y - 13).lineTo(x + 4, y - 13).lineTo(x + 10, y - 7).lineTo(x + 10, y + 13).lineTo(x - 10, y + 13).closePath(); c.drawPath(q, p)
                c.drawLine(x - 6, y - 3, x + 6, y - 3, p); c.drawLine(x - 6, y + 2, x + 6, y + 2, p); c.drawLine(x - 6, y + 7, x + 2, y + 7, p) }
            "Loadout" -> { c.drawLine(x - 12, y - 10, x + 12, y - 10, p); c.drawLine(x - 4, y - 10, x - 4, y - 6, p); c.drawLine(x + 4, y - 10, x + 4, y - 6, p)
                c.drawRRect(rrxy(x - 4, y - 6, x + 4, y + 10, 4f, 4f), p); c.drawLine(x - 4, y + 10, x - 7, y + 13, p); c.drawLine(x + 4, y + 10, x + 7, y + 13, p) }
            "Flight Plan" -> { val q = Path().moveTo(x - 12, y + 10).lineTo(x - 4, y - 4).lineTo(x + 4, y + 4).lineTo(x + 12, y - 10); c.drawPath(q, p)
                listOf(x - 12 to y + 10, x - 4 to y - 4, x + 4 to y + 4, x + 12 to y - 10).forEach { (a, b) -> c.drawCircle(a, b, 2.5f, fill(col)) } }
            "Data Cartridge" -> { c.drawRRect(rrxy(x - 12, y - 8, x + 8, y + 8, 2f, 2f), p); c.drawLine(x + 8, y - 4, x + 12, y - 4, p); c.drawLine(x + 8, y + 4, x + 12, y + 4, p)
                for (k in 0..2) c.drawLine(x - 8 + k * 5f, y - 3, x - 8 + k * 5f, y + 3, p) }
            "Help" -> { c.drawCircle(x, y, 12f, p); c.drawString("?", x - 4.5f, y + 6f, aa(semi, 17f), fill(col)) }
        }
    }

    private fun jetIcon(c: Canvas, x: Float, y: Float, col: Int) {
        val q = Path().moveTo(x + 14, y).lineTo(x + 4, y - 3).lineTo(x - 4, y - 13).lineTo(x - 8, y - 13).lineTo(x - 4, y - 3).lineTo(x - 11, y - 2)
            .lineTo(x - 14, y - 7).lineTo(x - 16, y - 7).lineTo(x - 15, y).lineTo(x - 16, y + 7).lineTo(x - 14, y + 7).lineTo(x - 11, y + 2)
            .lineTo(x - 4, y + 3).lineTo(x - 8, y + 13).lineTo(x - 4, y + 13).lineTo(x + 4, y + 3).closePath()
        c.drawPath(q, fill(col))
    }

    private fun segmented(c: Canvas, t: Theme, x: Float, y: Float, items: List<String>, sel: Int) {
        var px = x
        val f = aa(medium, 15f)
        items.forEachIndexed { i, s ->
            val w = f.measureTextWidth(s) + 26f
            val r = Rect.makeXYWH(px, y, w, 30f)
            if (i == sel) c.drawRRect(rrxy(r.left, r.top, r.right, r.bottom, 3f, 3f), fill(t.panel2))
            c.drawString(s, px + 13f, y + 20f, f, fill(if (i == sel) t.text else t.dim))
            px += w + 2f
        }
        c.drawRRect(rrxy(x - 1, y - 1, px + 1, y + 31, 4f, 4f), stroke(t.line, 1f))
    }

    private fun scheduleWindow(c: Canvas, t: Theme, x: Float, y: Float) {
        val w = 760f; val h = 420f
        // a soft shadow baked onto the map (the window always opens over it)
        for (i in 1..12) c.drawRRect(rrxy(x - i + 6, y - i + 10, x + w + i + 6, y + h + i + 10, 8f + i, 8f + i), fill(0xFF000000.toInt(), 6))
        c.drawRRect(rrxy(x, y, x + w, y + h, 6f, 6f), fill(t.panel))
        c.drawRRect(rrxy(x, y, x + w, y + h, 6f, 6f), stroke(t.line, 1f))
        c.drawString("Mission Schedule", x + 20f, y + 34f, aa(semi, 20f), fill(t.text))
        c.drawString("Package 2991 · OCA Strike", x + 210f, y + 34f, aa(medium, 15f), fill(t.dim))
        c.drawRect(Rect.makeXYWH(x, y + 52f, w, 1f), fill(t.line))
        val cols = listOf("TIME" to 20f, "CALLSIGN" to 110f, "AIRCRAFT" to 250f, "MISSION" to 440f, "STATUS" to 610f)
        cols.forEach { (s, cx) -> c.drawString(s, x + cx, y + 78f, aa(semi, 12f, 1.3f), fill(t.dim)) }
        val rows = listOf(
            listOf("06:51", "Viper 1", "F-16CM-52 ×4", "OCA Strike", "Briefing"),
            listOf("06:53", "Cobra 3", "F-16CM-50 ×2", "SEAD Escort", "Briefing"),
            listOf("06:58", "Eagle 2", "F-15C ×2", "Sweep", "Taxi"),
            listOf("07:04", "Texaco 1", "KC-135R ×1", "Tanker", "Airborne"),
            listOf("07:10", "Hog 4", "A-10C ×2", "CAS", "Planned"),
            listOf("07:15", "Magic 1", "E-3C ×1", "AWACS", "Airborne"),
            listOf("07:22", "Python 2", "F-16CM-40 ×4", "BAI", "Planned"),
        )
        var ry = y + 92f
        rows.forEachIndexed { i, r ->
            val sel = i == 0
            if (sel) c.drawRect(Rect.makeXYWH(x + 1, ry, w - 2, 34f), fill(t.panel2))
            if (sel) c.drawRect(Rect.makeXYWH(x + 1, ry, 3f, 34f), fill(t.accent))
            r.forEachIndexed { k, s -> c.drawString(s, x + cols[k].second, ry + 23f, bit(cond, 18f), fill(if (k == 4 && s == "Airborne") t.accent else if (sel || k == 1) t.text else mix(t.text, t.dim, 0.35f))) }
            ry += 36f
            c.drawRect(Rect.makeXYWH(x + 16, ry - 2, w - 32, 1f), fill(mix(t.panel, t.line, 0.5f)))
        }
        // buttons at the foot (pictures: anti-aliased)
        button(c, t, x + w - 300f, y + h - 54f, 130f, "Edit", false)
        button(c, t, x + w - 156f, y + h - 54f, 136f, "Fly this", true)
    }

    private fun button(c: Canvas, t: Theme, x: Float, y: Float, w: Float, s: String, primary: Boolean) {
        val r = rrxy(x, y, x + w, y + 38f, 4f, 4f)
        if (primary) c.drawRRect(r, fill(t.accent)) else { c.drawRRect(r, fill(t.panel2)); c.drawRRect(r, stroke(t.line, 1f)) }
        val f = aa(semi, 17f)
        c.drawString(s, x + (w - f.measureTextWidth(s)) / 2, y + 25f, f, fill(if (primary) t.onAccent else t.text))
    }

    private fun popupMenu(c: Canvas, t: Theme, x: Float, y: Float, items: List<Pair<String, Boolean>>) {
        val f = bit(cond, 18f)
        val w = 250f; val rowH = 30f
        val h = items.sumOf { (s, _) -> if (s.isBlank()) 9.0 else rowH.toDouble() }.toFloat() + 10f
        for (i in 1..8) c.drawRect(Rect.makeXYWH(x - i + 4, y - i + 6, w + 2 * i, h + 2 * i), fill(0xFF000000.toInt(), 8))
        c.drawRect(Rect.makeXYWH(x, y, w, h), fill(t.panel2))
        c.drawRect(Rect.makeXYWH(x, y, w, h), stroke(t.line, 1f))
        var iy = y + 5f
        items.forEachIndexed { i, (s, sub) ->
            if (s.isBlank()) { c.drawRect(Rect.makeXYWH(x + 10, iy + 4, w - 20, 1f), fill(t.line)); iy += 9f; return@forEachIndexed }
            val hot = i == 3
            if (hot) c.drawRect(Rect.makeXYWH(x + 3, iy, w - 6, rowH), fill(t.accent))
            c.drawString(s, x + 16f, iy + 21f, f, fill(if (hot) t.onAccent else t.text))
            if (sub) chevron(c, x + w - 20f, iy + rowH / 2, if (hot) t.onAccent else t.dim)
            iy += rowH
        }
    }

    private fun chevron(c: Canvas, x: Float, y: Float, color: Int) {
        val p = Path().moveTo(x - 3, y - 5).lineTo(x + 2, y).lineTo(x - 3, y + 5)
        c.drawPath(p, stroke(color, 1.8f))
    }

    /** A few map symbols in the style: an airbase, squadrons, a SAM site with its ring, a front line, a package's route. */
    private fun mapSymbols(c: Canvas, t: Theme) {
        val blue = if (isLightTheme(t)) 0xFF1F5FA8.toInt() else 0xFF5B9BE0.toInt()
        val red = if (isLightTheme(t)) 0xFFB3261E.toInt() else 0xFFE0574F.toInt()
        val halo = if (isLightTheme(t)) 0xFFFFFFFF.toInt() else 0xFF0A0C0E.toInt()
        // front line
        val front = Path().moveTo(0f, 470f).cubicTo(400f, 430f, 700f, 520f, 1000f, 480f).cubicTo(1300f, 440f, 1600f, 500f, 1920f, 460f)
        c.drawPath(front, stroke(halo, 6f, 140)); c.drawPath(front, stroke(red, 2.5f))
        // route
        val route = listOf(1460f to 860f, 1300f to 700f, 1120f to 560f, 980f to 360f, 1180f to 300f)
        for (i in 0 until route.size - 1) { c.drawLine(route[i].first, route[i].second, route[i + 1].first, route[i + 1].second, stroke(halo, 5f, 160)); c.drawLine(route[i].first, route[i].second, route[i + 1].first, route[i + 1].second, stroke(t.accent, 2.2f)) }
        route.forEachIndexed { i, (px, py) -> c.drawCircle(px, py, 9f, fill(halo)); c.drawCircle(px, py, 7f, fill(t.accent)); if (i > 0) label(c, t, "${i + 1}", px - 24f, py + 5f, halo) }
        // SAM ring
        c.drawCircle(1010f, 330f, 120f, fill(red, 28)); c.drawCircle(1010f, 330f, 120f, stroke(red, 1.6f))
        diamond(c, 1010f, 330f, red, halo); label(c, t, "SA-6", 1028f, 318f, halo)
        // airbase (blue) and squadrons
        airbase(c, 1460f, 860f, blue, halo); label(c, t, "Osan AB", 1480f, 852f, halo)
        airbase(c, 1610f, 780f, blue, halo); label(c, t, "Suwon AB", 1630f, 772f, halo)
        airbase(c, 820f, 250f, red, halo); label(c, t, "Sunan", 840f, 242f, halo)
        // units: friendly box, hostile diamond
        unitBox(c, 1250f, 540f, blue, halo); unitBox(c, 1290f, 556f, blue, halo); unitBox(c, 760f, 420f, red, halo, hostile = true)
    }

    private fun airbase(c: Canvas, x: Float, y: Float, col: Int, halo: Int) {
        c.drawCircle(x, y, 11f, fill(halo)); c.drawCircle(x, y, 9f, fill(col))
        c.drawLine(x - 6, y + 4, x + 6, y - 4, stroke(halo, 2.2f)); c.drawLine(x - 4, y - 5, x + 4, y + 5, stroke(halo, 1.4f))
    }
    private fun diamond(c: Canvas, x: Float, y: Float, col: Int, halo: Int) {
        val p = Path().moveTo(x, y - 11).lineTo(x + 11, y).lineTo(x, y + 11).lineTo(x - 11, y).closePath()
        c.drawPath(p, stroke(halo, 4f)); c.drawPath(p, fill(col))
        c.drawCircle(x, y, 3f, fill(halo))
    }
    private fun unitBox(c: Canvas, x: Float, y: Float, col: Int, halo: Int, hostile: Boolean = false) {
        if (hostile) { diamond(c, x, y, col, halo); return }
        c.drawRect(Rect.makeXYWH(x - 13, y - 9, 26f, 18f), fill(halo)); c.drawRect(Rect.makeXYWH(x - 11, y - 7, 22f, 14f), fill(col))
        c.drawLine(x - 11, y - 7, x + 11, y + 7, stroke(halo, 1.4f)); c.drawLine(x + 11, y - 7, x - 11, y + 7, stroke(halo, 1.4f))
    }
    private fun label(c: Canvas, t: Theme, s: String, x: Float, y: Float, halo: Int) {
        val f = aa(semi, 15f)
        c.drawString(s, x, y, f, stroke(halo, 3.5f, 200)); c.drawString(s, x, y, f, fill(t.text))
    }

    private fun mapPicture(t: Theme): Image? {
        val dir = File("app/src/main/assets/maps/korea/${t.map}/3")
        if (!dir.isDirectory) return null
        val tiles = dir.listFiles()!!.associate { it.nameWithoutExtension to Image.makeFromEncoded(it.readBytes()) }
        val ts = tiles.values.first().width
        val n = 8
        val s = Surface.makeRasterN32Premul(ts * n, ts * n)
        for ((k, img) in tiles) { val (r, col) = k.split('_').map { it.toInt() }; s.canvas.drawImage(img, (col * ts).toFloat(), (r * ts).toFloat()) }
        return s.makeImageSnapshot()
    }

    private fun popupItems(ui: UiData): List<Pair<String, Boolean>> {
        val f = ui.resolve("art\\_fhd\\campaign\\map_pop.scf") ?: return emptyList()
        val first = Script.read(f).filter { it.token == "[ADDITEM]" }.takeWhile { true }
        return first.take(12).map { l ->
            val text = l.args.getOrNull(2)?.let { ui.text(it) }?.trim().orEmpty()
            (if (l.args.getOrNull(1) == "C_TYPE_NOTHING") "" else text) to (l.args.getOrNull(1) == "C_TYPE_MENU")
        }
    }

    // ---------- helpers
    private fun rrxy(l: Float, t: Float, r: Float, b: Float, rx: Float, ry: Float) = RRect.makeLTRB(l, t, r, b, rx, ry)
    private fun aa(tf: Typeface, size: Float, tracking: Float = 0f) = Font(tf, size).apply { edging = FontEdging.SUBPIXEL_ANTI_ALIAS.let { FontEdging.ANTI_ALIAS }; hinting = FontHinting.SLIGHT; isSubpixel = true }
    /** One bit a pixel with full hinting: what a `.bft` made from this font will look like. */
    private fun bit(tf: Typeface, size: Float) = Font(tf, size).apply { edging = FontEdging.ALIAS; hinting = FontHinting.FULL; isSubpixel = false }
    private fun fill(c: Int, a: Int = 255) = Paint().apply { color = (c and 0x00FFFFFF) or (a shl 24); isAntiAlias = true }
    private fun stroke(c: Int, w: Float, a: Int = 255) = Paint().apply { color = (c and 0x00FFFFFF) or (a shl 24); mode = PaintMode.STROKE; strokeWidth = w; isAntiAlias = true }
    private fun mix(a: Int, b: Int, f: Float): Int {
        fun ch(s: Int) = (((a shr s) and 255) * (1 - f) + ((b shr s) and 255) * f).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun skImage(p: Pixels): Image {
        val bb = ByteBuffer.allocate(p.argb.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        p.argb.forEach { bb.putInt(it or (0xFF shl 24)) }
        return Image.makeRaster(ImageInfo.makeN32(p.width, p.height, ColorAlphaType.OPAQUE), bb.array(), p.width * 4)
    }

    private fun draw(block: (Canvas) -> Unit): IntArray {
        val s = Surface.makeRasterN32Premul(1920, 1080)
        block(s.canvas)
        val bmp = Bitmap(); bmp.allocN32Pixels(1920, 1080, true)
        s.makeImageSnapshot().readPixels(bmp, 0, 0)
        val bytes = bmp.readPixels()!!
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return IntArray(1920 * 1080) { bb.getInt(it * 4) }
    }

    /** RGB555 with a 4 × 4 ordered dither: what BMS's 2D surfaces can hold. */
    private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
    private fun save(argb: IntArray, file: File) {
        val p = Pixels(1920, 1080)
        for (y in 0 until 1080) for (x in 0 until 1920) {
            val v = argb[y * 1920 + x]
            val d = (BAYER[(y and 3) * 4 + (x and 3)] - 7.5f) / 16f * 8f
            fun q(ch: Int): Int { val c = ((v shr ch) and 255) + d; val five = (c / 255f * 31f + 0.5f).toInt().coerceIn(0, 31); return (five shl 3) or (five shr 2) }
            p[x, y] = (0xFF shl 24) or (q(16) shl 16) or (q(8) shl 8) or q(0)
        }
        p.png(file)
    }
}
