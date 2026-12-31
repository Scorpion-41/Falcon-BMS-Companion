package com.bmscompanion.app.data.mission

import kotlinx.serialization.Serializable

/**
 * The briefing pages of the cockpit kneeboard (1.5.1): **Package & comms** and **Steerpoints & weather**, made by the PC
 * at every PRINT in BMS briefing mode (`PageMaker`, drawn by `BriefSheets`/`BriefDesigns`).
 *
 * The pilot chooses how they look on the Kneeboards page of any device; the choice is the PC's, so it is the same on
 * every device, and Upd Kneeboard's own two briefing pages follow it in both modes.
 */
enum class BriefDesign(val id: String, val title: String, val note: String) {
    CLASSIC("classic", "Classic", "Full tables on tinted rows, one under the other, as printed briefing pages have looked for years."),
    LINEUP("lineup", "Line-up card", "Ruled boxes with a name down the side, like a squadron's line-up card. Your own flight first."),
    AIRFIELD("airfield", "By airfield", "The four times large on top; the radios of departure, arrival and alternate side by side."),
    ROUTE("route", "Route line", "The radios in the order you use them, and the route drawn as a line with the target on it."),
    PLAIN("plain", "Plain", "One dense list in small print: every note of the comm ladder, nothing drawn round it.");

    companion object {
        val DEFAULT = CLASSIC
        fun of(id: String?): BriefDesign = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** One making of the two pages: when, whether it worked, the sentence for it and what was written. */
@Serializable
data class PagesRun(val time: Long = 0, val ok: Boolean = false, val durationMs: Long = 0, val message: String = "", val log: List<String> = emptyList(), val auto: Boolean = false)

/**
 * How the briefing pages stand (`BridgeInfo.pages`; `GET /api/pages/status`), and the pilot's choices about them, kept by
 * the PC and set from any device (`POST /api/pages/…`).
 */
@Serializable
data class PagesStatus(
    /** Falcon BMS was found, so there is somewhere to write them */
    val configured: Boolean = false,
    val autoOnPrint: Boolean = false,
    val running: Boolean = false,
    val lastRun: PagesRun? = null,
    /** Planner mode: PRINT makes no pages (the Planner's Upd Kneeboard does); [autoOnPrint] is kept for the way back */
    val suspended: Boolean = false,
    /** a [BriefDesign] id; empty from a PC older than 1.5.1, which has no designs to choose from */
    val design: String = "",
    /** dark paper chosen by hand */
    val dark: Boolean = false,
    /** dark paper by itself when the mission is flown at night, whatever [dark] says */
    val nightAuto: Boolean = true,
    /** the F-16's page they are written on, both knees (the F-15C's: this one and the next) */
    val page: Int = 1,
    /** the mission is flown at night ([NightFlight]); null when neither the briefing nor the save tells */
    val night: Boolean? = null,
    /** the sentence for it: "Night mission: the sun sets at 18:02, take-off 19:40, landing 21:05 (local)." */
    val nightWhy: String? = null,
) {
    /** the paper the pages are made on now */
    val darkNow: Boolean get() = dark || nightAuto && night == true
    val look: BriefDesign get() = BriefDesign.of(design)
}

/**
 * Whether a mission is flown in the dark: at least half of the time from take-off to landing lies after the last
 * light of civil twilight or before the first. All times are hours of one clock (zulu or local, the same for all); a landing
 * before the take-off is the next day's.
 */
object NightFlight {
    /** civil twilight's length where only sunrise and sunset are known, hours */
    const val TWILIGHT = 0.5

    /** The share of the flight in the dark, 0-1. [dawn] and [dusk]: the sun 6° below the horizon. */
    fun share(takeoff: Double, landing: Double, dawn: Double, dusk: Double): Double {
        val from = wrap(takeoff)
        val length = wrap(landing - takeoff).takeIf { it > 0.0 } ?: return if (dark(from, dawn, dusk)) 1.0 else 0.0
        val steps = 240
        return (0..steps).count { dark(wrap(from + length * it / steps), dawn, dusk) } / (steps + 1.0)
    }

    fun night(takeoff: Double, landing: Double, dawn: Double, dusk: Double): Boolean = share(takeoff, landing, dawn, dusk) >= 0.5

    private fun dark(h: Double, dawn: Double, dusk: Double): Boolean {
        val day = wrap(dusk - dawn)
        return wrap(h - dawn) > day
    }

    fun wrap(h: Double): Double { val v = h % 24.0; return if (v < 0) v + 24.0 else v }

    /** "19:40:00z" → 19.667; null for anything else */
    fun hours(s: String?): Double? = Regex("^\\s*(\\d{1,2}):(\\d{2})(?::(\\d{2}))?").find(s.orEmpty())?.let { m ->
        m.groupValues[1].toInt() + m.groupValues[2].toInt() / 60.0 + (m.groupValues[3].toIntOrNull() ?: 0) / 3600.0
    }?.takeIf { it < 24.0 }
}
