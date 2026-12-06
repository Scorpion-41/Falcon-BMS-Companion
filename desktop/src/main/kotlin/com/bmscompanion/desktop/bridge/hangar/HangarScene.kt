package com.bmscompanion.desktop.bridge.hangar

import com.bmscompanion.app.data.hangar.HangarFormat
import com.bmscompanion.app.data.hangar.HangarInfo
import com.bmscompanion.desktop.bridge.BmlModel
import com.bmscompanion.desktop.bridge.CampaignArchive
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * One aircraft put together as Falcon BMS shows it in the Hangar's scene ([build]): the airframe posed (parked, gear
 * down where [gearDown] proves the pose, else gear up), the stores of a loadout on their pylons and racks
 * (`AdvancedWeaponStation::AttachPylonBSP / AttachRackBSP / AttachWeaponBSP`), every triangle with its texture's place
 * in the atlas ([HangarAtlas]). Read only; nothing throws: a refusal is a sentence.
 */
object HangarScene {
    class Load(val n: Int, val key: String, val count: Int)

    /** `n:key:count,...` (a key holds no colon or comma). */
    fun parseLoads(s: String?): List<Load> = s.orEmpty().split(',').mapNotNull { part ->
        val bits = part.trim().split(':')
        if (bits.size < 2) return@mapNotNull null
        val n = bits[0].trim().toIntOrNull() ?: return@mapNotNull null
        val count = bits.getOrNull(2)?.trim()?.toIntOrNull() ?: 1
        Load(n, bits[1].trim(), count).takeIf { n in 1..15 && it.key.isNotEmpty() && count in 1..64 }
    }

    // ================================================================================================ pose

    /** Switches set on the ground (bit 0): canopy, gear, doors, holes, legs, the first serial decal, what BMS's preview sets. */
    private val PARKED_SWITCHES = listOf(5, 1, 2, 3, 4) + (14..22) + listOf(61, 10, 31)
    private val UP_SWITCHES = listOf(5, 10, 31, 61)
    private val GEAR_DOFS = setOf(19, 20, 21)
    private val GEAR_SWITCHES = setOf(1, 2, 3, 20, 21, 22)

    fun parked(m: BmlModel, mark: Boolean = false): BmlModel.Pose {
        val dofs = HashMap<Int, Float>()
        for (d in GEAR_DOFS) dofs[d] = 1.6f
        for (n in m.nodes) if (n is BmlModel.Dof && n.dof in 22..24) dofs[n.dof] = max(dofs[n.dof] ?: -Float.MAX_VALUE, max(n.min, n.max))
        return BmlModel.Pose(PARKED_SWITCHES.associateWith { 1 }, dofs,
            if (mark) GEAR_DOFS else emptySet(), if (mark) GEAR_SWITCHES else emptySet())
    }

    fun gearUp(): BmlModel.Pose = BmlModel.Pose(UP_SWITCHES.associateWith { 1 })

    private val gearCache = ConcurrentHashMap<String, Boolean>()

    /**
     * Whether the parked pose puts the gear where it belongs: the triangles under each gear DOF (19-21; else under
     * each gear switch) end at least a foot below everything else, so no leg folds into the fuselage.
     */
    fun gearDown(file: File, m: BmlModel): Boolean = gearCache.getOrPut(CampaignArchive.key(file)) {
        try {
            val out = BmlModel.MeshOut()
            m.mesh(parked(m, mark = true), out)
            var body = Float.MAX_VALUE
            val groups = HashMap<Int, Float>()
            for (t in 0 until out.triangles) {
                var y = Float.MAX_VALUE
                for (k in 0 until 3) y = min(y, out.pos.data[t * 9 + k * 3 + 1])
                val mk = out.triMark[t]
                if (mk < 0) body = min(body, y) else groups[mk] = min(groups[mk] ?: Float.MAX_VALUE, y)
            }
            val dofGroups = groups.filterKeys { it < 1000 }
            val checked = dofGroups.ifEmpty { groups }
            body < Float.MAX_VALUE && checked.isNotEmpty() && checked.values.all { it < body - 1f }
        } catch (_: Throwable) { false }
    }

    // ================================================================================================ info

    fun info(theater: String?, key: String): HangarInfo {
        fun no(why: String, name: String = "") = HangarInfo(aircraft = key, name = name, found = false, why = why)
        val (db, why) = HangarModels.db(theater)
        if (db == null) return no(why ?: "Falcon BMS's tables could not be read.")
        val ac = HangarModels.aircraft(db, key) ?: return no("There is no aircraft \"$key\" in ${db.theater?.name ?: "this theater"}.")
        val dir = ac.dir ?: return no("Falcon BMS has no 3-D model for the ${ac.name}.", ac.name)
        val lod = HangarModels.lod(dir, HangarModels.AIRFRAME_TRIANGLES) ?: return no("The ${ac.name}'s model folder has no model file.", ac.name)
        val m = HangarModels.model(lod.file) ?: return no("The ${ac.name}'s model could not be read (${HangarModels.lastError ?: "unknown"}).", ac.name)
        val slots = m.mesh(gearUp(), BmlModel.MeshOut())
        return HangarInfo(
            aircraft = key, name = ac.name, found = true, why = null,
            skins = HangarModels.sets(dir), model = ac.gfx, lod = lod.name, triangles = lod.triangles, bml = m.version,
            hardpoints = ac.hardpoints.keys.filter { slots.containsKey(it - 1) }.sorted(),
            gearDown = gearDown(lod.file, m),
        )
    }

    // ================================================================================================ the scene

    class Report {
        var aircraft = ""; var model = 0; var lod = ""; var triangles = 0; var bml = 0; var skins = 1; var gearDown = false
        val parts = ArrayList<String>()
        val notDrawn = ArrayList<String>()
        val notes = ArrayList<String>()
        /** each child model's level: "<name> Model_n (triangles)" */
        val levels = ArrayList<String>()
        val timings = LinkedHashMap<String, Long>()
        var atlasW = 0; var atlasH = 0; var atlasKey = ""
        var alphaTriangles = 0
    }

    class Result(val scene: HangarFormat.Scene?, val why: String?, val report: Report)

    private class PartBuild(val part: HangarFormat.Part, val materials: HangarModels.Materials, val store: Boolean)

    fun build(theater: String?, key: String, skin: Int, gear: Boolean, atlas: Int, loads: List<Load>): Result {
        val rep = Report()
        fun no(why: String) = Result(null, why, rep)
        return try {
            var t0 = System.nanoTime()
            fun lap(name: String) { val t = System.nanoTime(); rep.timings[name] = (t - t0) / 1_000_000; t0 = t }
            val (db, why) = HangarModels.db(theater)
            if (db == null) return no(why ?: "Falcon BMS's tables could not be read.")
            val ac = HangarModels.aircraft(db, key) ?: return no("There is no aircraft \"$key\" in ${db.theater?.name ?: "this theater"}.")
            rep.aircraft = ac.name
            val dir = ac.dir ?: return no("Falcon BMS has no 3-D model for the ${ac.name}.")
            val lod = HangarModels.lod(dir, HangarModels.AIRFRAME_TRIANGLES) ?: return no("The ${ac.name}'s model folder has no model file.")
            lap("tables")
            val m = HangarModels.model(lod.file) ?: return no("The ${ac.name}'s model could not be read (${HangarModels.lastError ?: "unknown"}).")
            lap("airframe read")
            val sets = HangarModels.sets(dir)
            val set = skin.coerceIn(0, sets - 1)
            rep.model = ac.gfx; rep.lod = lod.name; rep.bml = m.version; rep.skins = sets
            rep.gearDown = gearDown(lod.file, m)
            val pose = if (gear && rep.gearDown) parked(m) else gearUp()
            lap("gear check")

            val out = BmlModel.MeshOut()
            val parts = ArrayList<PartBuild>()
            fun part(p: HangarFormat.Part, mats: HangarModels.Materials, store: Boolean): Int {
                parts += PartBuild(p, mats, store); rep.parts += "${p.hardpoint}:${kindName(p.kind)} ${p.name}"
                return parts.size - 1
            }
            val airMats = HangarModels.materials(db, dir, lod.name, m, set)
            rep.notes += airMats.notes.map { "${ac.name}: $it" }
            out.tag = part(HangarFormat.Part(0, HangarFormat.PART_AIRFRAME, ac.name, ac.key), airMats, false)
            val acSlots = m.mesh(pose, out)
            lap("airframe mesh")

            // a child model: its level, its texture set (the aircraft's when it has that many), meshed in [outer]
            fun child(gfx: Int?, what: String, n: Int, kind: Int, name: String, storeKey: String, outer: List<BmlModel.Xf>): Map<Int, List<BmlModel.Xf>>? {
                val cdir = gfx?.let { db.modelDir(it) } ?: run { rep.notes += "$n: $what $name has no model folder"; return null }
                val clod = HangarModels.lod(cdir, HangarModels.STORE_TRIANGLES) ?: run { rep.notes += "$n: $what $name has no model file"; return null }
                val cm = HangarModels.model(clod.file) ?: run { rep.notes += "$n: $what $name: ${HangarModels.lastError}"; return null }
                rep.levels += "$name ${clod.name} of " + HangarModels.levels(cdir).joinToString(" ") { "${it.triangles}" }
                val csets = HangarModels.sets(cdir)
                val mats = HangarModels.materials(db, cdir, clod.name, cm, if (set < csets) set else 0)
                rep.notes += mats.notes.map { "$n: $name: $it" }
                out.tag = part(HangarFormat.Part(n, kind, name, storeKey), mats, true)
                return cm.mesh(BmlModel.Pose(), out, outer)
            }

            for (load in loads) {
                val s = HangarModels.store(db, ac, load.n, load.key, load.count)
                if (s.why != null) { rep.notDrawn += "${load.n}: ${load.key} x ${load.count}: ${s.why}"; continue }
                val acXf = acSlots[load.n - 1] ?: run { rep.notDrawn += "${load.n}: ${load.key}: the model has no slot ${load.n - 1}"; null } ?: continue
                val wct = db.int(db.wcd[s.wid], "CtIdx")
                val wGfx = wct?.let { db.gfx(it) }
                if (wGfx == null || db.modelDir(wGfx) == null) { rep.notDrawn += "${load.n}: ${s.name}: Falcon BMS has no model for it"; continue }
                val pylonSlots = if (s.pylonCt != 0) child(db.gfx(s.pylonCt), "pylon", load.n, HangarFormat.PART_PYLON, db.ctName(s.pylonCt), "", acXf) else null
                val rackOuter = pylonSlots?.get(0) ?: acXf
                val rackSlots = if (s.rackCt != 0) child(db.gfx(s.rackCt), "rack", load.n, HangarFormat.PART_RACK, db.ctName(s.rackCt), "", rackOuter) else null
                var drawn = 0
                for (i in 0 until load.count) {
                    val outer = when {
                        rackSlots != null -> {
                            val slot = s.loadOrder.getOrNull(i) ?: (s.stations - 1 - i)
                            rackSlots[slot] ?: run { rep.notDrawn += "${load.n}: ${s.name} #${i + 1}: rack ${db.ctName(s.rackCt)} has no slot $slot"; null }
                        }
                        pylonSlots != null -> pylonSlots[0] ?: acXf
                        else -> acXf
                    } ?: continue
                    if (child(wGfx, "store", load.n, HangarFormat.PART_STORE, s.name, load.key, outer) != null) drawn++
                }
                if (drawn == 0) rep.notDrawn += "${load.n}: ${s.name}: its model could not be read"
            }
            lap("stores mesh")
            val scene = assemble(out, parts, ac, acSlots, atlas, rep)
            lap("assemble + atlas layout")
            Result(scene, null, rep)
        } catch (e: Throwable) {
            no("The scene could not be put together (${e.message ?: e.javaClass.simpleName}).")
        }
    }

    private fun kindName(k: Int) = when (k) { 0 -> "airframe"; 1 -> "pylon"; 2 -> "rack"; else -> "store" }

    private fun assemble(out: BmlModel.MeshOut, parts: List<PartBuild>, ac: HangarModels.Aircraft, acSlots: Map<Int, List<BmlModel.Xf>>, atlas: Int, rep: Report): HangarFormat.Scene {
        // Lights off, engine off: what BMS adds on top of the scene (lights, lenses' glow, afterburner flame —
        // the emissive templates and version 1's additive states) adds nothing on a parked jet, so it is left out.
        // Drawn with the white tile they were bright white discs (the F-16CM-52's taxi light under the intake).
        val keep = IntArray(out.triangles)
        var n = 0
        var lightsOff = 0
        for (t in 0 until out.triangles) {
            val look = parts[out.triTag[t]].materials.lookOf(out.prims[out.triPrim[t]])
            if (look.flags and HangarFormat.TRI_ADDITIVE != 0) { lightsOff++; continue }
            keep[n++] = t
        }
        if (lightsOff > 0) rep.notes += "$lightsOff light and afterburner triangles left out (lights off)"
        val looks = arrayOfNulls<HangarModels.Look>(n)
        val textures = HashMap<File, Int>()
        val occlusion = HashMap<File, File>()
        val full = if (atlas >= 4096) 2048 else 1024
        val storeSize = full / 4
        for (i in 0 until n) {
            val t = keep[i]
            val pb = parts[out.triTag[t]]
            val look = pb.materials.lookOf(out.prims[out.triPrim[t]])
            looks[i] = look
            look.albedo?.let { f ->
                textures[f] = max(textures[f] ?: 0, if (pb.store) storeSize else full)
                look.ao?.let { a -> occlusion.putIfAbsent(f, a) }
            }
        }
        val layout = HangarAtlas.layout(textures, atlas, occlusion)
        rep.notes += layout.notes
        rep.atlasW = layout.width; rep.atlasH = layout.height; rep.atlasKey = layout.key

        val pos = FloatArray(n * 9)
        val nrm = FloatArray(n * 9)
        val uv = FloatArray(n * 6)
        val col = IntArray(n * 3)
        val src = FloatArray(n * 6)
        val triPart = ShortArray(n) { out.triTag[keep[it]].toShort() }
        val triFlags = ByteArray(n)
        for (i in 0 until n) {
            val t = keep[i]
            System.arraycopy(out.pos.data, t * 9, pos, i * 9, 9)
            System.arraycopy(out.nrm.data, t * 9, nrm, i * 9, 9)
            System.arraycopy(out.col, t * 3, col, i * 3, 3)
            System.arraycopy(out.uv.data, t * 6, src, i * 6, 6)
        }
        // a record whose uv is not a number (a few version 1 primitives): the texture's corner
        for (i in 0 until n * 6) if (!src[i].isFinite()) src[i] = 0f
        for (t in 0 until n) {
            val look = looks[t]!!
            triFlags[t] = look.flags.toByte()
            if (look.flags and HangarFormat.TRI_ALPHA != 0) rep.alphaTriangles++
            val cell = layout.cellOf(look.albedo)
            // one integer cell for all three: tiled, take it back to 0..1; else clamp
            val u0 = floor(src[t * 6]); val v0 = floor(src[t * 6 + 1])
            var same = true
            for (k in 1 until 3) if (floor(src[t * 6 + k * 2]) != u0 || floor(src[t * 6 + k * 2 + 1]) != v0) same = false
            for (k in 0 until 3) {
                var u = src[t * 6 + k * 2]; var v = src[t * 6 + k * 2 + 1]
                if (same) { u -= u0; v -= v0 } else { u = u.coerceIn(0f, 1f); v = v.coerceIn(0f, 1f) }
                if (cell.file == null) { u = 0.5f; v = 0.5f }
                uv[t * 6 + k * 2] = cell.u(u, layout.width)
                uv[t * 6 + k * 2 + 1] = cell.v(v, layout.height)
            }
            // a missing normal: the face's
            val b = t * 9
            if (nrm[b] == 0f && nrm[b + 1] == 0f && nrm[b + 2] == 0f) {
                val ax = pos[b + 3] - pos[b]; val ay = pos[b + 4] - pos[b + 1]; val az = pos[b + 5] - pos[b + 2]
                val bx = pos[b + 6] - pos[b]; val by = pos[b + 7] - pos[b + 1]; val bz = pos[b + 8] - pos[b + 2]
                var cx = ay * bz - az * by; var cy = az * bx - ax * bz; var cz = ax * by - ay * bx
                val l = sqrt(cx * cx + cy * cy + cz * cz)
                if (l > 1e-9f) { cx /= l; cy /= l; cz /= l }
                for (k in 0 until 3) { nrm[b + k * 3] = cx; nrm[b + k * 3 + 1] = cy; nrm[b + k * 3 + 2] = cz }
            }
        }
        // bounds of the whole scene
        var lo = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE)
        var hi = floatArrayOf(-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
        for (i in 0 until n * 3) for (k in 0 until 3) { lo[k] = min(lo[k], pos[i * 3 + k]); hi[k] = max(hi[k], pos[i * 3 + k]) }
        if (n == 0) { lo = floatArrayOf(0f, 0f, 0f); hi = floatArrayOf(0f, 0f, 0f) }
        val c = FloatArray(3) { (lo[it] + hi[it]) / 2 }
        var r2 = 0f
        for (i in 0 until n * 3) {
            val dx = pos[i * 3] - c[0]; val dy = pos[i * 3 + 1] - c[1]; val dz = pos[i * 3 + 2] - c[2]
            r2 = max(r2, dx * dx + dy * dy + dz * dz)
        }
        val hps = ac.hardpoints.keys.sorted().mapNotNull { hp ->
            val xf = acSlots[hp - 1] ?: return@mapNotNull null
            val v = FloatArray(3)
            BmlModel.placeStatic(xf, v)
            HangarFormat.Hardpoint(hp, v[0], v[1], v[2])
        }
        rep.triangles = n
        return HangarFormat.Scene(
            radius = max(sqrt(r2), 1f), cx = c[0], cy = c[1], cz = c[2],
            atlasKey = layout.key, atlasW = layout.width, atlasH = layout.height,
            parts = parts.map { it.part }, hardpoints = hps,
            triPart = triPart, triFlags = triFlags, pos = pos, nrm = nrm, uv = uv, color = col,
        )
    }
}
