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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import app.dijo.tv.core.designsystem.requestWhenAttached
import app.dijo.tv.core.network.Connectivity
import app.dijo.tv.data.config.ConfigState
import app.dijo.tv.data.update.Updates
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** Where Settings' data comes from. Built once by the app. */
class SettingsDependencies(
    val connectivity: StateFlow<Connectivity>,
    /** When GitHub last answered, for "synced 2 minutes ago". */
    val config: StateFlow<ConfigState>,
    val updates: Updates,
    /** The installed version, "1.0.0". */
    val version: String,
)

/**
 * The Settings sheet wired to the TV. Back closes it ([onClose]); TV settings takes focus when it
 * opens. The Network page and About and help arrive in M4 steps 2 and 3.
 */
@Composable
fun SettingsRoute(deps: SettingsDependencies, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val connectivity by deps.connectivity.collectAsState()
    val config by deps.config.collectAsState()
    val update by deps.updates.status.collectAsState()
    val tvSettings = remember { FocusRequester() }

    BackHandler(onBack = onClose)
    LaunchedEffect(Unit) { tvSettings.requestWhenAttached() }

    val actions = remember(deps) {
        SettingsActions(
            openTvSettings = { context.openSystemSettings(Settings.ACTION_SETTINGS) },
            checkForUpdates = { scope.launch { deps.updates.checkNow() } },
            install = deps.updates::install,
        )
    }
    SettingsSheet(
        SettingsUiState(connectivity, config.lastSuccess, update, deps.version),
        now = rememberMinuteInstant(),
        zone = ZoneId.systemDefault(),
        use24Hour = DateFormat.is24HourFormat(context),
        actions = actions,
        modifier = modifier,
        tvSettings = tvSettings,
    )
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
