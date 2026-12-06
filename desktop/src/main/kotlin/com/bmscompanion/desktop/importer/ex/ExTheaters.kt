package com.bmscompanion.desktop.importer.ex

import kotlinx.serialization.json.JsonElement

/**
 * A theater as the extractor's `loadTheaters` makes it (`theaters.mjs`): `theater.lst` + its `.tdf`, every folder
 * absolute and resolved without case ([ExBms.resolveCI]). Folders are strings joined as Node joins them.
 */
data class ExTheater(
    val bms: ExBms,
    val id: String,
    val name: String,
    val desc: String,
    /** the `.tdf` as theater.lst names it, relative to Data */
    val tdf: String,
    val addon: Boolean,
    val campaignDir: String,
    val terrainDir: String,
    /** whether the definition names its terrain at all (Weapon Delivery Planner's default differs from BMS's) */
    val tdfTerrainDir: Boolean,
    /** holds TacRefDB.xml and ATC/ */
    val terrDataDir: String,
    val objectDir: String,
    val data3dDir: String,
    val simDir: String,
    val artDir: String,
    val magDecl: Double,
    val minTacan: Double,
) {
    /** The record as the extractor's object (folders relative to the BMS root), for the parity check. */
    fun toJson(): JsonElement {
        fun rel(p: String) = ExJson.str(Js.relative(bms.root, p).replace('\\', '/'))
        return ExJson.obj(
            "id" to ExJson.str(id), "name" to ExJson.str(name), "desc" to ExJson.str(desc), "tdf" to ExJson.str(tdf),
            "addon" to ExJson.bool(addon), "campaignDir" to rel(campaignDir), "terrainDir" to rel(terrainDir),
            "tdfTerrainDir" to ExJson.bool(tdfTerrainDir), "terrDataDir" to rel(terrDataDir), "objectDir" to rel(objectDir),
            "data3dDir" to rel(data3dDir), "simDir" to rel(simDir), "artDir" to rel(artDir),
            "magDecl" to ExJson.num(magDecl), "minTacan" to ExJson.num(minTacan),
        )
    }
}

/** One row of a theater's `Campaign/Ppt.ini`. */
data class ExPptRow(val code: String, val radiusFt: Double, val name: String) {
    fun toJson() = ExJson.obj("code" to ExJson.str(code), "radiusFt" to ExJson.num(radiusFt), "name" to ExJson.str(name))
}

/** [file] relative to Data with forward slashes, [rows] in the file's order. */
data class ExPptTable(val file: String, val rows: List<ExPptRow>) {
    fun rowsJson(): JsonElement = ExJson.arr(rows.map { it.toJson() })
    fun toJson(): JsonElement = ExJson.obj("file" to ExJson.str(file), "rows" to rowsJson())
}

object ExTheaters {
    // JS's `$` without the m flag is the end of the text only (Java's would also match before a last line terminator): \z
    private val TDF_LINE = Regex("^(${Js.NS}+)${Js.S}*(${Js.DOT}*)\\z")
    private val WARNING = Regex("${Js.S}*-?${Js.S}*WARNING:${Js.DOT}*\\z", RegexOption.IGNORE_CASE)
    private val PPT_LINE = Regex("^(${Js.NS}+)${Js.S}+([-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?)(?:${Js.S}+(${Js.DOT}*))?\\z")

    private fun parseTdf(bms: ExBms, file: String): Map<String, String> {
        val out = HashMap<String, String>()
        for (raw in Js.lines(bms.readText(file, latin1 = true) ?: "")) {
            val line = Js.trim(raw)
            if (line.isEmpty() || line.startsWith("#")) continue
            val m = TDF_LINE.find(line) ?: continue
            out[m.groupValues[1].lowercase()] = Js.trim(m.groupValues[2])
        }
        return out
    }

    /** `loadTheaters()`: every theater of `theater.lst`, in its order; a `.tdf` that is missing is logged and left out. */
    fun load(bms: ExBms): List<ExTheater> {
        val lst = bms.readText(Js.join(bms.data, "TerrData/TheaterDefinition/theater.lst"), latin1 = true)
        if (lst == null) { bms.log.fail("no theater list: Data\\TerrData\\TheaterDefinition\\theater.lst"); return emptyList() }
        val theaters = ArrayList<ExTheater>()
        for (raw in Js.lines(lst)) {
            val rel = Js.trim(raw)
            if (rel.isEmpty() || rel.startsWith("#")) continue
            val tdfPath = bms.resolveCI(bms.data, rel)
            if (!bms.exists(tdfPath)) { bms.log.warn("missing tdf $rel"); continue }
            val t = parseTdf(bms, tdfPath)
            fun dir(key: String, def: String) = bms.resolveCI(bms.data, t[key]?.takeIf { it.isNotEmpty() } ?: def)
            val terrainDir = dir("terraindir", "Terrdata/korea")
            val fallbackName = Js.basename(rel.replace('/', '\\'), ".tdf")
            val name = t["name"]?.takeIf { it.isNotEmpty() } ?: fallbackName
            // Korea TvT has no terraindir: it falls back to default Korea terrain.
            theaters += ExTheater(
                bms = bms,
                id = ExBms.slug(name),
                name = Js.trim(name),
                desc = Js.trim((t["desc"] ?: "").replace(WARNING, "")),
                tdf = rel,
                addon = rel.startsWith("add-on", ignoreCase = true),
                campaignDir = dir("campaigndir", "Campaign"),
                terrainDir = terrainDir,
                tdfTerrainDir = !t["terraindir"].isNullOrEmpty(),
                terrDataDir = Js.dirname(terrainDir),
                objectDir = dir("objectdir", "Terrdata/objects"),
                data3dDir = dir("3ddatadir", "Terrdata/objects"),
                simDir = dir("simdatadir", "Sim"),
                artDir = dir("artdir", "Art"),
                magDecl = Js.number(t["magneticdeclination"]?.takeIf { it.isNotEmpty() } ?: "0"),
                minTacan = Js.number(t["mintacan"]?.takeIf { it.isNotEmpty() } ?: "1"),
            )
        }
        return theaters
    }

    /**
     * The theater's PPT type table, `Campaign/Ppt.ini`: one line per type, `<code> <radius ft> <name>` (e.g.
     * `SA2 164055.124511719 SA-2`, `AWC 0.1 AWACS`), which is the list BMS's DTC offers for a pre-planned threat and
     * the radius it draws when the cartridge gives none. Every campaign folder has its own (the Korea 2012 pack has one
     * per campaign), so it is read from the definition's `campaigndir`. Rows are kept in the file's order and as the
     * file has them, repeats and "---" separator rows included (Hellas's list is sectioned with them), because that is
     * the order the pilot sees in BMS. Null when the file is missing.
     */
    fun readPptTable(th: ExTheater): ExPptTable? {
        val bms = th.bms
        val file = bms.findFileCI(th.campaignDir, "Ppt.ini") ?: return null
        val rows = ArrayList<ExPptRow>()
        for (raw in Js.lines(bms.readText(file, latin1 = true) ?: "")) {
            val m = PPT_LINE.find(Js.trim(raw))
            if (m == null) {
                if (Js.trim(raw).isNotEmpty()) bms.log.warn("ppt: $file: \"${Js.trim(raw)}\" is not <code> <radius> <name>; left out")
                continue
            }
            rows += ExPptRow(m.groupValues[1], Js.number(m.groupValues[2]), Js.trim(m.groups[3]?.value ?: ""))
        }
        return ExPptTable(Js.relative(bms.data, file).replace('\\', '/'), rows)
    }
}
