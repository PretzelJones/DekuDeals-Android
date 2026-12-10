package com.pattywagon.dekudeals

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatUrlTest {
    private fun url(s: String) = "https://www.dekudeals.com$s"
    private val formats = "include%5Ball_formats%5D=true"

    @Test fun listsUseFilterFormat() {
        assertEquals(url("/games?sort=hottest&filter%5Bformat%5D=physical&$formats"),
            FormatUrl.setting(Format.PHYSICAL, url("/games?sort=hottest&page=3")))
        assertEquals(Format.DIGITAL, FormatUrl.format(url("/games?filter%5Bformat%5D=digital")))
        assertEquals(Format.ALL, FormatUrl.format(url("/games")))
    }

    @Test fun gamePagesUsePlainFormat() {
        assertEquals(url("/items/returnal?format=digital"), FormatUrl.setting(Format.DIGITAL, url("/items/returnal")))
        assertEquals(url("/items/returnal"), FormatUrl.setting(Format.ALL, url("/items/returnal?format=physical")))
    }

    @Test fun otherPagesAreLeftAlone() {
        assertNull(FormatUrl.format(url("/account")))
        assertEquals(url("/account"), FormatUrl.setting(Format.PHYSICAL, url("/account")))
        assertNull(FormatUrl.redirect(url("/account"), Format.PHYSICAL))
    }

    @Test fun redirectAddsTheChosenFormatOnlyWhenMissing() {
        assertEquals(url("/games?sort=hottest&filter%5Bformat%5D=physical&$formats"),
            FormatUrl.redirect(url("/games?sort=hottest"), Format.PHYSICAL))
        assertNull(FormatUrl.redirect(url("/games?filter%5Bformat%5D=digital&$formats"), Format.PHYSICAL))
        assertNull(FormatUrl.redirect(url("/hottest?$formats"), Format.ALL))
        assertEquals(url("/hottest?$formats"), FormatUrl.redirect(url("/hottest"), Format.ALL))
        assertNull(FormatUrl.redirect(url("/wishlist"), Format.ALL))
    }

    @Test fun listsKeepToTheAccountsPlatforms() {
        assertEquals(url("/hottest?$formats"),
            FormatUrl.redirect(url("/hottest?include%5Ball_platforms%5D=true&$formats"), Format.ALL))
    }

    @Test fun searchTakesTheFormat() {
        assertEquals(url("/search?q=x&filter%5Bformat%5D=physical"), FormatUrl.setting(Format.PHYSICAL, url("/search?q=x")))
        assertEquals(Format.ALL, FormatUrl.format(url("/search?q=x")))
    }

    @Test fun settingAFilterReplacesItAndDropsThePage() {
        assertEquals(url("/games?sort=hottest&filter%5Btype%5D=bundle"),
            FormatUrl.settingItem(url("/games?sort=hottest&filter%5Btype%5D=game&page=2"), "filter[type]", "bundle"))
    }

    @Test fun everyBrowseListTakesTheFormat() {
        assertEquals(Format.PHYSICAL, FormatUrl.format(url("/top-rated?filter%5Bformat%5D=physical")))
        assertEquals(Format.ALL, FormatUrl.format(url("/dlc")))
    }

    @Test fun filtersAreArrangedInTheSameOrder() {
        val site = listOf("Type", "Platform", "Store", "Discount", "Price", "Demo", "Multiplayer", "Genre", "Community rating",
            "Critic score", "Language", "ESRB Rating", "Exclude")
        assertEquals(listOf("Type", "Platform", "Critic score", "Store", "Price", "Genre", "Discount", "Demo", "Multiplayer",
            "Community rating", "Language", "ESRB Rating", "Exclude"), FilterOrder.arranged(site) { it })
    }
}
