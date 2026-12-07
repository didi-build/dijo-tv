package app.dijo.tv.data.favorites

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.dijo.tv.core.model.FavoriteRef
import app.dijo.tv.core.model.config.FavoritesSeed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The storage seam: a real DataStore file in a temporary folder, as on the TV. */
class FavoritesTest {
    @get:Rule val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val file by lazy { folder.newFolder().resolve("home.preferences_pb") }
    private val store by lazy { PreferenceDataStoreFactory.create(scope = scope) { file } }

    private val netflix = FavoriteRef.App("com.netflix.ninja")
    private val youtube = FavoriteRef.App("com.google.android.youtube.tv")

    @After fun close() = scope.cancel()

    private fun seed(vararg refs: FavoriteRef, version: Int = 1) = MutableStateFlow(FavoritesSeed(version, refs.toList()))

    @Test fun `shows the seed until anything is saved`() = runBlocking {
        assertEquals(listOf(netflix), StoredFavorites(store, seed(netflix)).favorites.first())
    }

    @Test fun `toggle saves the change on top of the seed`() = runBlocking {
        val favorites = StoredFavorites(store, seed(netflix))
        favorites.toggle(youtube)
        assertEquals(listOf(netflix, youtube), favorites.favorites.first())
    }

    @Test fun `an emptied row stays empty instead of returning to the seed`() = runBlocking {
        val favorites = StoredFavorites(store, seed(netflix))
        favorites.replace(emptyList())
        assertEquals(emptyList<FavoriteRef>(), favorites.favorites.first())
    }

    @Test fun `saved favorites survive a restart`() = runBlocking {
        StoredFavorites(store, seed()).replace(listOf(youtube, FavoriteRef.Input(3, "PlayStation")))
        // A second repository on the same store reads what the first one wrote.
        assertEquals(listOf(youtube, FavoriteRef.Input(3, "PlayStation")), StoredFavorites(store, seed(netflix)).favorites.first())
    }

    @Test fun `the row follows a changed seed until Kojo saves his own list`() = runBlocking {
        val seed = seed(netflix)
        val favorites = StoredFavorites(store, seed)
        seed.value = FavoritesSeed(1, listOf(youtube))
        assertEquals(listOf(youtube), favorites.favorites.first())
        favorites.toggle(netflix)
        seed.value = FavoritesSeed(1, listOf(FavoriteRef.Input(3)))
        assertEquals(listOf(youtube, netflix), favorites.favorites.first())
    }

    @Test fun `raising favoritesVersion resets to the seed, and only then`() = runBlocking {
        val seed = seed(netflix)
        val favorites = StoredFavorites(store, seed)
        favorites.replace(listOf(youtube))
        seed.value = FavoritesSeed(2, listOf(netflix))
        assertEquals(listOf(netflix), favorites.favorites.first())
        favorites.toggle(youtube) // saved under version 2 now
        assertEquals(listOf(netflix, youtube), favorites.favorites.first())
    }

    @Test fun `recent puts the latest launch first without duplicates`() = runBlocking {
        val recent = StoredRecentApps(store, limit = 3)
        listOf("a", "b", "c", "a", "d").forEach { recent.recordLaunch(it) }
        assertEquals(listOf("d", "a", "c"), recent.recent.first())
    }
}
