package com.pattywagon.dekudeals

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GenreSetsTest {
    private val sets = emptyList<GenreSet>().saving(" Couch ", listOf("Party", "Family")).saving("Scary", listOf("Horror")).saving(" ", listOf("Music"))
        .saving("couch", listOf("Party", "Racing"))

    @Test fun savingAddsOrReplacesByName() =
        assertEquals(listOf(GenreSet("couch", listOf("Party", "Racing")), GenreSet("Scary", listOf("Horror"))), sets)

    @Test fun renamingNeverTakesAnotherSetsName() {
        assertEquals(sets, sets.renaming("couch", "SCARY"))
        assertEquals(listOf("Couch", "Scary"), sets.renaming("couch", "Couch").map { it.name })
    }

    @Test fun aListWithoutOneOfTheGenresSkipsIt() {
        val offered = listOf("Action", "Party")
        assertEquals(listOf("Party"), sets[0].genres(offered))
        assertTrue(sets[0].isChosen(listOf("Party"), offered))
        assertFalse(sets[0].isChosen(listOf("Party"), offered + "Racing"))
        assertFalse(sets[1].isChosen(emptyList(), offered))
    }
}
