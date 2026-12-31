package com.bmscompanion.desktop.bridge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.compose.rememberNavController
import com.bmscompanion.app.data.Platform
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.hangar.HangarClient
import com.bmscompanion.app.data.hangar.HangarFigures
import com.bmscompanion.app.data.hangar.HangarFormat
import com.bmscompanion.app.data.hangar.HangarInfo
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.data.wdp.PerformanceLoadout
import com.bmscompanion.app.ui.components.HangarCamera
import com.bmscompanion.app.ui.components.HangarMesh
import com.bmscompanion.app.ui.components.HangarView
import com.bmscompanion.app.ui.screens.HangarLoadoutPreview
import com.bmscompanion.app.ui.screens.HangarScreen
import com.bmscompanion.app.ui.screens.wdp.LoadoutInks
import com.bmscompanion.app.ui.theme.BmsTheme
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.desktop.SkiaMesh
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * `--hangarrender <out folder> [<BMS folder>]` — the Hangar's device side drawn headless:
 * (a) a scene built here (an aircraft-like model with pylons, stores, a double-sided tail, an alpha canopy and an
 * additive light; a closed box; two overlapping quads) through [HangarFormat]'s encode and decode, laid out by
 * [HangarMesh] and drawn by the PC's `Platform.drawMesh` ([SkiaMesh]) — culling (only faces towards the eye), the
 * painter's order, hit-testing, and the time a layout and a draw take at 30k and 60k triangles;
 * (b) the Hangar page at a phone's, a tablet's and a PC's size with a made-up PC answering and with none, and the
 * loadout preview of the Planner's window and the Briefing's card;
 * (c) with a BMS folder whose PC routes answer, the real f-16cm-52 with a loadout and the F-15C through the built-in
 * bridge (read only). PNGs and `hangarrender.txt` into the out folder.
 */
internal object HangarRender {
    private class Owner : LifecycleOwner, ViewModelStoreOwner {
        private val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
        override val viewModelStore = ViewModelStore()
    }

    // ================================================================ building a scene

    private class Floats(n: Int = 1024) {
        var a = FloatArray(n); var size = 0
        fun add(v: Float) { if (size == a.size) a = a.copyOf(a.size * 2); a[size++] = v }
        fun array() = a.copyOf(size)
    }

    private class Ints(n: Int = 1024) {
        var a = IntArray(n); var size = 0
        fun add(v: Int) { if (size == a.size) a = a.copyOf(a.size * 2); a[size++] = v }
        fun array() = a.copyOf(size)
    }

    private data class V(val x: Float, val y: Float, val z: Float) {
        operator fun plus(o: V) = V(x + o.x, y + o.y, z + o.z)
        operator fun minus(o: V) = V(x - o.x, y - o.y, z - o.z)
        operator fun times(k: Float) = V(x * k, y * k, z * k)
        fun dot(o: V) = x * o.x + y * o.y + z * o.z
        fun cross(o: V) = V(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
        fun len() = sqrt(dot(this))
        fun unit() = len().let { if (it < 1e-9f) this else this * (1f / it) }
    }

    /** An atlas region: u0, v0, u1, v1. */
    private class Region(val u0: Float, val v0: Float, val u1: Float, val v1: Float) {
        fun u(f: Float) = u0 + (u1 - u0) * f
        fun v(f: Float) = v0 + (v1 - v0) * f
    }

    private val SKIN = Region(0.02f, 0.02f, 0.48f, 0.48f)
    private val MISSILE = Region(0.52f, 0.02f, 0.98f, 0.48f)
    private val DARK = Region(0.02f, 0.52f, 0.48f, 0.98f)
    private val GLASS = Region(0.52f, 0.52f, 0.98f, 0.98f)

    private class Builder {
        val pos = Floats(); val nrm = Floats(); val uv = Floats(); val col = Ints(); val tp = Ints(); val tf = Ints()
        val parts = ArrayList<HangarFormat.Part>()
        val hardpoints = ArrayList<HangarFormat.Hardpoint>()

        fun part(hp: Int, kind: Int, name: String, key: String = ""): Int { parts += HangarFormat.Part(hp, kind, name, key); return parts.size - 1 }

        private fun vert(p: V, n: V, u: Float, v: Float, c: Int) {
            pos.add(p.x); pos.add(p.y); pos.add(p.z); nrm.add(n.x); nrm.add(n.y); nrm.add(n.z); uv.add(u); uv.add(v); col.add(c)
        }

        /** One triangle, its vertices as given (clockwise seen from the front: cross(b - a, c - a) is its outward normal). */
        fun tri(a: V, b: V, c: V, na: V, nb: V, nc: V, ua: Pair<Float, Float>, ub: Pair<Float, Float>, uc: Pair<Float, Float>, part: Int, flags: Int, color: Int) {
            vert(a, na, ua.first, ua.second, color); vert(b, nb, ub.first, ub.second, color); vert(c, nc, uc.first, uc.second, color)
            tp.add(part); tf.add(flags)
        }

        /** A flat quad [p] (four corners round it) facing [out]: its winding made to agree. */
        fun quad(p: List<V>, out: V, part: Int, flags: Int, color: Int, r: Region) {
            val q = if ((p[1] - p[0]).cross(p[2] - p[0]).dot(out) < 0f) listOf(p[0], p[3], p[2], p[1]) else p
            val uvs = listOf(r.u(0f) to r.v(0f), r.u(1f) to r.v(0f), r.u(1f) to r.v(1f), r.u(0f) to r.v(1f))
            val n = out.unit()
            tri(q[0], q[1], q[2], n, n, n, uvs[0], uvs[1], uvs[2], part, flags, color)
            tri(q[0], q[2], q[3], n, n, n, uvs[0], uvs[2], uvs[3], part, flags, color)
        }

        fun box(c: V, h: V, part: Int, color: Int, r: Region, flags: Int = 0) {
            for (axis in 0 until 3) for (s in listOf(-1f, 1f)) {
                val n = when (axis) { 0 -> V(s, 0f, 0f); 1 -> V(0f, s, 0f); else -> V(0f, 0f, s) }
                val u = when (axis) { 0 -> V(0f, h.y, 0f); 1 -> V(0f, 0f, h.z); else -> V(h.x, 0f, 0f) }
                val w = when (axis) { 0 -> V(0f, 0f, h.z); 1 -> V(h.x, 0f, 0f); else -> V(0f, h.y, 0f) }
                val f = c + V(n.x * h.x, n.y * h.y, n.z * h.z)
                quad(listOf(f - u - w, f - u + w, f + u + w, f + u - w), n, part, flags, color, r)
            }
        }

        /** An ellipsoid along z (nose forward), smooth normals, its triangles wound outward. */
        fun ellipsoid(c: V, rx: Float, ry: Float, rz: Float, rings: Int, segs: Int, part: Int, color: Int, r: Region, flags: Int = 0) {
            fun p(i: Int, j: Int): V {
                val th = PI * i / rings; val ph = 2 * PI * j / segs
                return c + V((rx * sin(th) * cos(ph)).toFloat(), (ry * sin(th) * sin(ph)).toFloat(), (rz * cos(th)).toFloat())
            }
            fun n(q: V): V { val d = q - c; return V(d.x / (rx * rx), d.y / (ry * ry), d.z / (rz * rz)).unit() }
            fun t(i: Int, j: Int) = r.u(j.toFloat() / segs) to r.v(i.toFloat() / rings)
            for (i in 0 until rings) for (j in 0 until segs) {
                val ids = listOf(i to j, i to j + 1, i + 1 to j + 1, i + 1 to j)
                for (tr in listOf(listOf(0, 1, 2), listOf(0, 2, 3))) {
                    var a = ids[tr[0]]; var b = ids[tr[1]]; var d = ids[tr[2]]
                    val pa = p(a.first, a.second); var pb = p(b.first, b.second); var pd = p(d.first, d.second)
                    val cr = (pb - pa).cross(pd - pa)
                    if (cr.len() < 1e-6f) continue
                    if (cr.dot((pa + pb + pd) * (1f / 3f) - c) < 0f) { val tb = b; b = d; d = tb; val tq = pb; pb = pd; pd = tq }
                    tri(pa, pb, pd, n(pa), n(pb), n(pd), t(a.first, a.second), t(b.first, b.second), t(d.first, d.second), part, flags, color)
                }
            }
        }

        fun scene(atlasKey: String, w: Int, h: Int): HangarFormat.Scene {
            val p = pos.array()
            var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var minZ = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
            for (i in 0 until p.size / 3) {
                minX = minOf(minX, p[i * 3]); maxX = maxOf(maxX, p[i * 3]); minY = minOf(minY, p[i * 3 + 1]); maxY = maxOf(maxY, p[i * 3 + 1])
                minZ = minOf(minZ, p[i * 3 + 2]); maxZ = maxOf(maxZ, p[i * 3 + 2])
            }
            val cx = (minX + maxX) / 2; val cy = (minY + maxY) / 2; val cz = (minZ + maxZ) / 2
            var rad = 0f
            for (i in 0 until p.size / 3) rad = maxOf(rad, V(p[i * 3] - cx, p[i * 3 + 1] - cy, p[i * 3 + 2] - cz).len())
            return HangarFormat.Scene(
                rad, cx, cy, cz, atlasKey, w, h, parts.toList(), hardpoints.toList(),
                ShortArray(tp.size) { tp.a[it].toShort() }, ByteArray(tf.size) { tf.a[it].toByte() }, p, nrm.array(), uv.array(), col.array(),
            )
        }
    }

    private const val ADDITIVE_MARK = 0xFFFF00FF.toInt()

    /** The made-up aircraft: a fuselage, wings, tail, canopy, a light, pylons and stores on hardpoints 1-8, hardpoint 9 empty. */
    private fun aircraft(): HangarFormat.Scene {
        val b = Builder()
        val air = b.part(0, HangarFormat.PART_AIRFRAME, "airframe")
        b.ellipsoid(V(0f, 0f, 0f), 2.6f, 2.4f, 24f, 24, 32, air, 0xFFFFFFFF.toInt(), SKIN)
        for (s in listOf(-1f, 1f)) {
            b.box(V(s * 8.6f, -0.2f, -2f), V(6.2f, 0.25f, 4.5f), air, 0xFFFFFFFF.toInt(), SKIN)
            // the tailplanes: one face, drawn from both sides
            b.quad(listOf(V(s * 2.4f, 0f, -16f), V(s * 8f, 0f, -19f), V(s * 8f, 0f, -22f), V(s * 2.4f, 0f, -22f)), V(0f, 1f, 0f), air, HangarFormat.TRI_DOUBLE, 0xFFFFFFFF.toInt(), SKIN)
        }
        b.quad(listOf(V(0f, 2.2f, -13f), V(0f, 10f, -18f), V(0f, 10f, -21f), V(0f, 2.2f, -23f)), V(1f, 0f, 0f), air, HangarFormat.TRI_DOUBLE, 0xFFFFFFFF.toInt(), SKIN)
        val glass = b.part(0, HangarFormat.PART_AIRFRAME, "canopy")
        b.ellipsoid(V(0f, 2.1f, 9f), 1.4f, 1.3f, 4.5f, 10, 16, glass, 0x99FFFFFF.toInt(), GLASS, HangarFormat.TRI_ALPHA)
        // a light, which a device leaves out: drawn, it would be a magenta triangle over the nose
        b.tri(V(0f, 6f, 20f), V(3f, 9f, 20f), V(-3f, 9f, 20f), V(0f, 0f, -1f), V(0f, 0f, -1f), V(0f, 0f, -1f), 0.6f to 0.6f, 0.7f to 0.6f, 0.6f to 0.7f, glass, HangarFormat.TRI_ADDITIVE, ADDITIVE_MARK)
        fun pylon(hp: Int, x: Float, y: Float) {
            val p = b.part(hp, HangarFormat.PART_PYLON, "pylon $hp")
            b.box(V(x, y - 0.55f, -1f), V(0.25f, 0.55f, 2.2f), p, 0xFFB8B8B8.toInt(), DARK)
        }
        fun store(hp: Int, key: String, x: Float, y: Float, r: Float, len: Float, region: Region) {
            val p = b.part(hp, HangarFormat.PART_STORE, key.uppercase(), key)
            b.ellipsoid(V(x, y - r, -0.5f), r, r, len, 10, 14, p, 0xFFFFFFFF.toInt(), region)
        }
        val wingBottom = -0.45f
        store(1, "aim-9x", -15.1f, 0.1f, 0.3f, 4.8f, MISSILE)
        for ((hp, x) in listOf(2 to -12f, 8 to 12f)) { pylon(hp, x, wingBottom); store(hp, "aim-120c", x, wingBottom - 1.1f, 0.35f, 6f, MISSILE) }
        for ((hp, x) in listOf(3 to -7.5f, 7 to 7.5f)) { pylon(hp, x, wingBottom); store(hp, "mk-84", x, wingBottom - 1.1f, 0.8f, 5.5f, DARK) }
        pylon(5, 0f, -2.3f); store(5, "fuel-tank-300", 0f, -3.4f, 1.1f, 6.5f, DARK)
        for ((hp, x, y) in listOf(Triple(1, -15.1f, 0f), Triple(2, -12f, wingBottom), Triple(3, -7.5f, wingBottom), Triple(5, 0f, -2.3f),
            Triple(7, 7.5f, wingBottom), Triple(8, 12f, wingBottom), Triple(9, 15.1f, 0f))) b.hardpoints += HangarFormat.Hardpoint(hp, x, y, -0.5f)
        return b.scene("synthetic-1", 256, 256)
    }

    /** One closed box: what culling may show of it is the faces towards the eye, and only those. */
    private fun closedBox(): HangarFormat.Scene {
        val b = Builder()
        b.box(V(0f, 0f, 0f), V(3f, 2f, 5f), b.part(0, HangarFormat.PART_AIRFRAME, "box"), 0xFFFFFFFF.toInt(), SKIN)
        return b.scene("synthetic-1", 256, 256)
    }

    /** Two quads facing an eye behind (yaw 0), the near one (hardpoint 3) over the far one (hardpoint 7). */
    private fun overlap(): HangarFormat.Scene {
        val b = Builder()
        val near = b.part(3, HangarFormat.PART_STORE, "near", "near")
        val far = b.part(7, HangarFormat.PART_STORE, "far", "far")
        // the far one listed last, so only the depth order can put it underneath
        b.quad(listOf(V(-3f, -3f, -5f), V(-3f, 3f, -5f), V(3f, 3f, -5f), V(3f, -3f, -5f)), V(0f, 0f, -1f), near, 0, 0xFFFF0000.toInt(), SKIN)
        b.quad(listOf(V(-1f, -5f, 5f), V(-1f, 5f, 5f), V(5f, 5f, 5f), V(5f, -5f, 5f)), V(0f, 0f, -1f), far, 0, 0xFF0000FF.toInt(), SKIN)
        return b.scene("synthetic-1", 256, 256)
    }

    /** A smooth body of about [triangles] triangles, for the timing. */
    private fun heavy(triangles: Int): HangarFormat.Scene {
        val b = Builder()
        val rings = sqrt(triangles / 3.0).toInt().coerceAtLeast(8)
        val segs = (triangles / (2.0 * rings)).toInt().coerceAtLeast(8)
        b.ellipsoid(V(0f, 0f, 0f), 6f, 4f, 22f, rings, segs, b.part(0, HangarFormat.PART_AIRFRAME, "body"), 0xFFFFFFFF.toInt(), SKIN)
        return b.scene("synthetic-1", 256, 256)
    }

    /** The made-up atlas: panelled grey skin, a white missile with a red band, a dark checker, pale blue glass. */
    private fun atlasPng(): ByteArray {
        val s = org.jetbrains.skia.Surface.makeRasterN32Premul(256, 256)
        val c = s.canvas
        val p = org.jetbrains.skia.Paint()
        fun rect(x: Float, y: Float, w: Float, h: Float, col: Int) { p.color = col; c.drawRect(org.jetbrains.skia.Rect.makeXYWH(x, y, w, h), p) }
        rect(0f, 0f, 128f, 128f, 0xFF9AA3AD.toInt())
        for (i in 0 until 8) { rect(i * 16f, 0f, 1f, 128f, 0xFF6E7781.toInt()); rect(0f, i * 16f, 128f, 1f, 0xFF6E7781.toInt()) }
        rect(128f, 0f, 128f, 128f, 0xFFF2F2F2.toInt()); rect(128f, 40f, 128f, 14f, 0xFFC0392B.toInt()); rect(128f, 90f, 128f, 6f, 0xFFE0B020.toInt())
        for (i in 0 until 8) for (j in 0 until 8) rect(i * 16f, 128f + j * 16f, 16f, 16f, if ((i + j) % 2 == 0) 0xFF5A6068.toInt() else 0xFF7C848D.toInt())
        rect(128f, 128f, 128f, 128f, 0xFF9FC4E8.toInt())
        return s.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes
    }

    // ================================================================ the checks

    fun run(out: File, bms: File?): String = buildString {
        out.mkdirs()
        Platform.encodePng = { com.bmscompanion.desktop.skiaPng(it) }
        Platform.decodeImage = { com.bmscompanion.desktop.skiaDecode(it) }
        Platform.nowMillis = { System.currentTimeMillis() }
        Platform.drawMesh = SkiaMesh::draw
        Platform.imageFromArgb = SkiaMesh::imageFromArgb
        org.jetbrains.skia.Surface.makeRasterN32Premul(1, 1).close()
        kotlinx.coroutines.runBlocking { Repo.index() }
        val atlasBytes = atlasPng()
        val atlas = com.bmscompanion.desktop.skiaDecode(atlasBytes)!!

        appendLine("== (a) a scene built here")
        val built = aircraft()
        val bytes = HangarFormat.encode(built)
        val ac = HangarFormat.decode(bytes)
        if (ac == null) { appendLine("FAIL: the encoded scene does not decode"); return@buildString }
        roundTrip(built, ac, bytes.size)
        cullCheck("closed box", closedBox(), listOf(0.4f to 0.3f, 2.2f to -0.5f, 4.0f to 1.1f, 5.5f to 0.0f))
        cullCheck("aircraft", ac, listOf(HangarCamera.DEFAULT_YAW to HangarCamera.DEFAULT_PITCH, 0.7f to -0.4f, (PI / 2).toFloat() to 0.9f))
        sortCheck(ac)
        overlapCheck(atlas)
        hitCheck(ac)
        // pictures of the made-up aircraft through the composable, as every device draws it
        val cams = listOf(
            Triple("synthetic-default", HangarCamera.DEFAULT_YAW to HangarCamera.DEFAULT_PITCH, 3),
            Triple("synthetic-below-front", (PI * 0.15).toFloat() to -0.45f, 0),
            Triple("synthetic-above-side", (PI * 0.5).toFloat() to 0.95f, 9),
        )
        for ((name, cam, sel) in cams) {
            val camera = HangarCamera().apply { yaw = cam.first; pitch = cam.second }
            shot(out, name, 900, 560, 1f, frames = 4) { HangarView(ac, atlas, Modifier.fillMaxSize(), camera, sel) {} }
        }
        timing(out, atlas, 30_000)
        timing(out, atlas, 60_000)

        appendLine()
        appendLine("== (b) the Hangar page")
        val info = HangarInfo(aircraft = "f-16cm-52", name = "F-16CM-52", found = true, skins = 3, model = 1, lod = "LOD0",
            triangles = ac.triangles, bml = 2, hardpoints = listOf(1, 2, 3, 5, 7, 8, 9), gearDown = true)
        val infoJson = Repo.json.encodeToString(HangarInfo.serializer(), info).encodeToByteArray()
        val fakePc: suspend (String) -> ByteArray? = { path ->
            when {
                path.startsWith("/api/hangar/info") -> infoJson
                path.startsWith("/api/hangar/scene") -> bytes
                path.startsWith("/api/hangar/atlas") -> atlasBytes
                path.startsWith("/api/info") -> "{}".encodeToByteArray()
                else -> null
            }
        }
        val asked = ArrayList<String>()
        val keepFetch = HangarClient.fetch
        val load = pageLoad()
        // the previews' OPEN IN HANGAR link (AppRoot sets the real one)
        com.bmscompanion.app.ui.screens.HangarEntry.opener = { a, l, _, _ -> appendLine("(opened the Hangar on $a with $l)") }
        appendLine("the page's loadout: $load")
        try {
            HangarClient.fetch = { p -> synchronized(asked) { asked += p }; fakePc(p) }
            for ((name, w, h, d) in listOf(Shot("phone", 400, 800, 2f), Shot("tablet", 1280, 800, 1.5f), Shot("pc", 1600, 1000, 1f))) {
                shot(out, "page-$name-pc", w, h, d, frames = 60) { HangarScreen(rememberNavController(), "f-16cm-52", load) }
            }
            // as the Command section's flight opens it: another theater's file, the jet's second paint, the way back
            shot(out, "page-pc-linked", 1280, 720, 1f, frames = 60) { HangarScreen(rememberNavController(), "f-16cm-52", load, "balkans", 1) }
            if (synchronized(asked) { asked.none { it.startsWith("/api/hangar/scene") && "theater=balkans" in it } }) appendLine("FAIL: a link's theater was not asked for")
            val scenes = asked.filter { it.startsWith("/api/hangar/scene") }
            appendLine("asked of the made-up PC: ${asked.count { it.startsWith("/api/hangar/info") }} info, ${scenes.size} scenes, ${asked.count { it.startsWith("/api/hangar/atlas") }} atlases")
            appendLine("   atlas sizes asked: ${scenes.map { Regex("atlas=(\\d+)").find(it)?.groupValues?.get(1) }.distinct()}")
            if (scenes.isNotEmpty() && scenes.none { it.contains("load=") && it.substringAfter("load=").isNotEmpty() })
                appendLine("FAIL: the scene was asked for without the loadout")
            // the loadout preview of the Planner's window (paper-white) and the Briefing's card (dark)
            val lo = previewLoadout(load)
            if (lo != null) {
                shot(out, "preview-window-pc", 1000, 560, 1f, frames = 60, bg = Color.White) {
                    HangarLoadoutPreview(Repo.selectedTheater.value, "f-16cm-52", lo, 0, 0, Modifier.fillMaxSize())
                }
                shot(out, "preview-card-pc", 620, 310, 1.5f, frames = 60) {
                    HangarLoadoutPreview(Repo.selectedTheater.value, "f-16cm-52", lo, 0, 0, Modifier.fillMaxSize(), inks = LoadoutInks.DARK)
                }
            }
            HangarClient.fetch = { null }
            for ((name, w, h, d) in listOf(Shot("phone", 400, 800, 2f), Shot("tablet", 1280, 800, 1.5f), Shot("pc", 1600, 1000, 1f))) {
                shot(out, "page-$name-nopc", w, h, d, frames = 30) { HangarScreen(rememberNavController(), "f-16cm-52", load) }
            }
            shot(out, "page-pc-nopc-f15c", 1600, 1000, 1f, frames = 30) { HangarScreen(rememberNavController(), "f-15c", "") }
            if (lo != null) shot(out, "preview-window-nopc", 1000, 560, 1f, frames = 30, bg = Color.White) {
                HangarLoadoutPreview(Repo.selectedTheater.value, "f-16cm-52", lo, 0, 0, Modifier.fillMaxSize())
            }
        } finally {
            HangarClient.fetch = keepFetch
        }

        appendLine()
        appendLine("== (c) a real BMS folder through the built-in bridge")
        if (bms == null) { appendLine("skipped: no BMS folder given"); return@buildString }
        Bridge.startForCheck()
        Bridge.update { it.copy(BmsDirOverride = bms.path, PagesOnPrint = false) }
        MissionLink.useThisPc()
        val theater = Repo.selectedTheater.value
        val probe = get(HangarClient.infoPath(theater, "f-16cm-52"))
        val probeInfo = runCatching { Repo.json.decodeFromString(HangarInfo.serializer(), probe.body.toString(Charsets.UTF_8)) }.getOrNull()
        if (probe.status != 200 || probeInfo == null) {
            appendLine("skipped: the PC's /api/hangar/info answers ${probe.status} (${probe.body.toString(Charsets.UTF_8).take(200)})")
            return@buildString
        }
        for ((key, ld) in listOf("f-16cm-52" to load, "f-15c" to "")) {
            val r = get(HangarClient.infoPath(theater, key))
            appendLine("$key info: ${r.status} ${r.body.toString(Charsets.UTF_8).take(400)}")
            val t0 = System.nanoTime()
            val sc = get(HangarClient.scenePath(theater, key, 0, true, 2048, ld))
            val dt = (System.nanoTime() - t0) / 1e6
            val s = if (sc.status == 200) HangarFormat.decode(sc.body) else null
            if (s == null) { appendLine("FAIL: $key scene: ${sc.status} ${sc.body.toString(Charsets.UTF_8).take(300)}"); continue }
            appendLine("$key scene: ${sc.body.size / 1024} KB in ${"%.0f".format(dt)} ms, ${s.triangles} triangles, ${s.parts.size} parts, hardpoints ${s.hardpoints.map { it.n }}, radius ${"%.1f".format(s.radius)} ft")
            windingAgreement(key, s)
            val atlasResp = get(HangarClient.atlasPath(s.atlasKey))
            val atlasImg = if (atlasResp.status == 200) com.bmscompanion.desktop.skiaDecode(atlasResp.body) else null
            appendLine("   atlas: ${atlasResp.status}, ${atlasResp.body.size / 1024} KB, ${atlasImg?.width ?: 0} x ${atlasImg?.height ?: 0}")
            stillCheck(out, key, s, atlasImg)
            val mesh = HangarMesh(s)
            for (yaw in listOf(0.3f, 1.9f, 3.6f)) { mesh.render(1600f, 1000f, yaw, 0.3f, 1f, 0f, 0f, 2048, 2048, 0) }
            appendLine("   layout at 1600 x 1000: ${"%.1f".format(mesh.lastMs)} ms (${mesh.drawn} drawn, ${mesh.culled} culled)")
            for ((name, w, h, d) in listOf(Shot("phone", 400, 800, 2f), Shot("pc", 1600, 1000, 1f))) {
                shot(out, "real-$key-$name", w, h, d, frames = 140) { HangarScreen(rememberNavController(), key, ld) }
            }
        }
    }

    /**
     * The still ([HangarStill]) of a real scene at a PC's and a phone's pixel size, timed; for the PC size the moving
     * view's picture (the painter's order through `drawMesh`) and the still side by side, whole and cropped round the
     * canopy (the alpha triangles' extent), into `still-<key>-*.png`.
     */
    private fun StringBuilder.stillCheck(out: File, key: String, s: HangarFormat.Scene, atlas: androidx.compose.ui.graphics.ImageBitmap?) {
        val t0 = System.nanoTime()
        val texels = atlas?.let { kotlinx.coroutines.runBlocking { com.bmscompanion.app.ui.components.HangarTexels.read(it) } }
        appendLine("   atlas pixels for the still: ${texels?.w ?: 0} x ${texels?.h ?: 0} (1 texel = ${texels?.step ?: 0} px) read in ${"%.0f".format((System.nanoTime() - t0) / 1e6)} ms")
        for ((name, w, h) in listOf(Triple("pc", 1600, 1000), Triple("phone", 800, 1600))) {
            val m = HangarMesh(s)
            m.render(w.toFloat(), h.toFloat(), HangarCamera.DEFAULT_YAW, HangarCamera.DEFAULT_PITCH, 1f, 0f, 0f, atlas?.width ?: 0, atlas?.height ?: 0, 0)
            val snap = com.bmscompanion.app.ui.components.HangarStill.snapshot(m)
            var r: com.bmscompanion.app.ui.components.HangarStill.Result? = null
            val times = (0 until 4).map {
                val a = System.nanoTime()
                r = kotlinx.coroutines.runBlocking { com.bmscompanion.app.ui.components.HangarStill.draw(snap, texels, w, h) }
                (System.nanoTime() - a) / 1e6
            }
            val res = r!!
            appendLine("   still at $w x $h ($name): ${"%.0f".format(times.drop(1).sorted()[1])} ms (first ${"%.0f".format(times[0])} ms), ${res.w} x ${res.h} px, ${m.drawn} triangles")
            if (name != "pc") continue
            val bg = 0xFF14181C.toInt()
            // before: the moving view's picture
            val before = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h)
            before.canvas.clear(bg)
            Platform.drawMesh!!(before.canvas.asComposeCanvas(), m.pos, if (atlas != null) m.tex else null, m.col, m.drawn * 3, atlas)
            val beforeImg = before.makeImageSnapshot()
            // after: the still over the same ground
            val stillImg = (Platform.imageFromArgb!!(res.argb, res.w, res.h) ?: return)
            val after = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h)
            after.canvas.clear(bg)
            after.canvas.drawImage(org.jetbrains.skia.Image.makeFromBitmap(stillImg.asSkiaBitmap()), 0f, 0f)
            val afterImg = after.makeImageSnapshot()
            fun save(img: org.jetbrains.skia.Image, file: String) { img.encodeToData(EncodedImageFormat.PNG)?.bytes?.let { File(out, file).writeBytes(it) } }
            save(beforeImg, "still-$key-before.png"); save(afterImg, "still-$key-after.png")
            // the canopy: where the alpha triangles lie, with room round them
            var x0 = Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
            for (i in 0 until snap.n) if (snap.alpha[i]) for (k in 0 until 3) {
                val x = snap.pos[i * 6 + k * 2]; val y = snap.pos[i * 6 + k * 2 + 1]
                x0 = minOf(x0, x); x1 = maxOf(x1, x); y0 = minOf(y0, y); y1 = maxOf(y1, y)
            }
            if (x0 > x1) { appendLine("   no alpha triangles: no canopy crop"); continue }
            val cx = (x0 + x1) / 2; val cy = (y0 + y1) / 2
            val half = maxOf(x1 - x0, y1 - y0) * 0.75f + 30f
            val src = org.jetbrains.skia.Rect.makeLTRB(cx - half, cy - half * 0.6f, cx + half, cy + half * 0.6f)
            val crop = org.jetbrains.skia.Surface.makeRasterN32Premul(((src.width) * 2).toInt() * 2 + 12, (src.height * 2).toInt())
            crop.canvas.clear(0xFF000000.toInt())
            val p = org.jetbrains.skia.Paint()
            val dw = src.width * 2
            crop.canvas.drawImageRect(beforeImg, src, org.jetbrains.skia.Rect.makeXYWH(0f, 0f, dw, src.height * 2), org.jetbrains.skia.SamplingMode.DEFAULT, p, true)
            crop.canvas.drawImageRect(afterImg, src, org.jetbrains.skia.Rect.makeXYWH(dw + 12f, 0f, dw, src.height * 2), org.jetbrains.skia.SamplingMode.DEFAULT, p, true)
            save(crop.makeImageSnapshot(), "still-$key-canopy-before-after.png")
            appendLine("   still-$key-before.png, still-$key-after.png, still-$key-canopy-before-after.png (left: moving view, right: still; 2x)")
        }
    }

    /** A route of the built-in bridge with its query, as the PC window's own link asks it. */
    private fun get(path: String): ApiResponse {
        val q = path.substringAfter('?', "").split('&').filter { it.contains('=') }
            .associate { java.net.URLDecoder.decode(it.substringBefore('='), Charsets.UTF_8) to java.net.URLDecoder.decode(it.substringAfter('='), Charsets.UTF_8) }
        return Bridge.handle(ApiRequest("GET", path.substringBefore('?'), q))
    }

    private data class Shot(val name: String, val w: Int, val h: Int, val d: Float)

    /** A loadout for the f-16cm-52 from the app's own data: missiles on the wing tips and outboard, bombs inboard, a tank in the middle. */
    private fun pageLoad(): String {
        val lo = previewLoadout("") ?: return ""
        val wants = listOf(Regex("AIM-120", RegexOption.IGNORE_CASE), Regex("AIM-9", RegexOption.IGNORE_CASE), Regex("GBU-12|Mk-?82", RegexOption.IGNORE_CASE),
            Regex("300|370", RegexOption.IGNORE_CASE), Regex("ALQ|pod", RegexOption.IGNORE_CASE))
        for (s in lo.stations) {
            val fits = lo.fits(s.n)
            val pick = when (s.n) {
                1, 9, 2, 8 -> fits.firstOrNull { wants[0].containsMatchIn(it.first.name) } ?: fits.firstOrNull { wants[1].containsMatchIn(it.first.name) }
                3, 7 -> fits.firstOrNull { wants[0].containsMatchIn(it.first.name) }
                4, 6 -> fits.firstOrNull { wants[2].containsMatchIn(it.first.name) } ?: fits.firstOrNull { wants[3].containsMatchIn(it.first.name) }
                5 -> fits.firstOrNull { wants[3].containsMatchIn(it.first.name) }
                else -> null
            } ?: continue
            lo.set(0, s.n, pick.first.key, pick.second.coerceAtLeast(1))
        }
        return HangarClient.loadText(lo.seats[0].map { (hp, l) -> HangarClient.Load(hp, l.key, l.count) })
    }

    private fun previewLoadout(load: String): PerformanceLoadout? = kotlinx.coroutines.runBlocking {
        val a = Repo.aircraft().firstOrNull { it.key == "f-16cm-52" } ?: return@runBlocking null
        val v = HangarFigures.variantFor(a, Repo.selectedTheater.value) ?: return@runBlocking null
        HangarFigures.loadoutOf(a, v, Repo.weaponMap(), PerformanceLoadout.loadRacks(), Repo.selectedTheater.value).also { l ->
            for (ld in HangarClient.parseLoad(load)) l.set(0, ld.n, ld.key, ld.count)
        }
    }

    private fun StringBuilder.roundTrip(a: HangarFormat.Scene, b: HangarFormat.Scene, size: Int) {
        var posErr = 0f; var uvErr = 0f; var nErr = 0f; var colBad = 0
        for (i in a.pos.indices) posErr = maxOf(posErr, abs(a.pos[i] - b.pos[i]))
        for (i in a.uv.indices) uvErr = maxOf(uvErr, abs(a.uv[i] - b.uv[i]))
        for (i in a.nrm.indices) nErr = maxOf(nErr, abs(a.nrm[i] - b.nrm[i]))
        for (i in a.color.indices) if (a.color[i] != b.color[i]) colBad++
        val same = a.triangles == b.triangles && a.parts.size == b.parts.size && a.hardpoints.size == b.hardpoints.size &&
            a.parts.indices.all { a.parts[it].hardpoint == b.parts[it].hardpoint && a.parts[it].kind == b.parts[it].kind && a.parts[it].key == b.parts[it].key } &&
            a.triPart.contentEquals(b.triPart) && a.triFlags.contentEquals(b.triFlags)
        appendLine("round trip: ${a.triangles} triangles, ${a.parts.size} parts, ${a.hardpoints.size} hardpoints, $size bytes; " +
            "position error ${"%.2g".format(posErr)} ft, uv ${"%.2g".format(uvErr)}, normal ${"%.3f".format(nErr)}, colours differing $colBad")
        if (!same || posErr > 1e-4f || uvErr > 2f / 65535f || nErr > 0.02f || colBad > 0) appendLine("FAIL: the scene does not come back as it was encoded")
    }

    /** The eye in the scene's frame for a camera: where the projection's centre is ([HangarMesh]: x1 = y2 = 0, z2 = −dist). */
    private fun eye(s: HangarFormat.Scene, yaw: Float, pitch: Float): V {
        val d = s.radius * HangarMesh.PERSPECTIVE
        val cY = cos(yaw); val sY = sin(yaw); val cP = cos(pitch); val sP = sin(pitch)
        val y = d * sP; val z1 = -d * cP
        return V(-z1 * sY + s.cx, y + s.cy, z1 * cY + s.cz)
    }

    private fun corner(s: HangarFormat.Scene, v: Int) = V(s.pos[v * 3], s.pos[v * 3 + 1], s.pos[v * 3 + 2])

    /**
     * Every single-sided triangle drawn faces the eye (its outward normal, cross(b − a, c − a) for the clockwise
     * front, points at it), and every one culled faces away: worked out in 3-D, apart from the screen's sign.
     */
    private fun StringBuilder.cullCheck(name: String, s: HangarFormat.Scene, cams: List<Pair<Float, Float>>) {
        val m = HangarMesh(s)
        for ((yaw, pitch) in cams) {
            m.render(800f, 500f, yaw, pitch, 1f, 0f, 0f, 256, 256, 0)
            val e = eye(s, yaw, pitch)
            val drawnSet = HashSet<Int>()
            var away = 0; var lost = 0; var single = 0; var additive = 0
            for (i in 0 until m.drawn) drawnSet += m.order[i]
            for (t in 0 until s.triangles) {
                val fl = s.triFlags[t].toInt()
                if (fl and HangarFormat.TRI_ADDITIVE != 0) { if (t in drawnSet) additive++; continue }
                if (fl and HangarFormat.TRI_DOUBLE != 0) continue
                single++
                val a = corner(s, t * 3); val b = corner(s, t * 3 + 1); val c = corner(s, t * 3 + 2)
                val n = (b - a).cross(c - a)
                val toEye = e - (a + b + c) * (1f / 3f)
                val f = n.dot(toEye) / (n.len() * toEye.len()).coerceAtLeast(1e-9f)
                if (abs(f) < 1e-3f) continue // edge on: either is right
                if (t in drawnSet && f < 0f) away++
                if (t !in drawnSet && f > 0f) lost++
            }
            appendLine("culling, $name at yaw ${"%.2f".format(yaw)} pitch ${"%.2f".format(pitch)}: ${m.drawn} drawn, ${m.culled} culled of $single one-sided; " +
                "drawn facing away $away, facing the eye but not drawn $lost, additive drawn $additive")
            if (away > 0 || lost > 0 || additive > 0 || m.culled == 0) appendLine("FAIL: culling, $name")
        }
    }

    /** The painter's order: the depth of each triangle drawn never grows from one to the next (farthest first). */
    private fun StringBuilder.sortCheck(s: HangarFormat.Scene) {
        val m = HangarMesh(s)
        val yaw = 2.2f; val pitch = 0.4f
        m.render(800f, 500f, yaw, pitch, 1f, 0f, 0f, 256, 256, 0)
        val cY = cos(yaw); val sY = sin(yaw); val cP = cos(pitch); val sP = sin(pitch)
        fun depth(t: Int): Float {
            var d = 0f
            for (k in 0 until 3) {
                val v = t * 3 + k
                val x = s.pos[v * 3] - s.cx; val y = s.pos[v * 3 + 1] - s.cy; val z = s.pos[v * 3 + 2] - s.cz
                val z1 = -x * sY + z * cY
                d += -y * sP + z1 * cP
            }
            return d / 3f
        }
        var bad = 0
        val step = 2f * s.radius / (1 shl 30) * 4f
        for (i in 1 until m.drawn) if (depth(m.order[i]) > depth(m.order[i - 1]) + step) bad++
        appendLine("painter's order over ${m.drawn} triangles: $bad out of order")
        if (bad > 0) appendLine("FAIL: the painter's order")
    }

    /** Two overlapping quads: the near one is hit and is the one seen, though it is listed first. */
    private fun StringBuilder.overlapCheck(atlas: androidx.compose.ui.graphics.ImageBitmap) {
        val s = overlap()
        val m = HangarMesh(s)
        val w = 400; val h = 300
        val n = m.render(w.toFloat(), h.toFloat(), 0f, 0f, 1f, 0f, 0f, 0, 0, 0)
        val at = m.project(0.5f, 1.1f, -5f) // inside the near quad, off its diagonal, over the far one
        val hp = m.hardpointAt(at.x, at.y)
        val surface = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h)
        surface.canvas.clear(0xFF000000.toInt())
        SkiaMesh.draw(surface.canvas.asComposeCanvas(), m.pos, null, m.col, n * 3, null)
        val bmp = org.jetbrains.skia.Bitmap().apply { allocN32Pixels(w, h) }
        surface.readPixels(bmp, 0, 0)
        val px = bmp.getColor(at.x.toInt(), at.y.toInt())
        val r = (px shr 16) and 0xFF; val b = px and 0xFF
        appendLine("overlap: hardpoint hit on the near quad (over the far one) $hp (want 3); its pixel r=$r b=$b (want red over blue)")
        if (hp != 3 || r <= b) appendLine("FAIL: the near quad is not on top")
        // a click beside the near one, on the far one only
        val farOnly = m.project(4.5f, 4.5f, 5f)
        val hp2 = m.hardpointAt(farOnly.x, farOnly.y)
        appendLine("   beside it, on the far quad only: hardpoint $hp2 (want 7)")
        if (hp2 != 7) appendLine("FAIL: hit-test on the far quad")
    }

    /** A tap on each store from below finds its hardpoint; one on the fuselage finds the airframe. */
    private fun StringBuilder.hitCheck(s: HangarFormat.Scene) {
        val m = HangarMesh(s)
        m.render(900f, 560f, (PI * 0.15).toFloat(), -0.45f, 1f, 0f, 0f, 256, 256, 0)
        val found = ArrayList<String>()
        var bad = 0
        for (hp in listOf(1, 2, 3, 5, 7, 8)) {
            val p = s.hardpoints.first { it.n == hp }
            val r = if (hp == 5) 1.1f else if (hp == 3 || hp == 7) 0.8f else 0.35f
            val at = m.project(p.x, p.y - (if (hp == 1) 0.1f else 1.1f) - r, -0.5f)
            val got = m.hardpointAt(at.x, at.y)
            found += "$hp→$got"
            if (got != hp && hp in listOf(3, 5, 7)) bad++
        }
        val body = m.project(0f, 0f, 16f)
        val gotBody = m.hardpointAt(body.x, body.y)
        appendLine("hit-test from below: ${found.joinToString(", ")}; the fuselage's nose → $gotBody (want 0)")
        if (bad > 0 || gotBody != 0) appendLine("FAIL: hit-test")
    }

    /** How a real scene's winding agrees with its own normals (the PC's frame against the device's culling). */
    private fun StringBuilder.windingAgreement(key: String, s: HangarFormat.Scene) {
        var agree = 0; var disagree = 0
        for (t in 0 until s.triangles) {
            if (s.triFlags[t].toInt() and (HangarFormat.TRI_DOUBLE or HangarFormat.TRI_ADDITIVE) != 0) continue
            val a = corner(s, t * 3); val b = corner(s, t * 3 + 1); val c = corner(s, t * 3 + 2)
            val n = (b - a).cross(c - a)
            if (n.len() < 1e-6f) continue
            var vn = V(0f, 0f, 0f)
            for (k in 0 until 3) { val v = t * 3 + k; vn = vn + V(s.nrm[v * 3], s.nrm[v * 3 + 1], s.nrm[v * 3 + 2]) }
            if (vn.len() < 1e-3f) continue
            if (n.dot(vn) >= 0f) agree++ else disagree++
        }
        val share = if (agree + disagree == 0) 0.0 else agree * 100.0 / (agree + disagree)
        val double = (0 until s.triangles).count { s.triFlags[it].toInt() and HangarFormat.TRI_DOUBLE != 0 }
        val alpha = (0 until s.triangles).count { s.triFlags[it].toInt() and HangarFormat.TRI_ALPHA != 0 }
        val additive = (0 until s.triangles).count { s.triFlags[it].toInt() and HangarFormat.TRI_ADDITIVE != 0 }
        appendLine("   winding against the normals (one-sided): ${"%.1f".format(share)} % agree ($agree / ${agree + disagree}); double $double, alpha $alpha, additive $additive")
        if (agree + disagree > 100 && share < 80.0) appendLine("FAIL: $key's winding disagrees with its normals: back-face culling would show the inside")
    }

    /** A layout and a draw of about [tris] triangles at 1600 x 1000 on the processor (Skia's raster surface). */
    private fun StringBuilder.timing(out: File, atlas: androidx.compose.ui.graphics.ImageBitmap, tris: Int) {
        val s0 = heavy(tris)
        val enc = HangarFormat.encode(s0)
        val td = System.nanoTime()
        val s = HangarFormat.decode(enc)!!
        val decodeMs = (System.nanoTime() - td) / 1e6
        val m = HangarMesh(s)
        val w = 1600; val h = 1000
        val surface = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h)
        val canvas = surface.canvas.asComposeCanvas()
        val layout = ArrayList<Double>(); val draw = ArrayList<Double>()
        repeat(12) { i ->
            val t0 = System.nanoTime()
            val n = m.render(w.toFloat(), h.toFloat(), 0.3f + i * 0.47f, 0.3f, 1f, 0f, 0f, atlas.width, atlas.height, 0)
            val t1 = System.nanoTime()
            surface.canvas.clear(0xFF101418.toInt())
            Platform.drawMesh!!(canvas, m.pos, m.tex, m.col, n * 3, atlas)
            surface.flushAndSubmit()
            val t2 = System.nanoTime()
            if (i >= 2) { layout += (t1 - t0) / 1e6; draw += (t2 - t1) / 1e6 }
        }
        fun med(l: List<Double>) = l.sorted()[l.size / 2]
        appendLine("timing, ${s.triangles} triangles (${enc.size / 1024} KB, decoded in ${"%.0f".format(decodeMs)} ms): layout ${"%.1f".format(med(layout))} ms, " +
            "draw ${"%.1f".format(med(draw))} ms (Skia raster 1600 x 1000), ${m.drawn} drawn")
        surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)?.bytes?.let { File(out, "timing-${tris / 1000}k.png").writeBytes(it) }
    }

    private fun StringBuilder.shot(out: File, name: String, w: Int, h: Int, density: Float, frames: Int, bg: Color? = null, content: @Composable () -> Unit) {
        val owner = Owner()
        fun <T> edt(f: () -> T): T {
            var r: Result<T>? = null
            javax.swing.SwingUtilities.invokeAndWait { r = runCatching(f) }
            return r!!.getOrThrow()
        }
        var scene: ImageComposeScene? = null
        try {
            scene = edt {
                ImageComposeScene((w * density).toInt(), (h * density).toInt(), Density(density)) {
                    CompositionLocalProvider(
                        LocalLifecycleOwner provides owner,
                        LocalViewModelStoreOwner provides owner,
                        LocalConfiguration provides Configuration(w, h),
                    ) {
                        BmsTheme { Box(Modifier.fillMaxSize().background(bg ?: Hud.Bg)) { content() } }
                    }
                }
            }
            var t = 0L
            repeat(frames) {
                val at = t
                edt { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); scene.render(at).close() }
                t += 50_000_000; Thread.sleep(50)
            }
            val png = edt {
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                scene.render(t).use { it.encodeToData(EncodedImageFormat.PNG)?.bytes }
            }
            if (png != null) { File(out, "$name.png").writeBytes(png); appendLine("$name.png") } else appendLine("FAIL: $name: nothing drawn")
        } catch (e: Throwable) {
            appendLine("FAIL: $name: ${e.javaClass.simpleName} ${e.message}")
        } finally {
            runCatching { edt { scene?.close() } }
        }
    }
}
