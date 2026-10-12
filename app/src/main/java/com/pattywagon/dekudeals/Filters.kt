package com.pattywagon.dekudeals

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The chosen format and stores, remembered between launches. Format defaults to Physical, stores to any. */
class Filters(private val prefs: SharedPreferences) {
    var format by mutableStateOf(Format.from(prefs.getString("format", null)) ?: Format.PHYSICAL)
        private set

    /** Site store keys. Empty means any store. A game matches if any chosen store sells it. */
    var stores by mutableStateOf(
        (prefs.getStringSet("stores", emptySet()) ?: emptySet()).filter { Stores.store(it) != null }.toSet()
    )
        private set

    fun chooseFormat(value: Format) {
        format = value
        // A digital-only store makes no sense with Physical, and the other way round.
        val fitting = stores.filter { Stores.store(it)?.kind?.fits(value) ?: true }.toSet()
        if (fitting != stores) chooseStores(fitting)
        prefs.edit().putString("format", value.raw).apply()
    }

    fun chooseStores(value: Set<String>) {
        stores = value
        prefs.edit().putStringSet("stores", value).apply()
    }

    fun toggle(key: String) = chooseStores(if (key in stores) stores - key else stores + key)
}
