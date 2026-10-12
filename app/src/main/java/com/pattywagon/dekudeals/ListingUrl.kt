package com.pattywagon.dekudeals

import java.net.URLDecoder
import java.net.URLEncoder

/** Digital / physical choice. ALL means the site's own default, with no format filter. */
enum class Format(val title: String) {
    ALL("All"), DIGITAL("Digital"), PHYSICAL("Physical");

    val raw: String get() = name.lowercase()

    /** Value of the site's format parameter. Null for ALL. */
    val queryValue: String? get() = if (this == ALL) null else raw

    companion object {
        fun from(raw: String?): Format? = entries.firstOrNull { it.raw == raw }
    }
}

/**
 * Reads and rewrites the format and store parameters of listing and game-page URLs.
 * Parameter names come from recon (iOS repo, docs/recon.md) and are site conventions, not a documented API.
 * Port of ListingURL.swift; keep the two in step.
 */
object ListingUrl {
    /** Listings use filter[format]. A game's own page uses plain format (the site filters it server-side). */
    const val LISTING_FORMAT = "filter[format]"
    const val ITEM_FORMAT = "format"
    /** Store filter. Listings only. The site takes one store. */
    const val STORE = "filter[store]"
    /** App marker: physical on any platform, checked by offer_check.js (the site's filter is Switch only). */
    const val PHYSICAL_MARKER = "deku_physical"
    /** App marker: several stores, checked by offer_check.js (the site filters one store). */
    const val STORES_MARKER = "deku_stores"
    private const val PAGE = "page"
    /** Listing pages that honor filter[...]. /items is where the site sends a search with no term. */
    private val listingPaths = setOf("/games", "/search", "/items")

    fun isListing(url: String): Boolean = path(url) in listingPaths

    /** A game's own page, /items/<slug>. */
    fun isItem(url: String): Boolean {
        val parts = path(url).split('/').filter { it.isNotEmpty() }
        return parts.size == 2 && parts[0] == "items"
    }

    fun usesFormat(url: String): Boolean = isListing(url) || isItem(url)

    fun search(term: String, base: String): String =
        base.trimEnd('/') + "/search?q=" + URLEncoder.encode(term, "UTF-8")

    fun searchTerm(url: String): String? =
        if (path(url) == "/search") value("q", url) else null

    /** The format in the URL. Null if there is no format parameter or its value is unknown. */
    fun format(url: String): Format? {
        if (!usesFormat(url)) return null
        value(formatName(url), url)?.let { return Format.from(it) }
        if (isListing(url) && has(PHYSICAL_MARKER, url)) return Format.PHYSICAL
        return null
    }

    /** The store keys in a listing URL: the site's single store, or the app's several. */
    fun stores(url: String): Set<String> {
        if (!isListing(url)) return emptySet()
        value(STORE, url)?.takeIf { it.isNotEmpty() }?.let { return setOf(it) }
        return (value(STORES_MARKER, url) ?: "").split(',').filter { it.isNotEmpty() }.toSet()
    }

    /** The same URL with the format set (or removed for ALL). Drops page. Listings use the app's marker for physical. */
    fun withFormat(format: Format, url: String): String {
        if (isItem(url)) return replacing(ITEM_FORMAT, ITEM_FORMAT, format.queryValue, url)
        if (!isListing(url)) return url
        val site = if (format == Format.DIGITAL) format.queryValue else null
        val withFilter = replacing(LISTING_FORMAT, "filter%5Bformat%5D", site, url)
        return replacing(PHYSICAL_MARKER, PHYSICAL_MARKER, if (format == Format.PHYSICAL) "1" else null, withFilter)
    }

    /** One store uses the site's filter, several the app's marker, none removes both. Listings only. */
    fun withStores(stores: Set<String>, url: String): String {
        if (!isListing(url)) return url
        val keys = stores.sorted()
        val withSite = replacing(STORE, "filter%5Bstore%5D", if (keys.size == 1) keys[0] else null, url)
        return replacing(STORES_MARKER, STORES_MARKER, if (keys.size > 1) keys.joinToString(",") else null, withSite)
    }

    /** Both filters applied where they apply. Unchanged filters are left alone so the page number survives. */
    fun applying(format: Format, stores: Set<String>, url: String): String {
        if (!usesFormat(url)) return url
        var out = if (formatState(url) == format) url else withFormat(format, url)
        if (isListing(out) && stores(out) != stores) out = withStores(stores, out)
        return out
    }

    /**
     * For a listing or game URL missing a chosen filter, or a listing using the site's physical filter:
     * the URL to load instead. Null when nothing needs to change.
     */
    fun redirect(url: String, format: Format, stores: Set<String>): String? {
        if (!usesFormat(url)) return null
        var out = url
        if (isListing(url)) {
            when (formatState(url)) {
                Format.ALL -> if (format != Format.ALL) out = withFormat(format, out)
                Format.DIGITAL -> if (has(PHYSICAL_MARKER, url)) out = withFormat(Format.DIGITAL, out)
                Format.PHYSICAL -> {}
                null -> if (value(LISTING_FORMAT, url) == Format.PHYSICAL.raw) out = withFormat(Format.PHYSICAL, out)
            }
        } else if (format != Format.ALL && !has(ITEM_FORMAT, url)) {
            out = withFormat(format, out)
        }
        if (stores.isNotEmpty() && isListing(url) && !has(STORE, url) && !has(STORES_MARKER, url)) {
            out = withStores(stores, out)
        }
        return if (out == url) null else out
    }

    /** The format a URL is already in, as the app represents it. Null when it needs rewriting. */
    private fun formatState(url: String): Format? {
        if (isItem(url)) return if (has(ITEM_FORMAT, url)) format(url) else Format.ALL
        value(LISTING_FORMAT, url)?.let { return if (it == Format.DIGITAL.raw) Format.DIGITAL else null }
        return if (has(PHYSICAL_MARKER, url)) Format.PHYSICAL else Format.ALL
    }

    private fun formatName(url: String) = if (isItem(url)) ITEM_FORMAT else LISTING_FORMAT

    // Query helpers. Raw string handling, because java.net.URI rejects the site's [ ] in queries.

    private class Parts(val base: String, val items: List<String>, val fragment: String)

    private fun parts(url: String): Parts {
        val hash = url.indexOf('#')
        val noFragment = if (hash >= 0) url.substring(0, hash) else url
        val fragment = if (hash >= 0) url.substring(hash) else ""
        val q = noFragment.indexOf('?')
        val base = if (q >= 0) noFragment.substring(0, q) else noFragment
        val query = if (q >= 0) noFragment.substring(q + 1) else ""
        return Parts(base, query.split('&').filter { it.isNotEmpty() }, fragment)
    }

    fun path(url: String): String {
        val afterScheme = parts(url).base.substringAfter("://", parts(url).base)
        val slash = afterScheme.indexOf('/')
        return if (slash >= 0) afterScheme.substring(slash) else "/"
    }

    private fun decode(s: String): String = try { URLDecoder.decode(s, "UTF-8") } catch (e: IllegalArgumentException) { s }

    private fun name(item: String) = decode(item.substringBefore('='))

    private fun has(key: String, url: String) = parts(url).items.any { name(it) == key }

    private fun value(key: String, url: String): String? {
        for (item in parts(url).items) {
            if (name(item) != key) continue
            return if ('=' in item) decode(item.substringAfter('=')) else null
        }
        return null
    }

    /** Replaces one parameter (matched by decoded name) and drops page. */
    private fun replacing(key: String, encoded: String, value: String?, url: String): String {
        val p = parts(url)
        val items = p.items.filter { name(it) != key && name(it) != PAGE }.toMutableList()
        if (value != null) items.add("$encoded=$value")
        return p.base + (if (items.isEmpty()) "" else "?" + items.joinToString("&")) + p.fragment
    }
}
