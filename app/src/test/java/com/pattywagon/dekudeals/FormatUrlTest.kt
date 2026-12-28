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

    @Test fun linksThatNameAFormatKeepIt() {
        val deals = url("/games?filter%5Bstore%5D=playstation_us&filter%5Bformat%5D=digital")
        for (chosen in Format.entries) assertEquals(Format.DIGITAL, FormatUrl.format(FormatUrl.opening(deals, chosen)))
        assertEquals(Format.PHYSICAL, FormatUrl.format(FormatUrl.opening(url("/games"), Format.PHYSICAL)))
    }

    @Test fun clearingFiltersKeepsTheSearchSortAndLayout() {
        assertEquals(url("/search?q=mario%20kart&sort=price&view=list"), FormatUrl.clearingFilters(
            url("/search?q=mario%20kart&filter%5Bstore%5D=amazon&filter%5Bprice_range%5D%5Bmin%5D=5&exclude%5Bspam%5D=true&sort=price&view=list&page=3")))
        assertEquals(url("/games?filter%5Bstore%5D=eshop"),
            FormatUrl.clearingFilters(url("/games?filter%5Bstore%5D=eshop&filter%5Bgenre%5D=Action"), setOf("filter[store]")))
    }

    @Test fun siteLinksAreNotEscapedTwice() {
        assertEquals(url("/search?q=pok%C3%A9mon&filter%5Bstore%5D=amazon&sort=price"),
            FormatUrl.link(url("/search?q=pok%C3%A9mon&filter[store]=amazon&sort=price")))
    }

    @Test fun typedValuesReplaceTheGroupsChoice() {
        assertEquals(url("/games?sort=price&filter%5Bprice_range%5D%5Bmin%5D=5"), FormatUrl.settingItems(
            url("/games?filter%5Bprice%5D=low&sort=price&page=2"), setOf("filter[price]", "filter[price_range][min]"), listOf("filter[price_range][min]" to "5")))
    }

    @Test fun valuesWithSpacesReadTheSameHoweverTheyAreWritten() {
        for (query in listOf("filter[genre]=Board+Game", "filter%5Bgenre%5D=Board%20Game")) {
            assertEquals("Board Game", FormatUrl.value("filter[genre]", url("/games?$query")))
        }
        assertEquals("Health & Fitness", FormatUrl.value("filter[genre]", url("/games?filter[genre]=Health+%26+Fitness")))
        assertEquals("Health & Fitness", FormatUrl.value("filter[genre]", FormatUrl.settingItem(url("/games"), "filter[genre]", "Health & Fitness")))
    }

    @Test fun filtersAreArrangedInTheSameOrder() {
        val site = listOf("Type", "Platform", "Store", "Discount", "Price", "Demo", "Multiplayer", "Genre", "Community rating",
            "Critic score", "Language", "ESRB Rating", "Exclude")
        assertEquals(listOf("Type", "Platform", "Critic score", "Store", "Price", "Genre", "Discount", "Demo", "Multiplayer",
            "Community rating", "Language", "ESRB Rating", "Exclude"), FilterOrder.arranged(site) { it })
    }
}
