package com.bmscompanion.bms2d

import com.bmscompanion.bms2d.art.Bundle
import com.bmscompanion.bms2d.art.Pixels
import com.bmscompanion.bms2d.art.UiData
import com.bmscompanion.bms2d.engine.Install
import com.bmscompanion.bms2d.engine.MapGen
import com.bmscompanion.bms2d.engine.MapPart
import java.io.File
import java.io.RandomAccessFile

/**
 * `bms2d mapkinds bms <out.png> [x0 y0]`: one 1200 × 700 piece of the base theater's 2D map in BMS's own picture and
 * in every kind [MapGen] can draw for it, as they would be written (lines and names kept), with the time a tile takes.
 * Read only.
 */
object MapKinds {
    fun run(bms: File, out: File, x0In: Int?, y0In: Int?) {
        val inst = Install(bms)
        val ui = UiData(bms)
        val idx = ui.bundleOf(MapPart.MAP)!!
        val rsc = idx.parentFile.listFiles()!!.first { it.name.equals(idx.nameWithoutExtension + ".rsc", true) }
        val e = Bundle.read(idx, rsc)!!.images.first { it.name.equals(MapPart.MAP, true) }
        val raw = ByteArray(e.paletteSize * 2); RandomAccessFile(rsc, "r").use { it.seek(8 + e.paletteOffset); it.readFully(raw) }
        val pal = IntArray(e.paletteSize) { (raw[it * 2].toInt() and 0xFF) or ((raw[it * 2 + 1].toInt() and 0xFF) shl 8) }
        val w = 1200; val h = 700
        val x0 = x0In ?: (e.width / 2 - w / 2); val y0 = y0In ?: (e.height / 2 - h / 2)
        val kinds = MapGen.available(inst, null)
        println("terrain ${MapGen.terrainOf(inst, null)}, kinds: ${kinds.joinToString()}")
        val pieces = ArrayList<Pair<String, Pixels>>()
        // BMS's own
        val own = Pixels(w, h)
        RandomAccessFile(rsc, "r").use { f -> val row = ByteArray(w); for (y in 0 until h) { f.seek(8 + e.offset + (y0 + y).toLong() * e.width + x0); f.readFully(row)
            for (x in 0 until w) own.argb[y * w + x] = com.bmscompanion.bms2d.art.argbOf555(pal[row[x].toInt() and 0xFF]) } }
        pieces += "BMS's own" to own
        for (k in kinds) {
            val t0 = System.currentTimeMillis()
            val p = MapGen.prepare(inst, MapGen.terrainOf(inst, null)!!, k, e.width, e.paletteSize)
            val t1 = System.currentTimeMillis()
            val tile0 = System.currentTimeMillis(); p.tile(e.height / 2 / 512, e.width / 2 / 512); val tileMs = System.currentTimeMillis() - tile0
            val px = MapGen.preview(p, x0, y0, w, h)
            val tiles = (e.width / 512) * (e.height / 512)
            println("${MapGen.KINDS[k]!!.first}: palette ${t1 - t0} ms, a tile $tileMs ms -> a whole map about ${tileMs * tiles / 1000 / 5} s on 5 threads")
            pieces += MapGen.KINDS[k]!!.first to px
        }
        val sheet = Pixels(w, pieces.size * (h + 30)).also { it.argb.fill(0xFF202428.toInt()) }
        pieces.forEachIndexed { i, (name, p) ->
            for (y in 0 until h) System.arraycopy(p.argb, y * w, sheet.argb, (i * (h + 30) + 30 + y) * w, w)
            val img = java.awt.image.BufferedImage(w, 30, java.awt.image.BufferedImage.TYPE_INT_ARGB)
            img.createGraphics().apply { color = java.awt.Color.WHITE; font = java.awt.Font("Tahoma", java.awt.Font.BOLD, 16); drawString(name, 8, 21); dispose() }
            for (yy in 0 until 30) for (xx in 0 until w) { val v = img.getRGB(xx, yy); if (v ushr 24 > 0) sheet.argb[(i * (h + 30) + yy) * w + xx] = v }
        }
        sheet.png(out); println("map kinds -> $out")
    }
}
