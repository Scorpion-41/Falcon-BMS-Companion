package com.bmscompanion.bms2d

import com.bmscompanion.bms2d.art.Script
import com.bmscompanion.bms2d.art.UiData
import java.io.File

/**
 * Every picture the full-HD interface's scripts name, by the token naming it and where it comes from (a bundle or a
 * TGA), with its size: the work list of the restyle. `bms2d refs bms <out.txt>`.
 */
object Refs {
    /** Tokens whose arguments name pictures, and which argument positions. */
    val PICTURE_ARGS: Map<String, (List<String>) -> List<String>> = mapOf(
        "[BUTTONIMAGE]" to { a -> a.drop(1).take(1) },
        "[IMAGES]" to { a -> a },
        "[BUTTONIMAGES]" to { a -> a },
        "[SLIDERIMAGE]" to { a -> a },
        "[DROPDOWN]" to { a -> a },
        "[BGIMAGE]" to { a -> a },
        "[PANIMAGE]" to { a -> a.drop(1) },
        "[HELPITEMIMAGE]" to { a -> a.drop(1) },
        "[ITEMIMAGE]" to { a -> a.drop(1) },
    )
    val SETUP_PICTURE = setOf("[BITMAP]", "[TILE]", "[IMAGE]")

    /** The scripts the full-HD interface loads: the `_fhd` lists, else the plain ones. */
    fun scripts(ui: UiData): List<File> {
        val lists = ui.art.listFiles()!!.filter { it.extension.equals("lst", true) && it.name.contains("_scf", true) }
        val chosen = lists.filter { it.name.contains("_fhd", true) } +
            lists.filter { !it.name.contains("_fhd", true) && lists.none { o -> o.name.equals(it.name.replace(Regex("(?i)_scf\\.lst$"), "_Scf_fhd.lst"), true) } }
        return chosen.flatMap { l -> (ui.resolve("art\\" + l.name) ?: l).readLines(Charsets.ISO_8859_1).map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") } }
            .distinct().mapNotNull { ui.resolve(it) }
    }

    /** Picture names a script uses. */
    fun pictures(f: File): List<String> {
        val lines = Script.read(f)
        val out = ArrayList<String>()
        var control = ""
        for (l in lines) {
            if (l.token in com.bmscompanion.bms2d.art.ScreenRender.CONTROLS) control = l.token
            PICTURE_ARGS[l.token]?.invoke(l.args)?.let { out += it }
            if (l.token == "[SETUP]" && control in SETUP_PICTURE) l.args.lastOrNull()?.let { out += it }
        }
        return out.map { it.uppercase() }.filter { it != "NULL" && it.isNotEmpty() && !it.all { c -> c.isDigit() } && it != "0" }
    }

    fun run(bms: File, out: File) {
        val ui = UiData(bms)
        val scripts = scripts(ui)
        val use = LinkedHashMap<String, MutableSet<String>>()
        for (s in scripts) for (p in pictures(s)) use.getOrPut(p) { linkedSetOf() } += s.name
        val sb = StringBuilder("${scripts.size} scripts, ${use.size} pictures named\n")
        var missing = 0; val bySource = sortedMapOf<String, Int>(); var px = 0L
        for ((name, by) in use.toSortedMap()) {
            val img = ui.image(name)
            val src = ui.bundleOf(name)?.let { it.parentFile.name + "\\" + it.name } ?: if (img != null) "tga" else { missing++; "MISSING" }
            bySource[src] = (bySource[src] ?: 0) + 1
            img?.first?.let { px += it.width.toLong() * it.height }
            sb.appendLine("$name\t${img?.first?.let { "${it.width}x${it.height}" } ?: "-"}\t$src\t${by.take(3).joinToString()}")
        }
        sb.appendLine("\nby source:"); bySource.forEach { (k, v) -> sb.appendLine("  $k $v") }
        sb.appendLine("missing $missing, ${px / 1_000_000} Mpx")
        out.writeText(sb.toString())
        println(sb.lines().first()); println("missing $missing, ${px / 1_000_000} Mpx"); bySource.forEach { (k, v) -> println("  $k $v") }
    }
}
