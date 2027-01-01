package com.overclocked.launcher.ui.components

import com.overclocked.launcher.data.Playlist

/** Pure add-to-playlist rules shared by the panel and unit tests. */
object AddToPlaylistLogic {
    val emptySuggestions = listOf("Racing", "Couch co-op", "Backlog")
    val namedSuggestions = listOf("Favorites", "Night drives", "Racing", "Backlog", "Couch co-op")

    fun normalize(name: String): String = name.trim().lowercase()

    fun duplicateOf(name: String, playlists: List<Playlist>): Playlist? {
        val key = normalize(name)
        if (key.isEmpty()) return null
        return playlists.firstOrNull { normalize(it.name) == key }
    }

    fun isValidName(name: String, playlists: List<Playlist>): Boolean =
        name.trim().isNotEmpty() && duplicateOf(name, playlists) == null

    fun suggestions(playlists: List<Playlist>): List<String> {
        val used = playlists.map { normalize(it.name) }.toSet()
        val source = if (playlists.isEmpty()) emptySuggestions else namedSuggestions
        return source.filter { normalize(it) !in used }.take(3)
    }

    fun membership(playlists: List<Playlist>, gameId: String): List<Playlist> =
        playlists.filter { gameId in it.gameIds }

    fun toggled(playlist: Playlist, gameId: String, add: Boolean): Playlist {
        val has = gameId in playlist.gameIds
        return when {
            add && !has -> playlist.copy(gameIds = playlist.gameIds + gameId)
            !add && has -> playlist.copy(gameIds = playlist.gameIds - gameId)
            else -> playlist
        }
    }

    fun validationMessage(name: String, playlists: List<Playlist>, attempted: Boolean, saveError: String?): Pair<String, Boolean> {
        if (saveError != null) return saveError to true
        val duplicate = duplicateOf(name, playlists)
        if (duplicate != null) {
            return "You already have a playlist named \"${duplicate.name}\". Choose another name." to true
        }
        if (attempted && name.trim().isEmpty()) return "Enter a playlist name first." to true
        if (name.trim().isNotEmpty()) return "Ready to create \"${name.trim()}\"." to false
        return "Type a name or choose a suggestion below." to false
    }

    fun countLabel(count: Int, noun: String): String =
        "$count $noun" + if (count == 1) "" else "s"
}
