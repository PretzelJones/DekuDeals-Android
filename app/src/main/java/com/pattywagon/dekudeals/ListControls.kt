package com.pattywagon.dekudeals

import org.json.JSONArray
import org.json.JSONObject

/** A list page's sort, filter and view options, read from the site's own controls (controls.js). */
data class ListControls(
    val sortTitle: String,
    val sorts: List<Choice>,
    val chips: List<Chip>,
    val facets: List<Facet>,
    /** The page takes the app's format. */
    val takesFormat: Boolean,
    /** A store's own sales (see SitePage.hiddenFacets). */
    val storeSale: Boolean = false,
    /** The other layout (list or grid) to switch to. */
    val layout: Choice?,
    /** The page shown and the number of pages (0 when the list has no page links). */
    val page: Int?,
    val pages: Int?,
    /** The list (merged from several) may have more pages than that. */
    val atLeast: Boolean = false,
) {
    data class Choice(val title: String, val href: String, val active: Boolean = false, val key: String? = null, val value: String? = null)
    data class Chip(val label: String, val value: String, val href: String)
    data class Field(val name: String, val placeholder: String)
    data class Facet(val title: String, val items: List<Choice>, val fields: List<Field>, val form: Int) {
        /** With the choices it doesn't have yet. */
        fun adding(more: List<Choice>): Facet {
            val new = more.filter { choice -> items.none { it.key == choice.key && it.value == choice.value } }
            return if (new.isEmpty()) this else copy(items = items + new)
        }

        /** As [facet] reads it. */
        fun json(): JSONObject = JSONObject().put("title", title).put("form", form)
            .put("items", JSONArray(items.map { JSONObject().put("title", it.title).put("href", it.href).put("key", it.key).put("value", it.value) }))
            .put("fields", JSONArray(fields.map { JSONObject().put("name", it.name).put("placeholder", it.placeholder) }))
    }

    companion object {
        fun parse(text: String): ListControls? = try {
            val o = JSONObject(text)
            ListControls(
                sortTitle = o.optString("sortTitle"),
                sorts = o.optJSONArray("sorts").objects().map(::choice),
                chips = o.optJSONArray("chips").objects().map { Chip(it.optString("label"), it.optString("value"), it.optString("href")) },
                facets = o.optJSONArray("facets").objects().map(::facet),
                takesFormat = o.optBoolean("takesFormat", false),
                storeSale = o.optBoolean("storeSale", false),
                layout = o.optJSONObject("layout")?.let(::choice),
                page = if (o.isNull("page")) null else o.optInt("page"),
                pages = if (o.isNull("pages")) null else o.optInt("pages"),
                atLeast = o.optBoolean("atLeast", false),
            )
        } catch (e: Exception) {
            null
        }

        fun facet(f: JSONObject) = Facet(
            title = f.optString("title"),
            items = f.optJSONArray("items").objects().map(::choice),
            fields = f.optJSONArray("fields").objects().map { Field(it.optString("name"), it.optString("placeholder")) },
            form = f.optInt("form", -1),
        )

        private fun choice(o: JSONObject) = Choice(
            title = o.optString("title"),
            href = o.optString("href"),
            active = o.optBoolean("active", false),
            key = o.optStringOrNull("key"),
            value = o.optStringOrNull("value"),
        )
    }
}

/** The site's header menus (menu.js): the Browse links and the signed-in user's own lists. */
data class SiteMenu(val sections: List<Section>) {
    data class Section(val title: String, val items: List<Pair<String, String>>)

    companion object {
        fun parse(text: String): SiteMenu? = try {
            val o = JSONObject(text)
            SiteMenu(o.optJSONArray("sections").objects().map { s ->
                val items = s.optJSONArray("items") ?: JSONArray()
                Section(s.optString("title"), (0 until items.length()).mapNotNull { i ->
                    val pair = items.optJSONArray(i) ?: return@mapNotNull null
                    if (pair.length() == 2) pair.optString(0) to pair.optString(1) else null
                })
            })
        } catch (e: Exception) {
            null
        }
    }
}

/** Which of the app's sheets a list page's buttons open. */
enum class ControlPanel { SORT, FILTERS, FORMAT }

internal fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

internal fun JSONObject.optStringOrNull(name: String): String? = if (isNull(name)) null else optString(name)
