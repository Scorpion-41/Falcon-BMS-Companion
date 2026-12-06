package com.bmscompanion.desktop.importer.ex

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull

/**
 * One theater's entry of the app's `data/index.json` (the app's `Theater`), the part main.mjs makes from what is
 * ported here: terrain size and map, the airport/radio/PPT set names, the projection and WDP's terrain figures. The
 * ground charts' set (`airfieldSet`) and the aircraft count come from other parts and are given in.
 */
class ExIndexEntry(
    val id: String,
    val name: String,
    val desc: String,
    val addon: Boolean,
    val sizeFt: Double,
    /** `maps/<map id>/relief.webp`, null without a terrain */
    val map: String?,
    val mapId: String?,
    val airportSet: String?,
    val radioSet: String?,
    val airportCount: Int,
    /** true for a theater shipping its own terrain (base KTO, or an add-on whose terraindir is inside its own folder) */
    val primary: Boolean,
    /** the key theaters flying the same terrain share (main.mjs's `mapGroup`: the terrain's BIL/Theater.map path, else the id) */
    val mapGroup: String,
    val projection: JsonElement?,
    val pptSet: String?,
    val radioCount: Int,
    val wdpTerrain: ExTerrain.WdpTerrain?,
) {
    /** set by [ExIndex.group] */
    var mainTheater: String? = null
    var includes: List<String>? = null
    var airfieldSet: String? = null
    var aircraftCount: Int? = null

    /** What the Planner reads from this theater and this run could not build (main.mjs's `planner.missing`). */
    fun plannerMissing(): List<String> = buildList {
        if (airportCount == 0) add("airports")
        if (radioCount == 0) add("radio")
        if (airfieldSet == null) add("airfields")
        if (mapId == null) add("map")
        if (projection == null) add("projection")
        if (pptSet == null) add("ppt")
    }

    /**
     * The entry as main.mjs writes it, in its key order. [airfieldSet] and [aircraftCount] are written only once given
     * (main.mjs always has them); `planner` is worked out from what is known.
     */
    fun toJson(): JsonElement {
        val missing = plannerMissing()
        return ExJson.obj(
            "id" to ExJson.str(id), "name" to ExJson.str(name), "desc" to ExJson.str(desc), "addon" to ExJson.bool(addon),
            "sizeFt" to ExJson.num(sizeFt), "map" to ExJson.str(map), "mapId" to ExJson.str(mapId),
            "airportSet" to ExJson.str(airportSet), "radioSet" to ExJson.str(radioSet),
            "airfieldSet" to (if (aircraftCount != null || airfieldSet != null) ExJson.str(airfieldSet) else ExJson.UNDEFINED),
            "airportCount" to ExJson.num(airportCount),
            "aircraftCount" to (aircraftCount?.let { ExJson.num(it) } ?: ExJson.UNDEFINED),
            "primary" to ExJson.bool(primary),
            "projection" to (projection ?: JsonNull),
            "pptSet" to ExJson.str(pptSet),
            "wdpTerrain" to (wdpTerrain?.toJson() ?: ExJson.UNDEFINED),
            "mainTheater" to (mainTheater?.let { ExJson.str(it) } ?: ExJson.UNDEFINED),
            "includes" to (includes?.let { ExJson.strings(it) } ?: ExJson.UNDEFINED),
            "planner" to ExJson.obj("ok" to ExJson.bool(missing.isEmpty()), "missing" to ExJson.strings(missing)),
        )
    }
}

object ExIndex {
    private val OWN_ADDON = Regex("^(Add-On [^\\\\/]+)", RegexOption.IGNORE_CASE)

    /**
     * The per-theater fields of main.mjs's index entry. [maps] is the run's map table (terrain key → map file), shared by
     * every theater of one run so theaters flying one terrain get the first one's map name, as main.mjs's `maps`;
     * [airports] and [ppt] are this theater's ([ExAirports.build], [ExTheaters.readPptTable]).
     */
    fun entry(th: ExTheater, airports: ExAirportsResult?, ppt: ExPptTable?, maps: MutableMap<String, String>): ExIndexEntry {
        val bms = th.bms
        val ti = ExTerrain.info(th)
        var mapFile: String? = null
        if (ti != null) {
            val folder = ExBms.slug(Js.basename(Js.dirname(ti.dir)))
            mapFile = maps.getOrPut(ti.bil) { "maps/$folder/relief.webp" }
        }
        // A "main" theater ships its own terrain (base KTO, or an add-on whose terraindir is inside its own folder).
        // Add-ons that reuse another theater's terrain (LHTO, Hellas WCP, EF2000 BTO, Korea 2012 pack, LKTO…) are
        // grouped under that main theater for airfields/maps, but keep their own aircraft & weapon data.
        val ownAddon = OWN_ADDON.find(th.tdf)?.groupValues?.get(1)?.lowercase()
        val terrRel = Js.relative(bms.data, th.terrainDir).replace('\\', '/').lowercase()
        val primary = if (!th.addon) true else ownAddon != null && terrRel.startsWith("$ownAddon/")
        val ph = ppt?.takeIf { it.rows.isNotEmpty() }?.let { "pp-" + ExJson.hash10(it.rowsJson()) }
        return ExIndexEntry(
            id = th.id, name = th.name, desc = th.desc, addon = th.addon, sizeFt = ti?.sizeFt ?: 3358700.0,
            map = mapFile, mapId = mapFile?.split('/')?.getOrNull(1),
            airportSet = airports?.let { "ap-" + ExJson.hash10(it.airportSetJson()) },
            radioSet = airports?.let { "rm-" + ExJson.hash10(it.radioJson()) },
            airportCount = airports?.airports?.size ?: 0,
            primary = primary, mapGroup = ti?.bil ?: th.id,
            // BMS's own projection for this terrain (NewTerrain/Theater.txt), which is what turns theater feet into lat/lon
            projection = ExProjection.theaterProjection(bms, th.terrainDir),
            pptSet = ph, radioCount = airports?.radio?.size ?: 0,
            // what Weapon Delivery Planner reads to print lat/lon (the port sets its projection up from these)
            wdpTerrain = ExTerrain.wdpTerrain(th),
        )
    }

    /**
     * main.mjs's grouping over every theater of the install: an add-on flying another theater's terrain gets that main
     * theater (`mainTheater`, else the base KTO's), and each main theater lists the add-ons under it (`includes`).
     */
    fun group(entries: List<ExIndexEntry>) {
        for (t in entries) {
            val main = entries.firstOrNull { it.primary && it.mapGroup == t.mapGroup } ?: entries.firstOrNull { it.primary && it.id == "korea-kto" }
            t.mainTheater = if (t.primary) t.id else main?.id ?: t.id
        }
        for (t in entries) if (t.primary) t.includes = entries.filter { !it.primary && it.mainTheater == t.id }.map { it.name }
    }
}
