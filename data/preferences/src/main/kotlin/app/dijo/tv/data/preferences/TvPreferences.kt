package app.dijo.tv.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.dijo.tv.core.model.HomeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** What is picked in Settings that is not about favorites. Saved on the TV, never from the config. */
interface TvPreferences {
    /** The theme in use; Default until something else is picked. */
    val theme: Flow<HomeTheme>

    suspend fun setTheme(theme: HomeTheme)

    /** Developer mode (About and help): speed and memory shown on Home. Off until switched on. */
    val developerMode: Flow<Boolean>

    suspend fun setDeveloperMode(on: Boolean)

    /** The theme's music (Home's music button). Off until switched on, so sound never starts by surprise. */
    val themeMusic: Flow<Boolean>

    suspend fun setThemeMusic(on: Boolean)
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

    override val developerMode: Flow<Boolean> = store.data
        .map { prefs -> prefs[DEVELOPER_MODE] ?: false }
        .distinctUntilChanged()

    override suspend fun setDeveloperMode(on: Boolean) {
        store.edit { it[DEVELOPER_MODE] = on }
    }

    override val themeMusic: Flow<Boolean> = store.data
        .map { prefs -> prefs[THEME_MUSIC] ?: false }
        .distinctUntilChanged()

    override suspend fun setThemeMusic(on: Boolean) {
        store.edit { it[THEME_MUSIC] = on }
    }

    private companion object {
        /** Stored by name; a name this version does not know (from a newer one, rolled back) reads as Default. */
        val THEME = stringPreferencesKey("home_theme")
        val DEVELOPER_MODE = booleanPreferencesKey("developer_mode")
        val THEME_MUSIC = booleanPreferencesKey("theme_music")
    }
}
