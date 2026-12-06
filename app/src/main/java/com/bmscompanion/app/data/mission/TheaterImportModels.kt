package com.bmscompanion.app.data.mission

import kotlinx.serialization.Serializable

/**
 * Importing a theater the app does not ship (after 1.4.4; Setup → Theaters, `GET /api/theaters/import`): every theater
 * of the BMS PC's `theater.lst` with what the app has for it, and the import running now, if any. The PC builds the
 * data from the pilot's own Falcon BMS install (read only) into its own folder; nothing is downloaded and nothing of
 * the BMS folder changes.
 */
@Serializable
data class TheaterImportState(
    val theaters: List<ImportCandidate> = emptyList(),
    val job: ImportProgress? = null,
    /** why nothing can be imported (no Falcon BMS found), or null */
    val note: String? = null,
)

@Serializable
data class ImportCandidate(
    val name: String,
    /** the app's theater id */
    val id: String,
    /** [BUILT_IN], [IMPORTED], [CHANGED] (imported, and its files changed since), [IMPORTABLE] or [UNAVAILABLE] */
    val status: String,
    /** why it cannot be imported, or what changed since the import */
    val why: String? = null,
    /** BMS is set to this theater now */
    val current: Boolean = false,
    /** the bundled theater whose terrain it flies (its maps are that theater's), or null */
    val sharesTerrainWith: String? = null,
    val importedAt: String? = null,
    val sizeBytes: Long = 0,
    /** each stage's outcome in a few words ("ok", "783 of 783 fields", "borders left out: …") */
    val stages: Map<String, String> = emptyMap(),
    /** "verified", "fitted" or "unverified" */
    val georef: String? = null,
) {
    companion object {
        const val BUILT_IN = "built-in"
        const val IMPORTED = "imported"
        const val CHANGED = "changed"
        const val IMPORTABLE = "importable"
        const val UNAVAILABLE = "unavailable"
    }
}

@Serializable
data class ImportProgress(
    val theater: String,
    val running: Boolean,
    /** the stage now ("Airports", "Map pictures", …) */
    val stage: String = "",
    /** stages done and in all */
    val step: Int = 0,
    val steps: Int = 0,
    /** within the stage: items done and in all (0 when not counted) */
    val done: Int = 0,
    val total: Int = 0,
    /** the last thing it did, one line */
    val line: String = "",
    /** finished: true when every stage gave something, false when it stopped; null while running */
    val ok: Boolean? = null,
    /** why it stopped, or the stages that gave nothing */
    val error: String? = null,
    val startedAt: Long = 0,
    val endedAt: Long = 0,
    /** the whole import done, 0-100, each stage weighed by what it usually takes (1.4.5); -1 from an older PC */
    val percent: Int = -1,
    /** seconds since it started and about how many are left (-1 while too early to tell), on the PC's clock */
    val elapsedS: Int = 0,
    val leftS: Int = -1,
)

/** A plain answer of the PC: done ([ok]), and a path when it wrote a file. */
@Serializable
data class PcDone(val ok: Boolean = false, val path: String? = null)
