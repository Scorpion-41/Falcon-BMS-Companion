package com.bmscompanion.desktop.bridge

import com.bmscompanion.app.data.Repo
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Settings of the part of BMS Companion that reads Falcon BMS and serves devices, in %APPDATA%\BMS Companion\bridge-settings.json
 * (the same file and keys the earlier separate bridge used, so existing settings carry over).
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class BridgeSettings(
    val Port: Int = 47474,
    /**
     * The **active** Falcon BMS folder (1.4.1: the install chosen in the list, [Installs]); null = the registry's newest
     * install, as it always was. A folder that is gone is not used (the registry's then is).
     */
    val BmsDirOverride: String? = null,
    /**
     * The Falcon BMS folders the pilot added to the list of installs (1.4.1, Setup → Falcon BMS installs, [Installs]),
     * and the labels given to any install, the registry's too (a row whose path is a registry install only names it).
     * The registry's installs are found by themselves and are not kept here.
     */
    val BmsInstalls: List<BmsInstallSetting> = emptyList(),
    /** UOAF's kneeboard exporter, a separate download (looked for in Tools\\html_brief_win). Null means "the default place". */
    val KneeboardExporterDir: String? = null,
    /**
     * The folder holding `WeaponDeliveryPlanner.exe`. Null means "look in the usual places".
     *
     * WDP is not shipped with BMS and installs nowhere in particular, so the guess is only a convenience; this is
     * the answer. Nothing in that folder is ever written — the app starts the tool and shows its window.
     */
    val WeaponPlannerDir: String? = null,
    /**
     * The Planner's DataCards folder (WDP's Settings → DataCard directory, its `Setup.ini` `[Main] DatacardDir`): where
     * Load/Backup DataCard, Save/Load Codewords and Package Timing, Cards Directory and the plan pictures open. Null
     * (or blank) means the default, `DataCards` in the Planner's own folder inside the BMS install
     * (`<BMS>\User\BMS Companion Planner\DataCards`). Read and set from any device through `/api/files/planner`.
     */
    val PlannerDataCardDir: String? = null,
    /** Screenshot folder when it isn't the one BMS reports (rarely needed). */
    val PicturesDirOverride: String? = null,
    /**
     * Make the briefing pages of the cockpit kneeboard whenever the briefing is printed ([PageMaker]). **On**: pressing
     * PRINT is the moment they ought to appear, and it is what every page of this program says happens. (Up to 1.5.0 it
     * was stored under the second name.)
     */
    @JsonNames("AutoEzBoardsOnPrint")
    val PagesOnPrint: Boolean = true,
    /** The look of those pages, the pilot's choice on the Kneeboards page of any device: a `BriefDesign` id. */
    val BriefDesign: String = com.bmscompanion.app.data.mission.BriefDesign.DEFAULT.id,
    /** Dark paper, chosen by hand. */
    val BriefDark: Boolean = false,
    /** Dark paper by itself when the mission is flown at night (`NightFlight`), whatever [BriefDark] says. */
    val BriefNightAuto: Boolean = true,
    /** The F-16's kneeboard page they are written on, both knees; the F-15C's right leg gets this page and the next. */
    val BriefPage: Int = 1,
    /**
     * The page numbers they were written on, per kneeboard folder (theaters have their own, or share one): when the pilot
     * moves them, each folder's old page gets BMS's own picture back the next time pages are made there ([PageMaker.tidy]).
     */
    val BriefPagesAt: Map<String, List<Int>> = emptyMap(),
    val TacviewEnabled: Boolean = true,
    val TacviewHost: String = "127.0.0.1",
    val TacviewPort: Int = 42674,
    val TacviewPassword: String = "",
    /**
     * Whether hostile contacts from the live feed leave the PC (`/api/contacts`): **off** unless the pilot turns it on
     * (any Setup page, `POST /api/contacts/hostiles`), so the app is no cheat — the enemy is what the briefing and the
     * cockpit show. Set off once for everyone by step 3 of [migrate]. See `HostileContacts`.
     */
    val ShowHostiles: Boolean = false,
    /**
     * Opt-in (after 1.4.4, Setup → Opt-in features): the pen button on the VR boards, which switches OpenKneeboard
     * between drawing its doodles and pressing the board. Off: the boards never touch OpenKneeboard's cursor mode.
     */
    val VrBoardPen: Boolean = false,
    /** Opt-in (after 1.4.4): the pilot's ICP keys typing into the wind triangle ([IcpInput]); [IcpBindings] what presses each. */
    val IcpKeysOn: Boolean = false,
    val IcpBindings: List<com.bmscompanion.app.data.mission.IcpBinding> = emptyList(),
    /** What each VR board shows. Null until the pilot opens the VR board page, which starts from the defaults. */
    val Boards: com.bmscompanion.app.data.mission.BoardConfig? = null,
    /**
     * Where the Mission section's data comes from, on every device: `"briefing"` (**BMS briefing mode**, Falcon BMS's
     * printed briefing and the cartridge — the default, and the app as it always was) or `"wdp"` (**Planner mode**, the
     * snapshot the Planner's Populate from Planner took). See [MissionSource]; `MissionMode` has the words.
     */
    val MissionSource: String = com.bmscompanion.app.data.mission.MissionMode.BRIEFING,
    /** When [MissionSource] was last switched (ms since 1970); 0 = never. */
    val MissionSourceSince: Long = 0,
    /**
     * Delete Falcon BMS's old debug logs (`*_xlog.txt` and the same sessions' `*_xlog_*.csv`) to the Recycle Bin, at
     * program start and when a new log starts. **Off** unless the pilot turns it on (Setup, the radio log card); never
     * the newest session's, never anything else in the folder ([RadioLog.plan]).
     */
    val RadioLogCleanup: Boolean = false,
    /** how many sessions to keep, or days when [RadioLogKeepDays] */
    val RadioLogKeep: Int = 5,
    val RadioLogKeepDays: Boolean = false,
    /**
     * **Start each opened mission with clean lines, PPTs and Open 1/2 steerpoints** (1.3.9, the Planner's Settings window; `GET`/`POST /api/planner/settings`):
     * when the Planner plans another flight (Open mission… or Pick a flight), every HSD line and PPT goes from the
     * cartridge and from the campaign mission file BMS's LOAD reads for that flight, whoever made them
     * ([ModeSwitchReset.cleanOpened]; never in a TE or a training). Since 1.4.1 only a mirror of [OpenedLeftovers]
     * (true exactly when it is `clean`), kept for an older build that reads this file; [OpenedLeftovers] decides.
     */
    val CleanOpenedMission: Boolean = false,
    /**
     * The opened mission's leftovers (1.4.1): `"ask"` (not chosen yet — the Planner asks the first time it would clean,
     * and the answer is written here; a new install, and everyone once by step 5 of [migrate]), `"clean"` (the clean
     * start above) or `"keep"` (nothing cleaned at Open mission…, and the lines, PPTs and Open 1/2 steerpoints the
     * Planner saved are kept at a new mission and a switch of mode too: [CartridgeStore.resetForSwitch]'s `keepCarried`).
     * `PlannerPcSettings.ASK`/`CLEAN`/`KEEP`; set with [withOpenedLeftovers], which keeps the mirror right.
     */
    val OpenedLeftovers: String = com.bmscompanion.app.data.mission.PlannerPcSettings.ASK,
    /**
     * How far the stored file has been brought forward. See [migrate].
     *
     * Every setting is written to disk, defaults included, so a default that changes later never reaches anyone who
     * has run the program once. This is the number that lets a changed default be applied exactly once.
     */
    val SettingsVersion: Int = CURRENT,
) {
    companion object {
        private val file get() = File(Repo.settingsFolder, "bridge-settings.json")
        private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true; explicitNulls = true }

        /** The settings layout this build writes. Bump it when a default changes and add the step to [migrate]. */
        const val CURRENT = 7

        fun load(): BridgeSettings = runCatching {
            val text = file.readText()
            val s = json.decodeFromString(serializer(), text)
            // A file from before the number existed has no SettingsVersion, and decoding one gives the default —
            // this build's — which would skip every step. Such a file is layout 0.
            val numbered = runCatching { "SettingsVersion" in json.parseToJsonElement(text).jsonObject }.getOrDefault(true)
            migrate(if (numbered) s else s.copy(SettingsVersion = 0))
        }.getOrElse {
            if (file.exists()) BridgeLog.warn("Settings load failed: ${it.message}")
            BridgeSettings()
        }

        /**
         * Brings a stored file forward, once, one step at a time: each step runs only for a file older than it.
         *
         * 1: **kneeboards on PRINT.** It is on for a new install and every page in the program says PRINT produces
         *    them, but it was off to begin with and that off was written into everyone's file as a default rather
         *    than as a choice. Turned on once; a pilot who turns it off afterwards keeps it off.
         * 2: **the Mission section's source** (1.3.8). Everyone who had the program before starts in BMS briefing mode —
         *    the printed briefing, exactly as it was — whatever the file holds; Planner mode is a choice made on the page.
         * 3: **hostile contacts off** (1.3.8). The live feed's enemy is no longer shown unless the pilot turns
         *    [ShowHostiles] on; set off once whatever the file holds, and a pilot who turns it on afterwards keeps it on.
         * 4: **start each opened mission with clean lines, PPTs and Open 1/2 steerpoints** (1.3.9). [CleanOpenedMission] set on once whatever the file
         *    holds; a pilot who turns it off afterwards (the Planner's Settings) keeps it off.
         * 5: **ask once about the opened mission's leftovers** (1.4.1). The silent clean start of layout 4 surprised a
         *    pilot whose campaign PPTs went at every Open mission…, so [OpenedLeftovers] is set to `"ask"` once whatever
         *    the file holds: the Planner asks the next time it would clean, and the answer is the setting from then on.
         * 6: **the list of installs** (1.4.1). A BMS folder set by hand before ([BmsDirOverride]) is put in [BmsInstalls]
         *    once, so it stays in the list after the pilot switches to another install; it stays the active one.
         * 7: **the app's own briefing pages** (1.5.1): no other program makes them any more, so the folder of the one that
         *    did is dropped; whether PRINT makes them is kept as the pilot had it, and the briefing's mode has its new name.
         */
        internal fun migrate(s: BridgeSettings): BridgeSettings = migrate(s, save = true)

        /** [migrate], writing the file only when [save] (the check brings a settings object forward without a disk). */
        internal fun migrate(s: BridgeSettings, save: Boolean): BridgeSettings {
            if (s.SettingsVersion >= CURRENT) return s
            var next = s
            if (next.SettingsVersion < 1) {
                next = next.copy(PagesOnPrint = true, SettingsVersion = 1)
                BridgeLog.info("Settings brought forward to 1: kneeboards are now generated when the briefing is printed")
            }
            if (next.SettingsVersion < 2) {
                next = next.copy(MissionSource = com.bmscompanion.app.data.mission.MissionMode.BRIEFING, MissionSourceSince = 0, SettingsVersion = 2)
                BridgeLog.info("Settings brought forward to 2: the Mission section is in BMS briefing mode (the printed briefing)")
            }
            if (next.SettingsVersion < 3) {
                next = next.copy(ShowHostiles = false, SettingsVersion = 3)
                BridgeLog.info("Settings brought forward to 3: hostile contacts from the live feed are off (Setup turns them on)")
            }
            if (next.SettingsVersion < 4) {
                next = next.copy(CleanOpenedMission = true, SettingsVersion = 4)
                BridgeLog.info("Settings brought forward to 4: each opened mission starts with clean lines, PPTs and Open 1/2 steerpoints (the Planner's Settings turn it off)")
            }
            if (next.SettingsVersion < 5) {
                next = next.withOpenedLeftovers(com.bmscompanion.app.data.mission.PlannerPcSettings.ASK).copy(SettingsVersion = 5)
                BridgeLog.info("Settings brought forward to 5: the Planner asks once whether an opened mission starts with clean lines, PPTs and Open 1/2 steerpoints")
            }
            if (next.SettingsVersion < 6) {
                next = next.withOverrideListed().copy(SettingsVersion = 6)
                BridgeLog.info("Settings brought forward to 6: the BMS folder set by hand is in the list of installs")
            }
            if (next.SettingsVersion < 7) {
                next = next.copy(MissionSource = com.bmscompanion.app.data.mission.MissionMode.of(next.MissionSource) ?: com.bmscompanion.app.data.mission.MissionMode.BRIEFING, SettingsVersion = 7)
                BridgeLog.info("Settings brought forward to 7: BMS Companion makes the briefing's kneeboard pages itself")
            }
            next = next.copy(SettingsVersion = CURRENT)
            if (save) next.save()
            return next
        }
    }

    /** The opened mission's leftovers as `PlannerPcSettings.ASK`/`CLEAN`/`KEEP` (anything else is read as ask). */
    val leftoversChoice: String get() = choiceOf(OpenedLeftovers)

    /** Sets [OpenedLeftovers] to [choice] (ask, clean or keep) and [CleanOpenedMission], its mirror for an older build. */
    fun withOpenedLeftovers(choice: String): BridgeSettings {
        val c = choiceOf(choice)
        return copy(OpenedLeftovers = c, CleanOpenedMission = c == com.bmscompanion.app.data.mission.PlannerPcSettings.CLEAN)
    }

    /** [BmsDirOverride] put in [BmsInstalls] when it names a folder the list does not have yet (step 6 of [migrate]). */
    fun withOverrideListed(): BridgeSettings {
        val p = BmsDirOverride?.trim()?.trimEnd('\\', '/')?.takeIf { it.isNotEmpty() } ?: return this
        if (BmsInstalls.any { it.path.trim().trimEnd('\\', '/').equals(p, ignoreCase = true) }) return this
        return copy(BmsInstalls = BmsInstalls + BmsInstallSetting(path = p))
    }

    private fun choiceOf(s: String): String = s.trim().lowercase().takeIf {
        it == com.bmscompanion.app.data.mission.PlannerPcSettings.CLEAN || it == com.bmscompanion.app.data.mission.PlannerPcSettings.KEEP
    } ?: com.bmscompanion.app.data.mission.PlannerPcSettings.ASK

    fun save() {
        runCatching {
            file.parentFile.mkdirs()
            val tmp = File(file.parentFile, "bridge-settings.json.tmp")
            tmp.writeText(json.encodeToString(serializer(), this))
            // over the old one in one step: deleting it first left a moment with no settings at all
            try {
                java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }
        }.onFailure { BridgeLog.warn("Settings save failed: ${it.message}") }
    }
}

/** A Falcon BMS folder in the pilot's list of installs ([BridgeSettings.BmsInstalls]), with the name given to it. */
@Serializable
data class BmsInstallSetting(val path: String = "", val label: String? = null)

/** Recent activity shown in the server page (last 300 lines). */
object BridgeLog {
    private val lines = ArrayDeque<String>()
    private val time = DateTimeFormatter.ofPattern("HH:mm:ss")

    fun info(msg: String) = add("INFO", msg)
    fun warn(msg: String) = add("WARN", msg)

    @Synchronized private fun add(level: String, msg: String) {
        lines.addLast("${LocalTime.now().format(time)} $level $msg")
        while (lines.size > 300) lines.removeFirst()
    }

    @Synchronized fun snapshot(): List<String> = lines.toList()
}
