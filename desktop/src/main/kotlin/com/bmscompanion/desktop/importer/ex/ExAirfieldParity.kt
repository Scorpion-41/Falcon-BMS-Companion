package com.bmscompanion.desktop.importer.ex

import com.bmscompanion.desktop.importer.ImportLog
import java.io.File

/**
 * Developer check `--importparity-airfields <BMS folder, or - for BMSC_IMPORT_BMS> <outDir> [ids]`: the Kotlin port's
 * ground charts per theater ([ExAirfields], [ExAirfieldsStage.files]) written as the extractor's
 * `tools/extractor/src/paritydump-airfields.mjs` writes them, for `paritycompare-airfields.mjs` to compare:
 *
 *     BMS_ROOT="G:/Falcon BMS 4.38" node src/paritydump-airfields.mjs <jsDir>
 *     "BMS Companion.exe" --importparity-airfields - <ktDir>
 *     node src/paritycompare-airfields.mjs <jsDir> <ktDir>
 *
 * Theaters in theater.lst order with one set of model caches, as main.mjs runs them (pavement.mjs keys its cache by
 * graphics number alone, so a later theater may take an earlier one's model). Read only: everything goes under [outDir].
 */
object ExAirfieldParity {
    fun run(bmsArg: String?, outDir: File, ids: String?): String {
        val root = File(System.getenv("BMSC_IMPORT_BMS")?.takeIf { bmsArg.isNullOrBlank() || bmsArg == "-" } ?: bmsArg ?: return "FAIL: no BMS folder\n")
        if (!File(root, "Data").isDirectory) return "FAIL: $root has no Data folder\n"
        val log = ImportLog(root)
        log.stage("parity-airfields")
        val bms = ExBms(root, log)
        val only = ids?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
        val cache = ExAirfieldCaches()
        val report = StringBuilder()
        if (ExShips.table == null) report.appendLine("WARN: importer/carriers.json is not on the classpath")
        var peak = 0L
        val rt = Runtime.getRuntime()
        for (th in ExTheaters.load(bms)) {
            if (only != null && th.id !in only) continue
            val t0 = System.currentTimeMillis()
            val db = ExDb.load(th)
            val a = ExAirports.build(th)
            val r = ExAirfields.build(th, a, db, cache, onField = { _, _, _ -> peak = maxOf(peak, rt.totalMemory() - rt.freeMemory()) })
            val f = ExAirfieldsStage.files(r)
            val dir = File(outDir, th.id)
            dir.deleteRecursively(); dir.mkdirs()
            for ((name, text) in f.texts) File(dir, "$name.json").writeText(text)
            File(dir, "set.txt").writeText(f.set ?: "null")
            File(dir, "warnings.txt").writeText(r.warnings.joinToString("\n"))
            val used = rt.totalMemory() - rt.freeMemory()
            peak = maxOf(peak, used)
            report.appendLine("${th.id}: ${f.fields} of ${a.airports.size} airports charted, ${f.ships} ships, ${f.set}, ${r.failed} failed " +
                "(${System.currentTimeMillis() - t0} ms, heap ${used / 1_048_576} MB)")
        }
        val ps = cache.pavement
        report.appendLine("pavement: ${ps.withGround} usable surfaces of ${ps.models} models opened (${ps.doesNotTile} did not tile, ${ps.unreadable} would not read)")
        report.appendLine("control towers: ${cache.towers} placed — ${cache.towerModel} from their model, ${cache.towerBox} from Parent.dat's box, ${cache.towerKind} at a representative size")
        report.appendLine("arresting cables: ${cache.cables} across ${cache.cableFields} fields' runways (${cache.strayCables} on no runway)")
        report.appendLine("peak heap seen ${peak / 1_048_576} MB")
        log.stage("end")
        File(outDir, "import-log.txt").writeText(log.text("--importparity-airfields"))
        return report.toString()
    }
}
