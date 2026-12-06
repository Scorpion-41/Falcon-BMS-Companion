package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.Mockups
import com.bmscompanion.bms2d.Refs
import com.bmscompanion.bms2d.art.Pixels
import com.bmscompanion.bms2d.art.ScreenRender
import com.bmscompanion.bms2d.art.UiData
import com.bmscompanion.bms2d.png
import java.io.File

/**
 * Developer check on a **copy** of a Falcon BMS folder: every window and page of the 2D interface (every script the
 * base interface's lists load), each drawn alone before and after a style, on contact sheets of before/after pairs, one
 * sheet per list (`<out>/<list>.png`), plus `allscreens.txt` naming each script and whether its picture changed. The
 * copy is restored at the end. `bms2d allscreens copy <out> [style number 1-4]`.
 */
object AllScreens {
    private const val TW = 480
    private const val TH = 270

    fun run(copy: File, out: File, styleIndex: Int = 0): Int {
        val inst = Install(copy)
        val exe = inst.exe()
        if (exe == null || exe.length() > 1_000_000 || Install.detect()?.canonicalPath.equals(copy.canonicalPath, true)) {
            println("refused: ${copy.path} looks like a real Falcon BMS install (use a copy with a stand-in exe)"); return 2
        }
        out.mkdirs()
        val ap = Applier(inst)
        if (ap.state().written.isNotEmpty()) ap.restore()
        // which scripts, by list, as the base interface loads them
        val ui0 = UiData(copy)
        val lists = ui0.art.listFiles()!!.filter { it.extension.equals("lst", true) && it.name.contains("_scf", true) }.sortedBy { it.name.lowercase() }
        val byList = lists.associate { l ->
            l.nameWithoutExtension to l.readLines(Charsets.ISO_8859_1).map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.distinct()
        }.filterValues { it.isNotEmpty() }
        fun draw(rel: String): Pixels? = runCatching {
            val ui = UiData(copy)
            val f = ui.resolve(rel) ?: return null
            ScreenRender(ui).also { it.drawScript(f) }.canvas
        }.getOrNull()
        println("before…")
        val before = byList.mapValues { (_, l) -> l.map { thumb(draw(it)) } }
        println("applying ${Mockups.THEMES[styleIndex].name}…")
        ap.apply(Mockups.THEMES[styleIndex], "test").take(3).forEach { println("  $it") }
        println("after…")
        val report = StringBuilder()
        val used = Refs.scripts(ui0).map { it.canonicalPath.lowercase() }.toSet()
        for ((list, scripts) in byList) {
            val pairs = scripts.mapIndexed { i, rel -> Triple(rel, before.getValue(list)[i], thumb(draw(rel))) }
            val cols = 2; val rows = pairs.size
            val sheet = Pixels(cols * TW + 30, rows * (TH + 24) + 10).also { it.argb.fill(0xFF202428.toInt()) }
            pairs.forEachIndexed { i, (rel, a, b) ->
                val y = 10 + i * (TH + 24)
                a?.let { blit(sheet, it, 10, y + 18) }; b?.let { blit(sheet, it, 20 + TW, y + 18) }
                label(sheet, rel, 10, y)
                val changed = a != null && b != null && !a.argb.contentEquals(b.argb)
                val inLists = ui0.resolve(rel)?.canonicalPath?.lowercase() in used
                report.appendLine("${if (a == null) "NOT DRAWN" else if (changed) "changed  " else "SAME     "} ${if (inLists) "" else "(not restyled: list not used) "}$list  $rel")
            }
            sheet.png(File(out, "$list.png"))
        }
        File(out, "allscreens.txt").writeText(report.toString())
        ap.restore().take(1).forEach { println("  $it") }
        println(report.lines().count { it.startsWith("SAME") }.toString() + " unchanged of " + report.lines().count { it.isNotBlank() } + " -> $out")
        return 0
    }

    private fun thumb(p: Pixels?): Pixels? {
        p ?: return null
        val t = Pixels(TW, TH)
        val kx = p.width / TW; val ky = p.height / TH
        for (y in 0 until TH) for (x in 0 until TW) {
            var r = 0; var g = 0; var b = 0
            for (yy in 0 until ky) for (xx in 0 until kx) { val v = p.argb[(y * ky + yy) * p.width + x * kx + xx]; r += v shr 16 and 255; g += v shr 8 and 255; b += v and 255 }
            val n = kx * ky
            t.argb[y * TW + x] = (0xFF shl 24) or ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
        }
        return t
    }

    private fun blit(dst: Pixels, src: Pixels, x0: Int, y0: Int) {
        for (y in 0 until src.height) for (x in 0 until src.width) {
            val dy = y0 + y; val dx = x0 + x
            if (dy in 0 until dst.height && dx in 0 until dst.width) dst.argb[dy * dst.width + dx] = src.argb[y * src.width + x]
        }
    }

    private fun label(dst: Pixels, s: String, x: Int, y: Int) {
        val img = java.awt.image.BufferedImage(dst.width, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB)
        img.createGraphics().apply { color = java.awt.Color(220, 224, 228); font = java.awt.Font("Tahoma", java.awt.Font.PLAIN, 12); drawString(s, x, 12); dispose() }
        for (yy in 0 until 16) for (xx in 0 until dst.width) { val v = img.getRGB(xx, yy); if (v ushr 24 > 100 && y + yy < dst.height) dst.argb[(y + yy) * dst.width + xx] = v }
    }
}
