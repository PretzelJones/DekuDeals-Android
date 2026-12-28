package com.pattywagon.dekudeals

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedFiltersTest {
    private fun url(s: String) = "https://www.dekudeals.com$s"
    private val genres = GENRE_KEY to listOf("Board Game", "Party")
    private val rpgs = SavedFilter("RPGs", mapOf(genres, PLATFORM_KEY to listOf("ps5", "switch"), STORE_KEY to listOf("amazon")), "discount")

    @Test fun aStoresOwnSalesKeepTheirStoreAndPlatforms() {
        assertEquals(rpgs.filters, rpgs.fitted(null))
        assertEquals(mapOf(genres, PLATFORM_KEY to listOf("switch")), rpgs.fitted("eshop"))
        assertEquals(mapOf(genres), rpgs.fitted("microsoft_us"))
    }

    @Test fun theOrderOfValuesDoesNotMatter() {
        assertTrue(SavedFilter.same(mapOf("a" to listOf("1", "2")), mapOf("a" to listOf("2", "1"))))
        assertFalse(SavedFilter.same(mapOf("a" to listOf("1")), mapOf("a" to listOf("1"), "b" to listOf("1"))))
    }

    @Test fun theDefaultLeavesALinksOwnFiltersAndOrder() {
        assertEquals(rpgs.filters to "discount", rpgs.opening(url("/games")))
        assertNull(rpgs.opening(url("/most-wanted"))!!.second)
        assertEquals(mapOf(genres, PLATFORM_KEY to listOf("ps5")) to null,
            rpgs.opening(url("/games?filter%5Bstore%5D=playstation_us&filter%5Bdiscount%5D=discounted&sort=hottest")))
        assertEquals(listOf("switch"), rpgs.opening(url("/eshop-sales"))!!.first[PLATFORM_KEY])
        for (page in listOf("/wishlist", "/hardware", "/search?q=mario", "/items/hades")) assertNull(rpgs.opening(url(page)))
    }

    @Test fun savingAgainKeepsTheDefault() {
        val saved = listOf(rpgs.copy(isDefault = true)).saving(SavedFilter(" rpgs ", mapOf(genres)))
        assertEquals(listOf(SavedFilter("rpgs", mapOf(genres), null, true)), saved)
        assertEquals("New", saved.renamingFilter("rpgs", "New").single().name)
    }

    @Test fun choicesSeenLaterAreAdded() {
        fun choice(value: String, href: String = "") = ListControls.Choice(value, href, key = GENRE_KEY, value = value)
        val seen = ListControls.Facet("Genre", listOf(choice("Action")), emptyList(), -1)
        assertEquals(listOf("Action", "Party"), seen.adding(listOf(choice("Party"), choice("Action", "?other"))).items.map { it.value })
    }

    @Test fun readingFilters() = assertEquals(mapOf("filter[genre]" to "Board Game", "include[hidden_stores]" to "true"),
        FormatUrl.filters(url("/games?filter%5Bgenre%5D=Board+Game&sort=price&include%5Ball_formats%5D=true&include%5Bhidden_stores%5D=true&page=3")))
}
