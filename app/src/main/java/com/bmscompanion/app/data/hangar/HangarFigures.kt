package com.bmscompanion.app.data.hangar

import com.bmscompanion.app.data.Aircraft
import com.bmscompanion.app.data.AircraftVariant
import com.bmscompanion.app.data.Weapon
import com.bmscompanion.app.data.wdp.Engine
import com.bmscompanion.app.data.wdp.PerformanceLoadout
import com.bmscompanion.app.data.wdp.PerformancePlan

/**
 * The Hangar's figures for one aircraft and its loadout: the weights and drag as the Planner's Loadout window counts
 * them ([PerformanceLoadout], the theater's own pylons, racks and store figures), and for the F-16s the Planner's
 * Performance page run with nothing typed — WDP's [PerformancePlan] on a standard day at sea level, a long runway, full
 * internal and external fuel at brake release, full afterburner, a climb to 25,000 ft.
 */
object HangarFigures {
    /** The theaters an aircraft's data is read from: the page's own first, then the variant's. */
    fun theatersFor(theaterId: String?, v: AircraftVariant): List<String> = (listOfNotNull(theaterId) + v.theaters).distinct()

    /** The variant flown in [theaterId], else the first. */
    fun variantFor(a: Aircraft, theaterId: String?): AircraftVariant? =
        a.variants.firstOrNull { theaterId != null && theaterId in it.theaters } ?: a.variants.firstOrNull()

    /** An empty loadout of [a]'s variant [v] with the theater's mounts and store figures, as the Planner builds one. */
    fun loadoutOf(a: Aircraft, v: AircraftVariant, weapons: Map<String, Weapon>, racks: PerformanceLoadout.Racks?, theaterId: String?): PerformanceLoadout {
        val where = theatersFor(theaterId, v)
        val l = PerformanceLoadout(v.stations, weapons, racks?.forVariant(a.key, where).orEmpty(), racks?.storeFigures(where).orEmpty())
        // the jet's conformal tanks are part of its drag (the name says whether it carries them, as LoadoutDrag reads it)
        if (a.name.contains("CFT", ignoreCase = true)) l.airframeDrag = racks?.cft(a.key, where)?.drag ?: 0
        return l
    }

    /** One line of figures: a label and its value. */
    class Line(val label: String, val value: String, val warn: Boolean = false)

    /** The weights: what the stores, pylons and racks weigh and drag, the jet's own weights, and the gross weight. */
    fun weights(a: Aircraft, v: AircraftVariant, l: PerformanceLoadout): List<Line> {
        val t = l.totals(0)
        val s = v.spec
        val empty = s.emptyWeightLbs?.toInt()
        val fuel = s.internalFuelLbs?.toInt()
        val max = s.maxWeightLbs?.toInt()
        val gross = if (empty != null && fuel != null) empty + fuel + t.extFuel + t.loadWeight else null
        return listOfNotNull(
            Line("Load (stores${if (l.mounts.isEmpty()) "" else ", pylons and racks"})", "${num(t.loadWeight)} lb"),
            Line("Drag index", t.totalDrag.toString()),
            Line("External fuel", "${num(t.extFuel)} lb"),
            empty?.let { Line("Empty weight", "${num(it)} lb") },
            fuel?.let { Line("Internal fuel", "${num(it)} lb") },
            gross?.let { Line("Gross weight", "${num(it)} lb" + if (max != null && it > max) " · over the maximum" else "", warn = max != null && it > max) },
            max?.let { Line("Maximum weight", "${num(it)} lb") },
        )
    }

    /**
     * WDP's Performance figures for [a] carrying [l]'s seat 0, or null where the Planner does not plan for it (not an
     * F-16, no engine tables). The page as `PerformanceWiring` runs it, with nothing typed: 15 °C at sea level, calm,
     * 29.92, a 12,000 ft runway, taxi fuel 0 (full internal and external fuel at brake release), full afterburner,
     * pitch 13°, a climb to 25,000 ft.
     */
    fun performance(engines: Map<Int, Engine>, a: Aircraft, v: AircraftVariant, l: PerformanceLoadout, racks: PerformanceLoadout.Racks?, theaterId: String?): List<Line>? {
        if (engines.isEmpty() || !a.name.contains("F-16", ignoreCase = true)) return null
        val where = theatersFor(theaterId, v)
        val s = v.spec
        val data = if (s.emptyWeightLbs != null && s.internalFuelLbs != null && s.maxWeightLbs != null)
            PerformancePlan.AcData(s.emptyWeightLbs.toInt(), s.internalFuelLbs.toInt(), s.maxWeightLbs.toInt(), racks?.cft(a.key, where)) else null
        val p = PerformancePlan()
        p.engines = engines
        p.aircraftData = { data }
        p.load(emptyMap())
        val item = p.typeItem(a.name, *listOfNotNull(s.datFile).toTypedArray()) ?: return null
        p.cboType.selectItem(item)
        p.typeChange()
        if (p.currentEngine == 0) return null
        p.txtTemp.set("15")
        p.calmStandardDay()
        p.setTaxiFuel(0)
        p.cboPower.select(0)
        p.txtCruiseAlt.set("25000")
        p.database(PerformancePlan.Apt("Standard day", elevation = 0, runways = listOf(PerformancePlan.Rwy("36", 12000, 12000, 150))), "0")
        l.airframeDrag = p.cftDrag
        val t = l.totals(0)
        p.applyLoadout(t.loadWeight, t.totalDrag, p.intIntFuel, t.extFuel)
        p.programFlow()
        val lb = p.labels
        fun g(k: String) = lb[k].orEmpty().trim()
        fun kt(k: String) = g(k).takeIf { it.isNotEmpty() && it != "0" }?.let { "$it kt" } ?: "—"
        fun ft(k: String) = g(k).toDoubleOrNull()?.let { "${num(it.toInt())} ft" } ?: "—"
        fun climb(time: String, dist: String, fuel: String) = "${g(time)} · ${g(dist)} nm · ${num(g(fuel).toIntOrNull() ?: 0)} lb"
        return listOf(
            Line("Type (Planner)", "$item · ${g("lblPowerPlant_val")}"),
            Line("Gross weight", "${num(p.intGrossWt)} lb" + if (p.blnOverweight) " · over the maximum" else "", warn = p.blnOverweight),
            Line("Take-off factor", g("lblFactor_Val")),
            Line("Rotate / lift-off", "${kt("lblRotate_Val")} / ${kt("lblLiftOff_Val")}"),
            Line("MIL climb schedule", g("lblScheduleMil_Val")),
            Line("MIL to 25,000 ft", climb("lblTimeMil_Val", "lblDistMil_Val", "lblFuelMil_Val")),
            Line("MAX AB climb schedule", g("lblScheduleMax_Val")),
            Line("MAX AB to 25,000 ft", climb("lblTimeMax_Val", "lblDistMax_Val", "lblFuelMax_Val")),
            Line("Optimum cruise", "${ft("lblOptCruiseAlt_val")} · Mach ${g("lblOptMach_Val")}"),
            Line("Cruise ceiling", ft("lblCruiseCeiling_Val")),
            Line("Service ceiling", ft("lblServiceCeiling_Val")),
        )
    }

    /** The aircraft data's own figures, for an aircraft the Planner does not plan for. */
    fun specLines(v: AircraftVariant): List<Line> {
        val s = v.spec
        return listOfNotNull(
            s.maxSpeedKts?.let { Line("Max speed", "${num(it.toInt())} kt") },
            s.fm?.maxVcasKts?.let { Line("Max CAS", "${num(it.toInt())} kt") },
            s.fm?.cornerKts?.let { Line("Corner speed", "${num(it.toInt())} kt") },
            s.ceilingFt?.let { Line("Ceiling", "${num(it.toInt())} ft") },
            s.cruiseAltFt?.let { Line("Cruise altitude", "${num(it.toInt())} ft") },
            s.fm?.maxG?.let { Line("Max G", "${if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()} G") },
            s.fm?.aoaMax?.let { Line("Max AoA", "${it.toInt()}°") },
            s.fm?.type?.let { Line("Flight model", if (it == "FM_AFM") "Advanced" else it) },
        )
    }

    /** 12345 → "12,345" without a formatter (the browser's String.format knows only a few patterns). */
    fun num(n: Int): String {
        val neg = n < 0
        val d = (if (neg) -n.toLong() else n.toLong()).toString()
        val sb = StringBuilder()
        for (i in d.indices) { if (i > 0 && (d.length - i) % 3 == 0) sb.append(','); sb.append(d[i]) }
        return if (neg) "-$sb" else sb.toString()
    }
}
