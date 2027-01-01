package com.overclocked.launcher.ui.components

import com.overclocked.launcher.data.Playlist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddToPlaylistLogicTest {
    private val racing = Playlist("pl-racing", "Racing", listOf("g1", "g2"), 1L)
    private val couch = Playlist("pl-couch", "Couch co-op", listOf("g3"), 2L)

    @Test
    fun toggleAddsAndRemovesMembership() {
        val added = AddToPlaylistLogic.toggled(couch, "g1", add = true)
        assertTrue("g1" in added.gameIds)
        assertEquals(2, added.gameIds.size)

        val removed = AddToPlaylistLogic.toggled(added, "g1", add = false)
        assertFalse("g1" in removed.gameIds)
        assertEquals(listOf("g3"), removed.gameIds)
    }

    @Test
    fun toggleIsIdempotentWhenAlreadyInDesiredState() {
        assertEquals(racing.gameIds, AddToPlaylistLogic.toggled(racing, "g1", add = true).gameIds)
        assertEquals(couch.gameIds, AddToPlaylistLogic.toggled(couch, "g1", add = false).gameIds)
    }

    @Test
    fun duplicateNamesAreRejectedCaseInsensitively() {
        val playlists = listOf(racing, couch)
        assertEquals(racing, AddToPlaylistLogic.duplicateOf("  racing ", playlists))
        assertEquals(couch, AddToPlaylistLogic.duplicateOf("COUCH CO-OP", playlists))
        assertNull(AddToPlaylistLogic.duplicateOf("Night drives", playlists))
        assertFalse(AddToPlaylistLogic.isValidName("Racing", playlists))
        assertFalse(AddToPlaylistLogic.isValidName("   ", playlists))
        assertTrue(AddToPlaylistLogic.isValidName("Night drives", playlists))
    }

    @Test
    fun duplicateValidationCopyMatchesSpec() {
        val (message, error) = AddToPlaylistLogic.validationMessage("racing", listOf(racing), attempted = true, saveError = null)
        assertTrue(error)
        assertEquals("You already have a playlist named \"Racing\". Choose another name.", message)
    }

    @Test
    fun blankNameShowsEnterCopyOnlyAfterAttempt() {
        val idle = AddToPlaylistLogic.validationMessage("", emptyList(), attempted = false, saveError = null)
        assertFalse(idle.second)
        val attempted = AddToPlaylistLogic.validationMessage("  ", emptyList(), attempted = true, saveError = null)
        assertTrue(attempted.second)
        assertEquals("Enter a playlist name first.", attempted.first)
    }

    @Test
    fun suggestionsHideUsedNames() {
        assertEquals(listOf("Racing", "Couch co-op", "Backlog"), AddToPlaylistLogic.suggestions(emptyList()))
        assertEquals(
            listOf("Favorites", "Night drives"),
            AddToPlaylistLogic.suggestions(listOf(racing, couch, Playlist("pl-backlog", "Backlog", emptyList(), 3L))),
        )
    }
}
