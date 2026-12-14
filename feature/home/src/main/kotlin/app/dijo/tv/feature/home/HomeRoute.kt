package app.dijo.tv.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.dijo.tv.core.model.FavoriteRef
import app.dijo.tv.core.model.HomeTheme
import app.dijo.tv.feature.home.lofi.LatLon
import app.dijo.tv.feature.home.lofi.LofiReport
import app.dijo.tv.core.network.Connectivity
import app.dijo.tv.data.config.ConfigState
import app.dijo.tv.data.favorites.FavoritesRepository
import app.dijo.tv.core.model.UpdateStatus
import app.dijo.tv.data.favorites.RecentApps
import app.dijo.tv.core.model.config.WeatherConfig
import app.dijo.tv.data.weather.WeatherState
import app.dijo.tv.data.weather.shownWeather
import app.dijo.tv.system.tv.TvApp
import app.dijo.tv.system.tv.TvApps
import app.dijo.tv.system.tv.TvInputs
import app.dijo.tv.system.tv.TvPreviews
import app.dijo.tv.feature.home.dev.rememberPreviewProbe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import app.dijo.tv.feature.home.dev.DevPanelState
import app.dijo.tv.feature.home.dev.DevText
import app.dijo.tv.feature.home.dev.devPanelState
import app.dijo.tv.feature.home.dev.rememberNowPlaying
import app.dijo.tv.system.media.MediaSessions
import app.dijo.tv.feature.home.lofi.RoomAway
import app.dijo.tv.system.homecapture.HomeCaptureLog
import app.dijo.tv.feature.home.lofi.RoomStart
import app.dijo.tv.feature.home.dev.rememberDevReadout
import app.dijo.tv.feature.home.music.musicAsset
import app.dijo.tv.feature.home.music.rememberThemeMusic
import java.time.Duration
import java.time.ZoneId

/** Where Home's data comes from and how it reaches the TV. Built once by the app. */
class HomeDependencies(
    val favorites: FavoritesRepository,
    val recent: RecentApps,
    val tvApps: TvApps,
    val tvInputs: TvInputs,
    /** What apps share with the TV's home screen; read only by Developer mode's preview probe for now. */
    val tvPreviews: TvPreviews,
    /** What other apps are playing; read only by Developer mode's Spotify probe for now. */
    val mediaSessions: MediaSessions,
    /** The config from GitHub (cached): inputs and their names come from here. */
    val config: StateFlow<ConfigState>,
    /** Only Offline shows on Home, as the header pill (ARCHITECTURE.md 9.2). */
    val connectivity: StateFlow<Connectivity>,
    /** The last good Open-Meteo reading (cached); the offline rules decide what the header shows. */
    val weather: StateFlow<WeatherState>,
    /** The weather location in use: the TV's (Settings switch) or the config's. */
    val weatherConfig: StateFlow<WeatherConfig>,
    /** Only "ready to install" shows on Home, as the gear's pulsing dot. */
    val updates: StateFlow<UpdateStatus>,
    /** The TV's Cast name, under the header buttons. */
    val castName: StateFlow<String?>,
    /** Default or Lo-fi, as picked in Settings and saved on the TV. */
    val theme: Flow<HomeTheme>,
    /** Developer mode (Settings › About and help): the panel of speed and memory numbers. */
    val developerMode: Flow<Boolean>,
    /** Whether the weather location is the TV's (Settings switch, found) rather than the config's. */
    val weatherFromTv: Flow<Boolean>,
    /** The app's version, for the Developer mode panel. */
    val version: String,
    /** The music button's saved state (off until switched on) and how to change it. */
    val themeMusic: Flow<Boolean>,
    val setThemeMusic: suspend (Boolean) -> Unit,
)

/** An Edit favorites session in progress, plus what it needs to save correctly on Done. */
private class Editing(
    val session: EditSession,
    /** Favorites not shown while editing (their app is uninstalled). Kept at the end on Done. */
    val hidden: List<FavoriteRef>,
    val startKey: String?,
)

/**
 * Home wired to the TV: loads installed apps off the main thread, opens what Kojo picks, and owns
 * the drawer and Edit favorites. Back closes the drawer, then drops a held tile, then saves and
 * leaves Edit favorites. [settings] draws the Settings sheet (from `:feature:settings`, passed in by
 * the app so the two features stay independent); it handles its own Back and calls onClose.
 */
@Composable
@Suppress("LongMethod")
fun HomeRoute(deps: HomeDependencies, settings: @Composable (onClose: () -> Unit) -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stored by deps.favorites.favorites.collectAsState(initial = null)
    val config by deps.config.collectAsState()
    val inputs = config.config.inputs
    val connectivity by deps.connectivity.collectAsState()
    val weatherState by deps.weather.collectAsState()
    val weatherConfig by deps.weatherConfig.collectAsState()
    // Re-checked every minute so "3 h ago" counts up and old weather disappears on time, even offline.
    val minute = rememberMinuteClock()
    val shown = remember(weatherState, weatherConfig, minute) {
        shownWeather(weatherState.reading, weatherConfig, minute.atZone(ZoneId.systemDefault()).toInstant())
    }
    val recent by deps.recent.recent.collectAsState(initial = emptyList())
    val installed by produceState<List<TvApp>?>(null, deps.tvApps) {
        value = withContext(Dispatchers.Default) { deps.tvApps.installed() }
    }
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val update by deps.updates.collectAsState()
    val castName by deps.castName.collectAsState()
    // Null until the saved choice is read (a moment at start): Home shows its plain background meanwhile.
    val theme by deps.theme.collectAsState(initial = null)
    val developerMode by deps.developerMode.collectAsState(initial = false)
    val weatherFromTv by deps.weatherFromTv.collectAsState(initial = false)
    val musicOn by deps.themeMusic.collectAsState(initial = false)
    val musicAsset = theme?.musicAsset()
    val musicStatus = rememberThemeMusic(musicAsset, musicOn)
    val currentMusicOn by rememberUpdatedState(musicOn)
    // Frames are timed only while Developer mode is on.
    val readout = if (developerMode) rememberDevReadout() else null
    // The Lo-fi room's last frame; read only by the panel, so a new one redraws nothing else.
    val lofiReport = remember { mutableStateOf<LofiReport?>(null) }
    var editing by remember { mutableStateOf<Editing?>(null) }
    // Shown from Done until the store reports the saved list, so the row never flashes the old order.
    var justSaved by remember { mutableStateOf<List<FavoriteRef>?>(null) }
    LaunchedEffect(stored) { if (stored == justSaved) justSaved = null }

    val refs = justSaved ?: stored
    // Until favorites and apps have loaded, show no tiles rather than a row that fills in one at a time.
    val tiles = remember(refs, installed, inputs) {
        val apps = installed
        if (refs == null || apps == null) emptyList() else favoriteTiles(refs, apps, inputs)
    }
    val edit = editing?.let { e ->
        remember(e, installed, inputs) {
            EditUiState(favoriteTiles(e.session.draft, installed.orEmpty(), inputs), e.session.held, e.startKey)
        }
    }
    val allApps = remember(drawerOpen, installed, recent, refs, editing, inputs) {
        if (!drawerOpen) {
            null
        } else {
            val current = editing?.session?.draft ?: refs.orEmpty()
            allAppsState(installed.orEmpty(), recent, inputs, current, choosingFavorites = editing != null)
        }
    }

    // Developer mode only: which favorite apps share previews Home could show one day.
    val favoriteApps = remember(tiles) { tiles.filterIsInstance<FavoriteTile.App>().associate { it.ref.packageName to it.label } }
    val previewProbe = if (developerMode) rememberPreviewProbe(deps.tvPreviews, favoriteApps.keys.toList()) else null
    val nowPlaying = if (developerMode) rememberNowPlaying(deps.mediaSessions) else null
    val currentTiles by rememberUpdatedState(tiles)
    val currentRefs by rememberUpdatedState(refs.orEmpty())
    fun updateSession(change: (EditSession) -> EditSession) {
        editing = editing?.let { Editing(change(it.session), it.hidden, it.startKey) }
    }

    val actions = remember(deps) {
        HomeActions(
            open = { ref ->
                when (ref) {
                    is FavoriteRef.App -> deps.tvApps.launchIntent(ref.packageName)?.let { intent ->
                        scope.launch { deps.recent.recordLaunch(ref.packageName) }
                        context.startActivity(intent)
                    }
                    is FavoriteRef.Input -> deps.tvInputs.switchTo(ref.hdmiPort)
                }
            },
            toggleFavorite = { ref ->
                if (editing != null) updateSession { it.toggle(ref) } else scope.launch { deps.favorites.toggle(ref) }
            },
            openAllApps = { drawerOpen = true },
            closeAllApps = { drawerOpen = false },
            openSettings = { settingsOpen = true },
            toggleMusic = { scope.launch { deps.setThemeMusic(!currentMusicOn) } },
            startEditing = { ref ->
                val visible = currentTiles.map { it.ref }
                val visibleKeys = visible.mapTo(HashSet()) { it.key }
                editing = Editing(EditSession(visible), currentRefs.filterNot { it.key in visibleKeys }, ref.key)
            },
            editPickUpOrDrop = { index -> updateSession { it.pickUpOrDrop(index) } },
            editMove = { delta -> updateSession { it.moveHeld(delta) } },
            editRemove = { index -> updateSession { it.remove(index) } },
        )
    }

    BackHandler(enabled = drawerOpen || editing != null) {
        val e = editing
        when {
            drawerOpen -> drawerOpen = false
            e != null && e.session.held != null -> updateSession { it.drop() }
            e != null -> {
                val saved = e.session.draft + e.hidden
                justSaved = saved
                editing = null
                scope.launch { deps.favorites.replace(saved) }
            }
        }
    }
    val state = HomeUiState(
        weather = shown?.weather,
        weatherStaleLabel = shown?.staleFor?.let(HeaderText::staleLabel),
        isOffline = connectivity == Connectivity.OFFLINE,
        updateReady = update is UpdateStatus.ReadyToInstall,
        favorites = tiles,
        castName = castName,
        theme = theme,
        place = LatLon(weatherConfig.latitude, weatherConfig.longitude),
        music = musicOn.takeIf { musicAsset != null },
    )
    val settingsSheet: (@Composable () -> Unit)? = if (settingsOpen) ({ settings { settingsOpen = false } }) else null
    val developer: (() -> DevPanelState)? = readout?.let { r ->
        val fetchedAt = weatherState.reading?.fetchedAt
        val age = fetchedAt?.let { maxOf(Duration.ZERO, Duration.between(it, minute.atZone(ZoneId.systemDefault()).toInstant())) }
        val weatherLine = DevText.weather(shown?.weather?.label, age)
        val locationLine = DevText.location(weatherFromTv, weatherConfig.label)
        val appLine = DevText.app(deps.version, theme)
        // Read inside the panel, so the readout changing each second redraws only the panel.
        val rows: () -> DevPanelState = {
            val readout = r.value
            val start = if (theme == HomeTheme.LOFI) DevText.start(RoomStart.pictureAfterMs, RoomStart.afterMs, RoomStart.atMillis, readout.atMillis) else DevText.NONE
            val away = if (theme == HomeTheme.LOFI) DevText.away(RoomAway.bytes, RoomAway.atMillis, readout.atMillis) else DevText.NONE
            val homeButton = DevText.homeButton(HomeCaptureLog.lastCatch, readout.atMillis)
            val windows = DevText.windows(HomeCaptureLog.recent, context.packageName)
            val probe = previewProbe?.value
            devPanelState(
                readout, lofiReport.value.takeIf { theme == HomeTheme.LOFI }, weatherLine, locationLine, appLine, musicStatus, start, away, homeButton, windows,
                previews = DevText.previews(probe), previewApps = DevText.previewApps(probe, favoriteApps),
                playing = DevText.playing(nowPlaying?.value),
            )
        }
        rows
    }
    HomeScreen(state = state, allApps = allApps, edit = edit, settings = settingsSheet, actions = actions, developer = developer, onLofiFrame = { lofiReport.value = it })
}
