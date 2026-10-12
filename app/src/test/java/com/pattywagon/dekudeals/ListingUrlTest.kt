package com.pattywagon.dekudeals

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Port of ListingURLTests.swift. */
class ListingUrlTest {
    private val base = "https://www.dekudeals.com"
    private fun q(url: String) = url.substringAfter('?', "")

    @Test fun isListingAndItem() {
        assertTrue(ListingUrl.isListing("$base/games"))
        assertTrue(ListingUrl.isListing("$base/search?q=zelda"))
        assertTrue(ListingUrl.isListing("$base/items"))
        assertFalse(ListingUrl.isListing("$base/wishlist"))
        assertTrue(ListingUrl.isItem("$base/items/returnal"))
        assertTrue(ListingUrl.isItem("$base/items/returnal?foo=1"))
        assertFalse(ListingUrl.isItem("$base/items"))
        assertFalse(ListingUrl.isItem("$base/items/abc/watch"))
    }

    @Test fun formatReadsRawAndEncodedBrackets() {
        assertEquals(Format.DIGITAL, ListingUrl.format("$base/games?filter[format]=digital"))
        assertEquals(Format.DIGITAL, ListingUrl.format("$base/games?filter%5Bformat%5D=digital"))
        assertNull(ListingUrl.format("$base/games"))
        assertNull(ListingUrl.format("$base/games?filter[format]=bogus"))
    }

    @Test fun listingPhysicalUsesMarker() {
        val out = ListingUrl.withFormat(Format.PHYSICAL, "$base/search?q=assassins+creed")
        assertEquals("q=assassins+creed&deku_physical=1", q(out))
        assertEquals(Format.PHYSICAL, ListingUrl.format(out))
        assertEquals("q=assassins+creed&filter%5Bformat%5D=digital", q(ListingUrl.withFormat(Format.DIGITAL, out)))
        assertEquals("q=assassins+creed", q(ListingUrl.withFormat(Format.ALL, out)))
    }

    @Test fun settingDropsPageAndKeepsOthers() {
        val out = ListingUrl.withFormat(Format.DIGITAL, "$base/games?filter[platform]=switch&filter[format]=physical&sort=price&page=3")
        assertEquals("filter[platform]=switch&sort=price&filter%5Bformat%5D=digital", q(out))
    }

    @Test fun itemPagesUsePlainFormat() {
        assertEquals("format=digital", q(ListingUrl.withFormat(Format.DIGITAL, "$base/items/red-dead-redemption")))
        assertEquals(Format.PHYSICAL, ListingUrl.format("$base/items/foo?format=physical"))
        assertNull(ListingUrl.format("$base/items/foo?filter[format]=physical"))
        assertEquals("x=1&format=physical", q(ListingUrl.withFormat(Format.PHYSICAL, "$base/items/foo?format=digital&x=1")))
        assertEquals("x=1", q(ListingUrl.withFormat(Format.ALL, "$base/items/foo?format=digital&x=1")))
    }

    @Test fun redirect() {
        assertEquals(Format.PHYSICAL, ListingUrl.redirect("$base/games", Format.PHYSICAL, emptySet())?.let { ListingUrl.format(it) })
        assertNull(ListingUrl.redirect("$base/games", Format.ALL, emptySet()))
        assertNull(ListingUrl.redirect("$base/games?filter[format]=digital", Format.PHYSICAL, emptySet()))
        assertNull(ListingUrl.redirect("$base/wishlist", Format.PHYSICAL, emptySet()))
        assertEquals("sort=price&deku_physical=1", ListingUrl.redirect("$base/games?filter[format]=physical&sort=price", Format.DIGITAL, emptySet())?.let(::q))
        assertEquals("format=digital", ListingUrl.redirect("$base/items/foo", Format.DIGITAL, emptySet())?.let(::q))
        assertNull(ListingUrl.redirect("$base/items/foo?format=physical", Format.DIGITAL, emptySet()))
    }

    @Test fun stores() {
        val one = ListingUrl.withStores(setOf("amazon"), "$base/games?deku_physical=1&page=3")
        assertEquals("deku_physical=1&filter%5Bstore%5D=amazon", q(one))
        assertEquals(setOf("amazon"), ListingUrl.stores(one))
        val two = ListingUrl.withStores(setOf("walmart", "bestbuy"), one)
        assertEquals("deku_physical=1&deku_stores=bestbuy,walmart", q(two))
        assertEquals(setOf("bestbuy", "walmart"), ListingUrl.stores(two))
        assertEquals("deku_physical=1", q(ListingUrl.withStores(emptySet(), two)))
        assertEquals("deku_stores=amazon,target", ListingUrl.redirect("$base/games", Format.ALL, setOf("target", "amazon"))?.let(::q))
        assertNull(ListingUrl.redirect("$base/games?filter[store]=target", Format.ALL, setOf("eshop")))
    }

    @Test fun applyingKeepsPageWhenNothingChanges() {
        val u = "$base/games?deku_physical=1&filter[store]=amazon&page=4"
        assertEquals(u, ListingUrl.applying(Format.PHYSICAL, setOf("amazon"), u))
        val changed = ListingUrl.applying(Format.PHYSICAL, emptySet(), u)
        assertEquals(emptySet<String>(), ListingUrl.stores(changed))
        assertEquals(Format.PHYSICAL, ListingUrl.format(changed))
    }

    @Test fun searchRoundTrip() {
        val u = ListingUrl.search("rune factory & more", base)
        assertEquals("/search", ListingUrl.path(u))
        assertEquals("rune factory & more", ListingUrl.searchTerm(u))
        assertNull(ListingUrl.searchTerm("$base/games?q=a"))
    }

    @Test fun storeKinds() {
        assertTrue(StoreKind.BOTH.fits(Format.PHYSICAL))
        assertFalse(StoreKind.DIGITAL.fits(Format.PHYSICAL))
        assertEquals(listOf("amazon", "walmart", "target", "bestbuy", "gamestop", "limitedrun"), Stores.selling(Format.PHYSICAL).map { it.key })
    }

    @Test fun searchHistory() {
        var list = emptyList<String>()
        list = SearchHistory.adding("zelda", list)
        list = SearchHistory.adding("mario", list)
        list = SearchHistory.adding(" Zelda ", list)
        assertEquals(listOf("Zelda", "mario"), list)
        assertEquals(listOf("red dead 2"), SearchHistory.matching("red", listOf("zelda", "red dead 2")))
    }

    @Test fun adBlockDomains() {
        assertTrue(AdBlock.blocks("cdn.intergient.com"))
        assertTrue(AdBlock.blocks("securepubads.g.doubleclick.net"))
        assertTrue(AdBlock.blocks("pagead2.googlesyndication.com"))
        assertFalse(AdBlock.blocks("www.dekudeals.com"))
        assertFalse(AdBlock.blocks("cdn.dekudeals.com"))
        assertFalse(AdBlock.blocks("challenges.cloudflare.com"))
        assertFalse(AdBlock.blocks("notdoubleclick.net.example.com"))
    }
}
