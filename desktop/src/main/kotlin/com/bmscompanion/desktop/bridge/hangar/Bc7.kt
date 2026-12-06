package com.bmscompanion.desktop.bridge.hangar

/**
 * A BC7 block decoder (all eight modes), after the format's definition in the Direct3D 11 functional specification:
 * the mode is the lowest set bit of the first byte; then partition, rotation and index-selection bits, the endpoints
 * component by component (every endpoint's red, then green, blue, alpha), the P-bits, and the indices with one bit
 * less at each subset's anchor pixel. Endpoints are expanded to 8 bits by repeating their top bits; colours are
 * interpolated with the format's 2/3/4-bit weights. `BC7_UNORM` and `BC7_UNORM_SRGB` decode alike (the values are
 * what the picture shows). A reserved mode (first byte 0) decodes as transparent black, as the specification says.
 */
object Bc7 {
    private class Mode(
        val subsets: Int, val partitionBits: Int, val rotationBits: Int, val selectionBit: Int,
        val colourBits: Int, val alphaBits: Int, val endpointP: Boolean, val sharedP: Boolean,
        val indexBits: Int, val index2Bits: Int,
    )

    private val MODES = arrayOf(
        Mode(3, 4, 0, 0, 4, 0, true, false, 3, 0),
        Mode(2, 6, 0, 0, 6, 0, false, true, 3, 0),
        Mode(3, 6, 0, 0, 5, 0, false, false, 2, 0),
        Mode(2, 6, 0, 0, 7, 0, true, false, 2, 0),
        Mode(1, 0, 2, 1, 5, 6, false, false, 2, 3),
        Mode(1, 0, 2, 0, 7, 8, false, false, 2, 2),
        Mode(1, 0, 0, 0, 7, 7, true, false, 4, 0),
        Mode(2, 6, 0, 0, 5, 5, true, false, 2, 0),
    )

    private val W2 = intArrayOf(0, 21, 43, 64)
    private val W3 = intArrayOf(0, 9, 18, 27, 37, 46, 55, 64)
    private val W4 = intArrayOf(0, 4, 9, 13, 17, 21, 26, 30, 34, 38, 43, 47, 51, 55, 60, 64)

    /** The 64 two-subset partitions: bit i set = pixel i is in subset 1. */
    val P2 = intArrayOf(
        0xCCCC, 0x8888, 0xEEEE, 0xECC8, 0xC880, 0xFEEC, 0xFEC8, 0xEC80, 0xC800, 0xFFEC, 0xFE80, 0xE800, 0xFFE8, 0xFF00, 0xFFF0, 0xF000,
        0xF710, 0x008E, 0x7100, 0x08CE, 0x008C, 0x7310, 0x3100, 0x8CCE, 0x088C, 0x3110, 0x6666, 0x366C, 0x17E8, 0x0FF0, 0x718E, 0x399C,
        0xAAAA, 0xF0F0, 0x5A5A, 0x33CC, 0x3C3C, 0x55AA, 0x9696, 0xA55A, 0x73CE, 0x13C8, 0x324C, 0x3BDC, 0x6996, 0xC33C, 0x9966, 0x0660,
        0x0272, 0x04E4, 0x4E40, 0x2720, 0xC936, 0x936C, 0x39C6, 0x639C, 0x9336, 0x9CC6, 0x817E, 0xE718, 0xCCF0, 0x0FCC, 0x7744, 0xEE22,
    )

    /** The 64 three-subset partitions, 16 pixels each. */
    val P3: Array<IntArray> = arrayOf(
        "0011001102212222", "0001001122112221", "0000200122112211", "0222002200110111",
        "0000000011221122", "0011001100220022", "0022002211111111", "0011001122112211",
        "0000000011112222", "0000111111112222", "0000111122222222", "0012001200120012",
        "0112011201120112", "0122012201220122", "0011011211221222", "0011200122002220",
        "0001001101121122", "0111001120012200", "0000112211221122", "0022002200221111",
        "0111011102220222", "0001000122212221", "0000001101220122", "0000110022102210",
        "0122012200110000", "0012001211222222", "0110122112210110", "0000011012211221",
        "0022110211020022", "0110011020022222", "0011012201220011", "0000200022112221",
        "0000000211221222", "0222002200120011", "0011001200220222", "0120012001200120",
        "0000111122220000", "0120120120120120", "0120201212010120", "0011220011220011",
        "0011112222000011", "0101010122222222", "0000000021212121", "0022112200221122",
        "0022001100220011", "0220122102201221", "0101222222220101", "0000212121212121",
        "0101010101012222", "0222011102220111", "0002111200021112", "0000211221122112",
        "0222011101110222", "0002111211120002", "0110011001102222", "0000000021122112",
        "0110011022222222", "0022001100110022", "0022112211220022", "0000000000002112",
        "0002000100020001", "0222122202221222", "0101222222222222", "0111201122012220",
    ).map { s -> IntArray(16) { s[it] - '0' } }.toTypedArray()

    /** The anchor pixel of subset 1 in a two-subset partition. */
    val A2 = intArrayOf(
        15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15,
        15, 2, 8, 2, 2, 8, 8, 15, 2, 8, 2, 2, 8, 8, 2, 2,
        15, 15, 6, 8, 2, 8, 15, 15, 2, 8, 2, 2, 2, 15, 15, 6,
        6, 2, 6, 8, 15, 15, 2, 2, 15, 15, 15, 15, 15, 2, 2, 15,
    )

    /** The anchor pixels of subsets 1 and 2 in a three-subset partition. */
    val A3a = intArrayOf(
        3, 3, 15, 15, 8, 3, 15, 15, 8, 8, 6, 6, 6, 5, 3, 3,
        3, 3, 8, 15, 3, 3, 6, 10, 5, 8, 8, 6, 8, 5, 15, 15,
        8, 15, 3, 5, 6, 10, 8, 15, 15, 3, 15, 5, 15, 15, 15, 15,
        3, 15, 5, 5, 5, 8, 5, 10, 5, 10, 8, 13, 15, 12, 3, 3,
    )
    val A3b = intArrayOf(
        15, 8, 8, 3, 15, 15, 3, 8, 15, 15, 15, 15, 15, 15, 15, 8,
        15, 8, 15, 3, 15, 8, 15, 8, 3, 15, 6, 10, 15, 15, 10, 8,
        15, 3, 15, 10, 10, 8, 9, 10, 6, 15, 8, 15, 3, 6, 6, 8,
        15, 3, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 3, 15, 15, 8,
    )

    /** Where in the 16 bytes the next field is read from, least significant bit first. */
    private class Bits(val b: ByteArray, val o: Int) {
        var pos = 0
        fun take(n: Int): Int {
            var v = 0
            for (i in 0 until n) {
                val p = pos + i
                v = v or ((((b[o + (p ushr 3)].toInt() ushr (p and 7)) and 1)) shl i)
            }
            pos += n
            return v
        }
    }

    private fun subsetOf(subsets: Int, partition: Int, pixel: Int): Int = when (subsets) {
        2 -> (P2[partition] ushr pixel) and 1
        3 -> P3[partition][pixel]
        else -> 0
    }

    private fun isAnchor(subsets: Int, partition: Int, pixel: Int): Boolean = when {
        pixel == 0 -> true
        subsets == 2 -> A2[partition] == pixel
        subsets == 3 -> A3a[partition] == pixel || A3b[partition] == pixel
        else -> false
    }

    /** An endpoint of [bits] bits as 8, its top bits repeated into the low ones. */
    private fun expand(v: Int, bits: Int): Int {
        if (bits >= 8) return v and 0xFF
        val x = v shl (8 - bits)
        return (x or (x ushr bits)) and 0xFF
    }

    /** One 16-byte block at [o] of [b] into [out] (16 ARGB pixels, row by row). */
    fun decode(b: ByteArray, o: Int, out: IntArray) {
        val first = b[o].toInt() and 0xFF
        if (first == 0) { out.fill(0); return }
        val m = Integer.numberOfTrailingZeros(first)
        val mode = MODES[m]
        val r = Bits(b, o)
        r.take(m + 1)
        val partition = r.take(mode.partitionBits)
        val rotation = r.take(mode.rotationBits)
        val selection = r.take(mode.selectionBit)
        val ends = mode.subsets * 2
        // endpoints[e][c], c = r, g, b, a
        val ep = Array(ends) { IntArray(4) }
        for (c in 0 until 3) for (e in 0 until ends) ep[e][c] = r.take(mode.colourBits)
        if (mode.alphaBits > 0) for (e in 0 until ends) ep[e][3] = r.take(mode.alphaBits)
        var colourBits = mode.colourBits
        var alphaBits = mode.alphaBits
        if (mode.endpointP) {
            for (e in 0 until ends) {
                val p = r.take(1)
                for (c in 0 until 4) ep[e][c] = (ep[e][c] shl 1) or p
            }
            colourBits++; if (alphaBits > 0) alphaBits++
        } else if (mode.sharedP) {
            for (s in 0 until mode.subsets) {
                val p = r.take(1)
                for (e in s * 2 until s * 2 + 2) for (c in 0 until 4) ep[e][c] = (ep[e][c] shl 1) or p
            }
            colourBits++; if (alphaBits > 0) alphaBits++
        }
        for (e in 0 until ends) {
            for (c in 0 until 3) ep[e][c] = expand(ep[e][c], colourBits)
            ep[e][3] = if (mode.alphaBits > 0) expand(ep[e][3], alphaBits) else 255
        }
        val idx = IntArray(16)
        for (i in 0 until 16) idx[i] = r.take(mode.indexBits - if (isAnchor(mode.subsets, partition, i)) 1 else 0)
        val idx2 = IntArray(16)
        if (mode.index2Bits > 0) for (i in 0 until 16) idx2[i] = r.take(mode.index2Bits - if (i == 0) 1 else 0)
        for (i in 0 until 16) {
            val s = subsetOf(mode.subsets, partition, i)
            val e0 = ep[2 * s]; val e1 = ep[2 * s + 1]
            val cw: Int; val aw: Int
            if (mode.index2Bits == 0) {
                cw = weight(mode.indexBits, idx[i]); aw = cw
            } else if (selection == 0) {
                cw = weight(mode.indexBits, idx[i]); aw = weight(mode.index2Bits, idx2[i])
            } else {
                cw = weight(mode.index2Bits, idx2[i]); aw = weight(mode.indexBits, idx[i])
            }
            var cr = interp(e0[0], e1[0], cw); var cg = interp(e0[1], e1[1], cw); var cb = interp(e0[2], e1[2], cw)
            var ca = interp(e0[3], e1[3], aw)
            when (rotation) {
                1 -> { val t = ca; ca = cr; cr = t }
                2 -> { val t = ca; ca = cg; cg = t }
                3 -> { val t = ca; ca = cb; cb = t }
            }
            out[i] = (ca shl 24) or (cr shl 16) or (cg shl 8) or cb
        }
    }

    private fun weight(bits: Int, i: Int): Int = when (bits) { 2 -> W2[i]; 3 -> W3[i]; else -> W4[i] }

    private fun interp(a: Int, b: Int, w: Int): Int = ((64 - w) * a + w * b + 32) shr 6

    /**
     * Whether the tables agree with themselves: every anchor is a pixel of its own subset, and every three-subset
     * partition uses all three (a slip in copying them shows here first). Answers a sentence, or null.
     */
    fun selfCheck(): String? {
        if (P2.size != 64 || P3.size != 64 || A2.size != 64 || A3a.size != 64 || A3b.size != 64) return "a BC7 table is not 64 long"
        for (p in 0 until 64) {
            if ((P2[p] ushr A2[p]) and 1 != 1) return "two-subset partition $p: anchor ${A2[p]} is not in subset 1"
            if (P2[p] and 1 != 0) return "two-subset partition $p: pixel 0 is not in subset 0"
            if (P3[p][0] != 0) return "three-subset partition $p: pixel 0 is not in subset 0"
            if (P3[p][A3a[p]] != 1) return "three-subset partition $p: anchor ${A3a[p]} is not in subset 1"
            if (P3[p][A3b[p]] != 2) return "three-subset partition $p: anchor ${A3b[p]} is not in subset 2"
            if ((0..2).any { s -> P3[p].none { it == s } }) return "three-subset partition $p lacks a subset"
        }
        return null
    }
}
