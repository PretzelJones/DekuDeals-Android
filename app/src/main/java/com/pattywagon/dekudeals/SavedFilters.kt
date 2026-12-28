package com.pattywagon.dekudeals

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

/** All of a list's filters (and its sort, if one was chosen) saved under a name, to use again with one tap (port of SavedFilters.swift). */
data class SavedFilter(
    val name: String,
    /** The site's filters and their values; Platform, Store and Genre can have several. */
    val filters: Map<String, List<String>>,
    val sort: String? = null,
    /** The one that lists opened from the Browse menu start with. */
    val isDefault: Boolean = false,
) {
    /**
     * The filters as a list takes them. The sales of one console maker's store keep that store, and leave out other
     * makers' platforms (nothing would match).
     */
    fun fitted(store: String?): Map<String, List<String>> {
        if (store == null) return filters
        val out = (filters - STORE_KEY).toMutableMap()
        val own = makers[store]
        val platforms = out[PLATFORM_KEY]
        if (own != null && platforms != null) {
            val others = makers.values.filter { it != own }
            val kept = platforms.filter { platform -> others.none { platform.startsWith(it) } }
            if (kept.isEmpty()) out.remove(PLATFORM_KEY) else out[PLATFORM_KEY] = kept
        }
        return out
    }

    /**
     * What to add to a link of the Browse menu for a list to start with these filters: what the link sets itself stays,
     * and only the plain games list takes the sort (the others are what they are by their order). Null on other pages.
     */
    fun opening(url: String): Pair<Map<String, List<String>>, String?>? {
        if (!FormatUrl.takesDefault(url)) return null
        val own = FormatUrl.filters(url)
        val path = path(url)
        val mine = fitted(own[STORE_KEY] ?: storeOfPath(path)).filterKeys { it !in own }
        return mine to if (path == "/games" && !url.contains("?")) sort else null
    }

    companion object {
        /** A console maker's own stores, and how the names of its platforms start. */
        private val makers = mapOf("eshop" to "switch", "playstation_us" to "ps", "microsoft_us" to "xbox")
        val ownStores: Set<String> = makers.keys

        /** The store whose sales a page of the site is for. */
        fun storeOfPath(path: String): String? =
            mapOf("/eshop-sales" to "eshop", "/ps-deals" to "playstation_us", "/xbox-deals" to "microsoft_us")[path]

        fun path(url: String): String = try { URI(url).path ?: "" } catch (e: Exception) { "" }

        /** Whether two lists of filters choose the same things. */
        fun same(a: Map<String, List<String>>, b: Map<String, List<String>>) = a.mapValues { it.value.toSet() } == b.mapValues { it.value.toSet() }
    }
}

/** With a filter added at the end, or in place of the one that has its name (which stays the default if it was). */
fun List<SavedFilter>.saving(item: SavedFilter): List<SavedFilter> {
    val new = item.copy(name = item.name.trim())
    if (new.name.isEmpty()) return this
    val index = indexOfFirst { it.name.equals(new.name, ignoreCase = true) }
    return if (index < 0) this + new else mapIndexed { i, old -> if (i == index) new.copy(isDefault = old.isDefault) else old }
}

/** With a filter given another name. A name another one has is left alone, so nothing is lost. */
fun List<SavedFilter>.renamingFilter(old: String, new: String): List<SavedFilter> {
    val name = new.trim()
    if (name.isEmpty() || any { it.name != old && it.name.equals(name, ignoreCase = true) }) return this
    return map { if (it.name == old) it.copy(name = name) else it }
}

/** The saved filters, kept on the phone. */
class SavedFilters(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    var all by mutableStateOf(load())
        private set

    val standard: SavedFilter? get() = all.firstOrNull { it.isDefault }

    fun save(name: String, filters: Map<String, List<String>>, sort: String?) = keep(all.saving(SavedFilter(name, filters, sort)))
    fun rename(old: String, new: String) = keep(all.renamingFilter(old, new))
    fun remove(item: SavedFilter) = keep(all.filter { it.name != item.name })

    /** Makes one the default (null for none). */
    fun setDefault(item: SavedFilter?) = keep(all.map { it.copy(isDefault = it.name == item?.name) })

    private fun load(): List<SavedFilter> = try {
        val saved = JSONArray(prefs.getString(KEY, "[]"))
        List(saved.length()) { i ->
            val item = saved.getJSONObject(i)
            val filters = item.getJSONObject("filters")
            SavedFilter(item.getString("name"),
                filters.keys().asSequence().associateWith { key -> filters.getJSONArray(key).let { a -> List(a.length()) { a.getString(it) } } },
                if (item.has("sort")) item.getString("sort") else null, item.optBoolean("isDefault"))
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun keep(new: List<SavedFilter>) {
        all = new
        val json = JSONArray(new.map { item ->
            val filters = JSONObject()
            item.filters.forEach { (key, values) -> filters.put(key, JSONArray(values)) }
            // A null sort is left out.
            JSONObject().put("name", item.name).put("filters", filters).put("sort", item.sort).put("isDefault", item.isDefault)
        })
        prefs.edit().putString(KEY, json.toString()).apply()
    }

    private companion object { const val KEY = "saved.filters" }
}
