package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.art.Bundle
import com.bmscompanion.bms2d.art.UiData
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.max
import kotlin.math.min

/**
 * The 2D campaign map's style, made from BMS's own map of each theater. The map is the bundle picture `BIG_MAP_ID`
 * (`art\resource\campmap`, the theater's own first; 16,384² or 4,096² pixels, 8-bit with a palette of RGB555), so a
 * style is a new palette: every pixel, road, coast and label stays as BMS drew it, only the colours change, and the
 * file grows by the palette alone (a few hundred bytes).
 * - **original**: BMS's own colours (nothing written).
 * - **dark**: every colour dimmed and quieted (saturation 55 %, brightness 12 % + 45 % of the original), so the
 *   bright unit and objective symbols stand out over it.
 * - **muted**: colours softened (saturation 45 %) at their own brightness.
 */
class MapPart(private val p: Plan, private val ui: UiData, private val root: java.io.File?, private val style: String) {
    fun addTo() {
        // this folder's own map only (a theater without one shows the base interface's, made by the base)
        val idx = ui.bundleOf(MAP)?.takeIf(p::owns) ?: return
        val rsc = idx.parentFile.listFiles()!!.first { it.name.equals(idx.nameWithoutExtension + ".rsc", true) }
        val e = Bundle.read(p.original(idx), rsc)?.images?.firstOrNull { it.name.equals(MAP, true) } ?: return
        if (!e.paletted || e.paletteSize <= 0) return
        // the original palette sits inside the original bytes, which are the .rsc's start
        val raw = ByteArray(e.paletteSize * 2)
        RandomAccessFile(rsc, "r").use { it.seek(8 + e.paletteOffset); it.readFully(raw) }
        val pal = IntArray(e.paletteSize) { ((raw[it * 2].toInt() and 0xFF) or ((raw[it * 2 + 1].toInt() and 0xFF) shl 8)) }
        if (style.startsWith("gen-")) {
            // drawn anew from the theater's terrain ([MapGen]), BMS's lines and names kept
            val id = MapGen.terrainOf(p.install, root) ?: error("its terrain is not one this program can draw")
            if (style !in MapGen.available(p.install, root)) error("${MapGen.KINDS[style]?.first ?: style} needs files this theater does not have")
            val made = MapGen.make(p.install, id, style, e.width, e.paletteSize, p.log)
            require(e.width == e.height) { "the map is not square" }
            p.bundle(idx).palettes[MAP] = made.palette
            p.bundle(idx).indexed[MAP] = com.bmscompanion.bms2d.art.BundleWriter.Indexed(made.bytes, made.write)
            return
        }
        // (the palette styles of 0.4-0.6, Dark and Muted, are no longer offered: a folder still set to one keeps BMS's own)
    }

    companion object {
        /** BMS palette (RGB555 values) restyled for [style]. */
        fun palette(pal: IntArray, style: String): IntArray = IntArray(pal.size) { to555(restyle(from555(pal[it]), style)) }

        fun restyle(c: Int, style: String): Int {
            val r = (c shr 16 and 255) / 255f; val g = (c shr 8 and 255) / 255f; val b = (c and 255) / 255f
            val l = 0.2126f * r + 0.7152f * g + 0.0722f * b
            // dark: the light ground goes dark and the dark inks (labels, lines, grid) go light, so they stay readable
            val (sat, to) = when (style) {
                "dark" -> {
                    val ground = 0.10f + 0.30f * ((l - 0.42f) / 0.58f).coerceIn(0f, 1f)
                    val ink = 0.62f + 0.30f * ((0.28f - l) / 0.28f).coerceIn(0f, 1f)
                    // between the two a blend, so a label's soft edge is a mid tone, not a fringe
                    val t = ((l - 0.28f) / 0.14f).coerceIn(0f, 1f)
                    0.6f to (ink + (ground - ink) * t)
                }
                // muted: the colour pulled toward its grey and the light ground lowered a quarter (the dark inks kept),
                // so BMS's symbols and labels stand out
                else -> 0.45f to (l - 0.4f * (l - 0.3f).coerceAtLeast(0f))
            }
            fun ch(v: Float) = ((to + (v - l) * sat).coerceIn(0f, 1f) * 255).toInt()
            return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
        }

        private fun from555(v: Int): Int { val r = v shr 10 and 31; val g = v shr 5 and 31; val b = v and 31
            return (0xFF shl 24) or (((r shl 3) or (r shr 2)) shl 16) or (((g shl 3) or (g shr 2)) shl 8) or ((b shl 3) or (b shr 2)) }
        private fun to555(c: Int): Int = ((c shr 19 and 31) shl 10) or ((c shr 11 and 31) shl 5) or (c shr 3 and 31)

        const val MAP = "BIG_MAP_ID"

        /**
         * Whether the interface folder [root] (null = the base) carries a 2D map of its own: a theater without one shows
         * the base's (or its main theater's) map, made with that folder.
         */
        fun ownsMap(install: Install, root: java.io.File?): Boolean = runCatching {
            val ap = Applier(install)
            val idx = com.bmscompanion.bms2d.art.UiData(install.root, theaterRoot = root, original = ap::original).bundleOf(MAP) ?: return false
            Plan(install, com.bmscompanion.bms2d.Mockups.THEMES[0], ap::original).ownerOf(idx) == install.keyOf(root)
        }.getOrDefault(false)
        /** The map styles offered, in order: id to name. */
        val STYLES = listOf("original" to "Original")
    }
}
