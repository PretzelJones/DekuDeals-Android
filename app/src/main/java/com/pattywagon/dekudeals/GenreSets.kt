package com.pattywagon.dekudeals

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** Genres saved together under a name, to choose again with one tap (port of GenreSets.swift). */
data class GenreSet(val name: String, val genres: List<String>) {
    /** The set's genres that a list offers (the others are skipped there). */
    fun genres(offered: List<String>): List<String> = offered.filter { it in genres }

    /** Whether what is chosen on a list is this set. */
    fun isChosen(chosen: List<String>, offered: List<String>): Boolean {
        val mine = genres(offered)
        return mine.isNotEmpty() && mine.toSet() == chosen.toSet()
    }
}

/** With a set added at the end, or in place of the one that has its name. */
fun List<GenreSet>.saving(name: String, genres: List<String>): List<GenreSet> {
    val set = GenreSet(name.trim(), genres)
    if (set.name.isEmpty() || genres.isEmpty()) return this
    val index = indexOfFirst { it.name.equals(set.name, ignoreCase = true) }
    return if (index < 0) this + set else mapIndexed { i, old -> if (i == index) set else old }
}

/** With a set given another name. A name another set has is left alone, so no set is lost. */
fun List<GenreSet>.renaming(old: String, new: String): List<GenreSet> {
    val name = new.trim()
    if (name.isEmpty() || any { it.name != old && it.name.equals(name, ignoreCase = true) }) return this
    return map { if (it.name == old) it.copy(name = name) else it }
}

/** The saved genre sets, kept on the phone and offered on every list with a Genre filter. */
class GenreSets(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    var sets by mutableStateOf(load())
        private set

    fun save(name: String, genres: List<String>) = keep(sets.saving(name, genres))
    fun rename(old: String, new: String) = keep(sets.renaming(old, new))
    fun remove(set: GenreSet) = keep(sets.filter { it.name != set.name })

    private fun load(): List<GenreSet> = try {
        val saved = JSONArray(prefs.getString(KEY, "[]"))
        List(saved.length()) { i ->
            val genres = saved.getJSONObject(i).getJSONArray("genres")
            GenreSet(saved.getJSONObject(i).getString("name"), List(genres.length()) { genres.getString(it) })
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun keep(new: List<GenreSet>) {
        sets = new
        val json = JSONArray(new.map { JSONObject().put("name", it.name).put("genres", JSONArray(it.genres)) })
        prefs.edit().putString(KEY, json.toString()).apply()
    }

    private companion object { const val KEY = "genre.sets" }
}
