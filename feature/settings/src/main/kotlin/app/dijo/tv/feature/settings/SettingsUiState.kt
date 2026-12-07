package app.dijo.tv.feature.settings

import app.dijo.tv.core.model.UpdateStatus
import app.dijo.tv.core.network.Connectivity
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
)

/** What the sheet's buttons do. Defaults do nothing, for screenshots. */
data class SettingsActions(
    val openNetwork: () -> Unit = {},
    val openTvSettings: () -> Unit = {},
    val openAbout: () -> Unit = {},
    val checkForUpdates: () -> Unit = {},
    val install: () -> Unit = {},
)

/** Which control screenshots draw as focused (Paparazzi cannot focus for real). */
enum class SettingsFocus { NETWORK, TV_SETTINGS, ABOUT, FOOTER }
