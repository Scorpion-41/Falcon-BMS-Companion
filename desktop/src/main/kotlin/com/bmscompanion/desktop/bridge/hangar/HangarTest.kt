package com.bmscompanion.desktop.bridge.hangar

import com.bmscompanion.app.data.hangar.HangarFormat
import com.bmscompanion.desktop.bridge.BmlModel
import com.bmscompanion.desktop.bridge.Theaters
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * `--hangartest <a BMS folder> <out folder>` (read only): the Hangar's scenes of a few aircraft built through the same
 * code as the routes, each atlas written, and each scene drawn by a small software rasteriser (z-buffer, the atlas's
 * texels, a sun) in three views, so the pose, the stores' places and the textures can be looked at.
 * FAIL: a scene that fails; a store of the F-16CM-52's typical load not drawn; a uv outside 0..1; an atlas without
 * alpha where the scene has glass; the BC7 decoder's own table check.
 */
object HangarTest {
    private class Case(val key: String, val loads: String, val typical: Boolean = false, val allSkins: Boolean = false, val atlas: Int = 2048, val theater: String? = null)

    private val CASES = listOf(
        Case("f-16cm-52", "1:aim-120c-amraam:1,9:aim-120c-amraam:1,2:aim-9x-sidewinder:1,8:aim-9x-sidewinder:1," +
            "3:gbu-12b-b-he:2,7:gbu-12b-b-he:2,4:tank-370gal:1,6:tank-370gal:1,10:an-asq-213-hts:1,11:an-aaq-33-sniper:1", typical = true),
        Case("f-16cm-52", "", atlas = 4096),
        Case("f-16c-52-rokaf", "1:aim-120c-amraam:1,9:aim-120c-amraam:1,4:tank-370gal:1,6:tank-370gal:1,3:gbu-12b-b-he:3,11:an-aaq-33-sniper:1"),
        Case("f-15c", "1:aim-9x-sidewinder:1,11:aim-9x-sidewinder:1,3:aim-120c-amraam:1,9:aim-120c-amraam:1,6:tank-f-15c-600gal:1", allSkins = true),
        Case("f-a-18c", "1:aim-9x-sidewinder:1,9:aim-9x-sidewinder:1,2:gbu-12b-b-he:2,8:gbu-12b-b-he:2,5:tank-330gal:1,4:aim-120c-amraam:1"),
        // an add-on theater whose Models/1909 holds only its own Materials.mtl and pilot: the levels come from the base
        Case("f-16cm-52", "1:aim-120c-amraam:1,9:aim-120c-amraam:1,4:tank-370gal:1,6:tank-370gal:1", theater = "Balkans"),
        Case("a-10c", "3:an-aaq-33-sniper:1,4:gbu-12b-b-he:1,10:gbu-12b-b-he:1,5:mk-82:6"),
    )

    fun run(root: File, out: File): String {
        val sb = StringBuilder("Hangar check on ${root.path}\n\n")
        fun fail(s: String) { sb.append("FAIL: ").append(s).append('\n') }
        val set = Theaters.at(root)
        HangarModels.setOverride = set
        try {
            Bc7.selfCheck()?.let { fail("BC7 tables: $it") } ?: sb.append("BC7 tables: ok\n")
            val theater = set.theaters.firstOrNull()?.name
            sb.append("theater: ${theater ?: "(none)"}\n")
            // LZ4: the ROKAF F-16's most detailed level
            HangarModels.db(theater).first?.let { db ->
                HangarModels.aircraft(db, "f-16c-52-rokaf")?.dir?.let { d ->
                    d.file("Model_0.bml")?.let { f ->
                        val h = BmlModel.head(f)
                        val t = System.nanoTime()
                        val m = BmlModel.read(f)
                        sb.append("LZ4 ${d.name}/Model_0: compression ${h?.compression}, ${h?.vertexCount?.div(3)} triangles, read ${if (m == null) "FAILED ${BmlModel.lastError}" else "in ${(System.nanoTime() - t) / 1_000_000} ms, ${m.nodes.size} nodes"}\n")
                        if (m == null) fail("LZ4 model ${f.name} not read")
                    }
                }
            }
            sb.append('\n')
            for (c in CASES) {
                val th = c.theater ?: theater
                val info = HangarScene.info(th, c.key)
                sb.append("== ${c.key} (${th}): ${info.name} found=${info.found} ${info.why ?: ""} model ${info.model} ${info.lod} ${info.triangles} tri bml ${info.bml} skins ${info.skins} gearDown ${info.gearDown} hardpoints ${info.hardpoints}\n")
                if (!info.found) { fail("${c.key}: ${info.why}"); continue }
                if (c.loads.isNotEmpty() && c.theater == null) sb.append(untextured(th, c.key))
                val skins = if (c.allSkins) (0 until info.skins).toList() else listOf(0)
                for (skin in skins) {
                    val tag = "${c.key}-s${skin + 1}-${c.atlas}" + (if (c.loads.isEmpty()) "-clean" else "") + (c.theater?.let { "-" + Theaters.slug(it) } ?: "")
                    val t0 = System.nanoTime()
                    val r = HangarScene.build(th, c.key, skin, true, c.atlas, HangarScene.parseLoads(c.loads))
                    val ms = (System.nanoTime() - t0) / 1_000_000
                    val rep = r.report
                    val s = r.scene
                    if (s == null) { fail("$tag: ${r.why}"); continue }
                    val bytes = HangarFormat.encode(s)
                    val back = HangarFormat.decode(bytes)
                    if (back == null || back.triangles != s.triangles) fail("$tag: the scene does not decode")
                    sb.append("-- $tag: ${rep.lod} ${rep.triangles} triangles, ${s.parts.size} parts, ${rep.alphaTriangles} alpha, scene ${bytes.size / 1024} KB, built in $ms ms ${rep.timings}\n")
                    sb.append("   parts: ${rep.parts.joinToString("; ")}\n")
                    sb.append("   hardpoints: ${s.hardpoints.joinToString { "${it.n}(%.1f,%.1f,%.1f)".format(it.x, it.y, it.z) }}\n")
                    for (n in rep.notDrawn) sb.append("   not drawn: $n\n")
                    if (rep.levels.isNotEmpty()) sb.append("   levels: ${rep.levels.distinct().joinToString("; ")}\n")
                    for (n in rep.notes.distinct().take(20)) sb.append("   note: $n\n")
                    if (c.typical) for (n in rep.notDrawn) fail("$tag: typical-load store not drawn: $n")
                    var bad = 0
                    for (v in s.uv) if (v < 0f || v > 1f || v.isNaN()) bad++
                    if (bad > 0) fail("$tag: $bad uv values out of 0..1")
                    val ta = System.nanoTime()
                    val a = HangarAtlas.image(s.atlasKey)
                    val ams = (System.nanoTime() - ta) / 1_000_000
                    val ab = a.bytes
                    if (ab == null) { fail("$tag: atlas: ${a.why}"); continue }
                    sb.append("   atlas ${s.atlasW} x ${s.atlasH} ${a.type} ${ab.size / 1024} KB in $ams ms\n")
                    File(out, "$tag-atlas." + if (a.type == "image/png") "png" else "webp").writeBytes(ab)
                    val px = HangarAtlas.decodeForCheck(ab)
                    if (px == null) { fail("$tag: the atlas does not decode"); continue }
                    if (rep.alphaTriangles > 0 && px.first.none { (it ushr 24) < 250 }) fail("$tag: the scene has glass but the atlas has no alpha")
                    if (s.atlasW == 2048 || s.atlasW == 4096 || ab.size < 40 shl 20) {
                        val small = if (px.second > 2048) null else px
                        if (small != null) writePng(File(out, "$tag-atlas.png"), small.first, small.second, small.third)
                    }
                    val tr = System.nanoTime()
                    val pic = picture(back ?: s, px.first, px.second, px.third)
                    writePng(File(out, "$tag.png"), pic, W, H * 3)
                    sb.append("   picture in ${(System.nanoTime() - tr) / 1_000_000} ms\n")
                    // the typical load close up (the left wing's stores, from below and from the left), to judge the stores' levels
                    if (c.typical && skin == 0) {
                        val sc = back ?: s
                        val hp = sc.hardpoints.firstOrNull { it.n == 3 }
                        if (hp != null) {
                            val img = IntArray(W * H * 2)
                            System.arraycopy(view(sc, px.first, px.second, px.third, 160.0, 30.0, 3.2f, floatArrayOf(hp.x, hp.y - 1f, hp.z)), 0, img, 0, W * H)
                            System.arraycopy(view(sc, px.first, px.second, px.third, 270.0, 5.0, 3.2f, floatArrayOf(hp.x, hp.y - 1f, hp.z)), 0, img, W * H, W * H)
                            writePng(File(out, "$tag-stores.png"), img, W, H * 2)
                        }
                    }
                    if (info.gearDown && skin == 0) {
                        val up = HangarScene.build(th, c.key, 0, false, c.atlas, HangarScene.parseLoads(c.loads)).scene
                        if (up != null) writePng(File(out, "$tag-gearup.png"), picture(up, px.first, px.second, px.third), W, H * 3)
                    }
                }
                sb.append('\n')
            }
            val rt = Runtime.getRuntime()
            sb.append("heap: max ${rt.maxMemory() shr 20} MB, used ${(rt.totalMemory() - rt.freeMemory()) shr 20} MB at the end\n")
        } catch (e: Throwable) {
            fail("the check stopped: ${e.javaClass.simpleName} ${e.message}")
        } finally {
            HangarModels.setOverride = null
        }
        return sb.toString()
    }

    /** The airframe's shown triangles drawn without a picture or added as light, by material: what they are and where. */
    private fun untextured(theater: String?, key: String): String {
        val db = HangarModels.db(theater).first ?: return ""
        val ac = HangarModels.aircraft(db, key) ?: return ""
        val dir = ac.dir ?: return ""
        val lod = HangarModels.lod(dir, HangarModels.AIRFRAME_TRIANGLES) ?: return ""
        val m = HangarModels.model(lod.file) ?: return ""
        val mats = HangarModels.materials(db, dir, lod.name, m, 0)
        val out = BmlModel.MeshOut()
        m.mesh(HangarScene.parked(m), out)
        class G { var n = 0; val lo = floatArrayOf(1e9f, 1e9f, 1e9f); val hi = floatArrayOf(-1e9f, -1e9f, -1e9f); var flags = 0 }
        val groups = LinkedHashMap<String, G>()
        val pics = HashMap<String, HangarDds.Read>()
        for (t in 0 until out.triangles) {
            val look = mats.lookOf(out.prims[out.triPrim[t]])
            val uv = out.uv.data
            var span = false
            for (k in 1 until 3) if (kotlin.math.floor(uv[t * 6 + k * 2]) != kotlin.math.floor(uv[t * 6]) || kotlin.math.floor(uv[t * 6 + k * 2 + 1]) != kotlin.math.floor(uv[t * 6 + 1])) span = true
            var white = false
            val alb = look.albedo
            if (alb != null && !span) {
                val r = pics.getOrPut(alb.path) { HangarDds.read(alb, 512) }
                val px = r.px
                if (px != null) {
                    val u = (uv[t * 6] + uv[t * 6 + 2] + uv[t * 6 + 4]) / 3; val v = (uv[t * 6 + 1] + uv[t * 6 + 3] + uv[t * 6 + 5]) / 3
                    fun at(rd: HangarDds.Read) = rd.px!![((v - kotlin.math.floor(v)) * rd.height).toInt().coerceIn(0, rd.height - 1) * rd.width + ((u - kotlin.math.floor(u)) * rd.width).toInt().coerceIn(0, rd.width - 1)]
                    val c = at(r)
                    // as the atlas has it: the ambient occlusion multiplied in
                    val occ = look.ao?.let { a -> pics.getOrPut(a.path) { HangarDds.read(a, 512) } }?.takeIf { it.px != null }?.let { (at(it) ushr 16) and 0xFF } ?: 255
                    white = (c ushr 16 and 0xFF) * occ / 255 > 225 && (c ushr 8 and 0xFF) * occ / 255 > 225 && (c and 0xFF) * occ / 255 > 225 && (c ushr 24) > 200
                }
            }
            if (look.albedo != null && look.flags and HangarFormat.TRI_ADDITIVE == 0 && !span && !white) continue
            val g = groups.getOrPut(look.what + (if (look.albedo == null) " (no picture)" else if (span) " (uv across cells, clamped)" else if (white) " (white texels)" else " (additive)") + " prim ${out.prims[out.triPrim[t]].id} col ${Integer.toHexString(out.col[t * 3])}") { G() }
            g.n++; g.flags = look.flags
            for (k in 0 until 9) { val v = out.pos.data[t * 9 + k]; g.lo[k % 3] = min(g.lo[k % 3], v); g.hi[k % 3] = max(g.hi[k % 3], v) }
        }
        val sb = StringBuilder()
        for ((name, g) in groups) sb.append("   untextured/light: $name ${g.n} tri flags ${g.flags} x %.1f..%.1f y %.1f..%.1f z %.1f..%.1f\n".format(g.lo[0], g.hi[0], g.lo[1], g.hi[1], g.lo[2], g.hi[2]))
        return sb.toString()
    }

    // ================================================================================================ the rasteriser

    private const val W = 1200
    private const val H = 700

    /** Three views stacked: front left from above, the left side, front right from below. */
    private fun picture(s: HangarFormat.Scene, tex: IntArray, tw: Int, th: Int): IntArray {
        val out = IntArray(W * H * 3)
        val views = listOf(215.0 to -24.0, 270.0 to 0.0, 145.0 to 28.0)
        for ((i, v) in views.withIndex()) {
            val img = view(s, tex, tw, th, v.first, v.second)
            System.arraycopy(img, 0, out, i * W * H, W * H)
        }
        return out
    }

    private fun view(s: HangarFormat.Scene, tex: IntArray, tw: Int, th: Int, yawDeg: Double, pitchDeg: Double, zoom: Float = 1f, at: FloatArray? = null): IntArray {
        val img = IntArray(W * H) { y -> val g = 70 + (y / W) * 60 / H; (0xFF shl 24) or (g shl 16) or (g shl 8) or (g + 10) }
        val z = FloatArray(W * H) { Float.MAX_VALUE }
        val a = Math.toRadians(yawDeg); val b = Math.toRadians(pitchDeg)
        val ca = cos(a).toFloat(); val sa = sin(a).toFloat(); val cb = cos(b).toFloat(); val sbb = sin(b).toFloat()
        val scale = min(W, H) * 0.47f / s.radius * zoom
        val ox = at?.get(0) ?: s.cx; val oy = at?.get(1) ?: s.cy; val oz = at?.get(2) ?: s.cz
        val n = s.triangles
        val sx = FloatArray(n * 3); val sy = FloatArray(n * 3); val sz = FloatArray(n * 3)
        for (i in 0 until n * 3) {
            val x = s.pos[i * 3] - ox; val y = s.pos[i * 3 + 1] - oy; val zz = s.pos[i * 3 + 2] - oz
            val x1 = x * ca - zz * sa; val z1 = x * sa + zz * ca
            val y2 = y * cb - z1 * sbb; val z2 = y * sbb + z1 * cb
            sx[i] = W / 2f + x1 * scale; sy[i] = H / 2f - y2 * scale; sz[i] = z2
        }
        // the sun: from the camera's upper left
        val lx = -0.4f; val ly = 0.75f; val lz = -0.5f
        fun lit(i: Int): Float {
            val nx = s.nrm[i * 3]; val ny = s.nrm[i * 3 + 1]; val nz = s.nrm[i * 3 + 2]
            val x1 = nx * ca - nz * sa; val z1 = nx * sa + nz * ca
            val y2 = ny * cb - z1 * sbb; val z2 = ny * sbb + z1 * cb
            return 0.6f + 0.55f * abs(x1 * lx + y2 * ly - z2 * lz).coerceAtMost(1f)
        }
        for (pass in 0..1) for (t in 0 until n) {
            val f = s.triFlags[t].toInt()
            val alpha = f and (HangarFormat.TRI_ALPHA or HangarFormat.TRI_ADDITIVE) != 0
            if ((pass == 0) == alpha) continue
            val i0 = t * 3; val i1 = i0 + 1; val i2 = i0 + 2
            val area = (sx[i1] - sx[i0]) * (sy[i2] - sy[i0]) - (sx[i2] - sx[i0]) * (sy[i1] - sy[i0])
            if (abs(area) < 1e-6f) continue
            if (area < 0 && f and HangarFormat.TRI_DOUBLE == 0) continue // Direct3D's front face: clockwise on screen
            val l0 = lit(i0); val l1 = lit(i1); val l2 = lit(i2)
            val minX = max(0, min(sx[i0], min(sx[i1], sx[i2])).toInt()); val maxX = min(W - 1, max(sx[i0], max(sx[i1], sx[i2])).toInt() + 1)
            val minY = max(0, min(sy[i0], min(sy[i1], sy[i2])).toInt()); val maxY = min(H - 1, max(sy[i0], max(sy[i1], sy[i2])).toInt() + 1)
            for (py in minY..maxY) for (px in minX..maxX) {
                val qx = px + 0.5f; val qy = py + 0.5f
                var w0 = (sx[i1] - qx) * (sy[i2] - qy) - (sx[i2] - qx) * (sy[i1] - qy)
                var w1 = (sx[i2] - qx) * (sy[i0] - qy) - (sx[i0] - qx) * (sy[i2] - qy)
                var w2 = (sx[i0] - qx) * (sy[i1] - qy) - (sx[i1] - qx) * (sy[i0] - qy)
                if (area < 0) { w0 = -w0; w1 = -w1; w2 = -w2 }
                if (w0 < 0 || w1 < 0 || w2 < 0) continue
                val aa = abs(area); w0 /= aa; w1 /= aa; w2 /= aa
                val depth = w0 * sz[i0] + w1 * sz[i1] + w2 * sz[i2]
                val o = py * W + px
                if (depth >= z[o]) continue
                val u = w0 * s.uv[i0 * 2] + w1 * s.uv[i1 * 2] + w2 * s.uv[i2 * 2]
                val v = w0 * s.uv[i0 * 2 + 1] + w1 * s.uv[i1 * 2 + 1] + w2 * s.uv[i2 * 2 + 1]
                val texel = tex[(v * th).toInt().coerceIn(0, th - 1) * tw + (u * tw).toInt().coerceIn(0, tw - 1)]
                val vc = s.color[i0] // vertex colour (white unless the model gives one)
                val light = w0 * l0 + w1 * l1 + w2 * l2
                var r = ((texel ushr 16) and 0xFF) * ((vc ushr 16) and 0xFF) / 255f
                var g = ((texel ushr 8) and 0xFF) * ((vc ushr 8) and 0xFF) / 255f
                var bl = (texel and 0xFF) * (vc and 0xFF) / 255f
                if (f and HangarFormat.TRI_ADDITIVE != 0) {
                    val d = img[o]
                    img[o] = (0xFF shl 24) or (min(255, ((d ushr 16) and 0xFF) + r.toInt()) shl 16) or (min(255, ((d ushr 8) and 0xFF) + g.toInt()) shl 8) or min(255, (d and 0xFF) + bl.toInt())
                    continue
                }
                r *= light; g *= light; bl *= light
                if (alpha) {
                    val al = ((texel ushr 24) and 0xFF) / 255f * (((vc ushr 24) and 0xFF) / 255f)
                    val d = img[o]
                    r = r * al + ((d ushr 16) and 0xFF) * (1 - al); g = g * al + ((d ushr 8) and 0xFF) * (1 - al); bl = bl * al + (d and 0xFF) * (1 - al)
                } else z[o] = depth
                img[o] = (0xFF shl 24) or (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or bl.toInt().coerceIn(0, 255)
            }
        }
        return img
    }

    private fun writePng(f: File, px: IntArray, w: Int, h: Int) {
        val b = ByteArray(w * h * 4)
        for (i in 0 until w * h) {
            val c = px[i]; val o = i * 4
            b[o] = (c ushr 16).toByte(); b[o + 1] = (c ushr 8).toByte(); b[o + 2] = c.toByte(); b[o + 3] = (c ushr 24).toByte()
        }
        Image.makeRaster(ImageInfo(w, h, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL), b, w * 4).use { img ->
            img.encodeToData(EncodedImageFormat.PNG)?.bytes?.let { f.writeBytes(it) }
        }
    }
}
