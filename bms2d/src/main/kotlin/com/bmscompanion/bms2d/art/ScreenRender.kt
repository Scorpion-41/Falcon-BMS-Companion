package com.bmscompanion.bms2d.art

import java.io.File

/**
 * Draws a 2D screen the way BMS lays it out, from its `.scf` scripts and the install's own pictures and fonts — a
 * reference for the restyle, not a copy of BMS's renderer. Handled: windows (position, invisible ones skipped),
 * bitmaps, tiles, fills, lines and boxes, buttons (state-0 picture and label), texts, edit boxes, list boxes (the first
 * item and the drop-down arrow), scroll bars as a track. Everything is placed at the window's position plus its own;
 * client areas, scrolling and the exe's dynamic content (lists filled at run time, the map) are not drawn.
 */
class ScreenRender(val ui: UiData, val width: Int = 1920, val height: Int = 1080, val showClusters: Set<String> = emptySet()) {
    val canvas = Pixels(width, height).also { it.argb.fill(0xFF000000.toInt()) }
    val log = StringBuilder()

    private class Block(val token: String, val lines: List<ScriptLine>) {
        fun one(t: String) = lines.firstOrNull { it.token == t }
        fun all(t: String) = lines.filter { it.token == t }
        fun flags() = all("[FLAGBITON]").flatMap { it.args }.map { it.uppercase() }.toSet()
    }

    fun drawScript(file: File) {
        val lines = Script.read(file)
        val blocks = ArrayList<Block>()
        var cur: MutableList<ScriptLine>? = null; var tok = ""
        for (l in lines) {
            if (l.token in CONTROLS) { cur?.let { blocks += Block(tok, it) }; cur = mutableListOf(); tok = l.token }
            else if (l.token == "[LOADPRIVATERES]" || l.token == "[LOADRES]") l.args.getOrNull(1)?.let { ui.resolve(it) }?.let { }
            cur?.add(l)
        }
        cur?.let { blocks += Block(tok, it) }
        // private resources named in the script itself
        lines.filter { it.token == "[LOADPRIVATERES]" || it.token == "[LOADRES]" }.forEach { _ -> }
        var ox = 0; var oy = 0; var hidden = false
        for (b in blocks) {
            if (b.token == "[WINDOW]") {
                val xy = b.one("[XY]")?.args?.mapNotNull { it.toIntOrNull() }
                ox = xy?.getOrNull(0) ?: 0; oy = xy?.getOrNull(1) ?: 0
                hidden = "C_BIT_INVISIBLE" in b.flags()
                continue
            }
            // a control the exe shows for one tab (its [CLUSTER]) is drawn when that cluster is asked for
            val shownByCluster = b.one("[CLUSTER]")?.args?.firstOrNull() in showClusters
            if (hidden || ("C_BIT_INVISIBLE" in b.flags() && !shownByCluster)) continue
            runCatching { drawControl(b, ox, oy) }.onFailure { log.appendLine("${file.name}:${b.lines.firstOrNull()?.line}: ${it.message}") }
        }
    }

    private fun rect(b: Block): IntArray? = (b.one("[XYWH]") ?: b.one("[XY]"))?.args?.mapNotNull { it.toIntOrNull() }?.let { a ->
        intArrayOf(a.getOrElse(0) { 0 }, a.getOrElse(1) { 0 }, a.getOrElse(2) { 0 }, a.getOrElse(3) { 0 })
    }

    private fun rgb(l: ScriptLine?, from: Int = 0): Int? {
        val n = l?.args?.drop(from)?.mapNotNull { it.trimEnd(',').toIntOrNull() } ?: return null
        return if (n.size >= 3) (0xFF shl 24) or (n[0] shl 16) or (n[1] shl 8) or n[2] else null
    }

    private fun drawControl(b: Block, ox: Int, oy: Int) {
        val setup = b.one("[SETUP]")?.args.orEmpty().map { it.trimEnd(',') }
        val r = rect(b)
        when (b.token) {
            "[BITMAP]" -> { val img = setup.lastOrNull() ?: return; val xy = r ?: intArrayOf(0, 0, 0, 0); blit(img, ox + xy[0], oy + xy[1]) }
            "[TILE]" -> { val img = setup.lastOrNull() ?: return; val rr = r ?: return; tile(img, ox + rr[0], oy + rr[1], rr[2], rr[3]) }
            "[FILL]", "[LINE]" -> { val rr = r ?: return; val c = rgb(b.one("[COLOR]")) ?: return; fill(ox + rr[0], oy + rr[1], rr[2].coerceAtLeast(1), rr[3].coerceAtLeast(1), c) }
            "[BOX]" -> { val rr = r ?: return; val c = rgb(b.one("[COLOR]")) ?: return; frame(ox + rr[0], oy + rr[1], rr[2], rr[3], c) }
            "[BUTTON]" -> {
                val x = ox + (setup.getOrNull(2)?.toIntOrNull() ?: r?.get(0) ?: 0); val y = oy + (setup.getOrNull(3)?.toIntOrNull() ?: r?.get(1) ?: 0)
                // a preview may show one control under the mouse (BMS2D_HOVER) or pressed/selected (BMS2D_DOWN)
                val id = setup.getOrNull(0)
                val want = when (id) { System.getenv("BMS2D_HOVER") -> "C_STATE_MOUSE"; System.getenv("BMS2D_DOWN") -> "C_STATE_1"; else -> null }
                val img = (want?.let { w -> b.all("[BUTTONIMAGE]").firstOrNull { it.args.getOrNull(0) == w }?.args?.getOrNull(1) })
                    ?: b.all("[BUTTONIMAGE]").firstOrNull()?.args?.getOrNull(1)
                    ?: b.one("[IMAGES]")?.args?.map { it.trimEnd(',') }?.firstOrNull { it.isNotEmpty() && it != "NULL" }
                var w = r?.get(2) ?: 0; var h = r?.get(3) ?: 0
                if (img != null) ui.image(img)?.let { (px, _) -> blitPx(px, x, y); w = px.width; h = px.height }
                val label = (b.one("[LABELALL]")?.args?.getOrNull(0) ?: b.all("[LABEL]").firstOrNull()?.args?.getOrNull(1))?.let { ui.text(it) ?: it }
                if (label != null) {
                    val font = ui.font(b.one("[FONT]")?.args?.getOrNull(0) ?: "DEFAULT") ?: return
                    val c = rgb(b.all("[TEXTCOLOR]").firstOrNull(), 1) ?: 0xFFFFFFFF.toInt()
                    val tw = textWidth(font, label)
                    text(font, label, x + (w - tw) / 2, y + (h - font.height) / 2, c)
                }
            }
            "[TEXT]" -> {
                val s = b.one("[SETTEXT]")?.args?.getOrNull(0)?.let { ui.text(it) ?: it } ?: return
                val font = ui.font(b.one("[FONT]")?.args?.getOrNull(0) ?: "DEFAULT") ?: return
                val c = rgb(b.one("[FGCOLOR]")) ?: 0xFFFFFFFF.toInt()
                val rr = r ?: return
                val tw = textWidth(font, s)
                val f = b.flags()
                val x = when { "C_BIT_RIGHT" in f -> rr[0] + rr[2] - tw; "C_BIT_HCENTER" in f && rr[2] > 0 -> rr[0] + (rr[2] - tw) / 2; else -> rr[0] }
                text(font, s, ox + x, oy + rr[1], c)
            }
            "[EDITBOX]" -> {
                val rr = r ?: return
                val font = ui.font(b.one("[FONT]")?.args?.getOrNull(0) ?: "DEFAULT") ?: return
                val s = b.one("[STRING]")?.args?.getOrNull(0)?.let { ui.text(it) ?: it }.orEmpty()
                text(font, s, ox + rr[0] + 2, oy + rr[1] + (rr[3] - font.height) / 2, rgb(b.one("[FGCOLOR]")) ?: -1)
            }
            "[LISTBOX]" -> {
                val rr = r ?: return
                val font = ui.font(b.one("[FONT]")?.args?.getOrNull(0) ?: "DEFAULT") ?: return
                rgb(b.one("[BGCOLOR]"))?.let { fill(ox + rr[0], oy + rr[1], rr[2], rr[3], it) }
                val first = b.all("[ADDITEM]").firstOrNull()?.args?.getOrNull(2)?.let { ui.text(it) ?: it }
                if (first != null) text(font, first, ox + rr[0] + 2, oy + rr[1] + (rr[3] - font.height) / 2, rgb(b.one("[NORMCOLOR]")) ?: -1)
                b.one("[DROPDOWN]")?.args?.getOrNull(0)?.let { d -> ui.image(d)?.let { (px, _) -> blitPx(px, ox + rr[0] + rr[2] - px.width - 2, oy + rr[1] + (rr[3] - px.height) / 2) } }
            }
            "[SCROLLBAR]" -> { val rr = r ?: return; rgb(b.one("[BGLINE]"))?.let { frame(ox + rr[0], oy + rr[1], rr[2], rr[3], it) } }
        }
    }

    // --- drawing into the canvas (ARGB; a pixel whose alpha is 0 is BMS's transparent colour)
    fun blit(name: String, x: Int, y: Int) { ui.image(name)?.let { (px, _) -> blitPx(px, x, y) } ?: log.appendLine("no picture $name") }
    fun blitPx(px: Pixels, x: Int, y: Int) {
        for (j in 0 until px.height) for (i in 0 until px.width) {
            val v = px[i, j]; if (v ushr 24 == 0) continue
            val cx = x + i; val cy = y + j
            if (cx in 0 until width && cy in 0 until height) canvas[cx, cy] = v
        }
    }
    private fun tile(name: String, x: Int, y: Int, w: Int, h: Int) {
        val px = ui.image(name)?.first ?: return
        var ty = 0
        while (ty < h) { var tx = 0; while (tx < w) { blitClip(px, x + tx, y + ty, x + w, y + h); tx += px.width }; ty += px.height }
    }
    private fun blitClip(px: Pixels, x: Int, y: Int, x2: Int, y2: Int) {
        for (j in 0 until px.height) for (i in 0 until px.width) { val cx = x + i; val cy = y + j
            if (cx < x2 && cy < y2 && cx in 0 until width && cy in 0 until height && px[i, j] ushr 24 != 0) canvas[cx, cy] = px[i, j] }
    }
    fun fill(x: Int, y: Int, w: Int, h: Int, c: Int) { for (j in y until y + h) for (i in x until x + w) if (i in 0 until width && j in 0 until height) canvas[i, j] = c }
    fun frame(x: Int, y: Int, w: Int, h: Int, c: Int) { fill(x, y, w, 1, c); fill(x, y + h - 1, w, 1, c); fill(x, y, 1, h, c); fill(x + w - 1, y, 1, h, c) }

    /** BMS's 1-bit text: a glyph record is {0, width, before, after}; the pen moves before + width + after. */
    fun textWidth(f: Bft, s: String): Int = s.sumOf { ch -> f.glyphs.getOrNull(ch.code - f.first)?.let { it[2] + it[1] + it[3] } ?: 0 }
    fun text(f: Bft, s: String, x: Int, y: Int, c: Int) {
        var pen = x
        for (ch in s) {
            val gi = ch.code - f.first; val g = f.glyphs.getOrNull(gi) ?: continue
            pen += g[2]
            for (yy in 0 until f.height) for (xx in 0 until g[1]) if (f.bit(gi, xx, yy)) { val cx = pen + xx; val cy = y + yy
                if (cx in 0 until width && cy in 0 until height) canvas[cx, cy] = c }
            pen += g[1] + g[3]
        }
    }

    companion object {
        val CONTROLS = setOf("[WINDOW]", "[BUTTON]", "[TEXT]", "[EDITBOX]", "[LISTBOX]", "[SCROLLBAR]", "[TREELIST]", "[BITMAP]", "[IMAGE]",
            "[LINE]", "[BOX]", "[SLIDER]", "[POPUPMENU]", "[PANNER]", "[ANIM]", "[TILE]", "[FILL]", "[CLOCK]", "[MARQUE]", "[LOCATOR]", "[ANIMATION]", "[MOVIE]")
    }
}
