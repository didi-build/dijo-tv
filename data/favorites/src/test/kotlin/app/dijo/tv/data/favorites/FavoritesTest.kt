package app.dijo.tv.data.favorites

import app.dijo.tv.core.model.FavoriteRef
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoritesTest {
    private val netflix = FavoriteRef.App("com.netflix.ninja")
    private val youtube = FavoriteRef.App("com.google.android.youtube.tv")

    @Test fun `toggle adds a new favorite at the end of the row`() {
        val repo = InMemoryFavorites(listOf(netflix))
        repo.toggle(youtube)
        assertEquals(listOf(netflix, youtube), repo.favorites.value)
    }

    @Test fun `toggle removes an existing favorite and keeps the others in order`() {
        val spotify = FavoriteRef.App("com.spotify.tv.android")
        val repo = InMemoryFavorites(listOf(netflix, youtube, spotify))
        repo.toggle(youtube)
        assertEquals(listOf(netflix, spotify), repo.favorites.value)
    }

    @Test fun `an input is matched by port, whatever its name`() {
        val repo = InMemoryFavorites(listOf(FavoriteRef.Input(3, "PlayStation")))
        repo.toggle(FavoriteRef.Input(3))
        assertEquals(emptyList<FavoriteRef>(), repo.favorites.value)
    }

    @Test fun `recent puts the latest launch first without duplicates`() {
        val recent = InMemoryRecentApps(limit = 3)
        listOf("a", "b", "c", "a", "d").forEach(recent::recordLaunch)
        assertEquals(listOf("d", "a", "c"), recent.recent.value)
    }
}
