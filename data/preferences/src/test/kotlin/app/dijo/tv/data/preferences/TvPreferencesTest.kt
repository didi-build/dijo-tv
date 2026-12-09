package app.dijo.tv.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.dijo.tv.core.model.HomeTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The storage seam: a real DataStore file in a temporary folder, as on the TV. */
class TvPreferencesTest {
    @get:Rule val folder = TemporaryFolder()

    private val scopes = mutableListOf<CoroutineScope>()
    private val file by lazy { folder.newFolder().resolve("preferences.preferences_pb") }

    /** A fresh store on the same file, as after a restart. */
    private fun open() = CoroutineScope(Dispatchers.IO + SupervisorJob()).let { scope ->
        scopes += scope
        PreferenceDataStoreFactory.create(scope = scope) { file }
    }

    @After fun close() = scopes.forEach { it.cancel() }

    @Test fun `Default until something else is picked`() = runBlocking {
        assertEquals(HomeTheme.DEFAULT, StoredTvPreferences(open()).theme.first())
    }

    @Test fun `the picked theme survives a restart`() = runBlocking {
        val store = open()
        StoredTvPreferences(store).setTheme(HomeTheme.LOFI)
        // Close the first store, as a restart would (removeAt, not removeLast: CI runs Java 17).
        scopes.removeAt(scopes.lastIndex).cancel()
        delay(50)
        assertEquals(HomeTheme.LOFI, StoredTvPreferences(open()).theme.first())
    }

    @Test fun `Developer mode is off until switched on, and stays on after a restart`() = runBlocking {
        val store = open()
        assertEquals(false, StoredTvPreferences(store).developerMode.first())
        StoredTvPreferences(store).setDeveloperMode(true)
        scopes.removeAt(scopes.lastIndex).cancel()
        delay(50)
        val reopened = StoredTvPreferences(open())
        assertEquals(true, reopened.developerMode.first())
        assertEquals(HomeTheme.DEFAULT, reopened.theme.first())
    }

    @Test fun `theme music is off until switched on, and stays on after a restart`() = runBlocking {
        val store = open()
        assertEquals(false, StoredTvPreferences(store).themeMusic.first())
        StoredTvPreferences(store).setThemeMusic(true)
        scopes.removeAt(scopes.lastIndex).cancel()
        delay(50)
        val reopened = StoredTvPreferences(open())
        assertEquals(true, reopened.themeMusic.first())
        assertEquals(false, reopened.developerMode.first())
    }

    @Test fun `a theme this version does not know reads as Default`() = runBlocking {
        val store = open()
        store.edit { it[stringPreferencesKey("home_theme")] = "AQUARIUM" }
        assertEquals(HomeTheme.DEFAULT, StoredTvPreferences(store).theme.first())
    }
}
