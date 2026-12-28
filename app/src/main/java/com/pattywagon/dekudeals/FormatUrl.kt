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

    /** Pages whose lists take `filter[format]`. Search included. */
    private val listPaths get() = allFormatsPaths + "/wishlist" + "/search"

    /**
     * Lists that show every format's games (the wishlist is the user's own list and needs no switch): the Browse lists,
     * which all share the same filters on the site.
     */
    private val allFormatsPaths = setOf(
        "/games", "/hottest", "/recent-drops", "/bang-for-your-buck", "/ending-soon", "/most-wanted", "/upcoming-releases",
        "/recently-released", "/top-rated", "/highest-rated", "/staff-picks", "/deepest-discounts", "/newest-listings",
        "/switch-2-upgrades", "/dlc",
    )
    private const val ALL_FORMATS = "include[all_formats]"
    private const val ALL_PLATFORMS = "include[all_platforms]"

    private fun path(url: String): String = try { URI(url).rawPath ?: "" } catch (e: Exception) { "" }

    /** Other lists found to take the format (Recommended for you, ...), remembered between launches by the caller. */
    var learned: Set<String> = emptySet()
        private set

    fun restore(paths: Set<String>) { learned = paths }

    /** Notes that a page takes the format; true if it is new.  */
    fun learn(path: String): Boolean {
        if (path == "/" || path.startsWith("/search") || path.startsWith("/items/") || path in listPaths || path in learned) return false
        learned = learned + path
        return true
    }

    fun isList(url: String) = path(url).let { it in listPaths || it in learned }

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

    /** The address to open for a link: one that names a format keeps it (the store deals are digital), the others get the chosen one. */
    fun opening(url: String, chosen: Format): String = redirect(url, chosen) ?: url

    /** The same list with no filters: what was searched for, the sort and the layout stay. [keeping] names filters to leave. */
    fun clearingFilters(url: String, keeping: Set<String> = emptySet()): String = withQuery(url, rawItems(url).filter { item ->
        val name = name(item)
        name in keeping || name == ALL_FORMATS ||
            (name != "page" && listOf("filter[", "include[", "exclude[").none { name.startsWith(it) })
    })

    /** An address from one of the site's links, with their bare brackets escaped. */
    fun link(href: String): String = encode(href)

    /** The same list with every format's games included and only the account's platforms. */
    private fun includingAllFormats(url: String): String {
        val before = rawItems(url)
        val items = before.filter { name(it) != ALL_PLATFORMS }.toMutableList()
        if (path(url) in allFormatsPaths && value(ALL_FORMATS, url) == null) items.add(encode(ALL_FORMATS) + "=true")
        return if (items == before) url else withQuery(url, items)
    }

    /** The URL with one query item set, replacing any with that name, and without `page` unless it is the one set. */
    fun settingItem(url: String, key: String, value: String): String = settingItems(url, setOf(key), listOf(key to value))

    /** The URL without the query items named in [removing] (and without `page`), and with [adding]. */
    fun settingItems(url: String, removing: Set<String>, adding: List<Pair<String, String>>): String {
        val items = rawItems(url).filter { name(it) !in removing && name(it) != "page" }
        return withQuery(url, items + adding.map { (key, value) -> encode(key) + "=" + java.net.URLEncoder.encode(value, "UTF-8") })
    }

    /** The URL without one query item (and without `page`). */
    fun removingItem(url: String, key: String): String = withQuery(url, rawItems(url).filter { name(it) != key && name(it) != "page" })

    /** The lists of the Browse menu that a default filter applies to (not the user's own lists, hardware and the like). */
    fun takesDefault(url: String) = path(url).let { it in allFormatsPaths || it == "/eshop-sales" || it == "/trending" }

    /** The filters in a list's address, without the switches the app adds itself. */
    fun filters(url: String): Map<String, String> = rawItems(url).map { name(it) }
        .filter { name -> name != ALL_FORMATS && name != ALL_PLATFORMS && listOf("filter[", "include[", "exclude[").any { name.startsWith(it) } }
        .associateWith { value(it, url) ?: "" }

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

/** The order the filter sheet shows the groups in (port of FilterOrder in FormatURL.swift). */
object FilterOrder {
    /** Platform, (the sheet's Format), Critic score, Store, Price, Genre, then the rest as the site has them. */
    fun <T> arranged(items: List<T>, title: (T) -> String): List<T> {
        val rows = items.toMutableList()
        var anchor = rows.indexOfFirst { title(it) == "Platform" }
        for (name in listOf("Critic score", "Store", "Price", "Genre")) {
            val index = rows.indexOfFirst { title(it) == name }
            if (index < 0) continue
            val row = rows.removeAt(index)
            if (index < anchor) anchor -= 1
            anchor += 1
            rows.add(anchor, row)
        }
        return rows
    }
}
