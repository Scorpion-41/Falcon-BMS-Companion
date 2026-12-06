package com.bmscompanion.desktop.importer.ex

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * JavaScript's semantics for what the extractor (the `.mjs` modules of `tools/extractor/src`) does with numbers, strings and paths, so
 * the Kotlin port of it gives the same results to the bit: `Number(s)`, `parseFloat`, `parseInt`, `Math.round`,
 * `toFixed`, `String(number)`, `Math.hypot`, `Math.asinh`/`atanh`, `trim()`, `\s`, `\b`, and Node's `path.win32`.
 *
 * Why each matters: Java's `Math.round` gives a long (JS keeps NaN), `toDouble()` refuses what `Number()` takes
 * ("", " 12 ", "0x10"), Java's `\s` and `trim()` know other whitespace than JS's, Java 17's `\b` takes Unicode letters
 * as word characters, and V8 computes `hypot`, `asinh` and `atanh` its own way (`sin`, `cos`, `tan`, `atan2`, `pow`,
 * `sinh`, `cosh`, `log1p` are fdlibm in both V8 and [StrictMath], so those are taken from there).
 */
object Js {
    /** The characters JS's `\s` and `trim()` take as whitespace (WhiteSpace and LineTerminator). */
    const val WS = "\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF"
    /** JS `\s` */
    const val S = "[$WS]"
    /** JS `\S` */
    const val NS = "[^$WS]"
    /** JS `\b` (ASCII word characters, as `\w`) */
    const val B = "(?:(?<=[A-Za-z0-9_])(?![A-Za-z0-9_])|(?<![A-Za-z0-9_])(?=[A-Za-z0-9_]))"
    /** JS `.` (anything but a line terminator) */
    const val DOT = "[^\\n\\r\\u2028\\u2029]"

    fun isWs(c: Char): Boolean = c == '\t' || c == '\n' || c == '\u000B' || c == '\u000C' || c == '\r' || c == ' ' ||
        c == ' ' || c == ' ' || c in ' '..' ' || c == ' ' || c == ' ' || c == ' ' ||
        c == ' ' || c == '　' || c == '﻿'

    /** `s.trim()` */
    fun trim(s: String): String {
        var a = 0; var b = s.length
        while (a < b && isWs(s[a])) a++
        while (b > a && isWs(s[b - 1])) b--
        return s.substring(a, b)
    }

    fun trimStart(s: String): String { var a = 0; while (a < s.length && isWs(s[a])) a++; return s.substring(a) }

    /** `s.split(/\r?\n/)` (trailing empty strings kept, as JS keeps them) */
    fun lines(s: String): List<String> {
        val out = ArrayList<String>()
        var start = 0
        var i = 0
        while (i < s.length) {
            if (s[i] == '\n') {
                val end = if (i > start && s[i - 1] == '\r') i - 1 else i
                out += s.substring(start, end); start = i + 1
            }
            i++
        }
        out += s.substring(start)
        return out
    }

    /** `s.split(/\s+/)` */
    fun splitWs(s: String): List<String> = s.split(WS_RUN)
    private val WS_RUN = Regex("$S+")

    private val DECIMAL = Regex("[+-]?(?:Infinity|(?:[0-9]+\\.?[0-9]*|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?)")
    private val FLOAT_PREFIX = Regex("^[+-]?(?:Infinity|(?:[0-9]+\\.?[0-9]*|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?)")

    /** `Number(s)` (`+s`); null is `undefined` (NaN). Use [numOrZero] for `+null`. */
    fun number(s: String?): Double {
        if (s == null) return Double.NaN
        val t = trim(s)
        if (t.isEmpty()) return 0.0
        if (t.length > 2 && t[0] == '0' && t[1] in "xXoObB") {
            val radix = when (t[1]) { 'x', 'X' -> 16; 'o', 'O' -> 8; else -> 2 }
            return runCatching { java.math.BigInteger(t.substring(2), radix).toDouble() }.getOrDefault(Double.NaN)
        }
        if (!DECIMAL.matches(t)) return Double.NaN
        return parseDecimal(t)
    }

    /** `+x` where x may be null (`+null` is 0) */
    fun numOrZero(s: String?): Double = if (s == null) 0.0 else number(s)

    private fun parseDecimal(t: String): Double = when (t) {
        "Infinity", "+Infinity" -> Double.POSITIVE_INFINITY
        "-Infinity" -> Double.NEGATIVE_INFINITY
        else -> t.toDouble()
    }

    /** `parseFloat(s)` (null = `undefined`, NaN) */
    fun parseFloat(s: String?): Double {
        if (s == null) return Double.NaN
        val m = FLOAT_PREFIX.find(trimStart(s)) ?: return Double.NaN
        return parseDecimal(m.value)
    }

    /** `parseInt(s, 10)` (null = `undefined`, NaN) */
    fun parseInt(s: String?): Double {
        if (s == null) return Double.NaN
        val t = trimStart(s)
        var i = 0
        var neg = false
        if (i < t.length && (t[i] == '+' || t[i] == '-')) { neg = t[i] == '-'; i++ }
        val start = i
        while (i < t.length && t[i] in '0'..'9') i++
        if (i == start) return Double.NaN
        val v = t.substring(start, i).toBigDecimal().toDouble()
        return if (neg) -v else v
    }

    /** `Math.round(x)`: the nearest integer, a half toward +∞; NaN and ±∞ as they are */
    fun round(x: Double): Double {
        if (x.isNaN() || x.isInfinite()) return x
        val f = Math.floor(x)
        val r = if (x - f >= 0.5) f + 1 else f
        return if (r == 0.0 && (x < 0 || (x == 0.0 && 1 / x < 0))) -0.0 else r
    }

    /** `x.toFixed(digits)` */
    fun toFixed(x: Double, digits: Int): String {
        if (x.isNaN()) return "NaN"
        if (Math.abs(x) >= 1e21) return str(x)
        val neg = x < 0
        val s = BigDecimal(Math.abs(x)).setScale(digits, RoundingMode.HALF_UP).toPlainString()
        return if (neg) "-$s" else s
    }

    /** `x % y` */
    fun rem(x: Double, y: Double): Double = x % y

    /** Truthiness of a number (`if (x)`): neither 0 nor NaN. */
    fun truthy(x: Double): Boolean = x != 0.0 && !x.isNaN()

    /** `String(x)` for a number: the shortest digits that give x back, in JS's layout. */
    fun str(x: Double): String {
        if (x.isNaN()) return "NaN"
        if (x == Double.POSITIVE_INFINITY) return "Infinity"
        if (x == Double.NEGATIVE_INFINITY) return "-Infinity"
        if (x == 0.0) return "0"
        if (x < 0) return "-" + str(-x)
        if (x == Math.floor(x) && x < 1e21) return BigDecimal(x).toPlainString()
        val bd = shortest(x)
        var u = bd.unscaledValue().toString()
        var scale = bd.scale()
        while (u.length > 1 && u.endsWith('0')) { u = u.dropLast(1); scale-- }
        val k = u.length
        val n = k - scale
        return when {
            n in k..21 -> u + "0".repeat(n - k)
            n in 1..21 -> u.substring(0, n) + "." + u.substring(n)
            n in -5..0 -> "0." + "0".repeat(-n) + u
            else -> {
                val e = n - 1
                val sign = if (e < 0) "-" else "+"
                (if (k == 1) u else u.substring(0, 1) + "." + u.substring(1)) + "e" + sign + Math.abs(e)
            }
        }
    }

    /** The decimal with the fewest digits that reads back as [x], the closest to it among those (ECMAScript Number::toString). */
    private fun shortest(x: Double): BigDecimal {
        val exact = BigDecimal(x)
        for (p in 1..17) {
            val mc = MathContext(p, RoundingMode.HALF_EVEN)
            val near = exact.round(mc)
            if (near.toDouble() == x) return near
            // the nearest p-digit decimal may lie outside x's interval where another one is still inside (at a power of two)
            val down = exact.round(MathContext(p, RoundingMode.FLOOR))
            val up = exact.round(MathContext(p, RoundingMode.CEILING))
            val ok = listOf(down, up).filter { it.toDouble() == x }
            if (ok.isNotEmpty()) return ok.minByOrNull { it.subtract(exact).abs() }!!
        }
        return exact.round(MathContext(17, RoundingMode.HALF_EVEN))
    }

    /** `Math.hypot(a, b)` as V8 computes it (scaled, with Kahan summation). */
    fun hypot(vararg v: Double): Double {
        var max = 0.0
        var nan = false
        for (x in v) { val a = Math.abs(x); if (a.isNaN()) nan = true else if (a > max) max = a }
        if (max == Double.POSITIVE_INFINITY) return Double.POSITIVE_INFINITY
        if (nan) return Double.NaN
        if (max == 0.0) return 0.0
        var sum = 0.0
        var comp = 0.0
        for (x in v) {
            val n = Math.abs(x) / max
            val summand = n * n - comp
            val pre = sum + summand
            comp = (pre - sum) - summand
            sum = pre
        }
        return Math.sqrt(sum) * max
    }

    /** `Math.asinh` (V8's fdlibm s_asinh.c) */
    fun asinh(x: Double): Double {
        val ln2 = 6.93147180559945286227e-01
        val huge = 1.0e300
        val hx = (java.lang.Double.doubleToRawLongBits(x) ushr 32).toInt()
        val ix = hx and 0x7fffffff
        if (ix >= 0x7ff00000) return x + x
        if (ix < 0x3e300000) { if (huge + x > 1.0) return x }
        val w: Double
        if (ix > 0x41b00000) {
            w = StrictMath.log(Math.abs(x)) + ln2
        } else if (ix > 0x40000000) {
            val t = Math.abs(x)
            w = StrictMath.log(2.0 * t + 1.0 / (Math.sqrt(x * x + 1.0) + t))
        } else {
            val t = x * x
            w = StrictMath.log1p(Math.abs(x) + t / (1.0 + Math.sqrt(1.0 + t)))
        }
        return if (hx > 0) w else -w
    }

    /** `Math.atanh` (V8's fdlibm e_atanh.c) */
    fun atanh(x: Double): Double {
        val bits = java.lang.Double.doubleToRawLongBits(x)
        val hx = (bits ushr 32).toInt()
        val lx = bits.toInt()
        val ix = hx and 0x7fffffff
        if ((ix or ((lx or -lx) ushr 31)) > 0x3ff00000) return (x - x) / (x - x)
        if (ix == 0x3ff00000) return x / 0.0
        if (ix < 0x3e300000 && (1e300 + x) > 0.0) return x
        val ax = java.lang.Double.longBitsToDouble((ix.toLong() shl 32) or (lx.toLong() and 0xffffffffL))
        val t: Double = if (ix < 0x3fe00000) {
            val t0 = ax + ax
            0.5 * StrictMath.log1p(t0 + t0 * ax / (1.0 - ax))
        } else {
            0.5 * StrictMath.log1p((ax + ax) / (1.0 - ax))
        }
        return if (hx >= 0) t else -t
    }

    /** `s.padStart(n, '0')` */
    fun pad(s: String, n: Int): String = if (s.length >= n) s else "0".repeat(n - s.length) + s

    // ---------------------------------------------------------------- Node's path.win32

    private fun isSep(c: Char) = c == '\\' || c == '/'

    /** `path.join(...)` */
    fun join(vararg parts: String?): String {
        val joined = parts.filter { !it.isNullOrEmpty() }.joinToString("\\")
        return if (joined.isEmpty()) "." else normalize(joined)
    }

    /** `path.normalize` (drive letters and plain paths; UNC paths are kept as they are) */
    fun normalize(p: String): String {
        if (p.isEmpty()) return "."
        if (p.length >= 2 && isSep(p[0]) && isSep(p[1])) return p.replace('/', '\\')
        var device = ""
        var rest = p
        if (p.length >= 2 && p[1] == ':' && p[0].isLetter()) { device = p.substring(0, 2); rest = p.substring(2) }
        val abs = rest.isNotEmpty() && isSep(rest[0])
        val trailing = rest.isNotEmpty() && isSep(rest.last())
        val segs = ArrayList<String>()
        for (s in rest.split('\\', '/')) {
            when {
                s.isEmpty() || s == "." -> {}
                s == ".." -> if (segs.isNotEmpty() && segs.last() != "..") segs.removeAt(segs.size - 1) else if (!abs) segs += ".."
                else -> segs += s
            }
        }
        var tail = segs.joinToString("\\")
        if (tail.isEmpty() && !abs) tail = "."
        if (tail.isNotEmpty() && tail != "." && trailing) tail += "\\"
        return device + (if (abs) "\\" else "") + tail
    }

    /** `path.dirname` */
    fun dirname(p: String): String {
        val n = p.trimEnd('\\', '/')
        val i = n.indexOfLast { isSep(it) }
        return when {
            i < 0 -> if (n.length >= 2 && n[1] == ':') n.substring(0, 2) else "."
            i == 2 && n[1] == ':' -> n.substring(0, 3)
            i == 0 -> n.substring(0, 1)
            else -> n.substring(0, i)
        }
    }

    /** `path.basename` */
    fun basename(p: String): String {
        val n = p.trimEnd('\\', '/')
        val i = n.indexOfLast { isSep(it) || it == ':' }
        return n.substring(i + 1)
    }

    /** `path.basename(p, ext)` */
    fun basename(p: String, ext: String): String {
        val b = basename(p)
        return if (ext.isNotEmpty() && b != ext && b.endsWith(ext)) b.dropLast(ext.length) else b
    }

    /** `path.resolve(p)` for an absolute path (what the extractor gives it) */
    fun resolve(vararg p: String): String = normalize(join(*p)).let { if (it.length > 3) it.trimEnd('\\') else it }

    /** `path.relative(from, to)` (compared without case, as on Windows) */
    fun relative(from: String, to: String): String {
        val a = resolve(from).split('\\').filter { it.isNotEmpty() }
        val b = resolve(to).split('\\').filter { it.isNotEmpty() }
        var i = 0
        while (i < a.size && i < b.size && a[i].equals(b[i], ignoreCase = true)) i++
        if (i == 0 && a.isNotEmpty() && b.isNotEmpty()) return resolve(to)
        return (List(a.size - i) { ".." } + b.drop(i)).joinToString("\\")
    }
}
