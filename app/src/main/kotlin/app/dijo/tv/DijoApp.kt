package app.dijo.tv

import android.app.Application
import app.dijo.tv.core.network.OkHttpFetcher
import app.dijo.tv.data.config.ConfigRepository
import app.dijo.tv.data.config.FileConfigCache
import app.dijo.tv.data.config.builtInConfigText
import app.dijo.tv.data.favorites.StoredFavorites
import app.dijo.tv.data.favorites.StoredRecentApps
import app.dijo.tv.data.favorites.homeStore
import app.dijo.tv.feature.home.HomeDependencies
import app.dijo.tv.system.tv.NotYetSupportedInputs
import app.dijo.tv.system.tv.PackageManagerTvApps
import kotlinx.coroutines.flow.map

/**
 * Builds the app's long-lived objects once per process, so the config, its cache and the DataStore
 * file outlive Activity restarts. Plain constructor wiring: the graph is small enough not to need DI.
 */
class DijoApp : Application() {
    val config: ConfigRepository by lazy {
        ConfigRepository(
            builtInText = builtInConfigText(this),
            cache = FileConfigCache(filesDir.resolve("config")),
            fetcher = OkHttpFetcher(),
            url = ConfigRepository.GITHUB_URL,
        )
    }

    val home: HomeDependencies by lazy {
        HomeDependencies(
            favorites = StoredFavorites(homeStore, config.state.map { it.config.favorites }),
            recent = StoredRecentApps(homeStore),
            tvApps = PackageManagerTvApps(this),
            tvInputs = NotYetSupportedInputs,
            config = config.state,
        )
    }
}
