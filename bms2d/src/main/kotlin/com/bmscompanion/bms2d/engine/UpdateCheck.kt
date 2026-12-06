package com.bmscompanion.bms2d.engine

import com.bmscompanion.bms2d.Product
import java.net.HttpURLConnection
import java.net.URI

/**
 * Asks GitHub once at start whether a newer release of the mod is published (a release of [Product.REPO] tagged
 * [Product.TAG_PREFIX]`<version>`, not a draft or pre-release). Sends nothing about the pilot: a plain request with a
 * generic agent name. Nothing is downloaded; the window offers the release page. Never throws.
 */
object UpdateCheck {
    class Release(val version: String, val page: String)

    fun newer(prefix: String = Product.TAG_PREFIX, current: String = Product.VERSION): Release? = runCatching {
        val c = URI("https://api.github.com/repos/${Product.REPO}/releases?per_page=40").toURL().openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", "BMS-2D-Modernization-Mod")
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.connectTimeout = 8000; c.readTimeout = 8000
        val body = c.inputStream.bufferedReader().use { it.readText() }
        // per release: its tag, the page named last before it, and the draft and pre-release flags after it
        fun after(key: String, from: Int) = Regex(""""$key"\s*:\s*(true|false)""").find(body, from)?.groupValues?.get(1)
        val found = Regex(""""tag_name"\s*:\s*"([^"]+)"""").findAll(body).mapNotNull { m ->
            val tag = m.groupValues[1]
            val page = Regex(""""html_url"\s*:\s*"([^"]+/releases/tag/[^"]+)"""").findAll(body.substring(0, m.range.first)).lastOrNull()?.groupValues?.get(1)
            if (!tag.startsWith(prefix) || page == null || after("draft", m.range.last) == "true" || after("prerelease", m.range.last) == "true") null
            else Release(tag.removePrefix(prefix), page)
        }.maxWithOrNull { x, y -> compare(x.version, y.version) }
        found?.takeIf { compare(it.version, current) > 0 }
    }.getOrNull()

    /** Compares "1.2.10" with "1.2.9" number by number. */
    fun compare(a: String, b: String): Int {
        val x = a.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }; val y = b.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) { val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }; if (d != 0) return d }
        return 0
    }
}
