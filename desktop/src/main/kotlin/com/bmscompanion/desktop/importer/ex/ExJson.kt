package com.bmscompanion.desktop.importer.ex

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.security.MessageDigest

/**
 * JSON as the extractor writes it (`JSON.stringify`), built as kotlinx [JsonElement] trees:
 * - numbers as JS writes them ([Js.str]): an integral double without ".0" (an `Int` field of the app's models refuses
 *   "3.0"), otherwise the shortest digits; NaN and ±∞ as `null`;
 * - an object's keys in JS's order: integer-like keys ("0" … "4294967294") first, ascending, then the rest as inserted;
 * - strings escaped as JS escapes them (`"`, `\`, control characters, lone surrogates; nothing else);
 * - `undefined` is simply not put in ([obj] drops a value given as [UNDEFINED]); an explicit null stays.
 *
 * [stringify] gives the exact text `JSON.stringify` would, so [hash10] is the extractor's set hash
 * (`sha1(JSON.stringify(o)).slice(0, 10)`): the names `ap-…`, `rm-…`, `pp-…` the app's index points at.
 */
object ExJson {
    /** A value to leave out of an object, as JSON.stringify leaves out `undefined`. */
    val UNDEFINED: JsonElement = JsonPrimitive("\u0000undefined\u0000")

    fun num(v: Double?): JsonElement = if (v == null || v.isNaN() || v.isInfinite()) JsonNull else JsonPrimitive(v)
    fun num(v: Int?): JsonElement = if (v == null) JsonNull else JsonPrimitive(v)
    fun num(v: Long?): JsonElement = if (v == null) JsonNull else JsonPrimitive(v)
    fun str(v: String?): JsonElement = if (v == null) JsonNull else JsonPrimitive(v)
    fun bool(v: Boolean?): JsonElement = if (v == null) JsonNull else JsonPrimitive(v)

    /** An object from pairs in order; pairs whose value is [UNDEFINED] are left out. */
    fun obj(vararg pairs: Pair<String, JsonElement>): JsonObject = obj(pairs.asList())
    fun obj(pairs: List<Pair<String, JsonElement>>): JsonObject {
        val m = LinkedHashMap<String, JsonElement>()
        for ((k, v) in pairs) if (v !== UNDEFINED) m[k] = v
        return JsonObject(m)
    }
    fun arr(items: List<JsonElement>): JsonArray = JsonArray(items)
    fun strings(items: List<String?>): JsonArray = JsonArray(items.map { str(it) })

    /** `JSON.stringify(e)` */
    fun stringify(e: JsonElement): String = StringBuilder().also { write(it, e, null, 0) }.toString()

    /** `JSON.stringify(e, null, indent)` (for files people read; the parse is the same) */
    fun pretty(e: JsonElement, indent: Int = 1): String = StringBuilder().also { write(it, e, " ".repeat(indent), 0) }.toString()

    /** `sha1(JSON.stringify(e))`, hex, its first ten characters. */
    fun hash10(e: JsonElement): String {
        val d = MessageDigest.getInstance("SHA-1").digest(stringify(e).toByteArray(Charsets.UTF_8))
        return d.joinToString("") { "%02x".format(it) }.substring(0, 10)
    }

    private fun isIndexKey(k: String): Boolean {
        if (k.isEmpty() || k.length > 10 || (k.length > 1 && k[0] == '0') || k.any { it !in '0'..'9' }) return false
        return k.toLong() <= 4294967294L
    }

    /** An object's keys in the order a JS object enumerates them. */
    fun keyOrder(keys: Collection<String>): List<String> {
        val idx = keys.filter(::isIndexKey).sortedBy { it.toLong() }
        return if (idx.isEmpty()) keys.toList() else idx + keys.filterNot(::isIndexKey)
    }

    private fun write(sb: StringBuilder, e: JsonElement, ind: String?, depth: Int) {
        when (e) {
            is JsonNull -> sb.append("null")
            is JsonPrimitive -> when {
                e.isString -> quote(sb, e.content)
                e.content == "true" || e.content == "false" -> sb.append(e.content)
                else -> {
                    val d = e.content.toDoubleOrNull()
                    if (d == null || d.isNaN() || d.isInfinite()) sb.append("null") else sb.append(Js.str(d))
                }
            }
            is JsonArray -> {
                if (e.isEmpty()) { sb.append("[]"); return }
                sb.append('[')
                e.forEachIndexed { i, v ->
                    if (i > 0) sb.append(',')
                    if (ind != null) { sb.append('\n'); repeat(depth + 1) { sb.append(ind) } }
                    write(sb, v, ind, depth + 1)
                }
                if (ind != null) { sb.append('\n'); repeat(depth) { sb.append(ind) } }
                sb.append(']')
            }
            is JsonObject -> {
                val keys = keyOrder(e.keys).filter { e[it] !== UNDEFINED }
                if (keys.isEmpty()) { sb.append("{}"); return }
                sb.append('{')
                keys.forEachIndexed { i, k ->
                    if (i > 0) sb.append(',')
                    if (ind != null) { sb.append('\n'); repeat(depth + 1) { sb.append(ind) } }
                    quote(sb, k)
                    sb.append(':')
                    if (ind != null) sb.append(' ')
                    write(sb, e[k]!!, ind, depth + 1)
                }
                if (ind != null) { sb.append('\n'); repeat(depth) { sb.append(ind) } }
                sb.append('}')
            }
        }
    }

    private fun quote(sb: StringBuilder, s: String) {
        sb.append('"')
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c == '"' -> sb.append("\\\"")
                c == '\\' -> sb.append("\\\\")
                c == '\b' -> sb.append("\\b")
                c == '\u000C' -> sb.append("\\f")
                c == '\n' -> sb.append("\\n")
                c == '\r' -> sb.append("\\r")
                c == '\t' -> sb.append("\\t")
                c < ' ' -> sb.append("\\u").append(String.format("%04x", c.code))
                Character.isHighSurrogate(c) && i + 1 < s.length && Character.isLowSurrogate(s[i + 1]) -> { sb.append(c).append(s[i + 1]); i++ }
                Character.isSurrogate(c) -> sb.append("\\u").append(String.format("%04x", c.code))
                else -> sb.append(c)
            }
            i++
        }
        sb.append('"')
    }
}
