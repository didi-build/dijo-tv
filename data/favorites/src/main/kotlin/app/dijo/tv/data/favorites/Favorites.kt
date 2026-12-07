package app.dijo.tv.data.favorites

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.dijo.tv.core.model.FavoriteCodec
import app.dijo.tv.core.model.FavoriteRef
import app.dijo.tv.core.model.config.FavoritesSeed
import app.dijo.tv.core.model.toggled
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/** Kojo's favorites, in his order. Stored on the TV; never overwritten by a config sync. */
interface FavoritesRepository {
    val favorites: Flow<List<FavoriteRef>>

    /** Hold OK in All apps: removes [ref] if it is a favorite, otherwise adds it at the end of the row. */
    suspend fun toggle(ref: FavoriteRef)

    /** Done in Edit favorites: the edited list replaces the saved one. */
    suspend fun replace(refs: List<FavoriteRef>)
}

/**
 * Favorites saved on the TV, seeded from the config's `favorites.seed` (ARCHITECTURE.md 7.1):
 * until Kojo changes anything the row follows the seed; after that his list wins, unless the
 * config raises `favoritesVersion` above the version his list was saved under (a deliberate reset).
 */
class StoredFavorites(
    private val store: DataStore<Preferences>,
    private val seed: Flow<FavoritesSeed>,
) : FavoritesRepository {
    override val favorites: Flow<List<FavoriteRef>> =
        combine(store.data, seed) { prefs, seed -> effectiveFavorites(prefs[LIST], prefs[SEED_VERSION], seed) }

    override suspend fun toggle(ref: FavoriteRef) {
        val current = seed.first()
        store.edit { prefs ->
            val list = effectiveFavorites(prefs[LIST], prefs[SEED_VERSION], current)
            prefs.save(list.toggled(ref), current.version)
        }
    }

    override suspend fun replace(refs: List<FavoriteRef>) {
        val current = seed.first()
        store.edit { it.save(refs, current.version) }
    }

    private fun androidx.datastore.preferences.core.MutablePreferences.save(refs: List<FavoriteRef>, version: Int) {
        this[LIST] = FavoriteCodec.encode(refs)
        this[SEED_VERSION] = version
    }

    private companion object {
        val LIST = stringPreferencesKey("favorites")
        val SEED_VERSION = intPreferencesKey("favoritesSeedVersion")
    }
}

/**
 * Which list the row shows. Kojo's saved list, unless he has never saved one or the config's
 * seed version is newer than the one his list was saved under.
 */
internal fun effectiveFavorites(savedText: String?, savedVersion: Int?, seed: FavoritesSeed): List<FavoriteRef> {
    if (savedText == null) return seed.refs
    // Lists saved before versions were recorded count as version 1, so they are never reset by accident.
    return if (seed.version > (savedVersion ?: 1)) seed.refs else FavoriteCodec.decode(savedText)
}
