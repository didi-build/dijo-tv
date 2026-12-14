package app.dijo.tv.feature.settings

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import app.dijo.tv.data.weather.LatLon
import app.dijo.tv.data.weather.LocationProblem
import app.dijo.tv.data.weather.WeatherLocationState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.dijo.tv.core.designsystem.AmbientBackground
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoTheme
import app.dijo.tv.core.model.HomeTheme
import app.dijo.tv.core.model.UpdateStatus
import app.dijo.tv.core.network.Connectivity
import app.dijo.tv.core.network.NetworkKind
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import app.dijo.tv.system.media.MediaSessions
import app.dijo.tv.system.media.NowPlaying
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * The Settings sheet in each canvas state (boards "Settings sheet", "Settings · offline",
 * "· opened mid-download", "· ready to install"), over the ambient background and scrim. Home itself
 * is left out: `:feature:settings` cannot depend on `:feature:home`, and Home has its own screenshots.
 */
class SettingsScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(
            screenWidth = 1920, screenHeight = 1080, xdpi = 320, ydpi = 320,
            density = Density.XHIGH, orientation = ScreenOrientation.LANDSCAPE, softButtons = false,
        ),
        theme = "android:Theme.DeviceDefault.NoActionBar",
        maxPercentDifference = 0.1,
    )

    private val zone = ZoneId.of("America/Toronto")
    private val now = Instant.parse("2026-12-07T11:04:00Z") // 6:04 in Toronto
    private val checkedAt = Instant.parse("2026-12-07T11:02:00Z")

    /** The sheet's backdrop: the ambient background under the scrim. */
    private fun backdrop(content: @androidx.compose.runtime.Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) = paparazzi.snapshot {
        DijoTheme {
            Box(Modifier.fillMaxSize()) {
                AmbientBackground(timeSeconds = 4f)
                Box(Modifier.fillMaxSize().background(DijoColors.Scrim))
                content()
            }
        }
    }

    private fun snap(
        connectivity: Connectivity = Connectivity.ONLINE,
        update: UpdateStatus = UpdateStatus.UpToDate(checkedAt),
        synced: Duration = Duration.ofMinutes(2),
        focus: SettingsFocus = SettingsFocus.TV_SETTINGS,
        checking: Boolean = false,
        location: WeatherLocationState = WeatherLocationState(),
        theme: HomeTheme = HomeTheme.DEFAULT,
    ) = backdrop {
        SettingsSheet(
            SettingsUiState(connectivity, now.minus(synced), update, "1.0.0", checking = checking, location = location, configPlace = "High Park", theme = theme),
            now = now,
            zone = zone,
            use24Hour = false,
            modifier = Modifier.align(Alignment.CenterEnd),
            previewFocus = focus,
        )
    }

    private val networkOnline = NetworkUiState(
        connectivity = Connectivity.ONLINE,
        kind = NetworkKind.WIFI,
        offlineSince = null,
        configSynced = now.minus(Duration.ofMinutes(2)),
        configProblem = null,
        update = UpdateStatus.UpToDate(checkedAt),
        weather = WeatherHealth.Fresh(checkedAt),
    )

    private fun network(state: NetworkUiState, focus: NetworkFocus = NetworkFocus.PRIMARY) = backdrop {
        NetworkPage(state, now, zone, use24Hour = false, modifier = Modifier.align(Alignment.CenterEnd), previewFocus = focus)
    }

    /** Boards "Settings › Network" and "· offline": Sync now / Try again focused. */
    @Test fun network() = network(networkOnline)
    @Test fun networkOffline() = network(
        networkOnline.copy(
            connectivity = Connectivity.OFFLINE,
            offlineSince = now.minus(Duration.ofHours(3)),
            weather = WeatherHealth.Stale(Duration.ofHours(3)),
        ),
    )

    /** Not on the canvas: GitHub not answering, and Wi-Fi settings focused. */
    @Test fun networkLimited() = network(
        networkOnline.copy(connectivity = Connectivity.LIMITED, configProblem = ConfigProblem.UNREACHABLE),
        focus = NetworkFocus.WIFI,
    )

    @Test fun settings() = snap()
    @Test fun offline() = snap(Connectivity.OFFLINE, synced = Duration.ofHours(3))
    @Test fun downloading() = snap(update = UpdateStatus.Downloading("1.1.0", 0.64f))
    @Test fun readyToInstall() = snap(update = UpdateStatus.ReadyToInstall("1.1.0"))

    /** Not on the canvas: connected, but GitHub does not answer. */
    @Test fun limited() = snap(Connectivity.LIMITED, synced = Duration.ofHours(1))

    /** Down from the tiles: the footer's button, and Install when an update is ready. */
    @Test fun checkForUpdatesFocused() = snap(focus = SettingsFocus.FOOTER)
    @Test fun checking() = snap(focus = SettingsFocus.FOOTER, checking = true)
    @Test fun locationOn() = snap(focus = SettingsFocus.LOCATION, location = WeatherLocationState(useDevice = true, device = LatLon(43.65, -79.47), place = "High Park, Toronto"))
    @Test fun locationNeedsPermission() = snap(
        focus = SettingsFocus.LOCATION,
        location = WeatherLocationState(useDevice = true, problem = LocationProblem.NO_PERMISSION),
    )
    @Test fun installFocused() = snap(update = UpdateStatus.ReadyToInstall("1.1.0"), focus = SettingsFocus.FOOTER)

    private val deviceLine = "BRAVIA K-55XR8B \u00B7 Android TV 14 \u00B7 device 4F2A"

    @Test fun about() = backdrop { About(developerMode = false, focus = AboutFocus.SWITCH_BACK) }

    /** As the board locked Dec 9: switched on, focus on the switch. */
    @Test fun aboutDeveloperModeOn() = backdrop { About(developerMode = true, focus = AboutFocus.DEVELOPER_MODE) }

    /** Developer mode's Spotify probe row above the switch: a probe, so it has no board of its own. */
    @Test fun aboutSpotifyProbe() = backdrop {
        About(developerMode = true, focus = AboutFocus.DEVELOPER_MODE, probe = { SpotifyProbeRow(NoSessions) })
    }

    @Composable
    private fun BoxScope.About(developerMode: Boolean, focus: AboutFocus?, probe: (@Composable () -> Unit)? = null) = AboutPage(
        "1.0.0", deviceLine, developerMode, onDeveloperMode = {}, onSwitchBack = {},
        modifier = Modifier.align(Alignment.CenterEnd), previewFocus = focus, probe = probe,
    )

    /** A TV that has not given dijo-tv notification access yet. */
    private object NoSessions : MediaSessions {
        override fun allowed() = false
        override fun read(): NowPlaying = NowPlaying.NotAllowed
        override fun play(packagePrefix: String, play: Boolean) = false
        override fun openAccessSettings() = false
        override fun openSpotifyPlaylist(playlistId: String) = false
        override val grantCommand = "adb shell cmd notification allow_listener app.dijo.tv/app.dijo.tv.system.media.NowPlayingListener"
    }

    /** Paparazzi can't draw a dialog window, so the backdrop and card are drawn in place. */
    @Test fun switchBackConfirm() = backdrop {
        About(developerMode = false, focus = null)
        DialogBackdrop(scrim = 0.6f) { SwitchBackDialog(onKeep = {}, onSwitchBack = {}, previewFocus = DialogFocus.FIRST) }
    }

    /** Over the ambient background: Home's screenshots live in `:feature:home`. */
    @Test fun comeBack() = paparazzi.snapshot {
        DijoTheme {
            Box(Modifier.fillMaxSize()) {
                AmbientBackground(timeSeconds = 4f)
                DialogBackdrop(scrim = 0.7f) { ComeBackDialog(onMakeHome = {}, onLookAround = {}, previewFocus = DialogFocus.FIRST) }
            }
        }
    }

    /** The theme row focused, Lo-fi in use (canvas board "Settings sheet · LOCKED Dec 9"). */
    @Test fun themeRowFocusedLofi() = snap(focus = SettingsFocus.THEME, theme = HomeTheme.LOFI)

    /** The theme row at rest, Default in use. */
    @Test fun themeRowDefault() = snap(focus = SettingsFocus.LOCATION)

    /** Settings › Home screen theme with Lo-fi in use and focused (board "Settings › Home screen theme · LOCKED Dec 9"). */
    @Test fun themePageLofi() = backdrop {
        ThemePage(HomeTheme.LOFI, onChoose = {}, modifier = Modifier.align(Alignment.CenterEnd), previewFocus = HomeTheme.LOFI)
    }

    /** Default in use, focus moved to Lo-fi. */
    @Test fun themePageDefaultFocusOnLofi() = backdrop {
        ThemePage(HomeTheme.DEFAULT, onChoose = {}, modifier = Modifier.align(Alignment.CenterEnd), previewFocus = HomeTheme.LOFI)
    }
}
