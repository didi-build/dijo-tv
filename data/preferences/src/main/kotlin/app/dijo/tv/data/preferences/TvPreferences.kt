package app.dijo.tv.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.dijo.tv.core.model.HomeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** What Kojo picks in Settings that is not about favorites. Saved on the TV, never from the config. */
interface TvPreferences {
    /** The theme in use; Default until something else is picked. */
    val theme: Flow<HomeTheme>

    suspend fun setTheme(theme: HomeTheme)
}

/** The file on the TV. A property delegate, so the whole process shares one instance (DataStore requires it). */
val Context.preferencesStore: DataStore<Preferences> by preferencesDataStore(name = "preferences")

class StoredTvPreferences(private val store: DataStore<Preferences>) : TvPreferences {
    override val theme: Flow<HomeTheme> = store.data
        .map { prefs -> prefs[THEME]?.let { stored -> HomeTheme.entries.firstOrNull { it.name == stored } } ?: HomeTheme.DEFAULT }
        .distinctUntilChanged()

    override suspend fun setTheme(theme: HomeTheme) {
        store.edit { it[THEME] = theme.name }
    }

    private companion object {
        /** Stored by name; a name this version does not know (from a newer one, rolled back) reads as Default. */
        val THEME = stringPreferencesKey("home_theme")
    }
}
