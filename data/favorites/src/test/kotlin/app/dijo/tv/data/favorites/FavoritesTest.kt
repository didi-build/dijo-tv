package app.dijo.tv.data.favorites

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.dijo.tv.core.model.FavoriteRef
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

    @Test fun `shows the seed until anything is saved`() = runBlocking {
        assertEquals(listOf(netflix), StoredFavorites(store, seed = listOf(netflix)).favorites.first())
    }

    @Test fun `toggle saves the change on top of the seed`() = runBlocking {
        val favorites = StoredFavorites(store, seed = listOf(netflix))
        favorites.toggle(youtube)
        assertEquals(listOf(netflix, youtube), favorites.favorites.first())
    }

    @Test fun `an emptied row stays empty instead of returning to the seed`() = runBlocking {
        val favorites = StoredFavorites(store, seed = listOf(netflix))
        favorites.replace(emptyList())
        assertEquals(emptyList<FavoriteRef>(), favorites.favorites.first())
    }

    @Test fun `saved favorites survive a restart`() = runBlocking {
        StoredFavorites(store, seed = emptyList()).replace(listOf(youtube, FavoriteRef.Input(3, "PlayStation")))
        // A second repository on the same store reads what the first one wrote.
        assertEquals(listOf(youtube, FavoriteRef.Input(3, "PlayStation")), StoredFavorites(store, seed = listOf(netflix)).favorites.first())
    }

    @Test fun `recent puts the latest launch first without duplicates`() = runBlocking {
        val recent = StoredRecentApps(store, limit = 3)
        listOf("a", "b", "c", "a", "d").forEach { recent.recordLaunch(it) }
        assertEquals(listOf("d", "a", "c"), recent.recent.first())
    }
}
