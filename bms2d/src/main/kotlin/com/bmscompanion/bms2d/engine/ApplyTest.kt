package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.Mockups
import com.bmscompanion.bms2d.art.ScreenRender
import com.bmscompanion.bms2d.art.UiData
import com.bmscompanion.bms2d.png
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Developer check on a **copy** of a Falcon BMS folder (refused on a real install): apply one style to every
 * interface folder, check every written file and its (small) backup, draw each main menu; switch style with only some
 * theaters and a picture of the pilot's; restore and check every file is BMS's original byte for byte and the
 * program's folder is gone. Writes a report and pictures into [out].
 */
object ApplyTest {
    fun run(copy: File, real: File, out: File): Int {
        out.mkdirs()
        val r = StringBuilder(); var bad = 0
        fun check(name: String, ok: Boolean, detail: String = "") { r.appendLine("${if (ok) "PASS" else "FAIL"} $name${if (detail.isNotEmpty()) ": $detail" else ""}"); if (!ok) bad++ }
        val inst = Install(copy)
        val exe = inst.exe()
        if (exe == null || exe.length() > 1_000_000 || Install.detect()?.canonicalPath.equals(copy.canonicalPath, true)) {
            println("refused: ${copy.path} looks like a real Falcon BMS install (use a copy with a stand-in exe)"); return 2
        }
        r.appendLine("copy: ${copy.path}"); r.appendLine("interface folders: " + inst.uiRoots.joinToString { inst.keyOf(it).ifEmpty { "(base)" } })
        val ap = Applier(inst) { println("  $it") }
        // BMS's own bytes of a file of the real install (read through its backup when the mod is applied there too)
        val realAp = Applier(Install(real))
        fun realBytes(rel: String): ByteArray = realAp.originalBytes(File(real, rel))
        check("the program's folder is under Tools", ap.home.parentFile.name.equals("Tools", true))
        // 1. apply Carbon everywhere
        val m1 = ap.apply(Mockups.THEMES[0], "test", Applier.Options(maps = inst.uiRoots.associate { inst.keyOf(it) to "dark" })); r.appendLine("apply Carbon, map Dark (a 0.6 palette style, no longer offered):"); m1.forEach { r.appendLine("  $it") }
        check("a map style no longer offered leaves BMS's own map", ap.state().written.keys.none { it.contains("campmap", true) })
        val st = ap.state()
        check("state names the style", st.style == "Carbon", st.style ?: "none")
        var backed = 0; var differ = 0; val sameAs = ArrayList<String>()
        for (rel in st.written.keys) {
            val f = File(copy, rel); val orig = realBytes(rel)
            val ok = if (rel.endsWith(".rsc", true)) ap.originalBytes(f).contentEquals(orig)
                else File(ap.home, "Backup/$rel").let { it.isFile && it.readBytes().contentEquals(orig) }
            if (ok) backed++
            if (!f.readBytes().contentEquals(orig)) differ++ else sameAs += rel
        }
        check("every written file's original is kept (a .rsc rebuilt from its record)", backed == st.written.size, "$backed of ${st.written.size}")
        check("every written file differs from the original", differ == st.written.size, "$differ of ${st.written.size} ${sameAs.take(3)}")
        val backupBytes = File(ap.home, "Backup").walkTopDown().filter { it.isFile }.sumOf { it.length() }
        check("the backup is small", backupBytes < 20_000_000, "${backupBytes / 1024} KB")
        check("a Balkans file was written", st.written.keys.any { it.contains("Balkans", true) })
        missing(copy, inst, st.written.keys).let { check("every hover/pressed picture a script names exists for every folder that loads it", it.isEmpty(), it.take(5).joinToString()) }
        for (root in inst.uiRoots) draw(copy, root, File(out, "main-${root?.name ?: "base"}.png"))
        for ((name, list) in SCREENS) { screens(real, list, File(out, "screen-$name-0-original.png")); screens(copy, list, File(out, "screen-$name-1-carbon.png")) }
        // 2. Overcast on the base and Balkans only, with a picture of the pilot's for Balkans
        val pic = File(out, "pilot-picture.png").also { f ->
            val img = BufferedImage(1200, 800, BufferedImage.TYPE_INT_RGB)
            img.createGraphics().apply { paint = java.awt.GradientPaint(0f, 0f, Color(40, 80, 140), 1200f, 800f, Color(200, 120, 60)); fillRect(0, 0, 1200, 800)
                color = Color.WHITE; font = font.deriveFont(90f); drawString("PILOT'S OWN PICTURE", 120, 430); dispose() }
            ImageIO.write(img, "png", f)
        }
        val opt = Applier.Options(roots = setOf("", "Add-On Balkans"), pictures = mapOf("Add-On Balkans" to pic.path), styles = mapOf("Add-On Balkans" to "3-slate"))
        val m2 = ap.apply(Mockups.THEMES[3], "test", opt); r.appendLine("apply Overcast, base + Balkans:"); m2.forEach { r.appendLine("  $it") }
        val st2 = ap.state()
        check("Hellas left out now", st2.written.keys.none { it.contains("Hellas", true) })
        val hellas = st.written.keys.filter { it.contains("Hellas", true) }
        check("Hellas's files are BMS's again", hellas.all { File(copy, it).readBytes().contentEquals(realBytes(it)) }, "${hellas.size} files")
        check("Hellas's backups deleted", hellas.none { File(ap.home, "Backup/$it").exists() || File(ap.home, "Backup/$it.original").exists() })
        draw(copy, inst.uiRoots.firstOrNull { it?.name == "Add-On Balkans" }, File(out, "main-Balkans-own-picture.png"))
        check("the state names the Balkans style", st2.style?.contains("Slate") == true, st2.style ?: "none")
        fun header(rel: String) = File(copy, rel).readLines(Charsets.ISO_8859_1).firstOrNull().orEmpty()
        val balkScf = st2.written.keys.firstOrNull { it.contains("Balkans", true) && it.endsWith(".scf", true) && !it.contains("main_win", true) }
        val baseScf = st2.written.keys.firstOrNull { !it.contains("Add-On", true) && it.endsWith(".scf", true) && !it.contains("main_win", true) }
        check("a Balkans script is in Slate", balkScf != null && header(balkScf).contains("(Slate)"), balkScf?.let { header(it) } ?: "none")
        check("a base script is in Overcast", baseScf != null && header(baseScf).contains("(Overcast)"), baseScf?.let { header(it) } ?: "none")
        missing(copy, inst, st2.written.keys).let { check("hover/pressed pictures all exist (two styles)", it.isEmpty(), it.take(5).joinToString()) }
        // 2b. only Balkans ticked: nothing outside its folder is written but the fonts (one set for every theater)
        val m2b = ap.apply(Mockups.THEMES[1], "test", Applier.Options(roots = setOf("Add-On Balkans"))); r.appendLine("apply Gunmetal, Balkans only:"); m2b.take(3).forEach { r.appendLine("  $it") }
        val st2b = ap.state()
        val outside = st2b.written.keys.filter { !it.contains("Add-On Balkans", true) && !it.contains("""\Fonts\""", true) }
        check("only Balkans' files (and the fonts) are written", outside.isEmpty() && st2b.written.isNotEmpty(), "${outside.size} outside: ${outside.take(3)}")
        missing(copy, inst, st2b.written.keys).let { check("hover/pressed pictures all exist (Balkans only)", it.isEmpty(), it.take(5).joinToString()) }
        // 2c. the base's 2D map drawn anew (Relief) when the terrain can be read (BMS2D_TERRAIN_ROOT on a copy without it)
        if ("gen-relief" in MapGen.available(inst, null)) {
            val t0 = System.currentTimeMillis()
            val m2c = ap.apply(Mockups.THEMES[0], "test", Applier.Options(roots = setOf(""), maps = mapOf("" to "gen-relief")))
            r.appendLine("apply Carbon, base, map Relief (${(System.currentTimeMillis() - t0) / 1000} s):"); m2c.take(3).forEach { r.appendLine("  $it") }
            val idxRel = ap.state().written.keys.firstOrNull { it.endsWith("CampMap.idx", true) }
            check("the drawn map's bundle was written", idxRel != null)
            if (idxRel != null) {
                val idxNow = File(copy, idxRel); val rscNow = File(copy, idxRel.dropLast(4) + ".rsc")
                val rscOrig = File(real, idxRel.dropLast(4) + ".rsc")
                val now = com.bmscompanion.bms2d.art.Bundle.read(idxNow, rscNow)!!.images.first { it.name.equals(MapPart.MAP, true) }
                val was = com.bmscompanion.bms2d.art.Bundle.read(realAp.original(File(real, idxRel)), rscOrig)!!.images.first { it.name.equals(MapPart.MAP, true) }
                check("the map keeps its size and format", now.width == was.width && now.height == was.height && now.paletted, "${now.width} x ${now.height}")
                check("the bundle grew by the new map (no copy of the original)", rscNow.length() - realAp.originalLength(rscOrig) in was.width.toLong() * was.height .. was.width.toLong() * was.height + 4096,
                    "${(rscNow.length() - realAp.originalLength(rscOrig)) / 1048576} MB")
                // nothing of BMS's chart is kept: sampled pixels rarely keep their old colour, and the palette is full
                fun pal(rsc: File, e: com.bmscompanion.bms2d.art.Bundle.Entry): IntArray { val b = ByteArray(e.paletteSize * 2); java.io.RandomAccessFile(rsc, "r").use { it.seek(8L + e.paletteOffset); it.readFully(b) }
                    return IntArray(e.paletteSize) { (b[it * 2].toInt() and 0xFF) or ((b[it * 2 + 1].toInt() and 0xFF) shl 8) } }
                val pw = pal(rscOrig, was); val pn = pal(rscNow, now)
                var same = 0; var x = 12345L
                java.io.RandomAccessFile(rscOrig, "r").use { fo -> java.io.RandomAccessFile(rscNow, "r").use { fn ->
                    repeat(20000) {
                        x = (x * 6364136223846793005L + 1442695040888963407L); val p = ((x ushr 17) % (was.width.toLong() * was.height))
                        fo.seek(8L + was.offset + p); val o = fo.read(); fn.seek(8L + now.offset + p); val n = fn.read()
                        if (pw[o] == pn[n]) same++
                    }
                } }
                check("BMS's chart is not kept (the map drawn anew)", same < 2000, "$same of 20000 sampled pixels keep their colour")
                check("the new palette is full", pn.toSet().size >= 150, "${pn.toSet().size} colours")
                // 2c2. each part on its own: the 2D map applied, the interface style applied, the map restored; the other
                // part's files and record stay exactly as they were each time
                fun sums(part: Part) = ap.state().of(part).keys.associateWith { Applier.sha(File(copy, it)) }
                val face0 = sums(Part.INTERFACE); val st0 = ap.state()
                val mm = ap.apply(Mockups.THEMES[0], "test", Applier.Options(maps = mapOf("" to "gen-topo")), setOf(Part.MAP))
                r.appendLine("apply the 2D map only (Topographic):"); mm.take(2).forEach { r.appendLine("  $it") }
                check("a map-only apply leaves every interface file and its record as they were",
                    face0.isNotEmpty() && sums(Part.INTERFACE) == face0 && ap.state().style == st0.style && ap.state().settings == st0.settings)
                check("a map-only apply writes the map and records it", ap.state().of(Part.MAP).isNotEmpty() && ap.state().mapSettings == ":gen-topo", ap.state().mapSettings ?: "-")
                val map0 = sums(Part.MAP); val stm = ap.state()
                val ms = ap.apply(Mockups.THEMES[1], "test", Applier.Options(roots = setOf("")), setOf(Part.INTERFACE))
                r.appendLine("apply the interface style only (Gunmetal):"); ms.take(2).forEach { r.appendLine("  $it") }
                check("a style-only apply leaves the map and its record as they were", sums(Part.MAP) == map0 && ap.state().mapSettings == stm.mapSettings && ap.state().map == stm.map)
                check("a style-only apply records the new style", ap.state().style == "Gunmetal" && ap.state().of(Part.INTERFACE).isNotEmpty(), ap.state().style ?: "-")
                val face1 = sums(Part.INTERFACE)
                val mr = ap.restore(setOf(Part.MAP)); r.appendLine("restore the 2D map only:"); mr.forEach { r.appendLine("  $it") }
                check("restoring the map puts BMS's own map back", map0.keys.all { File(copy, it).readBytes().contentEquals(realBytes(it)) } && ap.state().of(Part.MAP).isEmpty() && ap.state().mapSettings == null)
                check("restoring the map leaves the interface style applied", sums(Part.INTERFACE) == face1 && ap.state().style == "Gunmetal" && ap.state().settings != null)
            }
        } else r.appendLine("(no terrain to draw a map from: set BMS2D_TERRAIN_ROOT to the real install to check a drawn map)")
        // 2d. a custom layout (Command): the toolbar moved and resized, the map larger; restore below puts it all back
        // only the base ticked: Hellas loads the base's campaign toolbar with bundles of its own, so the layout is left out
        // (BMS's layout in the style's colours), and nothing outside the base is written
        val m2e = ap.apply(Mockups.CUSTOM[0], "test", Applier.Options(roots = setOf("")))
        check("a custom layout is left out while a theater sharing its screens is not ticked", m2e.any { it.startsWith("Custom layout left out") } &&
            !File(copy, "Data/Art/_FHD/Campaign/Cp_Tool.scf").readText(Charsets.ISO_8859_1).contains("TOOL_TAC_FLY_SL"), m2e.firstOrNull { it.startsWith("Custom layout") } ?: m2e.take(3).joinToString())
        val outside2e = ap.state().written.keys.filter { it.contains("Add-On", true) }
        check("nothing of an unticked theater is written", outside2e.isEmpty(), outside2e.take(3).joinToString())
        check("the main menu keeps BMS's places when the layout is left out", File(copy, "Data/Art/_FHD/Main/Main_Win.scf").readText(Charsets.ISO_8859_1).contains("IA_MAIN_CTRL C_TYPE_RADIO 46 30"))
        val m2d = ap.apply(Mockups.CUSTOM[0], "test", Applier.Options())
        r.appendLine("apply ${Mockups.CUSTOM[0].name} (custom layout), every theater:"); m2d.take(2).forEach { r.appendLine("  $it") }
        val tool = File(copy, "Data/Art/_FHD/Campaign/Cp_Tool.scf").readText(Charsets.ISO_8859_1)
        check("the custom layout moved the toolbar", tool.contains("CP_TOOLBAR C_TYPE_NORMAL 1512 48") && tool.contains("TOOL_TAC_FLY_SL"), tool.lines().firstOrNull { it.contains("CP_TOOLBAR C_TYPE") } ?: "")
        val hdr = File(copy, "Data/Art/_FHD/Instant/Ia_Hdr.scf").readText(Charsets.ISO_8859_1)
        check("the custom layout laid out a mode screen", hdr.contains("IA_HEADER_WIN C_TYPE_NORMAL 1920 952") && hdr.contains("BG_INSTANT_ACTION_CM"), hdr.lines().firstOrNull { it.contains("IA_HEADER_WIN") } ?: "")
        val mainWin = File(copy, "Data/Art/_FHD/Main/Main_Win.scf").readText(Charsets.ISO_8859_1)
        check("the custom layout moved the main menu", mainWin.contains("IA_MAIN_CTRL C_TYPE_RADIO 28 12"), mainWin.lines().firstOrNull { it.contains("IA_MAIN_CTRL") } ?: "")
        missing(copy, inst, ap.state().written.keys).let { check("hover/pressed pictures all exist (custom layout)", it.isEmpty(), it.take(5).joinToString()) }
        // 3. restore
        val m3 = ap.restore(); r.appendLine("restore:"); m3.forEach { r.appendLine("  $it") }
        var same = 0
        for (rel in st.written.keys) if (File(copy, rel).readBytes().contentEquals(realBytes(rel))) same++
        check("every file is BMS's original again", same == st.written.size, "$same of ${st.written.size}")
        check("the program's folder is gone", !ap.home.exists())
        r.appendLine(if (bad == 0) "ALL PASS" else "$bad FAIL")
        File(out, "applytest.txt").writeText(r.toString())
        println(r)
        return if (bad == 0) 0 else 1
    }

    /**
     * Every `<name>_HV`/`_DN` picture a written script names that a folder loading the script cannot find (as BMS looks
     * pictures up: the folder's own bundles first, then the base ones).
     */
    private fun missing(copy: File, inst: Install, written: Collection<String>): List<String> {
        val out = ArrayList<String>()
        val uis = inst.uiRoots.map { it to UiData(copy, theaterRoot = it) }
        for (rel in written.filter { it.endsWith(".scf", true) }) {
            val f = File(copy, rel).canonicalFile
            val names = Regex("""\b(\w+_(?:HV|DN))\b""").findAll(f.readText(Charsets.ISO_8859_1)).map { it.groupValues[1] }.toSet()
            if (names.isEmpty()) continue
            val sub = rel.lowercase().let { r -> r.substring(r.indexOf("""\art\""") + 1) }
            for ((root, ui) in uis) {
                if (ui.locate(sub)?.canonicalFile != f) continue
                for (n in names) if (ui.image(n) == null) out += "${root?.name ?: "base"}: $rel names $n"
            }
        }
        return out
    }

    /** Screen groups drawn before and after: each list's scripts over one another (hidden windows left out). */
    private val SCREENS = listOf("campaign" to "Cp_Scf_fhd.lst", "setup" to "St_Scf_fhd.lst", "tacref" to "Ref_Scf_fhd.lst", "logbook" to "Lb_Scf.lst",
        "instant" to "Ia_Scf_fhd.lst", "dogfight" to "Df_Scf_fhd.lst", "te" to "Te_Scf_fhd.lst")

    private fun screens(root: File, list: String, png: File) {
        val ui = UiData(root)
        val sr = ScreenRender(ui, showClusters = setOf("6100"))
        val l = ui.resolve("art\\" + list) ?: return
        l.readLines(Charsets.ISO_8859_1).map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { s -> ui.resolve(s)?.let { sr.drawScript(it) } }
        sr.canvas.png(png)
    }

    private fun draw(copy: File, root: File?, png: File) {
        val ui = UiData(copy, theaterRoot = root)
        val sr = ScreenRender(ui)
        ui.resolve("art\\_fhd\\main\\main_win.scf")?.let { sr.drawScript(it) }
        sr.canvas.png(png)
    }
}
