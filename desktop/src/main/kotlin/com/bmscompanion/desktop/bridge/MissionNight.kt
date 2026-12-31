package com.bmscompanion.desktop.bridge

import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.Theater
import com.bmscompanion.app.data.mission.Briefing
import com.bmscompanion.app.data.mission.MissionWeather
import com.bmscompanion.app.data.mission.NightFlight
import com.bmscompanion.app.data.mission.ownFlight
import com.bmscompanion.app.data.weather.Astro
import com.bmscompanion.app.ui.screens.editor.MissionSkies
import com.bmscompanion.app.ui.screens.mission.resolveTheater

/**
 * Whether the mission is flown at night, for the briefing pages' dark paper (1.5.1, [NightFlight]). The flight's times
 * are the briefing's; the sun is the briefing's own Sunrise and Sunset where BMS fills them in (it often prints both as
 * 00:00), else worked out for the take-off field on the date BMS's sky is at, from the save's weather file
 * ([MissionWeatherRoute], [MissionSkies]). Worked out when the briefing, the save or the mode changes, never per request.
 */
object MissionNight {
    /** [night] null: neither the briefing nor the save tells, which [why] says. */
    class Answer(val night: Boolean?, val why: String?)

    @Volatile var now = Answer(null, null); private set
    private var key = ""

    /** Looks again when what it depends on changed ([force]: a PRINT was just seen). Cheap otherwise. Never throws. */
    @Synchronized
    fun look(force: Boolean = false) {
        runCatching {
            val b = if (MissionSource.wdp) MissionSource.mission().briefing else Bridge.currentBriefing()
            val save = if (MissionSource.wdp) null else runCatching { MissionDtcFile.verdict().save }.getOrNull()
            val k = "${MissionSource.stamp}|${Bridge.briefingModified}|${save?.path}|${save?.lastModified()}|${Bridge.install.theater}"
            if (k == key && !force) return
            key = k
            if (b == null) { now = Answer(null, null); return }
            val printed = of(b, null, null)
            now = if (printed.night != null) printed else {
                MissionWeatherRoute.forget()
                val w = MissionWeatherRoute.current().takeIf { it.ok }
                of(b, w, resolveTheater(kotlinx.coroutines.runBlocking { Repo.index() }.theaters, w?.theater ?: Bridge.install.theater))
            }
            now.why?.let { BridgeLog.info("Briefing pages: $it") }
        }.onFailure { now = Answer(null, null); BridgeLog.warn("Day or night could not be worked out: ${it.message}") }
    }

    /** The rule itself, on one briefing and the weather of its save (null: only what the briefing prints). */
    fun of(b: Briefing, w: MissionWeather?, theater: Theater?): Answer {
        val timed = b.steerpoints.filter { !it.time.isNullOrBlank() }
        val takeoff = NightFlight.hours(b.ownFlight()?.takeoff ?: timed.firstOrNull()?.time)
            ?: return Answer(null, "Day or night is not known: the briefing gives no take-off time.")
        val land = timed.firstOrNull { it.desc.orEmpty().startsWith("Land", true) && it.comments?.contains("Alternate", true) != true } ?: timed.lastOrNull()
        val landing = NightFlight.hours(land?.time) ?: (takeoff + 1.0)
        val rise = b.overview.sunrise
        val set = b.overview.sunset
        val zone = MissionSkies.printedZone(rise)
        val up = NightFlight.hours(rise)
        val down = NightFlight.hours(set)
        if (up != null && down != null && up != down)
            return said(takeoff, landing, up - NightFlight.TWILIGHT, down + NightFlight.TWILIGHT, down, zone)
        val sky = w?.let { runCatching { MissionSkies.of(it, theater, zone) }.getOrNull() }
            ?: return Answer(null, "Day or night is not known: the briefing prints no sunset and no save tells the date.")
        val s = sky.sm
        if (s.midnightSun == true) return Answer(false, "Day mission: the sun does not set that day.")
        val dawn = s.dawn ?: s.sunrise
        val dusk = s.dusk ?: s.sunset
        if (dawn == null || dusk == null) return Answer(s.midnightSun == false, if (s.midnightSun == false) "Night mission: the sun does not rise that day." else null)
        return said(takeoff, landing, dawn - s.tz, dusk - s.tz, s.sunset?.minus(s.tz), s.tz)
    }

    /** All hours zulu; [zone] turns them into the local ones of the sentence. */
    private fun said(takeoff: Double, landing: Double, dawn: Double, dusk: Double, sunset: Double?, zone: Double?): Answer {
        val night = NightFlight.night(takeoff, landing, NightFlight.wrap(dawn), NightFlight.wrap(dusk))
        fun at(h: Double) = Astro.hm(NightFlight.wrap(h + (zone ?: 0.0)).coerceAtMost(23.99))
        val clock = if (zone == null) "zulu" else "local time"
        return Answer(night, "${if (night) "Night" else "Day"} mission: take-off ${at(takeoff)}, landing ${at(landing)}, " +
            (sunset?.let { "sunset ${at(it)}, " } ?: "") + "dark from ${at(dusk)} to ${at(dawn)} ($clock).")
    }
}
