package app.dijo.tv.feature.settings

import app.dijo.tv.system.media.MediaSessions
import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.dijo.tv.core.designsystem.requestWhenAttached
import app.dijo.tv.core.network.Connectivity
import app.dijo.tv.core.network.NetworkKind
import app.dijo.tv.data.config.ConfigState
import app.dijo.tv.data.preferences.TvPreferences
import app.dijo.tv.data.update.Updates
import app.dijo.tv.core.model.HomeTheme
import app.dijo.tv.core.model.config.WeatherConfig
import app.dijo.tv.data.weather.WeatherLocation
import app.dijo.tv.data.weather.WeatherState
import app.dijo.tv.data.weather.shownWeather
import app.dijo.tv.system.homecapture.HomeCapture
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** Where Settings' data comes from. Built once by the app. */
class SettingsDependencies(
    val connectivity: StateFlow<Connectivity>,
    val networkKind: StateFlow<NetworkKind>,
    /** When the connection dropped, for "last online 3 hours ago". */
    val offlineSince: StateFlow<Instant?>,
    /** When GitHub last answered, and whether the config there had problems. */
    val config: StateFlow<ConfigState>,
    val weather: StateFlow<WeatherState>,
    val updates: Updates,
    /** Sync now / Try again: fetch the config, the weather and the update check at once. */
    val syncNow: suspend () -> Unit,
    /** The installed version, "1.0.0". */
    val version: String,
    /** "BRAVIA K-55XR8B · Android TV 14 · device 4F2A", for support (see [SettingsText.deviceLine]). */
    val deviceLine: String,
    /** Switch back to Google TV. */
    val homeCapture: HomeCapture,
    /** The "Use this TV's location" switch. */
    val weatherLocation: WeatherLocation,
    /** The weather location in use (the TV's or the config's), for the Network page's weather row. */
    val weatherConfig: StateFlow<WeatherConfig>,
    /** The home screen theme (its row and page) and Developer mode (About and help). */
    val preferences: TvPreferences,
    /** Developer mode's Spotify probe: what other apps are playing, and opening a playlist. */
    val mediaSessions: MediaSessions,
)

/** How long Check for updates shows "Checking…" at least. */
private const val MIN_CHECKING_MS = 900L

/** The pages inside the Settings sheet. */
private enum class Page { SHEET, NETWORK, THEME, ABOUT }

/**
 * Settings wired to the TV. Back goes from a page to the sheet, then closes it ([onClose]). Focus
 * lands on TV settings when the sheet opens, on the primary button of a page, and back on the card
 * that opened the page when returning. Switch back asks first; confirming closes Settings.
 */
@Composable
@Suppress("LongMethod")
fun SettingsRoute(deps: SettingsDependencies, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val connectivity by deps.connectivity.collectAsState()
    val kind by deps.networkKind.collectAsState()
    val offlineSince by deps.offlineSince.collectAsState()
    val config by deps.config.collectAsState()
    val weather by deps.weather.collectAsState()
    val update by deps.updates.status.collectAsState()
    val location by deps.weatherLocation.state.collectAsState()
    val weatherConfig by deps.weatherConfig.collectAsState()
    val theme by deps.preferences.theme.collectAsState(initial = HomeTheme.DEFAULT)
    val developerMode by deps.preferences.developerMode.collectAsState(initial = false)
    val now = rememberMinuteInstant()
    val zone = ZoneId.systemDefault()
    val use24Hour = DateFormat.is24HourFormat(context)

    var page by rememberSaveable { mutableStateOf(Page.SHEET) }
    var returningFrom by remember { mutableStateOf<Page?>(null) }
    var syncing by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    val tvSettings = remember { FocusRequester() }
    val networkCard = remember { FocusRequester() }
    val networkPrimary = remember { FocusRequester() }
    val themeRow = remember { FocusRequester() }
    val themeInUse = remember { FocusRequester() }
    val aboutTile = remember { FocusRequester() }
    val switchBack = remember { FocusRequester() }
    val keep = remember { FocusRequester() }
    var confirming by rememberSaveable { mutableStateOf(false) }
    val locationRow = remember { FocusRequester() }

    // Android's location prompt. If it never showed (said no for good), the app's settings page opens.
    var askedAt by remember { mutableStateOf(0L) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (promptWasSkipped(granted, SystemClock.uptimeMillis() - askedAt)) context.openAppSettings(deps.homeCapture)
        scope.launch { deps.weatherLocation.locate() }
    }
    // Back from Android's prompt or a settings page: look again, so the row shows the fix worked.
    LifecycleResumeEffect(deps) {
        if (deps.weatherLocation.state.value.problem != null) scope.launch { deps.weatherLocation.locate() }
        onPauseOrDispose { }
    }

    BackHandler {
        if (page == Page.SHEET) {
            onClose()
        } else {
            returningFrom = page
            page = Page.SHEET
        }
    }
    LaunchedEffect(page) {
        when (page) {
            Page.SHEET -> when (returningFrom) {
                Page.NETWORK -> networkCard
                Page.THEME -> themeRow
                Page.ABOUT -> aboutTile
                else -> tvSettings
            }.requestWhenAttached()
            Page.NETWORK -> networkPrimary.requestWhenAttached()
            Page.THEME -> themeInUse.requestWhenAttached()
            Page.ABOUT -> switchBack.requestWhenAttached()
        }
    }

    when (page) {
        Page.SHEET -> SettingsSheet(
            SettingsUiState(
                connectivity, config.lastSuccess, update, deps.version,
                checking = checking,
                location = location,
                configPlace = config.config.weather.label,
                theme = theme,
            ),
            now = now,
            zone = zone,
            use24Hour = use24Hour,
            actions = remember(deps) {
                SettingsActions(
                    openNetwork = { page = Page.NETWORK },
                    openTheme = { page = Page.THEME },
                    openTvSettings = { context.openSystemSettings(deps.homeCapture, Settings.ACTION_SETTINGS) },
                    openAbout = { page = Page.ABOUT },
                    checkForUpdates = {
                        if (!checking) {
                            scope.launch {
                                checking = true
                                try {
                                    // At least a moment of "Checking…", so even an instant answer visibly registers.
                                    val minimum = launch { delay(MIN_CHECKING_MS) }
                                    deps.updates.checkNow()
                                    minimum.join()
                                } finally {
                                    checking = false
                                }
                            }
                        }
                    },
                    install = { scope.launch { deps.updates.install() } },
                    toggleLocation = {
                        scope.launch {
                            val turningOn = !deps.weatherLocation.state.value.useDevice
                            deps.weatherLocation.setUseDevice(turningOn)
                            if (turningOn) {
                                when (fixAfterTurningOn(deps.weatherLocation.state.value)) {
                                    LocationFix.ASK_PERMISSION -> {
                                        askedAt = SystemClock.uptimeMillis()
                                        askPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    }
                                    LocationFix.OPEN_LOCATION_SETTINGS -> context.openSystemSettings(deps.homeCapture, Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                    LocationFix.NONE -> Unit
                                }
                            }
                        }
                    },
                )
            },
            modifier = modifier,
            tvSettings = tvSettings,
            network = networkCard,
            theme = themeRow,
            about = aboutTile,
            location = locationRow,
        )
        Page.NETWORK -> NetworkPage(
            NetworkUiState(
                connectivity = connectivity,
                kind = kind,
                offlineSince = offlineSince,
                configSynced = config.lastSuccess,
                configProblem = config.problem(),
                update = update,
                weather = weatherHealth(weather, weatherConfig, now),
                syncing = syncing,
            ),
            now = now,
            zone = zone,
            use24Hour = use24Hour,
            actions = remember(deps) {
                NetworkActions(
                    syncNow = {
                        scope.launch {
                            syncing = true
                            try {
                                deps.syncNow()
                            } finally {
                                syncing = false
                            }
                        }
                    },
                    openWifiSettings = { context.openSystemSettings(deps.homeCapture, Settings.ACTION_WIFI_SETTINGS) },
                )
            },
            modifier = modifier,
            primary = networkPrimary,
        )
        Page.THEME -> ThemePage(
            inUse = theme,
            onChoose = { picked -> scope.launch { deps.preferences.setTheme(picked) } },
            modifier = modifier,
            inUseRow = themeInUse,
        )
        Page.ABOUT -> AboutPage(
            version = deps.version,
            deviceLine = deps.deviceLine,
            developerMode = developerMode,
            onDeveloperMode = { scope.launch { deps.preferences.setDeveloperMode(!developerMode) } },
            onSwitchBack = { confirming = true },
            modifier = modifier,
            switchBack = switchBack,
            probe = if (developerMode) ({ SpotifyProbeRow(deps.mediaSessions) }) else null,
        )
    }

    if (confirming) {
        val keepDijo = {
            confirming = false
            scope.launch { switchBack.requestWhenAttached() }
            Unit
        }
        ScrimDialog(scrim = 0.6f, onDismiss = keepDijo, initialFocus = keep) {
            SwitchBackDialog(
                onKeep = keepDijo,
                onSwitchBack = {
                    confirming = false
                    deps.homeCapture.switchBack()
                    onClose()
                },
                keep = keep,
            )
        }
    }
}

/** GitHub not answering, or answering with a file the app rejects; null when the last fetch was fine. */
internal fun ConfigState.problem(): ConfigProblem? = when {
    githubReachable == false -> ConfigProblem.UNREACHABLE
    lastError != null -> ConfigProblem.REJECTED
    else -> null
}

/** The weather row follows the same offline rules as the header (`shownWeather`). */
internal fun weatherHealth(weather: WeatherState, config: WeatherConfig, now: Instant): WeatherHealth {
    val reading = weather.reading ?: return WeatherHealth.None
    val shown = shownWeather(reading, config, now) ?: return WeatherHealth.None
    return shown.staleFor?.let { WeatherHealth.Stale(it) } ?: WeatherHealth.Fresh(reading.fetchedAt)
}

/** This app's page in the TV's settings (Apps › dijo-tv), where a refused permission can be allowed. */
internal fun Context.openAppSettings(homeCapture: HomeCapture) {
    homeCapture.leavingOnPurpose()
    try {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)).fromHere(this))
    } catch (e: ActivityNotFoundException) {
        openSystemSettings(homeCapture, Settings.ACTION_SETTINGS)
    }
}

/**
 * Opens a page of the TV's own settings. A TV without that page does nothing rather than crash.
 * [homeCapture] is told first, so Google TV's home showing behind the page does not bring dijo-tv
 * back over it.
 */
internal fun Context.openSystemSettings(homeCapture: HomeCapture, action: String) {
    homeCapture.leavingOnPurpose()
    try {
        startActivity(Intent(action).fromHere(this))
    } catch (e: ActivityNotFoundException) {
        // Nothing to open on this TV; Settings stays on screen.
    }
}

/**
 * From Home's own screen the page opens over dijo-tv, in its task, so Back comes back here and dijo-tv,
 * not Google TV's home, is what shows behind a panel; anywhere else it needs a task of its own.
 */
private fun Intent.fromHere(context: Context): Intent =
    if (context.findActivity() != null) this else addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Now, updated on each new minute, so "synced 2 minutes ago" keeps counting while Settings is open. */
@Composable
internal fun rememberMinuteInstant(): Instant {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - now.toEpochMilli() % 60_000L)
            now = Instant.now()
        }
    }
    return now
}
