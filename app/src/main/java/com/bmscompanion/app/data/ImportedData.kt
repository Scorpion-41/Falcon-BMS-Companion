package com.bmscompanion.app.data

import kotlinx.serialization.Serializable

/**
 * Theaters imported on the BMS PC from the pilot's own install (after 1.4.4; the PC's `ImportedTheaters`), laid over
 * the data the app ships. One set of rules for every platform (the PC's Repo, Android's Repo, and the PC answering the
 * browser), so a theater looks the same everywhere:
 * - **the bundled data always wins**: an imported theater whose id the bundled index has is left out, and an imported
 *   catalogue row never changes a bundled one — it only adds the imported theater where the bundled row has none;
 * - imported entries come after the bundled ones, in the order the PC lists them (a new aircraft beside its family);
 *   no bundled entry moves.
 *
 * Pure Kotlin (the browser build compiles it).
 */
object ImportedData {
    /** The bundled index with the imported theaters appended. */
    fun mergeIndex(bundled: DataIndex, imported: List<Theater>): DataIndex {
        if (imported.isEmpty()) return bundled
        val have = bundled.theaters.mapTo(HashSet()) { it.id }
        val add = imported.filter { it.id !in have }.distinctBy { it.id }.map { it.copy(imported = true) }
        return if (add.isEmpty()) bundled else bundled.copy(theaters = bundled.theaters + add)
    }

    /**
     * An imported theater's aircraft added: a key the bundled list has gains the imported variants — a variant equal to
     * a bundled one (same figures, gun and stations) only adds the theater to it — and its picture where the bundled
     * row has none; a new key is appended.
     */
    fun mergeAircraft(bundled: List<Aircraft>, extra: List<Aircraft>): List<Aircraft> {
        if (extra.isEmpty()) return bundled
        val out = bundled.toMutableList()
        val at = HashMap<String, Int>().also { m -> out.forEachIndexed { i, a -> m[a.key] = i } }
        for (a in extra) {
            val i = at[a.key]
            if (i == null) {
                // beside its family (the lists are grouped by family title), else at the end
                val after = out.indexOfLast { it.familyTitle == a.familyTitle && a.familyTitle.isNotBlank() }
                if (after < 0) { at[a.key] = out.size; out += a }
                else { out.add(after + 1, a); at.clear(); out.forEachIndexed { k, x -> at[x.key] = k } }
                continue
            }
            val cur = out[i]
            val variants = cur.variants.toMutableList()
            for (v in a.variants) {
                val same = variants.indexOfFirst { it.spec == v.spec && it.gun == v.gun && it.stations == v.stations }
                if (same >= 0) variants[same] = variants[same].let { o -> o.copy(theaters = (o.theaters + v.theaters).distinct()) }
                else variants += v
            }
            // a picture only where the bundled row has none, as the extractor gives a later theater's link (reference.mjs):
            // a picture is the aircraft's, not a variant's, so it shows in every theater flying it, as a bundled one does
            out[i] = if (cur.pic == null && a.pic != null) cur.copy(variants = variants, pic = a.pic, tacref = cur.tacref ?: a.tacref)
                else cur.copy(variants = variants)
        }
        return out
    }

    /** An imported theater's stores added: a known key gains the theater and its carriers; a new key is appended. */
    fun mergeWeapons(bundled: List<Weapon>, extra: List<Weapon>): List<Weapon> {
        if (extra.isEmpty()) return bundled
        val out = bundled.toMutableList()
        val at = HashMap<String, Int>().also { m -> out.forEachIndexed { i, w -> m[w.key] = i } }
        for (w in extra) {
            val i = at[w.key]
            if (i == null) { at[w.key] = out.size; out += w; continue }
            val cur = out[i]
            out[i] = cur.copy(theaters = (cur.theaters + w.theaters).distinct(), carriedBy = (cur.carriedBy + w.carriedBy).distinct())
        }
        return out
    }

    /** An imported theater's encyclopedia entries added: a known key gains the theater; a new key is appended. */
    fun mergeEncyclopedia(bundled: List<EncyEntry>, extra: List<EncyEntry>): List<EncyEntry> {
        if (extra.isEmpty()) return bundled
        val out = bundled.toMutableList()
        val at = HashMap<String, Int>().also { m -> out.forEachIndexed { i, e -> m[e.key] = i } }
        for (e in extra) {
            val i = at[e.key]
            if (i == null) { at[e.key] = out.size; out += e; continue }
            out[i] = out[i].let { c -> c.copy(theaters = (c.theaters + e.theaters).distinct()) }
        }
        return out
    }
}

/**
 * What the PC has imported (`GET /api/theaters/imported`): each theater's index entry and the data files that go with
 * it, so a device can show the theaters and fetch their files (`GET /api/theaters/file?path=`). [stamp] changes whenever
 * an import is made, removed or rebuilt.
 */
@Serializable
data class ImportedList(
    val stamp: String = "",
    val theaters: List<ImportedTheaterInfo> = emptyList(),
)

@Serializable
data class ImportedTheaterInfo(
    val entry: Theater,
    /** every file of the theater, relative to the assets root (`data/…`, `maps/…`, `img/…`), with its size */
    val files: List<ImportedFile> = emptyList(),
    /** the catalogue rows the theater adds (merged with [ImportedData]) */
    val catalog: Boolean = false,
)

/** [mtime]: the file's time on the PC (ms), so a rebuilt file of the same size is fetched again */
@Serializable
data class ImportedFile(val path: String, val size: Long = 0, val mtime: Long = 0)
