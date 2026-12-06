package com.bmscompanion.desktop.importer.ex

import com.bmscompanion.desktop.bridge.Lzma
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Reading Falcon BMS's .bml models, as the extractor's `bml.mjs` reads them for the ground charts (the pavement and the
 * control towers' footprints). `tools/extractor/bml-format.md` has how the format was worked out. In short:
 *
 *   container   "BML\0", a 28-byte header, then an LZMA stream (the extractor rebuilds it as a .lzma for `xz`; here
 *               [Lzma] decodes the same stream with the same properties and size)
 *   header      a variable-length list, then the total vertex count and the number of meshes
 *   mesh table  one entry per mesh, each beginning with its vertex count and the vertex stride (36)
 *   vertices    one array, `total` records of 36 bytes: position, normal, colour, texture coordinates
 *   faces       none stored — each mesh is a plain triangle list, three consecutive vertices at a time
 *
 * The two checks that say a model has been read correctly: the mesh counts sum to exactly the total vertex count, and
 * every mesh count divides by three. Osan's fifteen meshes sum to 180,228 and every one divides by three; read this way
 * its 60,058 ground triangles cover 12.8 million square feet, which is an airbase.
 *
 * Positions are kept as the file's 32-bit floats ([FloatArray]), which is what the extractor's Float32Arrays hold.
 * Read only; nothing here throws (a file that will not read is null).
 */
object ExBml {
    /** One vertex record. Position first, then the normal, which is what makes a mis-read obvious. */
    const val STRIDE = 36
    /** How far off the ground plane a vertex may sit and still be part of the painted surface. */
    const val GROUND_TOL = 0.05
    /** The largest model this reads (the largest pavement model is a few tens of MB unpacked). */
    private const val MAX_BYTES = 192L shl 20

    private class Buf(val b: ByteArray) {
        val bb: ByteBuffer = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        val length get() = b.size
        fun u32(i: Int): Long = bb.getInt(i).toLong() and 0xFFFFFFFFL
        fun f32(i: Int): Float = bb.getFloat(i)
        fun f(i: Int): Double = bb.getFloat(i).toDouble()
    }

    /** The decompressed bytes of a .bml, or null if the file is not one or will not decompress. */
    fun inflate(file: String): ByteArray? {
        val b = try { File(file).readBytes() } catch (_: Exception) { return null }
        if (b.size < 40 || b[0] != 'B'.code.toByte() || b[1] != 'M'.code.toByte() || b[2] != 'L'.code.toByte()) return null
        val rawSize = ByteBuffer.wrap(b, 12, 8).order(ByteOrder.LITTLE_ENDIAN).getLong()
        if (rawSize < 0 || rawSize > MAX_BYTES) return null
        // a handful of models across all the theaters will not decompress
        return Lzma.decode(b.copyOfRange(28, 33), b, 33, rawSize.toInt())
    }

    private class Header(val total: Long, val meshes: Long, val tableAt: Int)
    private class Mesh(val count: Int, val stride: Int, val at: Int)

    /**
     * The counts at the top of the file. Nothing here sits at a fixed offset, because the file opens with a list whose
     * length it declares:
     *
     *   0x00  u32
     *   0x04  u32 n            how many u32s follow
     *   0x08  n x u32
     *   +0    1, 0, totalVertices, meshCount, 1, 0, 1, 4
     *   +32   20 bytes of zeros, then the mesh table
     */
    private fun header(b: Buf): Header? {
        if (b.length < 64) return null
        val n = b.u32(4)
        if (n > 4096) return null
        val at = (8 + 4 * n).toInt()
        if (at + 52 > b.length) return null
        val total = b.u32(at + 8)
        val meshes = b.u32(at + 12)
        if (total == 0L || meshes == 0L || meshes > 8192 || total > 8e6) return null
        return Header(total, meshes, at + 52)
    }

    /**
     * The mesh table: one entry per mesh, each starting with its vertex count and the stride.
     *
     * An entry is 78 bytes, or 78 plus one or more 48-byte blocks — Anshan's tenth mesh carries one. Nothing found so
     * far says which, so the chain is walked trying each length in turn and kept only if it comes out exactly right: as
     * many entries as it takes to use up the header's vertex total exactly, every count a multiple of three. The table
     * ends where the counts have used up every vertex the header declared — not after the number of meshes it states,
     * which is not always the number of entries: Anshan says sixteen and has fourteen.
     */
    private fun meshTable(b: Buf, hdr: Header): List<Mesh>? {
        val lengths = intArrayOf(78, 126, 174, 222, 270)
        fun ok(at: Int): Mesh? {
            if (at + 8 > b.length) return null
            val count = b.u32(at)
            val stride = b.u32(at + 4)
            if (stride != 32L && stride != STRIDE.toLong() && stride != 40L) return null
            if (count > hdr.total || count % 3 != 0L) return null
            return Mesh(count.toInt(), stride.toInt(), at)
        }
        val chain = ArrayList<Mesh>()
        fun walk(at: Int, sum: Long): Boolean {
            if (sum == hdr.total) return chain.size > 0
            if (chain.size >= 4096) return false
            val entry = ok(at) ?: return false
            if (sum + entry.count > hdr.total) return false
            chain += entry
            for (len in lengths) if (walk(at + len, sum + entry.count)) return true
            chain.removeAt(chain.size - 1)
            return false
        }
        return if (walk(hdr.tableAt, 0)) ArrayList(chain) else null
    }

    private fun unitLen(b: Buf, i: Int): Double = Js.hypot(b.f(i + 12), b.f(i + 16), b.f(i + 20))

    /**
     * Where the vertex array begins. It follows the table, but the gap between them is not fixed, so it is found rather
     * than computed: the first offset at which a long run of records all carry a unit normal.
     */
    private fun vertexStart(b: Buf, table: List<Mesh>, perMesh: Boolean): Int {
        val need = table.sumOf { it.count.toLong() * (if (perMesh) it.stride else STRIDE) }
        val from = table[table.size - 1].at + 8
        val to = minOf(b.length - need, from + 4096L)
        if (to < from) return -1                    // the array this reading needs does not fit
        var at = from
        while (at <= to) {
            var ok = true
            val step = if (perMesh) table[0].stride else STRIDE
            val runs = minOf(64, table[0].count)
            var k = 0
            while (k < runs && ok) {
                val i = at + k * step
                if (i + 24 > b.length) { ok = false; break }
                val len = unitLen(b, i)
                if (!(len > 0.97 && len < 1.03)) ok = false
                val x = b.f(i); val y = b.f(i + 4); val z = b.f(i + 8)
                if (!x.isFinite() || !y.isFinite() || !z.isFinite()) ok = false
                if (Math.abs(x) > 60000 || Math.abs(z) > 60000 || Math.abs(y) > 20000) ok = false
                k++
            }
            if (ok) return at
            at++
        }
        return -1
    }

    /** How much of a reading lands on real vertices: a wrong record size puts something that is not a normal at +12. */
    private fun unitNormalShare(b: Buf, table: List<Mesh>, at: Int, perMesh: Boolean): Double {
        var good = 0L; var seen = 0L
        var off = at.toLong()
        for (m in table) {
            val step = if (perMesh) m.stride else STRIDE
            for (k in 0 until m.count) {
                val i = off + k.toLong() * step
                if (i + 24 > b.length) break
                seen++
                val len = unitLen(b, i.toInt())
                if (len > 0.97 && len < 1.03) good++
            }
            off += m.count.toLong() * step
        }
        return if (seen > 0) good.toDouble() / seen else 0.0
    }

    /** A model read as one vertex array: nine floats per triangle (x,y,z three times), model feet. */
    class Model(val tris: FloatArray, val meshes: Int, val total: Long)

    /** `readModel(file)`: a model's triangles in its own feet, or null when the file cannot be read this way. */
    fun readModel(file: String): Model? {
        val raw = inflate(file) ?: return null
        val b = Buf(raw)
        val hdr = header(b) ?: return null
        val table = meshTable(b, hdr) ?: return null

        // Some models give every mesh its own record size and some use one size throughout, and nothing in the file
        // says which. Both are read and the normals decide.
        var bestAt = -1; var bestPer = false; var bestShare = -1.0
        for (perMesh in listOf(false, true)) {
            val at = vertexStart(b, table, perMesh)
            if (at < 0) continue
            val share = unitNormalShare(b, table, at, perMesh)
            if (bestAt < 0 || share > bestShare) { bestAt = at; bestPer = perMesh; bestShare = share }
        }
        if (bestAt < 0 || bestShare < 0.95) return null
        // The vertex array is the bulk of a model file. A reading that leaves most of the file unaccounted for has
        // found something else — a stray pair of numbers that happens to look like a one-triangle mesh.
        val used = table.sumOf { it.count.toLong() * (if (bestPer) it.stride else STRIDE) }
        if (used < (b.length - table[0].at) * 0.6) return null

        val tris = FloatArray((hdr.total / 3).toInt() * 9)
        var n = 0
        var off = bestAt.toLong()
        for (m in table) {
            val step = if (bestPer) m.stride else STRIDE
            var t = 0
            while (t + 2 < m.count) {
                for (j in 0 until 3) {
                    val i = off + (t + j).toLong() * step
                    if (i + 12 > b.length) break
                    val ii = i.toInt()
                    tris[n++] = b.f32(ii); tris[n++] = b.f32(ii + 4); tris[n++] = b.f32(ii + 8)
                }
                t += 3
            }
            off += m.count.toLong() * step
        }
        return Model(tris.copyOf(n), table.size, hdr.total)
    }

    /**
     * `modelTriangles(file)`: every triangle of a building's model, read mesh by mesh. A building's meshes change record
     * size from one to the next (36, 40, 32 bytes — a control tower's glass is a 40-byte mesh between two 36-byte ones)
     * and a mesh may begin a few bytes past where the one before it ended, so each mesh is found where it starts: from
     * where the previous mesh ended, the first offset at which its own record size lands on unit normals. Nine floats per
     * triangle, model feet: x right, y up, z forward. Null when the table does not read or a mesh cannot be found.
     */
    fun modelTriangles(file: String): FloatArray? {
        val raw = inflate(file) ?: return null
        val b = Buf(raw)
        val hdr = header(b) ?: return null
        val table = meshTable(b, hdr) ?: return null
        fun unit(i: Int): Boolean {
            if (i + 24 > b.length) return false
            val len = unitLen(b, i)
            return len > 0.97 && len < 1.03
        }
        fun startsAt(at: Int, m: Mesh): Boolean {
            val n = minOf(m.count, 24)
            var good = 0
            for (k in 0 until n) if (unit(at + k * m.stride)) good++
            // every one of them: a start one record early still passes four in five, and reads the mesh shifted
            return good == n
        }
        var size = 0
        for (m in table) size += (m.count / 3) * 9
        val out = FloatArray(size)
        var o = 0
        var at = table[table.size - 1].at + 8
        for (m in table) {
            var found = -1
            var s = at
            while (s < at + 4096 && s.toLong() + m.count.toLong() * m.stride <= b.length) {
                if (startsAt(s, m)) { found = s; break }
                s++
            }
            if (found < 0) return null
            var t = 0
            while (t + 2 < m.count) {
                for (j in 0 until 3) {
                    val i = found + (t + j) * m.stride
                    out[o++] = b.f32(i); out[o++] = b.f32(i + 4); out[o++] = b.f32(i + 8)
                }
                t += 3
            }
            at = found + m.count * m.stride
        }
        // read right, the last mesh ends where the file does (within a record)
        if (b.length - at > 64) return null
        return if (o == out.size) out else out.copyOf(o)
    }

    /** `groundTriangles(file)`: just the triangles lying flat on the ground (the painted surface), six floats each (x, z). */
    fun groundTriangles(file: String): FloatArray? {
        val model = readModel(file) ?: return null
        val t = model.tris
        var out = FloatArray(1024)
        var o = 0
        var i = 0
        while (i + 8 < t.size) {
            if (Math.abs(t[i + 1].toDouble()) > GROUND_TOL || Math.abs(t[i + 4].toDouble()) > GROUND_TOL || Math.abs(t[i + 7].toDouble()) > GROUND_TOL) { i += 9; continue }
            // A mesh can end on slots holding sentinels rather than points; they are not part of any surface.
            var sane = true
            var j = 0
            while (j < 9) {
                val x = t[i + j].toDouble(); val z = t[i + j + 2].toDouble()
                if (!x.isFinite() || !z.isFinite()) sane = false
                else if (Math.abs(x) > 60000 || Math.abs(z) > 60000) sane = false
                j += 3
            }
            if (sane) {
                if (o + 6 > out.size) out = out.copyOf(out.size * 2)
                out[o++] = t[i]; out[o++] = t[i + 2]; out[o++] = t[i + 3]; out[o++] = t[i + 5]; out[o++] = t[i + 6]; out[o++] = t[i + 8]
            }
            i += 9
        }
        return out.copyOf(o)
    }
}
