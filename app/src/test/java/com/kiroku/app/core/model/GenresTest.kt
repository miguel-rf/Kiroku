package com.kiroku.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GenresTest {
    @Test
    fun adultTitles_areHiddenUntilTurnedOn() {
        val genres = listOf("Drama", "Smut")

        assertEquals(ContentRestriction.ADULT_HIDDEN, contentRestriction(genres, showAdultTitles = false))
        assertNull(contentRestriction(genres, showAdultTitles = true))
    }

    @Test
    fun blockedGenres_stayHiddenWhateverTheSetting() {
        Genres.BLOCKED.forEach { genre ->
            assertEquals(ContentRestriction.BLOCKED, contentRestriction(listOf(genre), showAdultTitles = false))
            assertEquals(ContentRestriction.BLOCKED, contentRestriction(listOf(genre), showAdultTitles = true))
        }
        assertTrue(Genres.excluded(includeAdult = true).containsAll(Genres.BLOCKED))
        assertTrue(Genres.browsable(includeAdult = true).none { it in Genres.BLOCKED })
    }

    @Test
    fun otherTitles_areNeverRestricted() {
        assertNull(contentRestriction(listOf("Action", "Mature"), showAdultTitles = false))
        assertNull(contentRestriction(emptyList(), showAdultTitles = false))
    }
}
