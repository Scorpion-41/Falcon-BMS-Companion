package com.bmscompanion.desktop.importer.ex

import java.text.Normalizer

/**
 * `a.localeCompare(b)` as Node (full ICU, en-US, the CLDR root collation) orders the names the extractor sorts:
 * airports and places. Three levels, as the Unicode Collation Algorithm with CLDR's defaults (non-ignorable, tertiary
 * strength, no French accents, no case-first):
 *  1. primary: whitespace < punctuation < symbols < digits < letters, letters without case or accents, `æ` as "ae";
 *  2. secondary: the accents, in DUCET's order (acute < grave < breve < circumflex < caron < ring < diaeresis …);
 *  3. tertiary: lower case before upper case.
 * Equal at all three is 0 (the sort is stable, as V8's).
 *
 * The weights are DUCET's order for the characters BMS's names carry (Latin letters with their accents, the ASCII
 * punctuation, typographic quotes); a character outside them sorts after the letters by code point, with a warning
 * once, so a new theater that needs more is seen in the import log. Java's own Collator is not ICU's (it ignores
 * hyphens and spaces), so it would not do.
 */
object ExCollate {
    /** primary weights of the non-letters, lowest first (CLDR root order) */
    private const val ORDER = "\t\n\u000B\u000C\r\u0085                 　" +
        "_‗‐‑‒–—―-" +
        ",;:!¡?¿.…·'‘’‚‛‹›\"“”„‟«»()[]{}§¶@*/\\&#%‰†‡•`´˜^¯˘˙¨˚˝¸˛" +
        "°©®+±÷×<=>¬|¦~¤¢$£¥€"
    private val nonLetter = HashMap<Char, Int>().also { m -> ORDER.forEachIndexed { i, c -> m.putIfAbsent(c, i + 1) } }
    private const val DIGIT = 1000
    private const val LETTER = 1100
    private const val OTHER = 2000

    /** secondary weights of the combining marks (DUCET's order; 0x20 is a base letter's) */
    private val marks = mapOf(
        '́' to 0x24, '̀' to 0x25, '̆' to 0x26, '̂' to 0x27, '̌' to 0x28, '̊' to 0x29,
        '̈' to 0x2B, '̋' to 0x2C, '̃' to 0x2D, '̇' to 0x2E, '̧' to 0x30, '̨' to 0x31, '̄' to 0x32,
        '̵' to 0x33, '̸' to 0x34,
    )
    @Volatile private var unknown: ((Char) -> Unit)? = null

    /** Where to say a character outside the table was met (the import log). */
    fun onUnknown(f: ((Char) -> Unit)?) { unknown = f }

    private class Key(val p: IntArray, val s: IntArray, val t: IntArray)

    private fun key(str: String): Key {
        val p = ArrayList<Int>(); val s = ArrayList<Int>(); val t = ArrayList<Int>()
        fun letter(c: Char, upper: Boolean) { p += LETTER + (c.lowercaseChar() - 'a'); s += 0x20; t += if (upper) 8 else 2 }
        for (ch in Normalizer.normalize(str, Normalizer.Form.NFD)) {
            when {
                ch in 'a'..'z' -> letter(ch, false)
                ch in 'A'..'Z' -> letter(ch, true)
                ch in '0'..'9' -> { p += DIGIT + (ch - '0'); s += 0x20; t += 2 }
                ch == 'æ' || ch == 'Æ' -> {
                    val up = ch == 'Æ'
                    p += LETTER; s += 0x20; t += if (up) 0x0A else 4
                    s += 0x110; t += 4
                    p += LETTER + 4; s += 0x20; t += if (up) 0x0A else 4
                }
                ch == 'ß' -> { p += LETTER + 18; s += 0x20; t += 4; s += 0x110; t += 4; p += LETTER + 18; s += 0x20; t += 4 }
                marks.containsKey(ch) -> { s += marks.getValue(ch); t += 2 }
                nonLetter.containsKey(ch) -> { p += nonLetter.getValue(ch); s += 0x20; t += 2 }
                else -> { unknown?.invoke(ch); p += OTHER + ch.code; s += 0x20; t += 2 }
            }
        }
        return Key(p.toIntArray(), s.toIntArray(), t.toIntArray())
    }

    private fun cmp(a: IntArray, b: IntArray): Int {
        for (i in 0 until minOf(a.size, b.size)) if (a[i] != b[i]) return a[i].compareTo(b[i])
        return a.size.compareTo(b.size)
    }

    /** `a.localeCompare(b)` */
    fun compare(a: String, b: String): Int {
        if (a == b) return 0
        val ka = key(a); val kb = key(b)
        return cmp(ka.p, kb.p).takeIf { it != 0 } ?: cmp(ka.s, kb.s).takeIf { it != 0 } ?: cmp(ka.t, kb.t)
    }

    val ORDER_COMPARATOR: Comparator<String> = Comparator(::compare)
}
