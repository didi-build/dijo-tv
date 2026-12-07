package app.dijo.tv

import android.app.Application
import android.os.Build
import android.provider.Settings
import app.dijo.tv.core.network.AndroidNetworkMonitor
import app.dijo.tv.core.network.Connectivity
import app.dijo.tv.core.network.NetworkMonitor
import app.dijo.tv.core.network.OkHttpFetcher
import app.dijo.tv.core.network.connectivityFlow
import app.dijo.tv.data.config.ConfigRepository
import app.dijo.tv.data.config.ConfigSync
import app.dijo.tv.data.config.FileConfigCache
import app.dijo.tv.data.config.builtInConfigText
import app.dijo.tv.data.favorites.StoredFavorites
import app.dijo.tv.data.favorites.StoredRecentApps
import app.dijo.tv.data.favorites.homeStore
import app.dijo.tv.data.update.NoReleasesYet
import app.dijo.tv.data.update.Updates
import app.dijo.tv.data.weather.FileWeatherCache
import app.dijo.tv.data.weather.WeatherRepository
import app.dijo.tv.data.weather.WeatherSync
import app.dijo.tv.feature.home.HomeDependencies
import app.dijo.tv.feature.settings.SettingsDependencies
import app.dijo.tv.feature.settings.SettingsText
import app.dijo.tv.system.homecapture.HomeCapture
import app.dijo.tv.system.homecapture.HomeCaptureUntilM5
import app.dijo.tv.system.tv.NotYetSupportedInputs
import app.dijo.tv.system.tv.PackageManagerTvApps
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Builds the app's long-lived objects once per process, so the config, its cache and the DataStore
 * file outlive Activity restarts. Plain constructor wiring: the graph is small enough not to need DI.
 */
class DijoApp : Application() {
    /** Work that lives as long as the process (combining flows), never tied to a screen. */
    private val appScope = MainScope()

    val network: NetworkMonitor by lazy { AndroidNetworkMonitor(this) }

    /** One HTTP client for every download: shared connection pool and threads. */
    private val fetcher by lazy { OkHttpFetcher() }

    val config: ConfigRepository by lazy {
        ConfigRepository(
            builtInText = builtInConfigText(this),
            cache = FileConfigCache(filesDir.resolve("config")),
            fetcher = fetcher,
            url = ConfigRepository.GITHUB_URL,
        )
    }

    val configSync: ConfigSync by lazy { ConfigSync(config, network.networkUp) }

    val weather: WeatherRepository by lazy { WeatherRepository(FileWeatherCache(filesDir.resolve("weather")), fetcher) }

    /** Follows the config: a new location or unit in it fetches at once. */
    val weatherSync: WeatherSync by lazy {
        WeatherSync(weather, config.state.map { it.config.weather }.distinctUntilChanged(), network.networkUp)
    }

    /** Until M5 there is nothing to download: see [NoReleasesYet]. */
    val updates: Updates by lazy { NoReleasesYet() }

    /** Online, Limited or Offline: Android's network plus whether GitHub answered last time. */
    val connectivity: StateFlow<Connectivity> by lazy {
        connectivityFlow(network.networkUp, config.state.map { it.githubReachable != false })
            .stateIn(appScope, SharingStarted.Eagerly, Connectivity.ONLINE)
    }

    val home: HomeDependencies by lazy {
        HomeDependencies(
            favorites = StoredFavorites(homeStore, config.state.map { it.config.favorites }),
            recent = StoredRecentApps(homeStore),
            tvApps = PackageManagerTvApps(this),
            tvInputs = NotYetSupportedInputs,
            config = config.state,
            connectivity = connectivity,
            weather = weather.state,
            updates = updates.status,
        )
    }

    val settings: SettingsDependencies by lazy {
        SettingsDependencies(
            connectivity = connectivity,
            networkKind = network.kind,
            offlineSince = network.offlineSince,
            config = config.state,
            weather = weather.state,
            updates = updates,
            syncNow = ::syncNow,
            version = BuildConfig.VERSION_NAME,
            deviceLine = SettingsText.deviceLine(
                Build.MODEL,
                Build.VERSION.RELEASE,
                Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID),
            ),
            homeCapture = homeCapture,
        )
    }

    /** Whether the Home button opens dijo-tv. A stand-in until the accessibility service lands in M5. */
    val homeCapture: HomeCapture by lazy { HomeCaptureUntilM5(this) }

    /** Settings › Network's Sync now / Try again: everything that uses the internet, at once. */
    private suspend fun syncNow() = coroutineScope {
        launch { config.refresh() }
        launch { weather.refresh(config.state.value.config.weather) }
        launch { updates.checkNow() }
    }
}
