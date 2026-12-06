package com.bmscompanion.app.data.hangar

import kotlinx.serialization.Serializable

/**
 * The Hangar's scene: one aircraft as Falcon BMS draws it — its model at one level of detail, in one texture set
 * (its "skin"), with the pylons, racks and stores of a loadout hung on its hardpoints — flattened by the BMS PC into
 * one triangle list in the aircraft's own frame, every texture packed into one picture (the atlas).
 *
 * The PC writes it ([HangarFormat.encode], desktop `bridge/hangar/`), every device reads it ([HangarFormat.decode])
 * and draws it ([com.bmscompanion.app.ui.components.HangarView]). Nothing of it is kept on a device beyond the page's
 * memory: the routes answer with `Cache-Control: no-store` (docs/PROTOCOL.md "The Hangar").
 *
 * Frame: feet, the model's own — **x to starboard, y up, z forward** (Direct3D's left-handed frame, as BMS's models are
 * stored). Triangles are a plain list, three vertices each, in the model's winding: seen from the front a triangle's
 * vertices run **clockwise** (Direct3D's front face) — a device culls back faces only where [TRI_DOUBLE] is clear.
 *
 * Binary layout, little-endian, version [VERSION]:
 * ```
 * "BMSH"  u32 version
 * u32 T triangles, u32 P parts, u32 H hardpoints
 * f32 radius, f32 cx, cy, cz          bounding sphere of the scene (ft), centre in the model frame
 * str atlasKey, u16 atlasW, u16 atlasH  the atlas this scene's uvs point into (GET /api/hangar/atlas?key=)
 * P x part      u8 hardpoint (0 = the airframe), u8 kind (PART_*), str name, str key (the app's store key or "")
 * H x hardpoint u8 n (BMS's hardpoint number, the app's Station.n), f32 x, y, z (its slot on the airframe)
 * T x u16       part index of each triangle
 * T x u8        flags of each triangle (TRI_*)
 * 3T x vertex   f32 x, y, z; i8 nx, ny, nz, u8 0; u16 u, v (atlas, 0..65535 = 0..1, v down); u8 r, g, b, a
 * ```
 * `str` = u16 byte length + UTF-8. A vertex is 24 bytes.
 */
object HangarFormat {
    const val VERSION = 1
    const val VERTEX_BYTES = 24

    const val PART_AIRFRAME = 0
    const val PART_PYLON = 1
    const val PART_RACK = 2
    const val PART_STORE = 3

    /** alpha-blended (glass, decals): drawn in depth order with the texture's alpha */
    const val TRI_ALPHA = 1
    /** additive (lights): a device may leave it out */
    const val TRI_ADDITIVE = 2
    /** both faces drawn (the material's Cull NONE) */
    const val TRI_DOUBLE = 4

    class Part(val hardpoint: Int, val kind: Int, val name: String, val key: String)
    class Hardpoint(val n: Int, val x: Float, val y: Float, val z: Float)

    class Scene(
        val radius: Float,
        val cx: Float,
        val cy: Float,
        val cz: Float,
        val atlasKey: String,
        val atlasW: Int,
        val atlasH: Int,
        val parts: List<Part>,
        val hardpoints: List<Hardpoint>,
        /** per triangle */
        val triPart: ShortArray,
        val triFlags: ByteArray,
        /** per vertex (3 a triangle): x, y, z */
        val pos: FloatArray,
        /** per vertex: nx, ny, nz in -1..1 */
        val nrm: FloatArray,
        /** per vertex: u, v in 0..1 of the atlas */
        val uv: FloatArray,
        /** per vertex: ARGB */
        val color: IntArray,
    ) {
        val triangles: Int get() = triPart.size
    }

    fun encode(s: Scene): ByteArray {
        val t = s.triangles
        val out = Out(64 + t * (3 + 3 * VERTEX_BYTES) + s.parts.size * 64 + s.hardpoints.size * 13)
        out.bytes("BMSH".encodeToByteArray()); out.u32(VERSION)
        out.u32(t); out.u32(s.parts.size); out.u32(s.hardpoints.size)
        out.f32(s.radius); out.f32(s.cx); out.f32(s.cy); out.f32(s.cz)
        out.str(s.atlasKey); out.u16(s.atlasW); out.u16(s.atlasH)
        for (p in s.parts) { out.u8(p.hardpoint); out.u8(p.kind); out.str(p.name); out.str(p.key) }
        for (h in s.hardpoints) { out.u8(h.n); out.f32(h.x); out.f32(h.y); out.f32(h.z) }
        for (i in 0 until t) out.u16(s.triPart[i].toInt() and 0xFFFF)
        for (i in 0 until t) out.u8(s.triFlags[i].toInt() and 0xFF)
        for (v in 0 until t * 3) {
            out.f32(s.pos[v * 3]); out.f32(s.pos[v * 3 + 1]); out.f32(s.pos[v * 3 + 2])
            for (k in 0 until 3) out.u8((s.nrm[v * 3 + k].coerceIn(-1f, 1f) * 127f).let { kotlin.math.round(it).toInt() } and 0xFF)
            out.u8(0)
            out.u16((s.uv[v * 2].coerceIn(0f, 1f) * 65535f + 0.5f).toInt())
            out.u16((s.uv[v * 2 + 1].coerceIn(0f, 1f) * 65535f + 0.5f).toInt())
            val c = s.color[v]
            out.u8(c ushr 16 and 0xFF); out.u8(c ushr 8 and 0xFF); out.u8(c and 0xFF); out.u8(c ushr 24 and 0xFF)
        }
        return out.done()
    }

    /** The scene, or null when [b] is not one (a refusal sentence comes as JSON with another status instead). */
    fun decode(b: ByteArray): Scene? = try {
        val r = In(b)
        if (b.size < 8 || r.bytes(4).decodeToString() != "BMSH" || r.u32() != VERSION) null
        else {
            val t = r.u32(); val np = r.u32(); val nh = r.u32()
            val radius = r.f32(); val cx = r.f32(); val cy = r.f32(); val cz = r.f32()
            val key = r.str(); val aw = r.u16(); val ah = r.u16()
            val parts = List(np) { Part(r.u8(), r.u8(), r.str(), r.str()) }
            val hps = List(nh) { Hardpoint(r.u8(), r.f32(), r.f32(), r.f32()) }
            val triPart = ShortArray(t) { r.u16().toShort() }
            val triFlags = ByteArray(t) { r.u8().toByte() }
            val pos = FloatArray(t * 9); val nrm = FloatArray(t * 9); val uv = FloatArray(t * 6); val col = IntArray(t * 3)
            for (v in 0 until t * 3) {
                pos[v * 3] = r.f32(); pos[v * 3 + 1] = r.f32(); pos[v * 3 + 2] = r.f32()
                for (k in 0 until 3) nrm[v * 3 + k] = r.i8() / 127f
                r.u8()
                uv[v * 2] = r.u16() / 65535f; uv[v * 2 + 1] = r.u16() / 65535f
                val cr = r.u8(); val cg = r.u8(); val cb = r.u8(); val ca = r.u8()
                col[v] = (ca shl 24) or (cr shl 16) or (cg shl 8) or cb
            }
            Scene(radius, cx, cy, cz, key, aw, ah, parts, hps, triPart, triFlags, pos, nrm, uv, col)
        }
    } catch (_: Throwable) { null }

    private class Out(cap: Int) {
        private var a = ByteArray(maxOf(cap, 16))
        private var n = 0
        private fun room(k: Int) { if (n + k > a.size) a = a.copyOf(maxOf(a.size * 2, n + k)) }
        fun u8(v: Int) { room(1); a[n++] = v.toByte() }
        fun u16(v: Int) { room(2); a[n++] = v.toByte(); a[n++] = (v ushr 8).toByte() }
        fun u32(v: Int) { room(4); for (k in 0 until 4) a[n++] = (v ushr (8 * k)).toByte() }
        fun f32(v: Float) = u32(v.toRawBits())
        fun bytes(b: ByteArray) { room(b.size); b.copyInto(a, n); n += b.size }
        fun str(s: String) { val b = s.encodeToByteArray(); u16(b.size); bytes(b) }
        fun done(): ByteArray = a.copyOf(n)
    }

    private class In(private val a: ByteArray) {
        private var n = 0
        fun u8(): Int = a[n++].toInt() and 0xFF
        fun i8(): Int = a[n++].toInt()
        fun u16(): Int = u8() or (u8() shl 8)
        fun u32(): Int = u8() or (u8() shl 8) or (u8() shl 16) or (u8() shl 24)
        fun f32(): Float = Float.fromBits(u32())
        fun bytes(k: Int): ByteArray = a.copyOfRange(n, n + k).also { n += k }
        fun str(): String = bytes(u16()).decodeToString()
    }
}

/** `GET /api/hangar/info`: what the PC can show of one aircraft. Additive JSON (docs/PROTOCOL.md "The Hangar"). */
@Serializable
data class HangarInfo(
    /** the app's aircraft key, as asked */
    val aircraft: String = "",
    val name: String = "",
    /** false: no model on this PC for it ([why] says so in a sentence) */
    val found: Boolean = false,
    val why: String? = null,
    /** texture sets ("skins") the model has: 1 or more, shown as Skin 1…n (BMS has no names for them) */
    val skins: Int = 1,
    /** the model folder (`Models/<n>`) and the level of detail drawn */
    val model: Int = 0,
    val lod: String = "",
    val triangles: Int = 0,
    /** the model's BMS version (1 or 2) */
    val bml: Int = 0,
    /** BMS's hardpoint numbers this model has a slot for (the app's `Station.n`) */
    val hardpoints: List<Int> = emptyList(),
    /** whether a gear-down pose is known for this model (else only gear up is offered) */
    val gearDown: Boolean = false,
)
