package com.pattywagon.dekudeals

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class GamePassTest {
    @Test fun titlesMatchAcrossVersionsButNotEditions() {
        val same = listOf("FARCRY 6" to "Far Cry® 6", "Forza Horizon 5" to "Forza Horizon 5 Standard Edition",
            "Call of Duty: Black Ops 6" to "Call of Duty®: Black Ops 6 - Cross-Gen Bundle", "Marvel’s Spider-Man" to "Marvel's Spider-Man",
            "Grounded 2" to "Grounded 2 (Game Preview)", "The Crew Motorfest" to "The Crew Motorfest - Xbox Series X|S",
            "Pokémon" to "Pokemon", "Hollow Knight" to "Hollow Knight: Voidheart Edition")
        for ((a, b) in same) assertEquals(a, GamePassCatalog.key(a), GamePassCatalog.key(b))
        val different = listOf("Dead Space" to "Dead Space (2008)", "Hades" to "Hades II", "Grounded" to "Grounded 2",
            "Diablo IV" to "Diablo IV - Deluxe Edition")
        for ((a, b) in different) assertNotEquals(a, GamePassCatalog.key(a), GamePassCatalog.key(b))
    }

    /** The cheapest plan wins, also when only the game's PC version is in it; "X" has no title and gets no label. */
    @Test fun labelsNameTheCheapestPlan() {
        val catalog = GamePassCatalog(0, essential = listOf("1"), premium = listOf("1", "2", "3pc"),
            ultimate = listOf("1", "2", "3", "3pc", "4", "5", "X"), console = listOf("1", "2", "3", "4"),
            names = mapOf("1" to "Stardew Valley", "2" to "Avowed Standard Edition", "3" to "Diablo IV", "3pc" to "Diablo® IV PC",
                "4" to "EA SPORTS FC™ 26 Xbox One", "5" to "VALORANT PC"))
        assertEquals(mapOf("stardewvalley" to "Game Pass Essential", "avowed" to "Game Pass Premium", "diabloiv" to "Game Pass Premium",
            "easportsfc26" to "Game Pass Ultimate", "valorant" to "PC Game Pass"), catalog.labels())
    }
}
