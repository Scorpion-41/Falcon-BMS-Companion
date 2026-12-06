package com.bmscompanion.desktop.bridge

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * One Falcon BMS 3-D model (`Models/<id>/Model_<lod>.bml`), read as the sim reads it.
 *
 * The layout was read out of the sim itself (`Falcon BMS.exe` with its pdb: `bp::RTModel::loadFromFile`,
 * `RTModel::readNodeFromFile` and each node's `readFromBuffer`); `tools/extractor/bml-format.md` has the whole of it.
 *
 *   file          "BML\0", u32 version, u32 compression (2 = LZMA), u64 size, u64 packed size, the LZMA properties
 *                 (5 bytes) at 0x1C and the stream from 0x21
 *   unpacked      u32; version 1: u32 n + n texture numbers (`KoreaObj/<n>.dds`), version 2: u32 n + n material names
 *                 (u32 length + bytes); then u32 index format, u32, u32 vertex count, u32 node count, the nodes, u32 +
 *                 the index buffer, u32 + the vertex buffer
 *   node          u32 type, u32 id, u32 version, then by type: 1 primitive, 2 DOF, 3 DOF end, 4 switch, 5 switch end,
 *                 6 slot, 7 slot end, 8 render control
 *
 * The nodes are a tree written in order: a DOF, a switch or a slot opens a group that its end node closes. A DOF and a
 * slot carry a transform (scale, then a 3 x 3 rotation applied to the row vector, then a translation) that every
 * vertex inside it goes through, the innermost first; a switch shows one of its branches. A primitive is a run of the
 * vertex buffer (36-byte records: position, normal, colour, texture coordinates) drawn as a triangle list (topology 4),
 * a strip (5), lines or points. The model's axes are x to starboard, y up and z forward (a left-handed frame: the
 * Nimitz's island stands at +x, a T-72's gun points to +z). Nothing here throws: [read] answers null with [lastError]
 * saying why.
 */
class BmlModel(
    val textures: List<Int>,
    val nodes: List<Node>,
    private val vb: ByteBuffer,
    /** the BML version: 1 (legacy, textures by number in `KoreaObj`) or 2 (PBR, materials by name) */
    val version: Int = 1,
    /** version 2: the material names a primitive's [Primitive.material] indexes (version 1: empty, see [textures]) */
    val materials: List<String> = emptyList(),
    /** `mIBFormat`: 1 = 16-bit indices, 2 = 32-bit (the index buffer is not read: it is the identity) */
    val indexFormat: Int = 0,
    /** the header's vertex count (a third of it is the triangle count of a model of triangle lists) */
    val vertexCount: Int = 0,
    /** the unpacked size, for a cache's budget */
    val bytes: Int = 0,
) {
    sealed class Node(val id: Int)
    /**
     * A run of the vertex buffer. [material] (version 2) indexes [materials]; [texture] (version 1, `textureIndex0`)
     * indexes the model's texture list within a texture set, -1 untextured; [renderState] (`STATE_*`) and
     * [vertexType] (`VertexType`) are version 1's.
     */
    class Primitive(
        id: Int, val topology: Int, val vbOffset: Int, val count: Int, val stride: Int,
        val material: Int = -1, val texture: Int = -1, val renderState: Int = 0, val vertexType: Int = 0,
    ) : Node(id)
    /**
     * [type] 0 rotates, 1 slides, 2 scales (`bp::RTModelDofNode::DofType`); [min], [max], [mul] and [flags] (bit 0
     * clamp, bit 1 negate, bit 2 normalise) shape the value a pose gives it ([mesh]).
     */
    class Dof(
        id: Int, val dof: Int, val type: Int, val scale: FloatArray, val rot: FloatArray, val move: FloatArray,
        val min: Float = 0f, val max: Float = 0f, val mul: Float = 1f, val flags: Int = 0,
    ) : Node(id)
    class Slot(id: Int, val slot: Int, val rot: FloatArray, val move: FloatArray) : Node(id)
    class Switch(id: Int, val switch: Int, val branch: Int, val inverted: Boolean) : Node(id)
    class End(id: Int, val type: Int) : Node(id)
    class Control(id: Int) : Node(id)

    /** A transform of the tree: scale, the row-vector rotation (row-major 3 x 3), then the move. */
    class Xf(val scale: FloatArray, val rot: FloatArray, val move: FloatArray)

    /**
     * Every triangle of the model as the sim shows it at rest, by the sim's own rules (`RTModel::draw`):
     * - a DOF at value 0: a rotating one (type 0) is its stored rotation and move, a sliding one (1) moves nothing (its
     *   "move" is the axis it slides along), a scaling one (2) is its move alone;
     * - a switch shows a branch when that bit of the switch's value is set, or for an inverted switch (its flag) when
     *   it is not. Each switch is given the bit of its lowest ordinary branch (the first of an SA-6's six track
     *   frames; a ZPU-2's deployed gun rather than the inverted alternative drawn on top of it; a missile's plume, an
     *   inverted switch alone, stays off);
     * - on each slot whose number is in [slots], that model's triangles (a launcher's missiles), at the slot.
     * Nine floats a triangle, model feet, appended to [out]; [outer] is the transform this whole model sits in.
     */
    fun triangles(out: FloatList, slots: Map<Int, BmlModel> = emptyMap(), outer: List<Xf> = emptyList()) {
        val lowest = HashMap<Int, Int>()
        for (n in nodes) if (n is Switch && !n.inverted) lowest[n.switch] = minOf(lowest[n.switch] ?: Int.MAX_VALUE, n.branch)
        fun shows(s: Switch): Boolean {
            val bit = lowest[s.switch] ?: 0
            return if (s.inverted) s.branch != bit else s.branch == bit
        }
        class Frame(val xf: List<Xf>, val shown: Boolean)
        val stack = ArrayList<Frame>()
        stack += Frame(outer, true)
        val v = FloatArray(3)
        for (n in nodes) {
            val top = stack.last()
            when (n) {
                is Dof -> stack += when (n.type) {
                    0 -> Frame(listOf(Xf(ONE, n.rot, n.move)) + top.xf, top.shown)
                    2 -> Frame(listOf(Xf(ONE, IDENTITY, n.move)) + top.xf, top.shown)
                    else -> Frame(top.xf, top.shown)
                }
                is Slot -> {
                    val xf = listOf(Xf(ONE, n.rot, n.move)) + top.xf
                    stack += Frame(xf, top.shown)
                    if (top.shown) slots[n.slot]?.triangles(out, emptyMap(), xf)
                }
                is Switch -> stack += Frame(top.xf, top.shown && shows(n))
                is End -> if (stack.size > 1) stack.removeAt(stack.size - 1)
                is Control -> Unit
                is Primitive -> {
                    if (!top.shown || n.stride < 12 || n.count < 3) continue
                    if (n.vbOffset < 0 || n.vbOffset.toLong() + n.count.toLong() * n.stride > vb.capacity()) continue
                    fun vertex(k: Int) {
                        val o = n.vbOffset + k * n.stride
                        v[0] = vb.getFloat(o); v[1] = vb.getFloat(o + 4); v[2] = vb.getFloat(o + 8)
                        apply(top.xf, v)
                        out.add(v[0]); out.add(v[1]); out.add(v[2])
                    }
                    when (n.topology) {
                        LIST -> { var k = 0; while (k + 2 < n.count) { vertex(k); vertex(k + 1); vertex(k + 2); k += 3 } }
                        STRIP -> for (k in 0 until n.count - 2) {
                            if (k % 2 == 0) { vertex(k); vertex(k + 1); vertex(k + 2) } else { vertex(k + 1); vertex(k); vertex(k + 2) }
                        }
                        else -> Unit // lines and points: lamps, aerials, nothing with an area
                    }
                }
            }
        }
    }

    /** Switch values (a bit per branch) and DOF values for [mesh]; whatever is not named is 0, as in the sim. */
    class Pose(
        val switches: Map<Int, Int> = emptyMap(),
        val dofs: Map<Int, Float> = emptyMap(),
        /** DOFs and switches whose triangles [mesh] marks ([MeshOut.triMark]: the DOF's number, else 1000 + the switch's) */
        val markDofs: Set<Int> = emptySet(),
        val markSwitches: Set<Int> = emptySet(),
    )

    /**
     * Where [mesh] puts its triangles: per vertex the position (3 floats), the normal (3), the texture coordinates (2,
     * v down from the picture's top row) and the colour (ARGB; white where the record has none); per triangle the
     * primitive it came from ([prims], by [triPrim]) and the caller's [tag] at the time.
     */
    class MeshOut {
        val pos = FloatList(); val nrm = FloatList(); val uv = FloatList()
        var col = IntArray(1 shl 12); var vertices = 0
        var triPrim = IntArray(1 shl 10); var triTag = IntArray(1 shl 10); var triMark = IntArray(1 shl 10); var triangles = 0
        val prims = ArrayList<Primitive>()
        private val primIndex = java.util.IdentityHashMap<Primitive, Int>()
        /** set by the caller before each [mesh]: which part the next triangles belong to */
        var tag = 0
        internal fun prim(p: Primitive): Int = primIndex.getOrPut(p) { prims += p; prims.size - 1 }
        internal fun color(c: Int) {
            if (vertices == col.size) col = col.copyOf(col.size * 2)
            col[vertices++] = c
        }
        internal fun triangle(prim: Int, mark: Int = -1) {
            if (triangles == triPrim.size) {
                triPrim = triPrim.copyOf(triangles * 2); triTag = triTag.copyOf(triangles * 2); triMark = triMark.copyOf(triangles * 2)
            }
            triPrim[triangles] = prim; triTag[triangles] = tag; triMark[triangles] = mark; triangles++
        }
    }

    /** A DOF's value as `RTModel::draw` takes it: negated (flag bit 1), clamped (bit 0), normalised (bit 2), times the multiplier. */
    private fun dofValue(d: Dof, value: Float): Float {
        var v = value
        if (d.flags and 2 != 0) v = -v
        if (d.flags and 1 != 0) v = v.coerceIn(minOf(d.min, d.max), maxOf(d.min, d.max))
        if (d.flags and 4 != 0 && d.max != d.min) {
            v = (v - d.min) / (d.max - d.min)
            if (d.type == 0) v *= 0.0174533f
        }
        return v * d.mul
    }

    /**
     * Every shown triangle of the model posed by [pose], by the sim's rules (`RTModel::draw`), with its attributes:
     * - a switch branch shows when bit `branch` of the switch's value is set (an inverted one when it is clear);
     * - a rotating DOF (type 0) turns about its node's local z axis by minus its value (`x' = x cos a + y sin a`,
     *   `y' = -x sin a + y cos a`), then its stored rotation and move; a sliding one (1) moves by value x its move; a
     *   scaling one (2) scales by `1 - (1 - scale) x value`, then its move;
     * - a primitive's vertex records by their stride: 48 (version 2: position, normal at 12, uv at 36), 36 (version 1
     *   opaque: uv at 28), 40 (version 1 lit alpha: colour at 24, uv at 32), 32 (version 1 untextured: colour at 24).
     * Triangle and strip primitives only. Answers each slot's transform (innermost first, [outer] last), the first
     * of each number, posed, shown or not: what a store hung on that slot sits in.
     */
    fun mesh(pose: Pose, out: MeshOut, outer: List<Xf> = emptyList()): Map<Int, List<Xf>> {
        class Frame(val xf: List<Xf>, val shown: Boolean, val mark: Int = -1)
        val stack = ArrayList<Frame>()
        stack += Frame(outer, true, -1)
        val slots = HashMap<Int, List<Xf>>()
        val v = FloatArray(3); val nv = FloatArray(3)
        for (n in nodes) {
            val top = stack.last()
            when (n) {
                is Dof -> {
                    val value = dofValue(n, pose.dofs[n.dof] ?: 0f)
                    val mk = if ((top.mark < 0 || top.mark >= 1000) && n.dof in pose.markDofs) n.dof else top.mark
                    stack += when (n.type) {
                        0 -> {
                            val c = kotlin.math.cos(value); val s = kotlin.math.sin(value)
                            val rz = floatArrayOf(c, -s, 0f, s, c, 0f, 0f, 0f, 1f)
                            Frame(listOf(Xf(ONE, mul3(rz, n.rot), n.move)) + top.xf, top.shown, mk)
                        }
                        1 -> Frame(listOf(Xf(ONE, IDENTITY, floatArrayOf(value * n.move[0], value * n.move[1], value * n.move[2]))) + top.xf, top.shown, mk)
                        2 -> {
                            val sc = FloatArray(3) { 1f - (1f - n.scale[it]) * value }
                            Frame(listOf(Xf(sc, IDENTITY, n.move)) + top.xf, top.shown, mk)
                        }
                        else -> Frame(top.xf, top.shown, mk)
                    }
                }
                is Slot -> {
                    val xf = listOf(Xf(ONE, n.rot, n.move)) + top.xf
                    stack += Frame(xf, top.shown, top.mark)
                    if (n.slot !in slots) slots[n.slot] = xf
                }
                is Switch -> {
                    val on = ((pose.switches[n.switch] ?: 0) ushr n.branch.coerceIn(0, 31)) and 1 == 1 && n.branch in 0..31
                    val mk = if (top.mark < 0 && n.switch in pose.markSwitches) 1000 + n.switch else top.mark
                    stack += Frame(top.xf, top.shown && (if (n.inverted) !on else on), mk)
                }
                is End -> if (stack.size > 1) stack.removeAt(stack.size - 1)
                is Control -> Unit
                is Primitive -> {
                    if (!top.shown || n.stride < 12 || n.count < 3) continue
                    if (n.topology != LIST && n.topology != STRIP) continue
                    if (n.vbOffset < 0 || n.vbOffset.toLong() + n.count.toLong() * n.stride > vb.capacity()) continue
                    val uvAt = when (n.stride) { 48 -> 36; 36 -> 28; 40 -> 32; else -> -1 }
                    val nrmAt = if (n.stride >= 24) 12 else -1
                    val colAt = if (version == 1 && (n.stride == 40 || n.stride == 32)) 24 else -1
                    val pi = out.prim(n)
                    fun vertex(k: Int) {
                        val o = n.vbOffset + k * n.stride
                        v[0] = vb.getFloat(o); v[1] = vb.getFloat(o + 4); v[2] = vb.getFloat(o + 8)
                        apply(top.xf, v)
                        out.pos.add(v[0]); out.pos.add(v[1]); out.pos.add(v[2])
                        if (nrmAt >= 0) {
                            nv[0] = vb.getFloat(o + nrmAt); nv[1] = vb.getFloat(o + nrmAt + 4); nv[2] = vb.getFloat(o + nrmAt + 8)
                            rotate(top.xf, nv)
                        } else { nv[0] = 0f; nv[1] = 0f; nv[2] = 0f }
                        out.nrm.add(nv[0]); out.nrm.add(nv[1]); out.nrm.add(nv[2])
                        if (uvAt >= 0) { out.uv.add(vb.getFloat(o + uvAt)); out.uv.add(vb.getFloat(o + uvAt + 4)) } else { out.uv.add(0f); out.uv.add(0f) }
                        // the colour record: bytes R, G, B, A
                        out.color(if (colAt >= 0) {
                            val c = vb.getInt(o + colAt)
                            ((c ushr 24) shl 24) or ((c and 0xFF) shl 16) or (((c ushr 8) and 0xFF) shl 8) or ((c ushr 16) and 0xFF)
                        } else -1)
                    }
                    when (n.topology) {
                        LIST -> { var k = 0; while (k + 2 < n.count) { vertex(k); vertex(k + 1); vertex(k + 2); out.triangle(pi, top.mark); k += 3 } }
                        STRIP -> for (k in 0 until n.count - 2) {
                            if (k % 2 == 0) { vertex(k); vertex(k + 1); vertex(k + 2) } else { vertex(k + 1); vertex(k); vertex(k + 2) }
                            out.triangle(pi, top.mark)
                        }
                    }
                }
            }
        }
        return slots
    }

    /** A normal through the rotations (scales and moves left out), made unit length again. */
    private fun rotate(xf: List<Xf>, v: FloatArray) {
        var x = v[0]; var y = v[1]; var z = v[2]
        for (t in xf) {
            val r = t.rot
            val nx = x * r[0] + y * r[3] + z * r[6]
            val ny = x * r[1] + y * r[4] + z * r[7]
            val nz = x * r[2] + y * r[5] + z * r[8]
            x = nx; y = ny; z = nz
        }
        val l = kotlin.math.sqrt(x * x + y * y + z * z)
        if (l > 1e-6f) { v[0] = x / l; v[1] = y / l; v[2] = z / l } else { v[0] = 0f; v[1] = 0f; v[2] = 0f }
    }

    /** A point through a slot's transforms (as a vertex in it would go). */
    fun place(xf: List<Xf>, v: FloatArray) = apply(xf, v)

    private fun mul3(a: FloatArray, b: FloatArray): FloatArray = FloatArray(9) { i ->
        val r = i / 3; val c = i % 3
        a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c]
    }

    private fun apply(xf: List<Xf>, v: FloatArray) {
        var x = v[0]; var y = v[1]; var z = v[2]
        for (t in xf) {
            val xs = x * t.scale[0]; val ys = y * t.scale[1]; val zs = z * t.scale[2]
            val r = t.rot
            val nx = xs * r[0] + ys * r[3] + zs * r[6] + t.move[0]
            val ny = xs * r[1] + ys * r[4] + zs * r[7] + t.move[1]
            val nz = xs * r[2] + ys * r[5] + zs * r[8] + t.move[2]
            x = nx; y = ny; z = nz
        }
        v[0] = x; v[1] = y; v[2] = z
    }

    /** A growable float array (a model is a few thousand triangles; a carrier ninety thousand). */
    class FloatList(capacity: Int = 1 shl 14) {
        var data = FloatArray(capacity)
        var size = 0
        fun add(f: Float) {
            if (size == data.size) data = data.copyOf(data.size * 2)
            data[size++] = f
        }
    }

    companion object {
        const val LIST = 4
        const val STRIP = 5
        private val ONE = floatArrayOf(1f, 1f, 1f)
        private val IDENTITY = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

        /** A point through a list of transforms (innermost first), as a vertex there would go. */
        fun placeStatic(xf: List<Xf>, v: FloatArray) {
            var x = v[0]; var y = v[1]; var z = v[2]
            for (t in xf) {
                val xs = x * t.scale[0]; val ys = y * t.scale[1]; val zs = z * t.scale[2]
                val r = t.rot
                val nx = xs * r[0] + ys * r[3] + zs * r[6] + t.move[0]
                val ny = xs * r[1] + ys * r[4] + zs * r[7] + t.move[1]
                val nz = xs * r[2] + ys * r[5] + zs * r[8] + t.move[2]
                x = nx; y = ny; z = nz
            }
            v[0] = x; v[1] = y; v[2] = z
        }

        /** Why the last [read] answered null (a developer check prints it). */
        @Volatile var lastError: String? = null
            private set

        /** The model in [file], or null (see [lastError]). */
        fun read(file: File): BmlModel? {
            val raw = try { file.readBytes() } catch (e: Throwable) { lastError = "cannot read ${file.name}: ${e.message}"; return null }
            return parse(raw, file.name)
        }

        fun parse(raw: ByteArray, name: String = "model"): BmlModel? {
            try {
                val bytes = unpack(raw, name, Int.MAX_VALUE) ?: return null
                val h = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
                return nodes(bytes, h.getInt(4), name)
            } catch (e: Throwable) {
                lastError = "$name: ${e.javaClass.simpleName} ${e.message}"
                return null
            }
        }

        /**
         * The unpacked model (at most [limit] bytes of it): compression 0 stored, 1 a raw LZ4 block from 0x1C
         * (`LZ4_decompress_safe`), 2 LZMA (properties at 0x1C, the stream from 0x21).
         */
        private fun unpack(raw: ByteArray, name: String, limit: Int): ByteArray? {
            if (raw.size < 0x22 || raw[0] != 'B'.code.toByte() || raw[1] != 'M'.code.toByte() || raw[2] != 'L'.code.toByte()) {
                lastError = "$name is not a BML file"; return null
            }
            val h = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
            val compression = h.getInt(8)
            val size = h.getLong(12)
            if (size <= 0 || size > 256L shl 20) { lastError = "$name states a size of $size"; return null }
            val want = minOf(size, limit.toLong()).toInt()
            return when (compression) {
                2 -> Lzma.decode(raw.copyOfRange(0x1C, 0x21), raw, 0x21, want)
                1 -> lz4(raw, 0x1C, want)
                0 -> raw.copyOfRange(0x1C, minOf(raw.size, 0x1C + want))
                else -> null
            } ?: run { lastError = "$name: compression $compression could not be unpacked"; null }
        }

        /**
         * A raw LZ4 block from [offset] (tokens: literal length, literals, a two-byte offset, match length + 4), decoded
         * until [want] bytes are out; null when it is damaged or ends short of them.
         */
        internal fun lz4(src: ByteArray, offset: Int, want: Int): ByteArray? = try { lz4Block(src, offset, want) } catch (_: Throwable) { null }

        private fun lz4Block(src: ByteArray, offset: Int, want: Int): ByteArray? {
            val out = ByteArray(want)
            var i = offset
            var o = 0
            val n = src.size
            while (i < n && o < want) {
                val tok = src[i++].toInt() and 0xFF
                var ll = tok ushr 4
                if (ll == 15) while (true) { val c = src[i++].toInt() and 0xFF; ll += c; if (c != 255) break }
                val take = minOf(ll, want - o)
                System.arraycopy(src, i, out, o, take)
                o += take; i += ll
                if (o >= want || i >= n) break
                val off = (src[i].toInt() and 0xFF) or ((src[i + 1].toInt() and 0xFF) shl 8)
                i += 2
                var ml = tok and 15
                if (ml == 15) while (true) { val c = src[i++].toInt() and 0xFF; ml += c; if (c != 255) break }
                ml += 4
                val st = o - off
                if (off <= 0 || st < 0) return null
                val m = minOf(ml, want - o)
                for (k in 0 until m) out[o + k] = out[st + k]
                o += m
            }
            return if (o == want) out else null
        }

        /** What a model file says of itself before its nodes: version, compression and vertex count. */
        class Head(val version: Int, val compression: Int, val vertexCount: Int)

        /** [file]'s [Head], unpacking only its start (a level of detail is chosen by it without unpacking the rest). */
        fun head(file: File): Head? = try {
            val raw = file.readBytes()
            val h = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
            val version = h.getInt(4)
            val size = h.getLong(12)
            var limit = 1 shl 16
            var answer: Head? = null
            while (answer == null) {
                val b = unpack(raw, file.name, limit) ?: break
                val r = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
                try {
                    r.getInt()
                    val n = r.getInt()
                    require(n in 0..4096)
                    if (version == 1) r.position(r.position() + 4 * n)
                    else repeat(n) { val len = r.getInt(); require(len in 0..0xFFFF); r.position(r.position() + len) }
                    r.getInt(); r.getInt()
                    answer = Head(version, h.getInt(8), r.getInt())
                } catch (e: Throwable) {
                    if (b.size.toLong() >= size || e is IllegalArgumentException) break
                    limit *= 4
                }
            }
            answer
        } catch (_: Throwable) { null }

        private fun nodes(b: ByteArray, version: Int, name: String): BmlModel? {
            val r = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
            fun u(): Int = r.getInt()
            fun f(): Float = r.getFloat()
            fun floats(n: Int) = FloatArray(n) { f() }
            u() // script number
            val textures = ArrayList<Int>()
            val materials = ArrayList<String>()
            when (version) {
                1 -> { val n = u(); require(n in 0..4096); repeat(n) { textures += u() } }
                2 -> {
                    val n = u(); require(n in 0..4096)
                    repeat(n) {
                        val len = u(); require(len in 0..0xFFFF)
                        materials += String(b, r.position(), len, Charsets.ISO_8859_1).trimEnd('\u0000')
                        r.position(r.position() + len)
                    }
                }
                else -> { lastError = "$name: model version $version"; return null }
            }
            val indexFormat = u()
            u()
            val vertexCount = u()
            val count = u()
            if (count !in 0..100_000) { lastError = "$name: $count nodes"; return null }
            val nodes = ArrayList<Node>(count)
            repeat(count) {
                val type = u(); val id = u(); val v = u()
                nodes += when (type) {
                    1 -> {
                        val topology = u(); u(); u(); u(); u()
                        val vbOffset = u(); val n = u(); val stride = u()
                        r.position(r.position() + 12 + 2) // centre, two flags
                        if (v == 1) {
                            // vertexType, renderState, ptype, textureIndex0, textureIndex1
                            val vt = u(); val rs = u(); u(); val t0 = u(); u()
                            Primitive(id, topology, vbOffset, n, stride, texture = t0, renderState = rs, vertexType = vt)
                        } else {
                            val mat = r.getShort().toInt() and 0xFFFF
                            Primitive(id, topology, vbOffset, n, stride, material = mat)
                        }
                    }
                    2 -> {
                        // number, type, min, max, multiplier, flags, scale, move, rotation
                        val dof = u(); val type = u(); val mn = f(); val mx = f(); val mul = f(); val flags = u()
                        val scale = floats(3); val move = floats(3); val rot = floats(9)
                        Dof(id, dof, type, scale, rot, move, mn, mx, mul, flags)
                    }
                    4 -> { val sw = u(); val branch = u(); val inverted = r.get().toInt() != 0; Switch(id, sw, branch, inverted) }
                    6 -> { val slot = u(); val rot = floats(9); val move = floats(3); Slot(id, slot, rot, move) }
                    8 -> { r.position(r.position() + 36); Control(id) }
                    3, 5, 7 -> End(id, type)
                    else -> { lastError = "$name: node type $type at ${r.position() - 12}"; return null }
                }
            }
            val ib = u()
            require(ib in 0..r.remaining())
            r.position(r.position() + ib)
            val vbBytes = u()
            require(vbBytes in 0..r.remaining())
            val vb = ByteBuffer.wrap(b, r.position(), vbBytes).slice().order(ByteOrder.LITTLE_ENDIAN)
            return BmlModel(textures, nodes, vb, version, materials, indexFormat, vertexCount, b.size)
        }
    }
}
