package com.bmscompanion.bms2d.terrain

/**
 * BMS Companion's landmarks of a terrain (`app/src/main/assets/data/geo/<id>.json`, copied into this program's
 * resources at build time): Natural Earth 1:10m borders, provinces, country and region names and towns, laid on the
 * theater's square in theater feet, x north and y east — the frame the map tiles are drawn in.
 */
object Geo {
    /** A line as (north, east) pairs; [disputed] lines are dashed. */
    class Line(val pts: DoubleArray, val disputed: Boolean)
    /** A country's or region's name at (x north, y east), [r] its size in nautical miles. */
    class Name(val n: String, val x: Double, val y: Double, val r: Double)
    /** A town: [t] city, town or village. */
    class Place(val n: String, val t: String, val x: Double, val y: Double)
    class Data(val borders: List<Line>, val provinces: List<Line>, val countries: List<Name>, val regions: List<Name>, val places: List<Place>)

    private val cache = HashMap<String, Data?>()

    fun load(id: String): Data? = synchronized(cache) {
        cache.getOrPut(id) {
            val text = Geo::class.java.getResourceAsStream("/geo/$id.json")?.use { it.readBytes().toString(Charsets.UTF_8) } ?: return@getOrPut null
            @Suppress("UNCHECKED_CAST")
            val root = Json(text).value() as Map<String, Any?>
            fun list(k: String) = (root[k] as? List<*>).orEmpty().filterIsInstance<Map<String, Any?>>()
            fun num(m: Map<String, Any?>, k: String) = (m[k] as? Number)?.toDouble() ?: 0.0
            fun line(m: Map<String, Any?>) = Line(((m["hi"] ?: m["lo"]) as List<*>).map { (it as Number).toDouble() }.toDoubleArray(), num(m, "d") != 0.0)
            Data(
                list("borders").map(::line), list("provinces").map(::line),
                list("countries").map { Name(it["n"] as String, num(it, "x"), num(it, "y"), num(it, "r")) },
                list("regions").map { Name(it["n"] as String, num(it, "x"), num(it, "y"), num(it, "r")) },
                list("places").map { Place(it["n"] as String, it["t"] as? String ?: "village", num(it, "x"), num(it, "y")) },
            )
        }
    }

    /** A small JSON reader (objects, arrays, strings, numbers, true/false/null): enough for these files. */
    private class Json(val s: String) {
        var i = 0
        fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun value(): Any? {
            ws()
            return when (val c = s[i]) {
                '{' -> { i++; val m = LinkedHashMap<String, Any?>(); ws(); if (s[i] == '}') { i++; return m }
                    while (true) { ws(); val k = str(); ws(); i++ /* : */; m[k] = value(); ws(); if (s[i++] == '}') break }; m }
                '[' -> { i++; val l = ArrayList<Any?>(); ws(); if (s[i] == ']') { i++; return l }
                    while (true) { l += value(); ws(); if (s[i++] == ']') break }; l }
                '"' -> str()
                't' -> { i += 4; true }
                'f' -> { i += 5; false }
                'n' -> { i += 4; null }
                else -> { val st = i; while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
                    if (st == i) error("bad JSON at $i: '$c'"); s.substring(st, i).toDouble() }
            }
        }
        fun str(): String {
            i++ // "
            val sb = StringBuilder()
            while (s[i] != '"') {
                if (s[i] == '\\') { i++
                    when (s[i]) { 'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'u' -> { sb.append(s.substring(i + 1, i + 5).toInt(16).toChar()); i += 4 }; else -> sb.append(s[i]) }
                } else sb.append(s[i])
                i++
            }
            i++
            return sb.toString()
        }
    }
}
