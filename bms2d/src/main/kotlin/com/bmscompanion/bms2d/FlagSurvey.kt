package com.bmscompanion.bms2d

import com.bmscompanion.bms2d.art.Bundle
import java.io.File
import java.io.RandomAccessFile

/** `bms2d flags bms <out.txt>`: every bundle picture's flags against whether it holds BMS's transparent magenta. Read only. */
object FlagSurvey {
    fun run(bms: File, out: File) {
        val stats = HashMap<String, IntArray>() // flags hex -> [with magenta, without]
        val examples = HashMap<String, MutableList<String>>()
        File(bms, "Data").walkTopDown().filter { it.extension.equals("idx", true) }.forEach { idx ->
            val rsc = idx.parentFile.listFiles()!!.firstOrNull { it.name.equals(idx.nameWithoutExtension + ".rsc", true) } ?: return@forEach
            val b = runCatching { Bundle.read(idx, rsc) }.getOrNull() ?: return@forEach
            RandomAccessFile(rsc, "r").use { f ->
                for (e in b.images) {
                    if (e.paletted || e.width * e.height > 4_000_000) continue
                    val buf = ByteArray(e.width * e.height * 2)
                    runCatching { f.seek(8 + e.offset); f.readFully(buf) }.getOrNull() ?: continue
                    var mag = false
                    var i = 0
                    while (i < buf.size) { val v = (buf[i].toInt() and 0xFF) or ((buf[i + 1].toInt() and 0xFF) shl 8); if (v and 0x7FFF == 0x7C1F) { mag = true; break }; i += 2 }
                    val k = Integer.toHexString(e.flags)
                    val s = stats.getOrPut(k) { IntArray(2) }; s[if (mag) 0 else 1]++
                    val ex = examples.getOrPut("$k/$mag") { ArrayList() }; if (ex.size < 4) ex += "${idx.name}:${e.name}"
                }
            }
        }
        out.printWriter().use { w -> for ((k, s) in stats) w.println("flags 0x$k: magenta ${s[0]}, none ${s[1]}  e.g. ${examples["$k/true"]} | ${examples["$k/false"]}") }
        println(out.readText())
    }
}
