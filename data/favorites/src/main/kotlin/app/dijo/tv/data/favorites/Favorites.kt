package app.dijo.tv.data.favorites

import app.dijo.tv.core.model.FavoriteRef
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Kojo's favorites, in his order. Stored on the TV; never overwritten by a config sync. */
interface FavoritesRepository {
    val favorites: StateFlow<List<FavoriteRef>>

    /** Hold OK in All apps: removes [ref] if it is a favorite, otherwise adds it at the end of the row. */
    fun toggle(ref: FavoriteRef)
}

/**
 * Favorites held in memory, starting from [seed]. Persistence on the TV (DataStore) arrives with
 * Edit favorites mode, in the same step that adds reordering.
 */
class InMemoryFavorites(seed: List<FavoriteRef>) : FavoritesRepository {
    private val state = MutableStateFlow(seed)
    override val favorites: StateFlow<List<FavoriteRef>> = state.asStateFlow()

    override fun toggle(ref: FavoriteRef) = state.update { current ->
        if (current.any { it.key == ref.key }) current.filterNot { it.key == ref.key } else current + ref
    }
}

/** The starting favorites and inputs from the canvas. From M3 these come from the config. */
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

    /** The HDMI inputs Kojo uses, with his names for them. Which ports exist is confirmed at the spike visit. */
    val inputs: List<FavoriteRef.Input> = listOf(
        FavoriteRef.Input(3, "PlayStation"),
        FavoriteRef.Input(1, "Laptop"),
    )
}
