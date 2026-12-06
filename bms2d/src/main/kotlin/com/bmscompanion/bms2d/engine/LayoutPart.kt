package com.bmscompanion.bms2d.engine

import java.io.File

/**
 * A custom layout: BMS's screens with windows and controls moved, resized or hidden — BMS's behaviour untouched (every
 * control keeps its name, which is what the program wires to), only where and how big it is changes.
 *
 * An edit names a script (as the lists write it, `art\_fhd\campaign\cp_tool.scf`), a block in it (the window's or a
 * control's name: the first value of its `[SETUP]`), and what to set in that block:
 * - `size` the window's width and height (the last two numbers of its `[SETUP]`, and of its `[RANGES]`),
 * - `at` its place: a control's `[SETUP]` x y, or the `[XY]` line (window, text, bitmap), or the first two of `[XYWH]`,
 * - `wh` the last two numbers of `[XYWH]`,
 * - `client` a window's `[CLIENTAREA]` n: x y w h,
 * - `hide` the control drawn nowhere (`[FLAGBITON] C_BIT_INVISIBLE`, which BMS's own scripts use the same way),
 * - `lines` extra lines added to the block.
 * Applied to the script as this folder's restyle wrote it (or BMS's own), for every folder whose copy of the script it owns.
 */
class LayoutPart(private val p: Plan, private val root: File?, private val edits: List<Edit>) {
    class Edit(val script: String, val block: String, val at: Pair<Int, Int>? = null, val wh: Pair<Int, Int>? = null,
               val size: Pair<Int, Int>? = null, val client: Map<Int, IntArray> = emptyMap(), val hide: Boolean = false,
               val lines: List<String> = emptyList(), val occurrence: Int = 0,
               /** pictures the block names, renamed (with their `_HV`/`_DN` forms): the layout's own pictures */
               val rename: Map<String, String> = emptyMap(),
               /** instead of a block: move the script's controls past a line ([Shift]) */
               val shift: Shift? = null,
               /** instead of a block: the script's header window laid out anew ([Header]) */
               val header: Header? = null)

    fun addTo() {
        val ui = p.ui(root)
        // colours a layout's new lines name: the restyled toolbar's face, the style's hairline
        val rs = p.restylerFor(p.current)
        fun rgb(c: Int) = "${c shr 16 and 255} ${c shr 8 and 255} ${c and 255}"
        val bar = ui.image("TE_TOOL")?.first?.let { rs.color(it[it.width / 2, it.height / 2] or (0xFF shl 24)) } ?: p.theme.panel
        colours = mapOf("{bar}" to rgb(bar), "{line}" to rgb(p.theme.line))
        for ((script, list) in edits.groupBy { it.script.lowercase() }) {
            val at = ui.locate(script) ?: continue
            if (!p.owns(at)) continue
            runCatching {
                val src = p.files[at.canonicalFile]?.toString(Charsets.ISO_8859_1) ?: p.original(at).readText(Charsets.ISO_8859_1)
                val nl = if (src.contains("\r\n")) "\r\n" else "\n"
                var lines = src.split(nl).toMutableList()
                for (e in list) lines = apply(lines, e)
                p.putFile(at, lines.joinToString(nl).toByteArray(Charsets.ISO_8859_1))
            }.onFailure { p.notes += "layout of ${p.install.rel(at)} left as it is: ${it.message}" }
        }
    }

    private var colours: Map<String, String> = emptyMap()

    private val blockTokens = com.bmscompanion.bms2d.art.ScreenRender.CONTROLS + "[WINDOW]"

    private fun tok(line: String): String = line.trim().let { if (it.startsWith("[")) it.substringBefore(']') + "]" else "" }.uppercase()

    /** The block's line range: from its control token to the next one. */
    private fun find(lines: List<String>, name: String, occurrence: Int): IntRange? {
        var seen = 0
        var start = -1
        for ((i, l) in lines.withIndex()) {
            val t = tok(l)
            if (t in blockTokens) start = i
            if (t == "[SETUP]" && start >= 0) {
                val first = l.trim().removePrefix("[SETUP]").trim().split(Regex("[\\s,]+")).firstOrNull()
                if (first.equals(name, true)) {
                    if (seen++ == occurrence) {
                        var end = lines.size
                        for (j in i + 1 until lines.size) if (tok(lines[j]) in blockTokens) { end = j; break }
                        return start until end
                    }
                }
            }
        }
        return null
    }

    private fun nums(s: String) = Regex("-?\\d+").findAll(s).map { it.value }.toList()

    /** The line with its last [n] numbers replaced by [v]. */
    private fun replaceLast(line: String, v: List<Int>): String {
        val ms = Regex("-?\\d+").findAll(line).toList()
        if (ms.size < v.size) return line
        val sb = StringBuilder(line)
        val tail = ms.takeLast(v.size)
        for (k in tail.indices.reversed()) sb.replace(tail[k].range.first, tail[k].range.last + 1, v[k].toString())
        return sb.toString()
    }

    /** The line with its first [n] numbers (after the token) replaced by [v]. */
    private fun replaceFirst(line: String, v: List<Int>): String {
        val tokEnd = line.indexOf(']') + 1
        val ms = Regex("-?\\d+").findAll(line, tokEnd).toList()
        if (ms.size < v.size) return line
        val sb = StringBuilder(line)
        for (k in v.indices.reversed()) sb.replace(ms[k].range.first, ms[k].range.last + 1, v[k].toString())
        return sb.toString()
    }

    /**
     * Every control of the script at or right of [minX] moved [dx], at or below [minY] moved [dy] (the window blocks
     * themselves kept): a window narrowed or shortened takes the controls along its edge with it.
     */
    class Shift(val script: String, val minX: Int = Int.MAX_VALUE, val dx: Int = 0, val minY: Int = Int.MAX_VALUE, val dy: Int = 0)

    private fun shift(lines: MutableList<String>, s: Shift) {
        var inWindow = false; var placed = false
        for ((i, l) in lines.withIndex()) {
            val t = tok(l)
            if (t in blockTokens) { inWindow = t == "[WINDOW]"; placed = false; continue }
            if (inWindow) continue
            fun moved(x: Int, y: Int) = (if (x >= s.minX) x + s.dx else x) to (if (y >= s.minY) y + s.dy else y)
            when (t) {
                "[SETUP]" -> {
                    if (Regex("C_TYPE_\\w+[\\s,]+-?\\d+[\\s,]+-?\\d+\\s*$").containsMatchIn(l)) {
                        val n = nums(l.substringAfter(']')).takeLast(2).map { it.toInt() }
                        val (x, y) = moved(n[0], n[1]); lines[i] = replaceLast(l, listOf(x, y)); placed = true
                    }
                }
                "[XY]", "[XYWH]" -> if (!placed) {
                    val n = nums(l.substringAfter(']')).take(2).map { it.toInt() }
                    if (n.size == 2) { val (x, y) = moved(n[0], n[1]); lines[i] = replaceFirst(l, listOf(x, y)) }
                    placed = true
                }
            }
        }
    }

    /**
     * A mode screen's header window laid out anew: the window at ([x], [y]), [w] x [h]; its first tile shows the layout's
     * backdrop [backdrop] over the whole window; BMS's other decoration in it (fills, lines, bitmaps, boxes: cards and
     * rules placed for BMS's arrangement) hidden; the title centred; the close button [close] at the right end.
     */
    class Header(val x: Int, val y: Int, val w: Int, val h: Int, val backdrop: String, val close: String, val titleX: Int = w / 2)

    private fun header(lines: MutableList<String>, hd: Header): MutableList<String> {
        var block = ""; var name = ""; var tileSeen = false; var isTile = false
        val out = ArrayList<String>()
        for (l in lines) {
            val t = tok(l)
            if (t in blockTokens) { block = t; name = ""; isTile = false; out += l; continue }
            if (t == "[SETUP]") {
                name = l.trim().removePrefix("[SETUP]").trim().split(Regex("[\\s,]+")).firstOrNull().orEmpty()
                when {
                    block == "[WINDOW]" -> { out += replaceLast(l, listOf(hd.w, hd.h)); continue }
                    block == "[TILE]" && !tileSeen -> { tileSeen = true; isTile = true
                        out += l.trim().split(Regex("\\s+")).dropLast(1).joinToString(" ") + " " + hd.backdrop; continue }
                    block == "[BUTTON]" && name.equals(hd.close, true) -> { out += replaceLast(l, listOf(hd.w - 60, 2)); continue }
                    name.equals("NID", true) && block in DECOR -> { out += l; out += "[FLAGBITON] C_BIT_INVISIBLE"; continue }
                }
            }
            when {
                block == "[WINDOW]" && t == "[XY]" -> out += replaceFirst(l, listOf(hd.x, hd.y))
                block == "[WINDOW]" && t == "[RANGES]" -> out += "[RANGES] 0 0 ${hd.w} ${hd.h} ${hd.w} ${hd.h}"
                isTile && t == "[XYWH]" -> out += "[XYWH] 0 0 ${hd.w} ${hd.h}"
                name.equals("NID", true) && block in DECOR && (t == "[XYWH]") -> out += "[XYWH] 0 0 0 0"
                block == "[TEXT]" && name.equals("NID", true) && t == "[XY]" -> out += replaceFirst(l, listOf(hd.titleX, 24))
                else -> out += l
            }
        }
        return out
    }

    private val DECOR = setOf("[FILL]", "[LINE]", "[BITMAP]", "[BOX]", "[TILE]")

    private fun apply(lines: MutableList<String>, e: Edit): MutableList<String> {
        e.shift?.let { shift(lines, it); return lines }
        e.header?.let { return header(lines, it) }
        val r = find(lines, e.block, e.occurrence) ?: return lines
        val isWindow = tok(lines[r.first]) == "[WINDOW]"
        var placed = false
        for (i in r) {
            for ((from, to) in e.rename) lines[i] = lines[i].replace(Regex("(?i)\\b${Regex.escape(from)}(?=(_HV|_DN)?\\b)"), to)
            val l = lines[i]
            when (tok(l)) {
                "[SETUP]" -> {
                    if (isWindow && e.size != null) lines[i] = replaceLast(l, listOf(e.size.first, e.size.second))
                    // a control's [SETUP] name type x y
                    if (!isWindow && e.at != null && nums(l.substringAfter(']')).size >= 2 && Regex("C_TYPE_\\w+[\\s,]+-?\\d+[\\s,]+-?\\d+").containsMatchIn(l)) {
                        lines[i] = replaceLast(l, listOf(e.at.first, e.at.second)); placed = true
                    }
                }
                "[RANGES]" -> if (e.size != null) lines[i] = replaceLast(l, listOf(e.size.first, e.size.second))
                "[XY]" -> if (e.at != null && !placed) { lines[i] = replaceFirst(l, listOf(e.at.first, e.at.second)); placed = true }
                "[XYWH]" -> {
                    if (e.at != null && !placed) { lines[i] = replaceFirst(l, listOf(e.at.first, e.at.second)); placed = true }
                    if (e.wh != null) lines[i] = replaceLast(lines[i], listOf(e.wh.first, e.wh.second))
                }
                "[CLIENTAREA]" -> {
                    val n = nums(l.substringAfter(']'))
                    val idx = n.getOrNull(4)?.toIntOrNull() ?: 0
                    e.client[idx]?.let { v -> lines[i] = replaceFirst(l, v.toList()) }
                }
            }
        }
        val add = ArrayList<String>()
        if (e.hide) add += "[FLAGBITON] C_BIT_INVISIBLE"
        add += e.lines.map { l -> colours.entries.fold(l) { acc, (k, v) -> acc.replace(k, v) } }
        if (add.isNotEmpty()) {
            // after the block's last non-blank line
            var j = r.last
            while (j > r.first && lines[j].isBlank()) j--
            lines.addAll(j + 1, add)
        }
        return lines
    }
}
