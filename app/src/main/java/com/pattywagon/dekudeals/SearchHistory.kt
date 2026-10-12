package com.pattywagon.dekudeals

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Recent search terms, newest first, kept on the device. */
class SearchHistory(private val prefs: SharedPreferences) {
    var terms by mutableStateOf(prefs.getString(KEY, null)?.split('\n')?.filter { it.isNotEmpty() } ?: emptyList())
        private set

    fun add(term: String) = save(adding(term, terms))
    fun remove(term: String) = save(terms - term)
    fun clear() = save(emptyList())
    fun matches(typed: String) = matching(typed, terms)

    private fun save(list: List<String>) {
        terms = list
        prefs.edit().putString(KEY, list.joinToString("\n")).apply()
    }

    companion object {
        private const val KEY = "searchHistory"
        const val LIMIT = 20

        /** Moves the term to the front, dropping an earlier copy that differs only in case, and trims the list. */
        fun adding(term: String, list: List<String>, limit: Int = LIMIT): List<String> {
            val trimmed = term.trim()
            if (trimmed.isEmpty()) return list
            return (listOf(trimmed) + list.filter { !it.equals(trimmed, ignoreCase = true) }).take(limit)
        }

        fun matching(typed: String, list: List<String>): List<String> {
            val t = typed.trim()
            if (t.isEmpty()) return list
            return list.filter { it.contains(t, ignoreCase = true) && !it.equals(t, ignoreCase = true) }
        }
    }
}
