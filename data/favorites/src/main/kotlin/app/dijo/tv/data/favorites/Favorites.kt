package app.dijo.tv.data.favorites

import app.dijo.tv.core.model.FavoriteRef
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Kojo's favorites, in his order. Stored on the TV; never overwritten by a config sync. */
interface FavoritesRepository {
    val favorites: StateFlow<List<FavoriteRef>>
}

/**
 * Favorites held in memory, starting from [seed]. Persistence on the TV (DataStore) arrives with
 * Edit favorites mode, the first feature that changes the list.
 */
class InMemoryFavorites(seed: List<FavoriteRef>) : FavoritesRepository {
    private val state = MutableStateFlow(seed)
    override val favorites: StateFlow<List<FavoriteRef>> = state.asStateFlow()
}

/** The starting favorites from the canvas. From M3 these come from the config's `favorites.seed`. */
object DefaultFavorites {
    /** Dijo Games' package name is set by its own project; a placeholder until then (hidden if not installed). */
    const val DIJO_GAMES = "app.dijo.games"

    val seed: List<FavoriteRef> = listOf(
        FavoriteRef.App("com.netflix.ninja"),
        FavoriteRef.App("com.google.android.youtube.tv"),
        FavoriteRef.App(DIJO_GAMES),
        FavoriteRef.Input(3, "PlayStation"),
        FavoriteRef.App("ca.bellmedia.cravetv"),
        FavoriteRef.App("com.amazon.amazonvideo.livingroom"),
    )
}
