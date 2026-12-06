package com.bmscompanion.desktop.importer.ex

import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream

/** One Natural Earth feature of the pack: [rings] as flat `[lon, lat, lon, lat, …]` degrees. */
class NeFeature(val disputed: Boolean, val name: String, val rings: List<DoubleArray>)

/** A box of longitudes and latitudes; a longitude span of 360° or more takes every longitude. */
data class LonLatBox(val minLon: Double, val minLat: Double, val maxLon: Double, val maxLat: Double) {
    fun intersects(x0: Double, y0: Double, x1: Double, y1: Double): Boolean {
        if (y1 < minLat || y0 > maxLat) return false
        if (maxLon - minLon >= 360) return true
        // the box may cross the antimeridian: try it shifted a turn either way
        for (s in doubleArrayOf(0.0, -360.0, 360.0)) if (!(x1 < minLon + s || x0 > maxLon + s)) return true
        return false
    }

    companion object {
        /**
         * A generous box round a terrain of [sizeKm] centred at ([lat], [lon]): every point the geo layers' `near` test
         * (−0.2 … 1.2 of the side) can take lies well inside it, so a feature whose own box misses it is skipped unread.
         */
        fun around(lat: Double, lon: Double, sizeKm: Double): LonLatBox {
            val dLat = sizeKm / 111.0 + 3
            val minLat = Math.max(-90.0, lat - dLat)
            val maxLat = Math.min(90.0, lat + dLat)
            val worst = Math.min(85.0, Math.max(Math.abs(minLat), Math.abs(maxLat)))
            val dLon = dLat / Math.cos(worst * Math.PI / 180)
            return if (dLon >= 180) LonLatBox(-180.0, minLat, 180.0, maxLat) else LonLatBox(lon - dLon, minLat, lon + dLon, maxLat)
        }
    }
}

/**
 * Natural Earth 1:10m (public domain) as the PC program's resource `importer/ne10m.bin.gz` (made by the extractor's
 * nepack.mjs): the four layers geo.mjs reads — 1 boundary lines (land), 2 province lines, 3 countries, 4 provinces —
 * each feature its flags (bit 0 disputed), name, box (1e-5°, big-endian i32) and rings (varint counts, zigzag varint
 * deltas from 0, 0 for each ring). Lines are Natural Earth's own points; the two polygon layers were simplified at
 * 0.003° by the pack.
 *
 * [read] keeps only the features whose box meets the given box; the rest are stepped over without decoding their points.
 */
object ExGeoPack {
    const val BORDERS = 1
    const val PROVINCE_LINES = 2
    const val COUNTRIES = 3
    const val PROVINCES = 4

    /** The pack's bytes (about 8 MB), or null with the reason in [error]. */
    @Volatile var error: String? = null
        private set

    fun bytes(): ByteArray? = try {
        val s = ExGeoPack::class.java.getResourceAsStream("/importer/ne10m.bin.gz") ?: run { error = "the program has no importer/ne10m.bin.gz"; return null }
        GZIPInputStream(s, 1 shl 16).use { g -> ByteArrayOutputStream(9 shl 20).also { g.copyTo(it, 1 shl 16) }.toByteArray() }
    } catch (e: Exception) {
        error = "importer/ne10m.bin.gz could not be read: ${e.message ?: e.javaClass.simpleName}"; null
    }

    /** Layer id → its features meeting [box], in the pack's order (Natural Earth's). Null when the pack is unreadable. */
    fun read(box: LonLatBox, raw: ByteArray? = bytes()): Map<Int, List<NeFeature>>? {
        val b = raw ?: return null
        return try {
            val r = Reader(b)
            val head = "BMSCNE1\n"
            for (c in head) if (r.u8() != c.code) { error = "importer/ne10m.bin.gz is not a BMSCNE1 pack"; return null }
            val out = LinkedHashMap<Int, List<NeFeature>>()
            while (r.pos < b.size) {
                val id = r.u8()
                val count = r.varint().toInt()
                val list = ArrayList<NeFeature>()
                repeat(count) {
                    val flags = r.u8()
                    val nameLen = r.varint().toInt()
                    val name = String(b, r.pos, nameLen, Charsets.UTF_8); r.pos += nameLen
                    val x0 = r.i32() / 1e5; val y0 = r.i32() / 1e5; val x1 = r.i32() / 1e5; val y1 = r.i32() / 1e5
                    val rings = r.varint().toInt()
                    if (!box.intersects(x0, y0, x1, y1)) {
                        repeat(rings) { val n = r.varint().toInt(); repeat(2 * n) { r.skipVarint() } }
                    } else {
                        val rs = ArrayList<DoubleArray>(rings)
                        repeat(rings) {
                            val n = r.varint().toInt()
                            val a = DoubleArray(2 * n)
                            var px = 0L; var py = 0L
                            for (i in 0 until n) {
                                px += unzig(r.varint()); py += unzig(r.varint())
                                a[2 * i] = px / 1e5; a[2 * i + 1] = py / 1e5
                            }
                            rs += a
                        }
                        list += NeFeature(flags and 1 == 1, name, rs)
                    }
                }
                out[id] = list
            }
            out
        } catch (e: Exception) {
            error = "importer/ne10m.bin.gz is damaged: ${e.message ?: e.javaClass.simpleName}"; null
        }
    }

    private fun unzig(v: Long): Long = if (v and 1L == 0L) v ushr 1 else -((v + 1) ushr 1)

    private class Reader(val b: ByteArray) {
        var pos = 0
        fun u8(): Int = b[pos++].toInt() and 0xff
        fun i32(): Int = (u8() shl 24) or (u8() shl 16) or (u8() shl 8) or u8()
        fun varint(): Long {
            var v = 0L; var shift = 0
            while (true) {
                val c = u8()
                v = v or ((c and 0x7f).toLong() shl shift)
                if (c and 0x80 == 0) return v
                shift += 7
            }
        }
        fun skipVarint() { while (b[pos++].toInt() and 0x80 != 0) { } }
    }
}
