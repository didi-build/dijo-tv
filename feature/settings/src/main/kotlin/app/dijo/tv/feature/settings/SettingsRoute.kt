package app.dijo.tv.feature.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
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
import app.dijo.tv.core.designsystem.requestWhenAttached
import app.dijo.tv.core.network.Connectivity
import app.dijo.tv.core.network.NetworkKind
import app.dijo.tv.data.config.ConfigState
import app.dijo.tv.data.update.Updates
import app.dijo.tv.data.weather.WeatherState
import app.dijo.tv.data.weather.shownWeather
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
)

/** The pages inside the Settings sheet. About and help arrives in M4 step 3. */
private enum class Page { SHEET, NETWORK }

/**
 * Settings wired to the TV. Back goes from a page to the sheet, then closes it ([onClose]). Focus
 * lands on TV settings when the sheet opens, on the primary button of a page, and back on the card
 * that opened the page when returning.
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
    val now = rememberMinuteInstant()
    val zone = ZoneId.systemDefault()
    val use24Hour = DateFormat.is24HourFormat(context)

    var page by rememberSaveable { mutableStateOf(Page.SHEET) }
    var returningFrom by remember { mutableStateOf<Page?>(null) }
    var syncing by remember { mutableStateOf(false) }
    val tvSettings = remember { FocusRequester() }
    val networkCard = remember { FocusRequester() }
    val networkPrimary = remember { FocusRequester() }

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
            Page.SHEET -> (if (returningFrom == Page.NETWORK) networkCard else tvSettings).requestWhenAttached()
            Page.NETWORK -> networkPrimary.requestWhenAttached()
        }
    }

    when (page) {
        Page.SHEET -> SettingsSheet(
            SettingsUiState(connectivity, config.lastSuccess, update, deps.version),
            now = now,
            zone = zone,
            use24Hour = use24Hour,
            actions = remember(deps) {
                SettingsActions(
                    openNetwork = { page = Page.NETWORK },
                    openTvSettings = { context.openSystemSettings(Settings.ACTION_SETTINGS) },
                    checkForUpdates = { scope.launch { deps.updates.checkNow() } },
                    install = deps.updates::install,
                )
            },
            modifier = modifier,
            tvSettings = tvSettings,
            network = networkCard,
        )
        Page.NETWORK -> NetworkPage(
            NetworkUiState(
                connectivity = connectivity,
                kind = kind,
                offlineSince = offlineSince,
                configSynced = config.lastSuccess,
                configProblem = config.problem(),
                update = update,
                weather = weatherHealth(weather, config, now),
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
                    openWifiSettings = { context.openSystemSettings(Settings.ACTION_WIFI_SETTINGS) },
                )
            },
            modifier = modifier,
            primary = networkPrimary,
        )
    }
}

/** GitHub not answering, or answering with a file the app rejects; null when the last fetch was fine. */
internal fun ConfigState.problem(): ConfigProblem? = when {
    githubReachable == false -> ConfigProblem.UNREACHABLE
    lastError != null -> ConfigProblem.REJECTED
    else -> null
}

/** The weather row follows the same offline rules as the header (`shownWeather`). */
internal fun weatherHealth(weather: WeatherState, config: ConfigState, now: Instant): WeatherHealth {
    val reading = weather.reading ?: return WeatherHealth.None
    val shown = shownWeather(reading, config.config.weather, now) ?: return WeatherHealth.None
    return shown.staleFor?.let { WeatherHealth.Stale(it) } ?: WeatherHealth.Fresh(reading.fetchedAt)
}

/** Opens a page of the TV's own settings. A TV without that page does nothing rather than crash. */
internal fun Context.openSystemSettings(action: String) {
    try {
        startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        // Nothing to open on this TV; Settings stays on screen.
    }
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
