package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.Refs
import com.bmscompanion.bms2d.art.BundleWriter
import com.bmscompanion.bms2d.art.Pixels
import com.bmscompanion.bms2d.art.UiData
import java.io.File

/**
 * Every 2D screen of one interface folder restyled generically (the main menu has its own, hand-drawn part):
 * - every script the full-HD interface loads (the folder's own copy, else the base one, as BMS reads it): each colour
 *   it gives (`[COLOR]`, `[FGCOLOR]`, `[BGCOLOR]`, `[NORMCOLOR]`, `[SELCOLOR]`, `[TEXTCOLOR]`, …) mapped to the style,
 *   BMS's "F16 on" pointer over buttons replaced by the normal one, and a hover picture added to every button that has
 *   pictures (`[BUTTONIMAGE] C_STATE_MOUSE <name>_HV`);
 * - every picture those scripts name, in the bundle or TGA that gives it to this folder: interface art restyled, photos
 *   toned, meaningful colours (flags, patches, team colours …) kept.
 * A picture shared by several folders' scripts is restyled once per bundle that holds it.
 */
class ScreensPart(private val p: Plan, private val root: File?, private val ui: UiData, private val rs: Restyler) {
    private val key = p.install.keyOf(root)

    /**
     * [views]: every script the ticked folders load, with the folders that load it. A script is rewritten by its own
     * folder (with that folder's style, read as that folder sees it); its pictures are restyled as each folder that
     * loads it finds them, each by the style of the folder whose bundle or TGA holds it.
     */
    fun addTo(views: Map<File, List<File?>>) {
        // every window background first, so a picture is drawn as one whichever script names it first
        for ((at, viewers) in views) if (root in viewers) runCatching { backgroundsOf(p.original(at)).forEach { (n, tile) -> backgrounds[n] = (backgrounds[n] ?: false) || tile; if (dragH > 0) titles[n] = dragH } }
        for ((at, viewers) in views) {
            runCatching {
                if (p.ownerOf(at) == key && !p.files.containsKey(at.canonicalFile)) {
                    this.viewers = viewers
                    script(at)
                    // each hover/pressed picture made in the bundle every folder loading the script finds it in
                    for (v in viewers) {
                        val vui = p.ui(v)
                        p.hovers[at.canonicalFile]?.forEach { picture(it, hover = true, from = vui) }
                        p.downs[at.canonicalFile]?.forEach { picture(it, down = true, from = vui) }
                    }
                }
                if (root in viewers) for (name in Refs.pictures(p.original(at))) picture(name)
            }.onFailure { p.notes += "${p.install.rel(at)} left as it is: ${it.message} ${it.stackTrace.take(4).joinToString(" < ")}" }
        }
    }

    /**
     * Whether a button's picture may get a hover or pressed line: only when every folder that loads the script (ticked
     * or not) finds the picture in a bundle of a ticked folder, where it is then made — so the line never names a
     * picture some theater cannot find (a theater without its own copy of a script often has its own bundles).
     */
    private fun ownBundle(pic: String): Boolean = viewers.isNotEmpty() && viewers.all { v ->
        val vui = p.ui(v)
        vui.image(pic) != null && vui.bundleOf(pic)?.let { p.selected(p.ownerOf(it)) } == true
    }
    /**
     * Pictures laid as a window's background (a [TILE] or [BITMAP] at 0 0 of its window): where BMS used a photo there
     * (the F-16 behind the alert boxes, Priorities, …) the style draws a plain panel, since text and sliders sit on it.
     */
    private val backgrounds = HashMap<String, Boolean>()
    /** A background's title strip height (its window's `[DRAGH]`), 0 for none. */
    private val titles = HashMap<String, Int>()
    /** The size a tiled background is laid over: a tile exactly that size is one picture, framed like a bitmap. */
    private val tileSize = HashMap<String, Pair<Int, Int>>()

    private var dragH = 0

    private fun panelOf(n: String, img: Pixels, rs: Restyler): Pixels {
        val whole = backgrounds[n] != true || tileSize[n] == (img.width to img.height)
        return rs.panel(img, frame = whole, title = if (whole) titles[n] ?: 0 else 0)
    }

    private fun backgroundsOf(f: File): List<Pair<String, Boolean>> {
        val out = ArrayList<Pair<String, Boolean>>(); var control = ""; var pic: String? = null; dragH = 0
        var winW = 0; var winH = 0; var lineY = -1
        for (l in com.bmscompanion.bms2d.art.Script.read(f)) {
            if (l.token == "[WINDOW]") control = "[WINDOW]"
            if (control == "[WINDOW]" && l.token == "[DRAGH]") dragH = l.args.firstOrNull()?.toIntOrNull() ?: 0
            // the window's own size: [SETUP] <name> <type> <w> <h>
            if (control == "[WINDOW]" && l.token == "[SETUP]") { val n = l.args.mapNotNull { it.toIntOrNull() }; if (n.size >= 2) { winW = n[n.size - 2]; winH = n[n.size - 1] } }
            if (l.token in com.bmscompanion.bms2d.art.ScreenRender.CONTROLS) { control = l.token; pic = null }
            if (control == "[LINE]" && l.token == "[XYWH]" && l.args.size >= 4) {
                val ly = l.args[1].toIntOrNull() ?: -1; val lw = l.args[2].toIntOrNull() ?: 0; val lh = l.args[3].toIntOrNull() ?: 9
                if (lineY < 0 && ly in 20..90 && lh <= 3 && winW > 0 && lw >= winW * 0.3) lineY = ly
            }
            if (control != "[TILE]" && control != "[BITMAP]") continue
            if (l.token == "[SETUP]") pic = l.args.lastOrNull()?.uppercase()
            // at the window's corner (a pixel or so in), and with a size given, over most of the window
            val x0 = l.args.getOrNull(0)?.toIntOrNull() ?: -1; val y0 = l.args.getOrNull(1)?.toIntOrNull() ?: -1
            val w0 = l.args.getOrNull(2)?.toIntOrNull(); val h0 = l.args.getOrNull(3)?.toIntOrNull()
            val covers = l.token == "[XY]" || w0 == null || h0 == null || winW == 0 || (w0 >= winW * 0.8 && h0 >= winH * 0.8)
            if ((l.token == "[XYWH]" || l.token == "[XY]") && x0 in 0..4 && y0 in 0..4 && covers) pic?.let {
                out += it to (control == "[TILE]")
                if (l.token == "[XYWH]" && l.args.size >= 4) tileSize[it] = (l.args[2].toIntOrNull() ?: 0) to (l.args[3].toIntOrNull() ?: 0)
            }
        }
        // a separator line the window draws under its title (the logbook's at 51 under a drag height of 47): the title
        // strip ends on it, so the two never stand a few pixels apart
        if (lineY > 4) dragH = lineY - 1
        return out
    }

    /** The folders that load the script being rewritten. */
    private var viewers: List<File?> = emptyList()

    private fun script(at: File) {
        val src = p.original(at).readText(Charsets.ISO_8859_1)
        val nl = if (src.contains("\r\n")) "\r\n" else "\n"
        val lines = src.split(nl)
        val out = StringBuilder("# Restyled by BMS 2D Modernization Mod (${rs.t.name}).$nl")
        // pass 1: which pictures the buttons use in state 0, to give each a hover picture
        var control = ""
        var hoverFor: String? = null
        for ((i, raw) in lines.withIndex()) {
            val line = raw.trim()
            val tok = line.substringBefore(']', "").let { if (line.startsWith("[")) "$it]".uppercase() else "" }
            if (tok in com.bmscompanion.bms2d.art.ScreenRender.CONTROLS) {
                // the previous button's hover line goes before the next control
                // (not on a button whose label BMS draws in a font: under the pointer BMS drew some of those labels in no colour
                // at all, campaign select's Online among them, whatever the script said; such buttons keep BMS's own behaviour)
                hoverFor?.takeIf { !shows }?.let { out.append("[BUTTONIMAGE] C_STATE_MOUSE ${it}_HV").append(nl) }
                defaultColours(control, nl)?.let { out.append(it).append(nl) }
                shows = false; coloured = false
                hoverFor = null; control = tok; stateZero = null
            }
            out.append(transform(raw, tok, control) { pic -> if (control == "[BUTTON]" && hoverFor == null) hoverFor = pic })
            if (i < lines.size - 1) out.append(nl)
        }
        hoverFor?.takeIf { !shows }?.let { out.append(nl).append("[BUTTONIMAGE] C_STATE_MOUSE ${it}_HV") }
        defaultColours(control, nl)?.let { out.append(nl).append(it) }
        p.putFile(at, margins(out.toString(), nl).toByteArray(Charsets.ISO_8859_1))
        p.hovers[at.canonicalFile] = HashSet(hovers)
        p.downs[at.canonicalFile] = HashSet(downs)
        hovers.clear(); downs.clear()
    }

    /**
     * A window whose text BMS writes at run time (the briefing, the debriefing: a scrolling client area and only a few
     * controls of its own) gets a left margin like its right one: its main client area, starting 10 px or less from the
     * window's left edge, starts at [LEFT_MARGIN] instead (narrowed by as much, so its right edge stays).
     */
    private fun margins(text: String, nl: String): String {
        val lines = text.split(nl).toMutableList()
        // (only the windows named: a rule by shape caught the full-screen map and the video window too)
        if (lines.none { l -> l.trim().startsWith("[SETUP]", true) && l.trim().removePrefix("[SETUP]").trim().split(Regex("[\\s,]+")).firstOrNull()?.uppercase() in MARGIN_WINDOWS }) return text
        var inWindow = false
        for ((i, l) in lines.withIndex()) {
            val t = l.trim()
            if (t.startsWith("[WINDOW]", true)) { inWindow = true; continue }
            if (inWindow && t.startsWith("[") && "${t.substringBefore(']')}]".uppercase() in com.bmscompanion.bms2d.art.ScreenRender.CONTROLS) inWindow = false
            if (!inWindow || !t.startsWith("[CLIENTAREA]", true)) continue
            val n = t.removePrefix("[CLIENTAREA]").trim().split(Regex("[\\s,]+")).mapNotNull { it.toIntOrNull() }
            // the main client area: four numbers, or a fifth that is 0
            if (n.size < 4 || (n.size >= 5 && n[4] != 0)) continue
            val (x, y, w, h) = n
            if (x > 10 || w < 300) continue
            lines[i] = "[CLIENTAREA] $LEFT_MARGIN $y ${w - (LEFT_MARGIN - x)} $h" + (if (n.size >= 5) " 0" else "")
        }
        return lines.joinToString(nl)
    }

    /** The current control shows text, and gives it a colour. */
    private var shows = false
    private var coloured = false

    /**
     * A light style's colours for a button or text that gives none (BMS then draws it in its built-in white, which
     * vanishes on a light panel); nothing in a dark style, where that white is the style's own text.
     */
    private fun defaultColours(control: String, nl: String): String? {
        if (!rs.isLight() || !shows || coloured) return null
        fun rgb(c: Int) = "${(c shr 16) and 255} ${(c shr 8) and 255} ${c and 255}"
        return when (control) {
            "[BUTTON]" -> "[UPCOLOR] ${rgb(rs.t.text)}$nl[DOWNCOLOR] ${rgb(rs.textColor(0xFF00FF00.toInt()))}"
            "[TEXT]" -> "[FGCOLOR] ${rgb(rs.t.text)}"
            else -> null
        }
    }

    private val hovers = LinkedHashSet<String>()
    private val downs = LinkedHashSet<String>()
    /** The current button's state-0 picture, to know a state-1 line giving the same one. */
    private var stateZero: String? = null

    /** One line: colours mapped, the pointer kept normal, a button's state-0 picture noted for its hover picture. */
    private fun transform(raw: String, tok: String, control: String, onButtonPicture: (String) -> Unit): String {
        val line = raw.trim()
        if (tok in SHOWS_TEXT) shows = true
        if (tok in GIVES_TEXT_COLOUR) coloured = true
        if (tok == "[CURSOR]" && Regex("^\\[CURSOR]\\s+CRSR_F16_ON\\s*$", RegexOption.IGNORE_CASE).matches(line)) return "[CURSOR] CRSR_F16"
        if (control == "[BUTTON]") {
            // BMS often gives a button the same picture when pressed: a pressed picture of its own instead
            if (tok == "[IMAGES]") {
                val a = line.removePrefix("[IMAGES]").trim().split(Regex("[\\s,]+")).filter { it.isNotBlank() }
                if (a.size >= 2 && a[0].equals(a[1], true) && ownBundle(a[0]) && !Restyler.keepName(a[0])) {
                    downs += a[0].uppercase(); onButtonPicture(a[0]); hovers += a[0].uppercase()
                    return "[IMAGES] " + (listOf(a[0], a[0] + "_DN") + a.drop(2)).joinToString(" ")
                }
            }
            if (tok == "[BUTTONIMAGE]") Regex("^\\[BUTTONIMAGE]\\s+(C_STATE_1|C_STATE_2|1|2)\\s+(\\w+)\\s*$").find(line)?.let { m ->
                val pic = m.groupValues[2]
                if (pic.equals(stateZero, true) && ownBundle(pic) && !Restyler.keepName(pic)) { downs += pic.uppercase(); return "[BUTTONIMAGE] ${m.groupValues[1]} ${pic}_DN" }
            }
            val pic = when (tok) {
                "[BUTTONIMAGE]" -> Regex("^\\[BUTTONIMAGE]\\s+(C_STATE_0|0)\\s+([\\w]+)").find(line)?.groupValues?.get(2)
                "[IMAGES]" -> line.removePrefix("[IMAGES]").split(Regex("[\\s,]+")).firstOrNull { it.isNotBlank() && !it.equals("NULL", true) }
                else -> null
            }
            if (pic != null) stateZero = pic
            if (pic != null && ownBundle(pic) && !Restyler.keepName(pic)) { onButtonPicture(pic); hovers += pic.uppercase() }
        }
        // a box's outline (round an input field, a list): a hairline in the style's line colour, not a bright frame
        if (control == "[BOX]" && tok == "[COLOR]") Regex("^(\\s*\\[COLOR]\\s+)\\d+[\\s,]+\\d+[\\s,]+\\d+(.*)$", RegexOption.IGNORE_CASE).find(raw)?.let { m ->
            val c = rs.t.line; return m.groupValues[1] + "${(c shr 16) and 255} ${(c shr 8) and 255} ${c and 255}" + m.groupValues[2] }
        if (tok in COLOR_TOKENS) return recolor(raw, tok)
        return raw
    }

    /** `[TOKEN] [state] R G B [NAME]` with the R G B mapped; the rest of the line kept. */
    private fun recolor(raw: String, tok: String): String {
        val m = Regex("^(\\s*\\[\\w+]\\s+(?:[A-Za-z_]\\w*\\s+|\\d+\\s+(?=\\d+\\s+\\d+\\s+\\d+))?)(\\d+)[\\s,]+(\\d+)[\\s,]+(\\d+)(.*)$").find(raw) ?: return raw
        val (pre, r, g, b, rest) = m.destructured
        val c = (0xFF shl 24) or (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
        // disabled text (and the pop-up menus' titles, drawn in it) stays readable, only muted: BMS's grey would
        // otherwise land on the panel colour
        val n = when (tok) { "[DISCOLOR]" -> rs.disabled(); in TEXT_TOKENS -> rs.textColor(c); else -> rs.color(c) }
        // a trailing colour name (WHITE, GREY …) would now be wrong: dropped
        val tail = rest.replace(Regex("^\\s+[A-Z_]+\\s*$"), "")
        return "$pre${(n shr 16) and 255} ${(n shr 8) and 255} ${n and 255}$tail"
    }

    /** A picture restyled into the bundle that holds it for this folder (or the TGA it is cut from). */
    private fun picture(name: String, hover: Boolean = false, down: Boolean = false, from: UiData = ui) {
        val ui = from
        val n = name.uppercase()
        if (n in MainMenuPart.LABELS || n == "MAIN_SCRN" || n in ToolbarPart.NAMES) return
        val img = ui.image(n)?.first ?: return
        val idx = ui.bundleOf(n)
        // restyled by the style of the folder that holds it, and only when that folder is ticked
        val owner = p.ownerOf(idx ?: ui.regionOf(n)?.at ?: return)
        if (!p.selected(owner)) return
        val rs = p.restylerFor(owner!!)
        val kind = rs.classify(n, img)
        if (idx != null) {
            val e = p.bundle(idx)
            if (hover) {
                if ((n + "_HV") !in e.add) e.add[n + "_HV"] = BundleWriter.NewImage(n + "_HV", if (kind == Restyler.Kind.KEEP) img else rs.hover(img, kind))
            } else if (down) {
                if ((n + "_DN") !in e.add) e.add[n + "_DN"] = BundleWriter.NewImage(n + "_DN", if (kind == Restyler.Kind.KEEP) img else rs.down(img, kind))
            } else if (kind != Restyler.Kind.KEEP && n !in e.replace) e.replace[n] = if (kind != Restyler.Kind.KEEP && n in backgrounds && rs.photoBackground(n, img)) panelOf(n, img, rs) else rs.picture(img, kind)
            return
        }
        // a region of a TGA file
        if (hover || down) return
        val region = ui.regionOf(n) ?: return
        if (kind == Restyler.Kind.KEEP) return
        p.tga(region.at).put(region, if (kind != Restyler.Kind.KEEP && n in backgrounds && rs.photoBackground(n, img)) panelOf(n, img, rs) else rs.picture(img, kind))
    }

    companion object {
        /** The script's path as the lists write it, from the file found (art\…). */
        fun relOf(f: File): String {
            val s = f.canonicalPath; val i = s.lowercase().lastIndexOf("\\art\\")
            return if (i >= 0) s.substring(i + 1) else f.name
        }

        private val SHOWS_TEXT = setOf("[BUTTONTEXT]", "[LABELALL]", "[LABEL]", "[SETTEXT]", "[STRING]")
        private val GIVES_TEXT_COLOUR = setOf("[UPCOLOR]", "[TEXTCOLOR]", "[FGCOLOR]", "[NORMCOLOR]")

        /** Colours of text (mapped to stay readable); the rest are fills and lines. */
        val TEXT_TOKENS = setOf("[FGCOLOR]", "[NORMCOLOR]", "[SELCOLOR]", "[TEXTCOLOR]", "[UPCOLOR]", "[DOWNCOLOR]", "[CURSORCOLOR]")

        private const val LEFT_MARGIN = 22
        /** The windows given a left margin ([margins]). */
        private val MARGIN_WINDOWS = setOf("BRIEF_WIN", "DEBRIEF_WIN")
        val COLOR_TOKENS = setOf("[UPCOLOR]", "[COLOR]", "[FGCOLOR]", "[BGCOLOR]", "[NORMCOLOR]", "[SELCOLOR]", "[DISCOLOR]", "[TEXTCOLOR]", "[BARCOLOR]",
            "[BORDERCOLOR]", "[BGLINE]", "[CURSORCOLOR]", "[DOWNCOLOR]", "[BOXCOLOR]", "[BUTTONCOLOR]", "[HILITECOLOR]", "[LINECOLOR]")
    }
}
