package app.dijo.tv

import kotlinx.coroutines.flow.combine
import app.dijo.tv.system.location.DeviceFix
import app.dijo.tv.system.location.AndroidDeviceLocation
import app.dijo.tv.data.weather.effectiveWeather
import app.dijo.tv.data.weather.WeatherLocation
import app.dijo.tv.data.weather.LocationProblem
import app.dijo.tv.data.weather.LocationLookup
import app.dijo.tv.data.weather.LatLon
import app.dijo.tv.data.weather.FileWeatherLocationStore
import app.dijo.tv.data.preferences.StoredTvPreferences
import app.dijo.tv.data.preferences.TvPreferences
import app.dijo.tv.data.preferences.preferencesStore
import app.dijo.tv.core.model.config.WeatherConfig
import android.app.Application
import android.os.Build
import android.provider.Settings
import app.dijo.tv.core.network.AndroidNetworkMonitor
import app.dijo.tv.core.network.Connectivity
import app.dijo.tv.core.network.NetworkMonitor
import app.dijo.tv.core.network.OkHttpFetcher
import app.dijo.tv.core.network.OkHttpFileDownloader
import app.dijo.tv.core.network.connectivityFlow
import app.dijo.tv.data.config.ConfigRepository
import app.dijo.tv.data.config.ConfigSync
import app.dijo.tv.data.config.FileConfigCache
import app.dijo.tv.data.config.builtInConfigText
import app.dijo.tv.data.favorites.StoredFavorites
import app.dijo.tv.data.favorites.StoredRecentApps
import app.dijo.tv.data.favorites.homeStore
import app.dijo.tv.data.update.PackageInstallerApkInstaller
import app.dijo.tv.data.update.UpdateEngine
import app.dijo.tv.data.update.UpdateFiles
import app.dijo.tv.data.update.UpdateSync
import app.dijo.tv.data.update.Updates
import app.dijo.tv.data.weather.FileWeatherCache
import app.dijo.tv.data.weather.WeatherRepository
import app.dijo.tv.data.weather.WeatherSync
import app.dijo.tv.feature.home.HomeDependencies
import app.dijo.tv.feature.settings.SettingsDependencies
import app.dijo.tv.feature.settings.SettingsText
import app.dijo.tv.system.homecapture.HomeCapture
import app.dijo.tv.system.homecapture.AccessibilityHomeCapture
import app.dijo.tv.system.tv.PackageManagerTvApps
import app.dijo.tv.system.media.AndroidMediaSessions
import app.dijo.tv.system.media.MediaSessions
import app.dijo.tv.system.tv.ContentResolverTvPreviews
import app.dijo.tv.system.tv.DeviceCastName
import app.dijo.tv.system.tv.TvInputManagerInputs
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Duration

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

    /** The "Use this TV's location" switch (Settings) and the TV's last location, rounded to about 1 km. */
    private val weatherLocation: WeatherLocation by lazy {
        val device = AndroidDeviceLocation(this)
        WeatherLocation(FileWeatherLocationStore(filesDir.resolve("weather"))) { device.approximate().toLookup() }
    }

    /** The weather to fetch and show: the config's, or the TV's location when the switch is on. */
    private val weatherConfig: StateFlow<WeatherConfig> by lazy {
        combine(config.state.map { it.config.weather }, weatherLocation.state, ::effectiveWeather)
            .distinctUntilChanged()
            .stateIn(appScope, SharingStarted.Eagerly, effectiveWeather(config.state.value.config.weather, weatherLocation.state.value))
    }

    /** Follows the location in use: a new one (config change, the switch, the TV moved) fetches at once. */
    val weatherSync: WeatherSync by lazy { WeatherSync(weather, weatherConfig, network.networkUp) }

    private val updateEngine: UpdateEngine by lazy {
        UpdateEngine(
            installedVersionCode = BuildConfig.VERSION_CODE.toLong(),
            manifestUrl = { config.state.value.config.updates.manifestUrl },
            fetcher = fetcher,
            downloader = OkHttpFileDownloader(),
            files = UpdateFiles.forApp(this),
            installer = PackageInstallerApkInstaller(this),
        )
    }

    /** Checked every 12 h; a newer version downloads quietly and waits for Install in Settings. */
    val updates: Updates get() = updateEngine

    private val updateSync: UpdateSync by lazy {
        UpdateSync(
            updateEngine,
            config.state.map { Duration.ofHours(it.config.updates.checkHours.toLong()) },
            network.networkUp,
        )
    }

    override fun onCreate() {
        super.onCreate()
        // For the whole process, not just while Home is on screen: a download carries on during a show.
        appScope.launch { updateSync.run() }
        // The TV may have moved since last time: look it up again if the switch is on.
        appScope.launch { weatherLocation.locate() }
    }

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
            tvInputs = TvInputManagerInputs(this),
            tvPreviews = ContentResolverTvPreviews(this),
            mediaSessions = mediaSessions,
            config = config.state,
            connectivity = connectivity,
            weather = weather.state,
            weatherConfig = weatherConfig,
            updates = updates.status,
            castName = DeviceCastName(this).name,
            theme = preferences.theme,
            developerMode = preferences.developerMode,
            weatherFromTv = weatherLocation.state.map { it.useDevice && it.device != null },
            version = BuildConfig.VERSION_NAME,
            themeMusic = preferences.themeMusic,
            setThemeMusic = preferences::setThemeMusic,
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
            weatherLocation = weatherLocation,
            weatherConfig = weatherConfig,
            preferences = preferences,
            mediaSessions = mediaSessions,
        )
    }

    /** What other apps are playing (Developer mode's Spotify probe, for now). */
    private val mediaSessions: MediaSessions by lazy { AndroidMediaSessions(this) }

    /** The home screen theme, saved on the TV. */
    private val preferences: TvPreferences by lazy { StoredTvPreferences(preferencesStore) }

    /** Whether the Home button opens dijo-tv. A stand-in until the accessibility service lands in M5. */
    val homeCapture: HomeCapture by lazy { AccessibilityHomeCapture(this) }

    /** Settings › Network's Sync now / Try again: everything that uses the internet, at once. */
    private suspend fun syncNow() = coroutineScope {
        launch { config.refresh() }
        launch { weather.refresh(weatherConfig.value) }
        launch { updates.checkNow() }
    }
}

/** The system answer in the weather's terms (data and system modules do not know each other). */
private fun DeviceFix.toLookup(): LocationLookup = when (this) {
    is DeviceFix.Found -> LocationLookup.Found(LatLon(latitude, longitude), place)
    DeviceFix.NoPermission -> LocationLookup.Failed(LocationProblem.NO_PERMISSION)
    DeviceFix.LocationOff -> LocationLookup.Failed(LocationProblem.LOCATION_OFF)
    DeviceFix.NoFix -> LocationLookup.Failed(LocationProblem.NO_FIX)
}
