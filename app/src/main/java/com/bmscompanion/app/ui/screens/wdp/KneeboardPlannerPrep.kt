package com.bmscompanion.app.ui.screens.wdp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.MissionLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The Planner's pages filled for Upd Kneeboard when the window is opened outside the Planner in **Planner mode** (1.4.1:
 * from the Kneeboards page). The DataCard, the Coordination Card, the Briefing page, the target list, the route
 * map, the Airport Schedule and the ground charts are drawn from the Planner's own pages ([WdpSession]), which the
 * Planner fills when it is on screen. In Planner mode it may not have been yet: then they are filled here exactly as the
 * Planner fills them — from Falcon BMS's own files
 * (`MissionLink.bmsFiles`: the printed briefing, the cartridge, BMS's route; [plannerMission]), in the theater BMS is
 * set to, with the save's flight Open mission… picked in Planner mode — and the Planner, shown later, finds them filled
 * for the same mission and leaves them as they are. **Also after the Planner was shown**, whenever it is not on screen
 * ([WdpSession.onScreen]): up to 1.5.1 it then did nothing, so a second mission's pages, printed from the Kneeboards
 * page without opening the Planner again, were the first mission's (GP1508's report). **Never in BMS briefing mode**: the window offers no page of the
 * Planner's there, and the pages it offers read the Mission section's own data ([KneeboardBriefingSource]).
 *
 * Read only: nothing is written anywhere (the cartridge is read through the PC, as the Planner reads it). The pages are
 * given a mission only when it is another than they hold, exactly as the Planner gives it to them when it is shown: for
 * the same flight what the pilot typed on them stays. While the Planner is on screen it does this itself.
 */
internal object KneeboardPlannerPrep {
    /** Filling the pages now (the window says so). */
    var preparing by mutableStateOf(false)
        private set

    /** One filling at a time: the window asks as its data changes, and Print asks again before it draws. */
    private val one = Mutex()

    suspend fun ensure() = one.withLock { fill() }

    private suspend fun fill() {
        val wdp = KneeboardPrintSession.wdpMode()
        // BMS briefing mode (1.4.1): no page of the Planner's is offered there, so nothing of it is filled
        // (the Planner on screen gives its pages each new mission itself)
        if (!wdp || WdpSession.onScreen > 0) return
        try {
            // BMS's own files, which the link fetches by itself (a few seconds at most)
            var data = MissionLink.bmsFiles.value
            var waited = 0
            while (data == null && waited++ < 50) { delay(100); data = MissionLink.bmsFiles.value }
            val info = MissionLink.info.value
            // a save's flight is planned in the save's own theater, as WdpPane does (Planner mode only)
            val saveTheater = if (wdp) PlannerMissionState.theater?.takeIf { PlannerMissionState.fromSave && PlannerMissionState.flight != null } else null
            val name = saveTheater ?: info?.bms?.theater ?: MissionLink.live.value?.theater
            val theater = if (name != null && name == WdpSession.theaterName && WdpSession.theater != null) WdpSession.theater
            else plannerTheater(Repo.index().theaters, name)
            val flight = if (wdp) PlannerMissionState.flight.takeIf { PlannerMissionState.fromSave } else null
            val mission = plannerMission(data, theater, flight)
            val printed = data?.briefingModified ?: 0L
            if (mission == WdpSession.appliedMission) {
                // the same flight printed again in BMS: the card joins the new briefing, as on the Planner's page
                WdpSession.dataCard.briefingPrinted(printed)
                return
            }
            preparing = true
            WdpSession.theaterName = name
            WdpSession.theater = theater
            // what WdpPlanner does for a new mission, in its order
            val toss = WdpSession.toss
            val popup = WdpSession.popup
            val hadb = WdpSession.hadb
            val dataCard = WdpSession.dataCard
            val dtc = WdpSession.dtc
            val performance = WdpSession.performance
            dataCard.attackPages = { Triple(popup.plan, hadb.plan, toss.plan) }
            mission.coords?.let { c ->
                if (c != WdpSession.appliedCoords) {
                    popup.coordData(c.originLat, c.originLong, c.campW, c.campH, c.enableNewTerrain, c.tm)
                    hadb.coordData(c.originLat, c.originLong, c.campW, c.campH, c.enableNewTerrain, c.tm)
                    WdpSession.appliedCoords = c
                }
            }
            val attackMission = mission.withPlaced(dtc.placedThisSession(mission.key))
            toss.onMission(attackMission)
            popup.onMission(attackMission)
            hadb.onMission(attackMission)
            WdpSession.appliedAttackMission = attackMission
            dataCard.prepare(mission)
            dtc.onMission(mission)
            performance.prepare(mission)
            WdpHandOff.cardToPerformance(dataCard, performance, mission.briefing)
            WdpSession.appliedMission = mission
            dataCard.briefingPrinted(printed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // the pages print what they have; the window is not the place for a stack trace
        } finally {
            preparing = false
        }
    }
}
