package app.dijo.tv.data.favorites

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/**
 * The one file on the TV that holds favorites and Recent. A property delegate, so the whole process
 * shares a single instance: DataStore fails if two instances open the same file.
 */
val Context.homeStore: DataStore<Preferences> by preferencesDataStore(name = "home")
