package com.pattywagon.dekudeals

import android.content.Context
import org.json.JSONObject

/**
 * The filter groups' choices and typed values as last seen on any list, kept between launches: a list opened with filters
 * already on (a saved or default one) never shows those groups itself, and they can still be changed.
 */
class SeenFacets(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private var seen: Map<String, ListControls.Facet> = try {
        val saved = JSONObject(prefs.getString(KEY, "{}") ?: "{}")
        saved.keys().asSequence().associateWith { ListControls.facet(saved.getJSONObject(it)) }
    } catch (e: Exception) {
        emptyMap()
    }

    fun choices(title: String): ListControls.Facet? = seen["items|$title"]
    fun fields(title: String): ListControls.Facet? = seen["fields|$title"]

    fun note(facets: List<ListControls.Facet>, replacing: Boolean) {
        val new = seen.toMutableMap()
        for (facet in facets) {
            if (facet.form < 0 && facet.items.isEmpty()) continue
            val key = (if (facet.form >= 0) "fields|" else "items|") + facet.title
            val known = new[key]
            new[key] = if (replacing || known == null) facet else known.adding(facet.items)
        }
        if (new == seen) return
        seen = new
        val json = JSONObject()
        new.forEach { (key, facet) -> json.put(key, facet.json()) }
        prefs.edit().putString(KEY, json.toString()).apply()
    }

    private companion object { const val KEY = "facets.seen" }
}
