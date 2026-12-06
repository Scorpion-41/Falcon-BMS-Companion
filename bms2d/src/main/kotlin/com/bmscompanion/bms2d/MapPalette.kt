package com.bmscompanion.bms2d

import com.bmscompanion.bms2d.art.Bundle
import com.bmscompanion.bms2d.art.UiData
import com.bmscompanion.bms2d.engine.MapPart
import java.io.File
import java.io.RandomAccessFile

/** `bms2d mappalette bms <out.txt>`: the 2D map's palette, each entry's colour and how many pixels use it (every 4th row). */
object MapPalette {
    fun run(bms: File, out: File) {
        val ui = UiData(bms)
        val idx = ui.bundleOf(MapPart.MAP)!!
        val rsc = idx.parentFile.listFiles()!!.first { it.name.equals(idx.nameWithoutExtension + ".rsc", true) }
        val e = Bundle.read(idx, rsc)!!.images.first { it.name.equals(MapPart.MAP, true) }
        val raw = ByteArray(e.paletteSize * 2); RandomAccessFile(rsc, "r").use { it.seek(8 + e.paletteOffset); it.readFully(raw) }
        val count = LongArray(256)
        val row = ByteArray(e.width)
        RandomAccessFile(rsc, "r").use { f -> var y = 0; while (y < e.height) { f.seek(8 + e.offset + y.toLong() * e.width); f.readFully(row); for (b in row) count[b.toInt() and 0xFF]++; y += 4 } }
        val total = count.sum().toDouble()
        out.printWriter().use { w ->
            for (i in 0 until e.paletteSize) {
                val v = (raw[i * 2].toInt() and 0xFF) or ((raw[i * 2 + 1].toInt() and 0xFF) shl 8)
                val r = (v shr 10 and 31) * 255 / 31; val g = (v shr 5 and 31) * 255 / 31; val b = (v and 31) * 255 / 31
                w.println("%3d  %3d %3d %3d  %9d  %.4f%%".format(i, r, g, b, count[i], 100 * count[i] / total))
            }
        }
        println("palette -> $out")
    }
}
