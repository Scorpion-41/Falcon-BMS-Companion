package com.bmscompanion.bms2d

import com.bmscompanion.bms2d.art.Bft
import com.bmscompanion.bms2d.art.Pixels
import java.io.File

/**
 * `bms2d fontlab bms <out.png>`: each of BMS's fonts beside the candidate faces made into the same `.bft` (same height,
 * same width on typical text), drawn as BMS draws them (one bit a pixel) and enlarged 2x. Read only.
 */
object FontLab {
    val FACES = listOf(
        "current" to null, "Tahoma" to "sys:tahoma.ttf", "Tahoma Bold" to "sys:tahomabd.ttf", "Segoe UI" to "sys:segoeui.ttf",
        "Segoe UI Semibold" to "sys:seguisb.ttf", "Verdana" to "sys:verdana.ttf", "Arial Narrow" to "sys:ARIALN.TTF",
        "Arial Narrow Bold" to "sys:ARIALNB.TTF", "Bahnschrift" to "sys:bahnschrift.ttf", "Calibri" to "sys:calibri.ttf",
    )

    fun run(bms: File, out: File, only: List<String>) {
        val fonts = File(bms, "Data/Art/Fonts").listFiles()!!.filter { it.extension.equals("bft", true) }
            .filter { only.isEmpty() || it.nameWithoutExtension.lowercase() in only }.sortedBy { it.name.lowercase() }
        val sample = "Mission Schedule  Package 2991 OCA Strike  06:42:15  F-16CM-52 x4  Briefing"
        val ui = com.bmscompanion.bms2d.art.UiData(bms)
        val rowH = 34
        val r = com.bmscompanion.bms2d.art.ScreenRender(ui, 860, fonts.size * (FACES.size + 1) * rowH + 20)
        r.canvas.argb.fill(0xFF1A1E22.toInt())
        var y = 8
        val tmp = File.createTempFile("bms2d", ".bft")
        for (f in fonts) {
            val a = Bft.read(f) ?: continue
            r.text(a, "${f.nameWithoutExtension} BMS", 6, y, 0xFF8A929B.toInt()); r.text(a, sample, 170, y, 0xFFFFFFFF.toInt()); y += rowH
            for ((name, face) in FACES) {
                val made = runCatching { tmp.writeBytes(FontGen.make(f, face).first) }.isSuccess
                val b = if (made) Bft.read(tmp) else null
                if (b == null) { r.text(a, "$name: failed", 6, y, 0xFFC05050.toInt()); y += rowH; continue }
                r.text(a, name, 6, y, 0xFF6F9FBA.toInt()); r.text(b, sample, 170, y, 0xFFE2E5E9.toInt()); y += rowH
            }
            y += 6
        }
        tmp.delete()
        // enlarged 2x, pixel for pixel
        val s = r.canvas; val big = Pixels(s.width * 2, s.height * 2)
        for (yy in 0 until big.height) for (xx in 0 until big.width) big.argb[yy * big.width + xx] = s.argb[(yy / 2) * s.width + xx / 2]
        big.png(out); println("fonts -> $out")
    }
}
