package com.bmscompanion.desktop.importer.ex

import com.bmscompanion.app.data.Aircraft
import com.bmscompanion.app.data.EncyEntry
import com.bmscompanion.app.data.ImportedData
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.Weapon
import com.bmscompanion.desktop.importer.ImportLog
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File

/**
 * Developer check `--importparity-catalog <BMS folder, or - for BMSC_IMPORT_BMS> <outDir> [ids]`: for each bundled
 * theater T, T's catalogue rows built by the importer ([ExReference]) are merged with `ImportedData`'s own rules into
 * the bundled lists with T taken out, and the result must be the bundled lists again (every row, every variant, every
 * theater and carrier; the order of a row's theaters and variants, and of rows `ImportedData` appends, aside). Rows
 * whose first theater is T are also compared field by field. Pictures: every picture T's rows name that the app
 * ships is compared with the shipped WebP (the source as the importer reads it, and its own WebP), all `__` ones and
 * fifty more per theater; a picture a row names that the app neither ships nor replaced by a photograph fails.
 *
 * A difference only in `pic` where the bundled row shows a photograph is allowed and counted: `photos.json` gives
 * photographs to rows by key, which an import never needs (the bundled row of that key wins).
 *
 * Read only: the BMS folder is only read; fragments go under [outDir] (`<id>/aircraft.json` …) with the report.
 */
object ExCatalogCheck {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false }
    private val enc = Json { encodeDefaults = true }
    /**
     * Shipped pictures known not to match the source they are named for: the extractor writes a picture only when its
     * file is missing (`writePictures`), so a TacRef picture BMS changed after it was first converted stays as it was.
     * Allowed in the picture check, named in the report.
     */
    private val STALE_SHIPPED = mapOf(
        "cn235" to "img/tacref/cn235.webp is the Falklands' CN235.tga; Hellas' own (the first source, changed since) was never re-converted",
    )

    fun run(bmsArg: String?, outDir: File, ids: String?): String {
        val root = File(System.getenv("BMSC_IMPORT_BMS")?.takeIf { bmsArg.isNullOrBlank() || bmsArg == "-" } ?: bmsArg ?: return "FAIL: no BMS folder\n")
        if (!File(root, "Data").isDirectory) return "FAIL: $root has no Data folder\n"
        val log = ImportLog(root)
        log.stage("catalog parity")
        val bms = ExBms(root, log)
        val only = ids?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
        val ref = ExCatalogRef.bundled()
        val index = Repo::class.java.classLoader.getResourceAsStream("data/index.json")!!.use { Json.parseToJsonElement(it.readBytes().decodeToString()) as JsonObject }
        val order = HashMap<String, Int>(); val counts = HashMap<String, Int>()
        (index["theaters"] as JsonArray).forEachIndexed { i, t ->
            val o = t as JsonObject
            val id = (o["id"] as JsonPrimitive).content
            order[id] = i
            (o["aircraftCount"] as? JsonPrimitive)?.content?.toDoubleOrNull()?.let { counts[id] = it.toInt() }
        }
        fun ordered(l: List<String>) = l.distinct().sortedBy { order[it] ?: Int.MAX_VALUE }

        val report = StringBuilder()
        report.appendLine("bundled: ${ref.aircraft.size} aircraft, ${ref.weapons.size} stores, ${ref.ency.size} entries")
        // the carriers as the bundled rows' own variants say (a sanity check of the inverse below)
        val carriersAll = carriers(ref.aircraft)
        val carrierSlips = ref.weapons.count { w -> w.carriedBy.toSet() != (carriersAll[w.key] ?: emptySet<String>()) }
        report.appendLine("carriedBy worked out from the variants: ${ref.weapons.size - carrierSlips} of ${ref.weapons.size} stores agree${if (carrierSlips > 0) " (CHECK)" else ""}")
        val started = System.currentTimeMillis()
        var peak = 0L
        var failures = 0
        val theaters = ExTheaters.load(bms)
        for (th in theaters) {
            if (only != null && th.id !in only) continue
            if (th.id !in order) { report.appendLine("${th.id}: not a bundled theater, skipped"); continue }
            val t0 = System.currentTimeMillis()
            val res = try { ExReference.build(th, ref, log) } catch (e: Throwable) {
                report.appendLine("FAIL ${th.id}: ${e.javaClass.simpleName}: ${e.message}"); failures++; continue
            } ?: continue
            val dir = File(outDir, th.id).also { it.mkdirs() }
            File(dir, "aircraft.json").writeText(ExJson.pretty(ExReference.listJson(res.aircraft)))
            File(dir, "weapons.json").writeText(ExJson.pretty(ExReference.listJson(res.weapons)))
            File(dir, "encyclopedia.json").writeText(ExJson.pretty(ExReference.listJson(res.encyclopedia)))
            val fa = json.decodeFromString(ListSerializer(Aircraft.serializer()), ExJson.stringify(ExReference.listJson(res.aircraft)))
            val fw = json.decodeFromString(ListSerializer(Weapon.serializer()), ExJson.stringify(ExReference.listJson(res.weapons)))
            val fe = json.decodeFromString(ListSerializer(EncyEntry.serializer()), ExJson.stringify(ExReference.listJson(res.encyclopedia)))

            // ---- the bundled lists without T
            val t = th.id
            val minusA = ref.aircraft.mapNotNull { a ->
                val v = a.variants.map { it.copy(theaters = it.theaters.filter { x -> x != t }) }.filter { it.theaters.isNotEmpty() }
                if (v.isEmpty()) null else a.copy(variants = v)
            }
            val carriersMinus = carriers(minusA)
            val minusW = ref.weapons.mapNotNull { w ->
                val ts = w.theaters.filter { it != t }
                if (ts.isEmpty()) null else w.copy(theaters = ts, carriedBy = w.carriedBy.filter { it in (carriersMinus[w.key] ?: emptySet<String>()) })
            }
            val minusE = ref.ency.mapNotNull { e -> e.theaters.filter { it != t }.takeIf { it.isNotEmpty() }?.let { e.copy(theaters = it) } }

            val mA = ImportedData.mergeAircraft(minusA, fa)
            val mW = ImportedData.mergeWeapons(minusW, fw)
            val mE = ImportedData.mergeEncyclopedia(minusE, fe)

            val lines = ArrayList<String>()
            var photo = 0
            fun normA(a: Aircraft) = a.copy(variants = a.variants.map { it.copy(theaters = ordered(it.theaters)) }.sortedBy { enc.encodeToString(com.bmscompanion.app.data.AircraftVariant.serializer(), it) })
            fun normW(w: Weapon) = w.copy(theaters = ordered(w.theaters), carriedBy = w.carriedBy.distinct().sorted())
            fun normE(e: EncyEntry) = e.copy(theaters = ordered(e.theaters))
            fun <T> compare(what: String, merged: List<T>, bundled: List<T>, key: (T) -> String, norm: (T) -> T, pic: (T) -> String?, noPic: (T) -> T): Int {
                var bad = 0
                val m = merged.associateBy(key); val b = bundled.associateBy(key)
                for (k in b.keys - m.keys) { bad++; if (bad <= 8) lines += "  $what $k: missing after the merge" }
                for (k in m.keys - b.keys) { bad++; if (bad <= 8) lines += "  $what $k: not in the bundled list" }
                for ((k, bv) in b) {
                    val mv = m[k] ?: continue
                    val x = norm(mv); val y = norm(bv)
                    if (x == y) continue
                    if (noPic(x) == noPic(y) && pic(y)?.startsWith("ph-") == true) { photo++; continue }
                    bad++
                    if (bad <= 8) lines += "  $what $k differs:\n    merged  ${diffText(x, y, true)}\n    bundled ${diffText(x, y, false)}"
                }
                return bad
            }
            val badA = compare("aircraft", mA, ref.aircraft, { it.key }, ::normA, { it.pic }, { it.copy(pic = null) })
            val badW = compare("store", mW, ref.weapons, { it.key }, ::normW, { it.pic }, { it.copy(pic = null) })
            val badE = compare("entry", mE, ref.ency, { it.key }, ::normE, { it.pic }, { it.copy(pic = null) })
            val appended = (mA.size - minusA.size) + (mW.size - minusW.size) + (mE.size - minusE.size)

            // ---- rows whose first theater is T, field by field (the merge keeps the bundled row's fields otherwise)
            var firstBad = 0; var firstRows = 0
            fun first(ts: List<String>) = ordered(ts).firstOrNull() == t
            for (w in fw) {
                val b = ref.weaponsByKey[w.key] ?: continue
                if (!first(b.theaters)) continue
                firstRows++
                val x = w.copy(theaters = emptyList(), carriedBy = emptyList()); val y = b.copy(theaters = emptyList(), carriedBy = emptyList())
                if (x == y) continue
                if (x.copy(pic = null) == y.copy(pic = null) && y.pic?.startsWith("ph-") == true) { photo++; continue }
                firstBad++; if (firstBad <= 8) lines += "  first-theater store ${w.key}: ${diffText(x, y, true)} | bundled ${diffText(x, y, false)}"
            }
            for (a in fa) {
                val b = ref.aircraftByKey[a.key] ?: continue
                if (!first(b.variants.flatMap { it.theaters })) continue
                // the first theater's variant came first: the row's fields are its, except that a later theater linking the
                // aircraft to a TacRef entry gives its picture and link where the first had no linked picture (a same-nation
                // picture is chosen only after every theater)
                firstRows++
                var x = a.copy(variants = emptyList()); val y = b.copy(variants = emptyList())
                if (x.pic == null || x.tacref == null) x = x.copy(pic = y.pic, tacref = x.tacref ?: y.tacref)
                if (x == y) continue
                if (x.copy(pic = null) == y.copy(pic = null) && y.pic?.startsWith("ph-") == true) { photo++; continue }
                firstBad++; if (firstBad <= 8) lines += "  first-theater aircraft ${a.key}: ${diffText(x, y, true)} | bundled ${diffText(x, y, false)}"
            }
            for (e in fe) {
                val b = ref.encyByKey[e.key] ?: continue
                if (!first(b.theaters)) continue
                firstRows++
                val x = e.copy(theaters = emptyList()); val y = b.copy(theaters = emptyList())
                if (x == y) continue
                if (x.copy(pic = null) == y.copy(pic = null) && y.pic?.startsWith("ph-") == true) { photo++; continue }
                firstBad++; if (firstBad <= 8) lines += "  first-theater entry ${e.key}: ${diffText(x, y, true)} | bundled ${diffText(x, y, false)}"
            }

            // ---- pictures
            var picBad = 0; var picChecked = 0; var worst = 0.0; var worstWebp = 0.0
            val ids = res.sources.keys.filter { ref.shipped(it) }
            val step = maxOf(1, ids.count { "__" !in it } / 50)
            val sample = ids.filterIndexed { i, id -> "__" in id || i % step == 0 }
            for (id in sample) {
                val src = res.sources.getValue(id)
                val ours = ExImages.readTga(src)?.let(ExImages::flatten)
                val shipped = ref.pictureBytes(id)?.let(ExImages::decode)
                val mine = ours?.let(ExImages::webp)?.let(ExImages::decode)
                val d1 = if (ours != null && shipped != null) ExImages.meanDiff(ours, shipped) else null
                val d2 = if (mine != null && shipped != null) ExImages.meanDiff(mine, shipped) else null
                picChecked++
                if (id in STALE_SHIPPED && (d1 == null || d1 > ExImages.SAME_PICTURE_MAX_DIFF)) { lines += "  picture $id: stale in the app, allowed (${STALE_SHIPPED[id]})"; continue }
                if (d1 == null || d2 == null || d1 > ExImages.SAME_PICTURE_MAX_DIFF || d2 > ExImages.SAME_PICTURE_MAX_DIFF) {
                    picBad++; if (picBad <= 8) lines += "  picture $id ($src): source ${d1?.let { "%.2f".format(it) } ?: "-"}, our WebP ${d2?.let { "%.2f".format(it) } ?: "-"}"
                } else { worst = maxOf(worst, d1); worstWebp = maxOf(worstWebp, d2) }
            }
            // a picture a row shows must ship (or be a photograph)
            val unshipped = (res.aircraft + res.weapons + res.encyclopedia).mapNotNull { (it["pic"] as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
                .map { it.lowercase() }.filter { !it.startsWith("ph-") && !ref.shipped(it) }.distinct()
            if (unshipped.isNotEmpty()) { picBad += unshipped.size; lines += "  pictures shown but not shipped: ${unshipped.take(12).joinToString(" ")}" }
            val separate = res.compared.filter { it.value == null || it.value!! > ExImages.SAME_PICTURE_MAX_DIFF }.keys

            val countOk = counts[t] == res.aircraftCount
            val bad = badA + badW + badE + firstBad + picBad + (if (countOk) 0 else 1)
            if (bad > 0) failures++
            val rt = Runtime.getRuntime()
            peak = maxOf(peak, rt.totalMemory() - rt.freeMemory())
            report.appendLine(
                (if (bad > 0) "FAIL " else "") + "$t: ${fa.size} aircraft, ${fw.size} stores, ${fe.size} entries; merge-back " +
                    "${if (badA + badW + badE == 0) "equal" else "aircraft $badA, stores $badW, entries $badE differ"} ($appended appended, $photo photo-only); " +
                    "first-theater rows $firstRows, ${if (firstBad == 0) "equal" else "$firstBad differ"}; aircraftCount ${res.aircraftCount}${if (countOk) "" else " (bundled ${counts[t]})"}; " +
                    "pictures ${res.sources.size} named, $picChecked compared (worst source ${"%.2f".format(worst)}, our WebP ${"%.2f".format(worstWebp)}), $picBad bad, " +
                    "differing from the shipped WebP of their name ${separate.size}${if (separate.isNotEmpty()) " [${separate.joinToString(" ")}]" else ""}; " +
                    "${System.currentTimeMillis() - t0} ms, heap ${(rt.totalMemory() - rt.freeMemory()) / 1_048_576} MB",
            )
            lines.forEach { report.appendLine(it) }
        }
        report.appendLine("total ${(System.currentTimeMillis() - started) / 1000} s, peak heap seen ${peak / 1_048_576} MB, max heap ${Runtime.getRuntime().maxMemory() / 1_048_576} MB; ${if (failures == 0) "all equal" else "$failures theater(s) FAIL"}")
        log.stage("end")
        File(outDir, "import-log.txt").writeText(log.text("--importparity-catalog"))
        return report.toString()
    }

    /** store key → the aircraft carrying it, from the aircraft's variants (stations and gun) */
    private fun carriers(list: List<Aircraft>): Map<String, Set<String>> {
        val out = HashMap<String, HashSet<String>>()
        for (a in list) for (v in a.variants) {
            if (v.theaters.isEmpty()) continue
            for (s in v.stations) for (w in s.weapons) out.getOrPut(w.key) { HashSet() } += a.key
            v.gun?.let { out.getOrPut(it.weapon) { HashSet() } += a.key }
        }
        return out
    }

    /** The first differing field of two rows, for the report: [left] the first's value, else the second's. */
    private fun diffText(x: Any?, y: Any?, left: Boolean): String {
        val a = x.toString(); val b = y.toString()
        var i = 0
        while (i < a.length && i < b.length && a[i] == b[i]) i++
        val from = maxOf(0, i - 60)
        val s = if (left) a else b
        return "…" + s.substring(minOf(from, s.length), minOf(s.length, i + 140))
    }
}
