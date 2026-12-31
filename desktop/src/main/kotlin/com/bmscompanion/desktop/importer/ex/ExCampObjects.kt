package com.bmscompanion.desktop.importer.ex

import com.bmscompanion.desktop.bridge.CampaignArchive
import java.io.File

/** One campaign objective as the airports are made from it: its class (OCD) and its position (x north, y east, feet). */
internal class ExCampObject(val campId: Double, val name: String, val ocd: Double, val x: Double, val y: Double)

/**
 * A theater's campaign objectives (`campobjects.mjs`).
 *
 * The list is the theater's `CampObjData.XML`, which BMS writes from the campaign start. An add-on can ship another
 * theater's (US Southwest 4.38 ships Korea's, and the importer gave it Korean airbases), so it is checked against the
 * theater's own start, whose `.obj` part is what the sim flies: where fewer than half of the start's airbases and
 * airstrips are in the XML at the same place (1 nm), the start's objectives are used instead, and also where there is
 * no XML. Only a start BMS itself keeps up to date is asked, the first of [STARTS] that can be read: `te_new.tac` is
 * years behind in the Balkans, EF2000, the Falklands and Hellas, and so is Korea's `Save5.cam`.
 */
internal class ExCampObjects private constructor(
    /** by CampId, in the source's order; empty when nothing could be read */
    val objs: Map<Double, ExCampObject>,
    /** the file they come from, and what the comparison found */
    val source: String, val note: String,
    /** the start stands in for the XML */
    val instead: Boolean,
) {
    private class Start(val name: String, val objs: Map<Double, ExCampObject>, val fields: List<ExCampObject>)

    companion object {
        private const val XML = "CampObjData.XML"
        private val STARTS = listOf("te_new_nt.tac", "instant.cam", "save0.cam")
        private const val SAME_PLACE_FT = 6076.0
        /** an objective's type in a save is its class table row counted from 100 */
        private const val CT_BASE = 100
        private val CAMP_OBJ = Regex("<CampObj CampId=\"(\\d+)\">([\\s\\S]*?)</CampObj>")

        fun of(th: ExTheater, db: ExDb): ExCampObjects {
            val text = th.bms.readText(th.bms.findFileCI(th.campaignDir, XML))
            val xml = fromXml(text)
            val start = firstStart(th, db) ?: return ExCampObjects(xml, XML, "no campaign start to check it against", false)
            val same = start.fields.count { f -> xml[f.campId]?.let { Math.hypot(it.x - f.x, it.y - f.y) <= SAME_PLACE_FT } == true }
            val note = "$same of the ${start.fields.size} airbases and airstrips of ${start.name} are in $XML at the same place"
            if (same * 2 >= start.fields.size) return ExCampObjects(xml, XML, note, false)
            return ExCampObjects(start.objs, start.name, if (text != null) note else "the theater has no $XML", true)
        }

        private fun fromXml(text: String?): Map<Double, ExCampObject> {
            val objs = LinkedHashMap<Double, ExCampObject>()
            for (m in CAMP_OBJ.findAll(text ?: "")) {
                val body = m.groupValues[2]
                fun g(t: String): String? = Regex("<$t>([^<]*)</$t>").find(body)?.groupValues?.get(1)
                val id = Js.number(m.groupValues[1])
                objs[id] = ExCampObject(id, Js.trim(g("CampName") ?: ""), Js.number(g("OcdIndex")), Js.number(g("PositionX")), Js.number(g("PositionY")))
            }
            return objs
        }

        /** The first start of [STARTS] with a readable `.obj` part that holds an airfield. */
        private fun firstStart(th: ExTheater, db: ExDb): Start? {
            for (n in STARTS) {
                val file = File(th.bms.findFileCI(th.campaignDir, n) ?: continue)
                val walk = CampaignArchive.objectives(file)?.takeIf { it.exact } ?: continue
                val objs = LinkedHashMap<Double, ExCampObject>()
                val fields = ArrayList<ExCampObject>()
                for (o in walk.objectives.sortedBy { it.campId }) {
                    val c = db.ct[o.type - CT_BASE] ?: continue
                    if (c.n("Domain") != 3.0 || c.n("Class") != 4.0) continue
                    val r = ExCampObject(o.campId.toDouble(), o.name, c.n("EntityIdx"), mm(o.north), mm(o.east))
                    objs[r.campId] = r
                    if (c.n("Type") == 1.0 || c.n("Type") == 2.0) fields += r
                }
                if (fields.isNotEmpty()) return Start(file.name, objs, fields)
            }
            return null
        }

        /** a position as CampObjData.XML gives it, to three decimals */
        private fun mm(v: Double): Double = Js.round(v * 1000) / 1000
    }
}
