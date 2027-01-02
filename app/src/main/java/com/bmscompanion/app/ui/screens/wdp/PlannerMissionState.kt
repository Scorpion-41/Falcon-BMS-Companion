package com.bmscompanion.app.ui.screens.wdp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.bmscompanion.app.data.mission.CampFile
import com.bmscompanion.app.data.mission.CampFlight
import com.bmscompanion.app.data.mission.CampKind
import com.bmscompanion.app.data.mission.CampRef
import com.bmscompanion.app.data.mission.MissionData
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.data.mission.PlannerSync

/**
 * What the Planner is planning from (R3-PLAN A1): the printed briefing and the cartridge, as by default, or one flight
 * of a save opened with **Open mission…** and picked in the flight picker. Only one source is active at a time; the
 * identity strip names it and **Back to BMS briefing** ([backToBriefing]) returns to the default. Compose state, so
 * every page follows a change.
 *
 * The pages read it through `plannerMission` (WdpScreen.kt): with a save's flight they are given the [Briefing] the PC
 * made of it ([CampFlight.briefing]), its waypoints ([CampFlight.route]) and the [seat], and the Planner works in the
 * save's own theater ([theater]), which may not be the one Falcon BMS is set to. Whether the pilot's cartridge places
 * the steerpoints is WDP's own question, asked as the flight is planned ([precision], [asksPrecision]). Kept for as
 * long as the app runs, like the pages ([WdpSession]); a lost link to the PC does not clear it.
 */
object PlannerMissionState {
    /** [BRIEFING] (the default) or [SAVE] */
    var source: String by mutableStateOf(BRIEFING)
    /**
     * The save's theater as its definition names it ("Korea KTO", "Hellas WCP"; the app's theater of the same name);
     * null = the one BMS is set to, i.e. the printed briefing's.
     */
    var theater: String? by mutableStateOf(null)
    /** the save and the flight in it, as the PC names them: what Populate from Planner and a TE's Save to DTC send */
    var ref: CampRef? by mutableStateOf(null)
    /** the save's kind: `CampKind.CAMPAIGN`, `TE` or `TRAINING` */
    var kind: String? by mutableStateOf(null)
    /**
     * The seat in the flight, 0-3 (lead, wing, element lead, element wing): whose designated targets the DataCard names.
     * The flight picker sets it; a check may set it directly.
     */
    var seat: Int by mutableIntStateOf(0)
    /** the flight as the PC read it from the save, with its route and a Briefing made from it */
    var flight: CampFlight? by mutableStateOf(null)
    /**
     * The pilot's answer to WDP's question "Did you save Precision STPT in the DTC for THIS flight in BMS?", asked when
     * a save's flight is planned ([FlightPicker.plan]; [asksPrecision] says when). True (Yes): each steerpoint at the
     * cartridge's position, and at the mission file's where the cartridge's slot is empty. False (No, the default
     * answer, and the answer when nothing is asked): every steerpoint at the mission file's position, none of the
     * cartridge's. Null: not asked (the printed briefing, or a check that sets this state itself). The pages get it as
     * [WdpMission.precision].
     */
    var precision: Boolean? by mutableStateOf(null)

    /** the save as the Open mission list described it (its times, campaign clock and name), when it was opened from there */
    var file: CampFile? by mutableStateOf(null)
    /**
     * The sentences the PC gave about the save and this flight (R3-CAM §4.5): another theater, older than the printed
     * briefing, another flight than the briefed one, already flown, a mission file for another flight, more waypoints
     * than the cartridge holds. The identity strip shows them as notice chips.
     */
    var notes: List<String> by mutableStateOf(emptyList())
    /** Counts every change of source, flight or seat made here, so a view can tell "a new pick" from "the same one". */
    var changes: Int by mutableIntStateOf(0)

    const val BRIEFING = "briefing"
    const val SAVE = "save"

    /** The seats of a flight, in the words the flight picker and the identity strip use (WDP's `SelPilotSeat`). */
    val SEATS = listOf("Lead", "Wing", "Element lead", "Element wing")

    val fromSave: Boolean get() = source == SAVE

    /**
     * Plans [flight] of the save [ref] from [seat] (0-3). [file] is the row the Open mission list showed, when there was
     * one; [theater] the save's theater-definition name; [precision] the answer to the Precision STPT question. All of
     * it changes at once, so the pages see one new mission.
     */
    fun plan(theater: String, ref: CampRef, flight: CampFlight, seat: Int, file: CampFile? = null, precision: Boolean? = null, adopted: Boolean = false) {
        // another flight than the one planned (Open mission… or Pick a flight): the opened mission starts with clean
        // lines and PPTs when the PC's setting says so (PlannerLeftovers.planned); the same flight again (Reload from
        // BMS, a seat changed) keeps them
        val another = this.source != SAVE || this.flight == null ||
            !(this.theater.equals(theater.trim(), true) && this.ref?.file.equals(ref.file, true) &&
                this.flight?.row?.callsign.equals(flight.row.callsign, true) && this.flight?.row?.number == flight.row.number)
        Snapshot.withMutableSnapshot {
            this.theater = theater.trim()
            this.ref = ref
            this.flight = flight
            this.seat = seat.coerceIn(0, (flight.row.count - 1).coerceIn(0, 3))
            this.file = file
            this.precision = precision
            this.kind = file?.kind?.takeIf { it.isNotEmpty() } ?: kindOf(ref.file)
            this.notes = flight.notes
            this.source = SAVE
            changes++
        }
        // (-1: BMS's files have not been read yet, so what is printed now is told by the first reading, printedSince)
        openedOver = if (MissionLink.bmsFiles.value == null) -1L else PlannerLeftovers.printedNow()
        // what Settings → Auto load last mission on startup opens again
        PlannerSettings.rememberLast(ref, this.seat)
        // taken from the PC (PlannerShared, 1.4.2): the device that planned it already had the PC clean what it cleans,
        // and the flight is the PC's already
        if (adopted) return
        // what the Planner saved into the cartridge for another flight and is still there: asked about once
        PlannerLeftovers.planned(clean = another)
        PlannerSync.changed(PlannerSync.FLIGHT, strong = true)
    }

    /**
     * What every device plans from, as the PC keeps it ([PlannerSync.FLIGHT], 1.4.2): the source, the save and flight
     * as the PC names them, the seat and the Precision STPT answer. Never the flight's data: a device reads that from
     * the PC itself ([adoptShared]).
     */
    @kotlinx.serialization.Serializable
    class Shared(
        val source: String = BRIEFING,
        val theater: String? = null,
        val ref: CampRef? = null,
        val seat: Int = 0,
        val precision: Boolean? = null,
        val file: CampFile? = null,
    )

    /** This device's [Shared], as JSON. */
    fun sharedValue(): String = com.bmscompanion.app.data.Repo.json.encodeToString(
        Shared.serializer(),
        if (fromSave && ref != null) Shared(SAVE, theater, ref, seat, precision, file) else Shared(),
    )

    /**
     * Takes another device's [Shared] ([v]): the printed briefing again, or that save's flight read from the PC and
     * planned from the same seat with the same answer — never asking the Precision STPT question again, never asking
     * the PC to clean what it cleaned when the flight was first planned. False when the flight could not be read.
     */
    suspend fun adoptShared(v: String): Boolean {
        val s = runCatching { com.bmscompanion.app.data.Repo.json.decodeFromString(Shared.serializer(), v) }.getOrNull() ?: return false
        val r = s.ref
        if (s.source != SAVE || r == null) {
            if (fromSave) backToBriefing(share = false)
            return true
        }
        val f = flight
        if (fromSave && f != null && ref == r && theater.equals(s.theater ?: r.theater, true) && seat == s.seat && precision == s.precision) return true
        val read = runCatching { MissionLink.campaignFlight(r) }.getOrNull()?.value ?: return false
        plan(s.theater ?: r.theater, r, read, s.seat, s.file, s.precision, adopted = true)
        return true
    }

    /** The time of BMS's printed briefing when the flight was opened here: a later one is a PRINT since then. */
    private var openedOver = 0L

    /**
     * BMS printed **another flight's** briefing since this save's flight was opened: that flight's callsign, else null.
     * The Planner keeps the flight it has until another is opened, so its kneeboard pages would be the earlier mission's.
     */
    fun printedSince(data: MissionData?): String? {
        if (flight == null || !fromSave) return null
        if (data == null) return null
        if (openedOver < 0) openedOver = data.briefingModified ?: 0L
        val at = data.briefingModified ?: return null
        if (at <= openedOver) return null
        val printed = PlannerLeftovers.printedFlight(data) ?: return null
        val open = PlannerLeftovers.openFlight() ?: return null
        return printed.callsign.takeIf { !open.sameFlight(printed) }
    }

    /** **Back to BMS briefing**: the Planner plans the printed briefing and the cartridge again. */
    fun backToBriefing(share: Boolean = true) {
        Snapshot.withMutableSnapshot {
            source = BRIEFING
            theater = null
            ref = null
            flight = null
            kind = null
            seat = 0
            file = null
            precision = null
            notes = emptyList()
            changes++
        }
        if (share) PlannerSync.changed(PlannerSync.FLIGHT, strong = true)
    }

    /**
     * Whether planning [flight] of a save of [kind] asks the Precision STPT question, as WDP's `SelectNewFlight` does
     * (`cntDataCard.cs` l.40486-40497): a campaign (`.cam`) always; a TE or a training mission only when its mission file
     * (`<save>.ini`) is beside it — or when the PC does not say (an older PC). What is not asked is planned as WDP's No:
     * from the mission file.
     */
    fun asksPrecision(kind: String?, flight: CampFlight): Boolean {
        if (kind == CampKind.CAMPAIGN) return true
        val ini = flight.missionIni ?: return true
        return ini.matches || ini.modified > 0L || ini.reason?.startsWith("There is no mission file") != true
    }

    /**
     * WDP's question word for word (`cntDataCard.SelectNewFlight`): a campaign's with "DEFAULT ANSWER SHOULD BE: NO!", a
     * TE's with "If you are not sure, choose NO."; [callsign] is the flight's ("Satan7"), [path] the save's full path.
     */
    fun precisionQuestion(campaign: Boolean, callsign: String, path: String): String =
        "Did you save Precision STPT in the DTC for THIS flight in BMS?\n(flight callsign: $callsign)\n\n" +
            (if (campaign) "DEFAULT ANSWER SHOULD BE: NO!\n\nIf you answer YES, Precision STPT data from the DTC is used.\n"
            else "If you are not sure, choose NO.\n\nIf you answer YES, the STPT data from the DTC is used.\n") +
            "If you answer NO, the STPT data from the mission file (.tac/.cam) is used.\n\n" + path

    /** The question's title and answers, as WDP's `MessageBox` (Yes, No), No the default. */
    const val PRECISION_TITLE = "Question"
    const val YES = "Yes"
    const val NO = "No"

    /**
     * Whether the pilot's cartridge places steerpoints in a save of theater [saveTheater]: only when that is the theater
     * Falcon BMS is set to ([bmsTheater], the registry's), since the cartridge is made for BMS's mission there. A save
     * of another theater (Hellas WCP while BMS is on Korea KTO) would otherwise be planned against Korea's recon targets
     * at Korea's feet, which in Hellas land in the sea. True when either is unknown.
     */
    fun cartridgeApplies(saveTheater: String?, bmsTheater: String? = MissionLink.info.value?.bms?.theater): Boolean =
        saveTheater.isNullOrBlank() || bmsTheater.isNullOrBlank() || same(saveTheater, bmsTheater)

    /**
     * [data] as a save's flight is planned from it ([saveTheater]: the save's theater, by default the one planned now).
     * In a save of another theater than BMS's ([cartridgeApplies] false) the cartridge's positions — steerpoints, the
     * second target bank and weapon targets — are left out of the mission; its presets, codes, programs and everything
     * else stay. Anything else is [data] as it is.
     */
    fun missionData(
        data: MissionData?,
        saveTheater: String? = theater.takeIf { fromSave },
        bmsTheater: String? = MissionLink.info.value?.bms?.theater,
    ): MissionData? {
        val d = data?.dtc ?: return data
        if (cartridgeApplies(saveTheater, bmsTheater)) return data
        return data.copy(dtc = d.copy(steerpoints = emptyList(), open = emptyList(), weaponTargets = emptyList()))
    }

    /** Two theater names are the same theater: letters and digits only, any case (BMS pads some names with spaces). */
    private fun same(a: String, b: String): Boolean {
        fun key(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
        return key(a) == key(b)
    }

    /** "Cyborg6, Lead: Auto Save.cam (Korea KTO)", or null while the briefing is the source. */
    val label: String?
        get() {
            val f = flight ?: return null
            if (!fromSave) return null
            val r = ref
            return "${f.row.callsign}, ${SEATS.getOrElse(seat) { "Lead" }}" + (r?.let { ": ${it.file} (${it.theater})" } ?: "")
        }

    /** The kind of save a file name says (`.cam` campaign, `.tac` TE, `.trn` training). */
    fun kindOf(fileName: String): String? = when (fileName.substringAfterLast('.', "").lowercase()) {
        "cam" -> CampKind.CAMPAIGN
        "tac" -> CampKind.TE
        "trn" -> CampKind.TRAINING
        else -> null
    }
}
