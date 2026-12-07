package app.dijo.tv.data.favorites

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.dijo.tv.core.model.FavoriteCodec
import app.dijo.tv.core.model.FavoriteRef
import app.dijo.tv.core.model.toggled
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Kojo's favorites, in his order. Stored on the TV; never overwritten by a config sync. */
interface FavoritesRepository {
    val favorites: Flow<List<FavoriteRef>>

    /** Hold OK in All apps: removes [ref] if it is a favorite, otherwise adds it at the end of the row. */
    suspend fun toggle(ref: FavoriteRef)

    /** Done in Edit favorites: the edited list replaces the saved one. */
    suspend fun replace(refs: List<FavoriteRef>)
}

/** Favorites saved on the TV. Until Kojo changes anything, the row shows [seed]. */
class StoredFavorites(
    private val store: DataStore<Preferences>,
    private val seed: List<FavoriteRef>,
) : FavoritesRepository {
    override val favorites: Flow<List<FavoriteRef>> = store.data.map { it.favorites() }

    override suspend fun toggle(ref: FavoriteRef) {
        store.edit { it[KEY] = FavoriteCodec.encode(it.favorites().toggled(ref)) }
    }

    override suspend fun replace(refs: List<FavoriteRef>) {
        store.edit { it[KEY] = FavoriteCodec.encode(refs) }
    }

    private fun Preferences.favorites(): List<FavoriteRef> = this[KEY]?.let(FavoriteCodec::decode) ?: seed

    private companion object {
        val KEY = stringPreferencesKey("favorites")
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
