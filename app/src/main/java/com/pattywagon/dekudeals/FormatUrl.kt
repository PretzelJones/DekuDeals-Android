package com.pattywagon.dekudeals

import java.net.URI
import java.net.URLDecoder

/** All / Digital / Physical. */
enum class Format(val queryValue: String?) {
    ALL(null), DIGITAL("digital"), PHYSICAL("physical");

    val title: String get() = name.lowercase().replaceFirstChar { it.uppercase() }

    /** Digital or Physical: a format filter in use. */
    val inUse: Boolean get() = this != ALL

    companion object {
        fun of(value: String?): Format? = entries.firstOrNull { it.queryValue != null && it.queryValue == value }
    }
}

/**
 * Reads and sets the site's own format parameter (port of FormatURL.swift; keep in step). Lists use `filter[format]`;
 * a game's page uses plain `format` (it filters the prices, all-time lows and chart). The site's lists leave out games
 * in formats the account hasn't chosen; the app's own format choice decides instead, so the main lists carry
 * `include[all_formats]`. They keep to the account's platforms (consoles only): `include[all_platforms]` would bring
 * in PC games and PC prices.
 */
object FormatUrl {
    const val LIST_PARAMETER = "filter[format]"
    const val ITEM_PARAMETER = "format"

    /** Pages whose lists take `filter[format]`. Search is left out on purpose: like the official app, it shows every format. */
    private val listPaths = setOf("/games", "/wishlist", "/hottest", "/recent-drops")

    /** Lists that show every format's games (the wishlist is the user's own list and needs no switch). */
    private val allFormatsPaths = setOf("/games", "/hottest", "/recent-drops")
    private const val ALL_FORMATS = "include[all_formats]"
    private const val ALL_PLATFORMS = "include[all_platforms]"

    private fun path(url: String): String = try { URI(url).rawPath ?: "" } catch (e: Exception) { "" }

    fun isList(url: String) = path(url) in listPaths

    /** A game's own page, `/items/<slug>`. */
    fun isItem(url: String): Boolean {
        val parts = path(url).split("/").filter { it.isNotEmpty() }
        return parts.size == 2 && parts[0] == "items"
    }

    fun usesFormat(url: String) = isList(url) || isItem(url)

    private fun parameter(url: String) = if (isItem(url)) ITEM_PARAMETER else LIST_PARAMETER

    /** The format the URL asks for: null on pages without one, ALL when the parameter is absent. */
    fun format(url: String?): Format? {
        if (url == null || !usesFormat(url)) return null
        val value = value(parameter(url), url) ?: return Format.ALL
        return Format.of(value) ?: Format.ALL
    }

    /** The same URL with the format set (removed for All). Drops `page`, whose numbers belong to the old list. */
    fun setting(format: Format, url: String): String {
        if (!usesFormat(url)) return url
        val key = parameter(url)
        val items = rawItems(url).filter { name(it) != key && name(it) != "page" }.toMutableList()
        format.queryValue?.let { items.add(encode(key) + "=" + it) }
        return includingAllFormats(withQuery(url, items))
    }

    /** For a page that takes a format but has none in its URL while one is chosen: the URL to load instead. */
    fun redirect(url: String, chosen: Format): String? {
        if (!usesFormat(url)) return null
        var out = url
        if (chosen != Format.ALL && value(parameter(url), url) == null) out = setting(chosen, out)
        out = includingAllFormats(out)
        return if (out == url) null else out
    }

    /** The same list with every format's games included and only the account's platforms. */
    private fun includingAllFormats(url: String): String {
        val before = rawItems(url)
        val items = before.filter { name(it) != ALL_PLATFORMS }.toMutableList()
        if (path(url) in allFormatsPaths && value(ALL_FORMATS, url) == null) items.add(encode(ALL_FORMATS) + "=true")
        return if (items == before) url else withQuery(url, items)
    }

    /** The URL with one query item set, replacing any with that name, and without `page` unless it is the one set. */
    fun settingItem(url: String, key: String, value: String): String {
        val items = rawItems(url).filter { name(it) != key && name(it) != "page" }.toMutableList()
        items.add(encode(key) + "=" + java.net.URLEncoder.encode(value, "UTF-8"))
        return withQuery(url, items)
    }

    fun withoutQuery(url: String) = withQuery(url, emptyList())

    // Query helpers

    private fun encode(key: String) = key.replace("[", "%5B").replace("]", "%5D")

    private fun rawItems(url: String): List<String> {
        val query = try { URI(url).rawQuery } catch (e: Exception) { null }
        return if (query.isNullOrEmpty()) emptyList() else query.split("&")
    }

    private fun name(item: String): String {
        val raw = item.substringBefore("=")
        return try { URLDecoder.decode(raw, "UTF-8") } catch (e: Exception) { raw }
    }

    fun value(key: String, url: String): String? {
        for (item in rawItems(url)) {
            if (name(item) != key) continue
            if (!item.contains("=")) return ""
            val raw = item.substringAfter("=")
            return try { URLDecoder.decode(raw, "UTF-8") } catch (e: Exception) { raw }
        }
        return null
    }

    private fun withQuery(url: String, items: List<String>): String {
        val fragment = url.substringAfter("#", "").let { if (it.isEmpty()) "" else "#$it" }
        val base = url.substringBefore("#").substringBefore("?")
        return if (items.isEmpty()) base + fragment else base + "?" + items.joinToString("&") + fragment
    }
}
