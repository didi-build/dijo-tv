package app.dijo.tv.data.favorites

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Apps Kojo opened from dijo-tv, most recent first: the Recent section of All apps. */
interface RecentApps {
    val recent: Flow<List<String>>

    suspend fun recordLaunch(packageName: String)
}

/** The launch log saved on the TV, capped at [limit] entries. */
class StoredRecentApps(private val store: DataStore<Preferences>, private val limit: Int = 12) : RecentApps {
    override val recent: Flow<List<String>> = store.data.map { it.recent() }

    override suspend fun recordLaunch(packageName: String) {
        store.edit { prefs ->
            prefs[KEY] = (listOf(packageName) + prefs.recent().filterNot { it == packageName }).take(limit).joinToString("\n")
        }
    }

    private fun Preferences.recent(): List<String> = this[KEY]?.lines()?.filter { it.isNotBlank() }.orEmpty()

    private companion object {
        val KEY = stringPreferencesKey("recent")
    }
}
