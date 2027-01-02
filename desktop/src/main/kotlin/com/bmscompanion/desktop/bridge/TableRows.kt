package com.bmscompanion.desktop.bridge

/**
 * The rows of one of BMS's class tables, kept small. A theater's tables are a few ten thousand records of up to a hundred
 * fields, and as a map each they took 32 MB: a node, a name and a text for every figure, nearly all of them "0", "-1" or
 * a number said a thousand times. Here the column names are kept once for all records that have the same ones, an equal
 * text once for the whole table, and a record is the list of its texts. To its readers it is the same read-only map, in the
 * file's order.
 */
internal class TableRows {
    private val texts = HashMap<String, String>()
    private val columns = HashMap<List<String>, Columns>()

    /** [fields] (name → text, in the file's order) as a row; the map itself is not kept. */
    fun row(fields: Map<String, String>): Map<String, String> {
        if (fields.isEmpty()) return emptyMap()
        val names = fields.keys.toList()
        val cols = columns[names] ?: Columns(names.map(::once)).also { columns[it.names] = it }
        val values = arrayOfNulls<String>(names.size)
        var i = 0
        for (v in fields.values) values[i++] = once(v)
        return Row(cols, values)
    }

    private fun once(s: String): String = texts.getOrPut(s) { s }

    private class Columns(val names: List<String>) {
        val at = HashMap<String, Int>(names.size * 2).also { m -> names.forEachIndexed { i, n -> m[n] = i } }
    }

    private class Row(private val cols: Columns, private val texts: Array<String?>) : AbstractMap<String, String>() {
        override val size: Int get() = texts.size
        override fun get(key: String): String? = cols.at[key]?.let { texts[it] }
        override fun containsKey(key: String): Boolean = key in cols.at
        override val keys: Set<String> get() = LinkedHashSet(cols.names)
        override val entries: Set<Map.Entry<String, String>>
            get() = cols.names.indices.mapTo(LinkedHashSet(texts.size * 2)) { java.util.AbstractMap.SimpleImmutableEntry(cols.names[it], texts[it].orEmpty()) }
    }
}
