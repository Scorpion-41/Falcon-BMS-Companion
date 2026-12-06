package com.bmscompanion.bms2d

import com.bmscompanion.bms2d.art.Pixels
import com.bmscompanion.bms2d.art.UiData
import com.bmscompanion.bms2d.art.argbOf555
import com.bmscompanion.bms2d.engine.MapPart
import java.io.File
import java.io.RandomAccessFile

/**
 * A 1600 × 900 piece of the base theater's 2D map in each map style, side by side in one picture (read only, rows read
 * straight from the bundle). `bms2d mapsample bms <out.png>`.
 */
object MapSample {
    fun run(bms: File, out: File) {
        val ui = UiData(bms)
        val idx = ui.bundleOf(MapPart.MAP) ?: return println("no 2D map")
        val rsc = idx.parentFile.listFiles()!!.first { it.name.equals(idx.nameWithoutExtension + ".rsc", true) }
        val e = com.bmscompanion.bms2d.art.Bundle.read(idx, rsc)!!.images.first { it.name.equals(MapPart.MAP, true) }
        val w = 1600; val h = 900; val x0 = e.width / 2 - w / 2; val y0 = e.height / 2 - h / 2
        val idxs = ByteArray(w * h)
        RandomAccessFile(rsc, "r").use { f -> for (y in 0 until h) { f.seek(8 + e.offset + (y0 + y).toLong() * e.width + x0); f.readFully(idxs, y * w, w) } }
        val raw = ByteArray(e.paletteSize * 2); RandomAccessFile(rsc, "r").use { it.seek(8 + e.paletteOffset); it.readFully(raw) }
        val pal = IntArray(e.paletteSize) { (raw[it * 2].toInt() and 0xFF) or ((raw[it * 2 + 1].toInt() and 0xFF) shl 8) }
        val styles = MapPart.STYLES
        val sheet = Pixels(w, h * styles.size)
        for ((k, s) in styles.withIndex()) {
            val p = if (s.first == "original") pal else MapPart.palette(pal, s.first)
            for (i in 0 until w * h) sheet.argb[k * w * h + i] = argbOf555(p[idxs[i].toInt() and 0xFF])
        }
        sheet.png(out); println("map styles -> $out (${e.width} x ${e.height}, ${styles.joinToString { it.second }} from the top)")
    }
}
