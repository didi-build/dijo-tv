package app.dijo.tv.feature.settings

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
import app.dijo.tv.core.model.UpdateStatus
import app.dijo.tv.core.network.Connectivity
import com.android.resources.Density
import com.android.resources.ScreenOrientation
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

    private fun snap(
        connectivity: Connectivity = Connectivity.ONLINE,
        update: UpdateStatus = UpdateStatus.UpToDate(checkedAt),
        synced: Duration = Duration.ofMinutes(2),
        focus: SettingsFocus = SettingsFocus.TV_SETTINGS,
    ) = paparazzi.snapshot {
        DijoTheme {
            Box(Modifier.fillMaxSize()) {
                AmbientBackground(timeSeconds = 4f)
                Box(Modifier.fillMaxSize().background(DijoColors.Scrim))
                SettingsSheet(
                    SettingsUiState(connectivity, now.minus(synced), update, "1.0.0"),
                    now = now,
                    zone = zone,
                    use24Hour = false,
                    modifier = Modifier.align(Alignment.CenterEnd),
                    previewFocus = focus,
                )
            }
        }
    }

    @Test fun settings() = snap()
    @Test fun offline() = snap(Connectivity.OFFLINE, synced = Duration.ofHours(3))
    @Test fun downloading() = snap(update = UpdateStatus.Downloading("1.1.0", 0.64f))
    @Test fun readyToInstall() = snap(update = UpdateStatus.ReadyToInstall("1.1.0"))

    /** Not on the canvas: connected, but GitHub does not answer. */
    @Test fun limited() = snap(Connectivity.LIMITED, synced = Duration.ofHours(1))

    /** Down from the tiles: the footer's button, and Install when an update is ready. */
    @Test fun checkForUpdatesFocused() = snap(focus = SettingsFocus.FOOTER)
    @Test fun installFocused() = snap(update = UpdateStatus.ReadyToInstall("1.1.0"), focus = SettingsFocus.FOOTER)
}
