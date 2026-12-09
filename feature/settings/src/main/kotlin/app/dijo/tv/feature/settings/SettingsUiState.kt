package app.dijo.tv.feature.settings

import app.dijo.tv.core.model.HomeTheme
import app.dijo.tv.core.model.UpdateStatus
import app.dijo.tv.core.network.Connectivity
import app.dijo.tv.data.weather.WeatherLocationState
import java.time.Instant

/** Everything the Settings sheet draws. Built by [SettingsRoute]; set directly by screenshot tests. */
data class SettingsUiState(
    val connectivity: Connectivity,
    /** When GitHub last answered with the config. */
    val lastSynced: Instant?,
    val update: UpdateStatus,
    val version: String,
    /** Check for updates was pressed and the answer isn't in yet: the button spins. */
    val checking: Boolean = false,
    /** The "Use this TV's location" switch and how the lookup went. */
    val location: WeatherLocationState = WeatherLocationState(),
    /** The config's place ("High Park"), used while the switch is off or the TV is not found. */
    val configPlace: String = "",
    /** The home screen theme in use, shown on its row. */
    val theme: HomeTheme = HomeTheme.DEFAULT,
)

/** What the sheet's buttons do. Defaults do nothing, for screenshots. */
data class SettingsActions(
    val openNetwork: () -> Unit = {},
    val openTheme: () -> Unit = {},
    val openTvSettings: () -> Unit = {},
    val openAbout: () -> Unit = {},
    val checkForUpdates: () -> Unit = {},
    val install: () -> Unit = {},
    val toggleLocation: () -> Unit = {},
)

/** Which control screenshots draw as focused (Paparazzi cannot focus for real). */
enum class SettingsFocus { NETWORK, THEME, TV_SETTINGS, ABOUT, LOCATION, FOOTER }
