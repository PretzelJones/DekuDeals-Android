package com.pattywagon.dekudeals

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import java.text.Normalizer

/** The searches made from the app's search field, newest first, kept on the phone so a search can be repeated with a tap (port of SearchHistory.swift). */
class SearchHistory(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    val terms = mutableStateListOf<String>().also { list ->
        try {
            val saved = JSONArray(prefs.getString(KEY, "[]"))
            for (i in 0 until saved.length()) list.add(saved.getString(i))
        } catch (e: Exception) {
        }
    }

    fun add(text: String) {
        val term = text.trim()
        if (term.isEmpty()) return
        terms.removeAll { it.equals(term, ignoreCase = true) }
        terms.add(0, term)
        while (terms.size > LIMIT) terms.removeAt(terms.size - 1)
        save()
    }

    fun remove(term: String) {
        terms.remove(term)
        save()
    }

    fun clear() {
        terms.clear()
        save()
    }

    /** The searches containing what is typed (all of them for an empty field); the exact match is left out. */
    fun matching(typed: String): List<String> {
        val text = typed.trim()
        if (text.isEmpty()) return terms.toList()
        return terms.filter { plain(it).contains(plain(text)) && !it.equals(text, ignoreCase = true) }
    }

    private fun plain(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

    private fun save() = prefs.edit().putString(KEY, JSONArray(terms.toList()).toString()).apply()

    companion object {
        private const val KEY = "search.history"
        const val LIMIT = 20
    }
}
