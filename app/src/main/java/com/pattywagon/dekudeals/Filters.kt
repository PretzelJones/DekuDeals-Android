package com.pattywagon.dekudeals

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The chosen format and stores. The main set (Browse and Search) is remembered between launches, with
 * format defaulting to Physical and stores to any. The lists set (Wishlist and Collection, [forLists]) is
 * not saved and starts at All, because those lists hold both physical and digital games.
 */
class Filters(private val prefs: SharedPreferences?) {
    var format by mutableStateOf(
        if (prefs == null) Format.ALL else Format.from(prefs.getString("format", null)) ?: Format.PHYSICAL
    )
        private set

    /** Site store keys. Empty means any store. A game matches if any chosen store sells it. */
    var stores by mutableStateOf(
        if (prefs == null) emptySet() else
            (prefs.getStringSet("stores", emptySet()) ?: emptySet()).filter { Stores.store(it) != null }.toSet()
    )
        private set

    fun chooseFormat(value: Format) {
        format = value
        // A digital-only store makes no sense with Physical, and the other way round.
        val fitting = stores.filter { Stores.store(it)?.kind?.fits(value) ?: true }.toSet()
        if (fitting != stores) chooseStores(fitting)
        prefs?.edit()?.putString("format", value.raw)?.apply()
    }

    fun chooseStores(value: Set<String>) {
        stores = value
        prefs?.edit()?.putStringSet("stores", value)?.apply()
    }

    fun toggle(key: String) = chooseStores(if (key in stores) stores - key else stores + key)

    companion object {
        /** The filters for Wishlist and Collection: not saved, All formats, any store. */
        fun forLists() = Filters(null)
    }
}
