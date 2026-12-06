package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.Mockups.Theme
import com.bmscompanion.bms2d.art.Bundle
import com.bmscompanion.bms2d.art.Pixels
import com.bmscompanion.bms2d.art.ScreenRender
import com.bmscompanion.bms2d.art.UiData
import com.bmscompanion.bms2d.art.argbOf555
import java.io.File
import java.io.RandomAccessFile

/**
 * The program's preview: one interface folder made with the pilot's choices **without writing the install** — the
 * plan is made in memory, its scripts and fonts go into a temporary folder laid over the install, its pictures are
 * handed to the renderer straight from memory ([UiData.patch]) — and BMS's screens drawn from it as BMS would lay them
 * out. Made from BMS's originals even while a style is applied. The 2D map: a piece of it in the chosen map.
 */
class Preview(private val install: Install, private val root: File?, private val theme: Theme, private val opt: Applier.Options) {
    private val applier = Applier(install)
    private val key = install.keyOf(root)
    private lateinit var plan: Plan
    private val overlay: File = File(System.getProperty("java.io.tmpdir"), "BMS 2D Modernization Mod preview").also { it.deleteRecursively(); it.mkdirs() }

    /** Makes the plan (the slow part: every screen's pictures); [log] reports progress. */
    fun build(log: (String) -> Unit) {
        com.bmscompanion.bms2d.art.Spill.reset()
        plan = Plan(install, theme, applier::original, applier::originalBytes, opt.copy(roots = setOf(key, ""), maps = emptyMap()), log).also { it.previewOnly = true }.make()
        for ((f, bytes) in plan.files) File(overlay, install.rel(f)).apply { parentFile.mkdirs(); writeBytes(bytes) }
    }

    private fun ui(): UiData = UiData(install.root, overlay = overlay, theaterRoot = root, original = applier::original).also { ui ->
        ui.patch = { idx, region, name ->
            when {
                idx != null -> plan.bundles[idx.canonicalFile]?.let { e -> e.replace[name] ?: e.add[name]?.pixels }
                region != null -> plan.tgas[region.at.canonicalFile]?.regions?.get("${region.x},${region.y},${region.w},${region.h}")?.second
                else -> plan.bundles.values.firstNotNullOfOrNull { it.add[name]?.pixels }
            }
        }
    }

    /** One screen ([SCREENS]) as the style draws it, 1920 × 1080; [original] draws BMS's own instead. */
    fun screen(name: String, original: Boolean = false): Pixels {
        val scripts = SCREENS.firstOrNull { it.first == name }?.second ?: error("no screen $name")
        val ui = if (original) UiData(install.root, theaterRoot = root, original = applier::original) else ui()
        val r = ScreenRender(ui)
        for (s in scripts) ui.resolve(s)?.let { r.drawScript(it) } ?: run { lastLog += "missing $s\n" }
        lastLog += r.log.toString()
        return r.canvas
    }

    fun probe(name: String): String {
        val u = ui(); val plain = UiData(install.root, theaterRoot = root, original = applier::original)
        val idx = u.bundleOf(name)
        return "bundleOf=$idx inPlan=${idx?.let { plan.bundles.containsKey(it.canonicalFile) }} replace=${idx?.let { plan.bundles[it.canonicalFile]?.replace?.containsKey(name) }} " +
            "patched=${u.image(name) != null} plainBundle=${plain.bundleOf(name)} plainImage=${plain.image(name) != null} planKeys=${plan.bundles.keys.take(3)}"
    }

    /** What the renderer could not draw, for a check. */
    var lastLog = ""

    /** Cleans the temporary folder. */
    fun close() { overlay.deleteRecursively(); com.bmscompanion.bms2d.art.Spill.release() }

    companion object {
        /** The screens shown, each the scripts that lay it out (the main window and its toolbar, no pop-ups). */
        val SCREENS: List<Pair<String, List<String>>> = listOf(
            "Main menu" to listOf(MAIN),
            "Instant Action" to listOf(MAIN, "art\\_fhd\\instant\\ia_hdr.scf", "art\\_fhd\\instant\\ia_set.scf", "art\\_fhd\\instant\\ia_map.scf", "art\\_fhd\\instant\\ia_sh.scf", "art\\_fhd\\instant\\ia_sua.scf", "art\\_fhd\\instant\\ia_tool.scf"),
            "Dogfight select" to listOf(MAIN, "art\\_fhd\\dgft\\load\\df_head.scf", "art\\_fhd\\dgft\\load\\df_load.scf", "art\\_fhd\\dgft\\load\\df_sua.scf", "art\\_fhd\\dgft\\load\\df_tool.scf"),
            "TE select" to listOf(MAIN, "art\\_fhd\\taceng\\tac_load\\tac_head.scf", "art\\_fhd\\taceng\\tac_load\\tac_load.scf", "art\\_fhd\\taceng\\tac_load\\tac_sua.scf", "art\\_fhd\\taceng\\tac_load\\tac_pua.scf", "art\\_fhd\\taceng\\tac_load\\tac_ltul.scf"),
            "Campaign select" to listOf(MAIN, "art\\_fhd\\campaign\\select\\cs_head.scf", "art\\_fhd\\campaign\\select\\cs_load.scf", "art\\_fhd\\campaign\\select\\cs_pua.scf", "art\\_fhd\\campaign\\select\\cs_map.scf", "art\\_fhd\\campaign\\select\\cssuawin.scf", "art\\_fhd\\campaign\\select\\cs_tool.scf"),
            "Campaign" to listOf("art\\_fhd\\campaign\\cp_main.scf", "art\\_fhd\\campaign\\cp_mspua.scf", "art\\_fhd\\campaign\\cp_sua.scf", "art\\_fhd\\campaign\\mission\\cp_miss.scf", "art\\_fhd\\campaign\\cp_tool.scf"),
            "Campaign intel" to listOf("art\\_fhd\\campaign\\cp_main.scf", "art\\_fhd\\campaign\\cp_mspua.scf", "art\\_fhd\\campaign\\cp_sua.scf", "art\\_fhd\\campaign\\intel\\int_win.scf", "art\\_fhd\\campaign\\intel\\int_rvnts.scf", "art\\_fhd\\campaign\\cp_tool.scf"),
            "TE play" to listOf("art\\_fhd\\taceng\\tac_play\\tacpmain.scf", "art\\_fhd\\taceng\\tac_schd\\tac_smap.scf", "art\\_fhd\\taceng\\tac_schd\\tac_air.scf", "art\\_fhd\\taceng\\tac_play\\tacptool.scf"),
            "Dogfight" to listOf("art\\_fhd\\dgft\\play\\dgftmain.scf", "art\\_fhd\\dgft\\play\\df_phead.scf", "art\\_fhd\\dgft\\play\\df_set.scf", "art\\_fhd\\dgft\\play\\df_teams.scf", "art\\_fhd\\dgft\\play\\df_map.scf", "art\\_fhd\\dgft\\play\\df_psua.scf", "art\\_fhd\\dgft\\play\\dfm_tool.scf"),
            "Tactical Engagement" to listOf("art\\_fhd\\taceng\\tac_edit\\tacemain.scf", "art\\_fhd\\taceng\\tac_edit\\tacetool.scf"),
            "Setup" to listOf("art\\_fhd\\setup\\setup.scf"),
            "Tactical Reference" to listOf("art\\_fhd\\tacref\\tacref.scf"),
            "Logbook" to listOf("art\\logbook\\logbook.scf"),
            "Start campaign" to listOf("art\\_fhd\\campaign\\startcamp.scf"),
            "Data cartridge" to listOf("art\\_fhd\\planner\\dtcdialog.scf"),
            "Briefing" to listOf("art\\_fhd\\planner\\briefing.scf"),
        )
        private const val MAIN = "art\\_fhd\\main\\main_win.scf"

        /**
         * A [w] × [h] piece from the middle of a folder's 2D map in map [kind] (BMS's own, a recolouring or a drawn
         * map), as the files would hold it. Reads the map's original bytes only.
         */
        fun map(install: Install, root: File?, kind: String, inks: Boolean, w: Int = 1200, h: Int = 700): Pixels? {
            val applier = Applier(install)
            val ui = UiData(install.root, theaterRoot = root, original = applier::original)
            val idx = ui.bundleOf(MapPart.MAP) ?: return null
            val rsc = idx.parentFile.listFiles()!!.first { it.name.equals(idx.nameWithoutExtension + ".rsc", true) }
            val e = Bundle.read(applier.original(idx), rsc)?.images?.firstOrNull { it.name.equals(MapPart.MAP, true) } ?: return null
            if (!e.paletted) return null
            val raw = ByteArray(e.paletteSize * 2); RandomAccessFile(rsc, "r").use { it.seek(8 + e.paletteOffset); it.readFully(raw) }
            val pal = IntArray(e.paletteSize) { (raw[it * 2].toInt() and 0xFF) or ((raw[it * 2 + 1].toInt() and 0xFF) shl 8) }
            val at = System.getenv("BMS2D_AT")?.split(",")?.mapNotNull { it.trim().toIntOrNull() }
            val x0 = at?.getOrNull(0) ?: (e.width / 2 - w / 2); val y0 = at?.getOrNull(1) ?: (e.height / 2 - h / 2)
            if (kind.startsWith("gen-")) {
                val id = MapGen.terrainOf(install, root) ?: return null
                return MapGen.preview(MapGen.prepare(install, id, kind, e.width, e.paletteSize), x0, y0, w, h)
            }
            val p = if (kind == "original") pal else MapPart.palette(pal, kind)
            val out = Pixels(w, h)
            RandomAccessFile(rsc, "r").use { f -> val row = ByteArray(w)
                for (y in 0 until h) { f.seek(8L + e.offset + (y0 + y).toLong() * e.width + x0); f.readFully(row)
                    for (x in 0 until w) out.argb[y * w + x] = argbOf555(p[row[x].toInt() and 0xFF]) } }
            return out
        }
    }
}
