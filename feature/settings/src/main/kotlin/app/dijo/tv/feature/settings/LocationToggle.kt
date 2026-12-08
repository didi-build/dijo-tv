package app.dijo.tv.feature.settings

import app.dijo.tv.data.weather.LocationProblem
import app.dijo.tv.data.weather.WeatherLocationState

/** What Settings does next after the switch is turned on and the TV was looked up. */
internal enum class LocationFix { NONE, ASK_PERMISSION, OPEN_LOCATION_SETTINGS }

/** Turning the switch on goes straight to the fix it needs: Android's prompt, or the TV's location page. */
internal fun fixAfterTurningOn(state: WeatherLocationState): LocationFix = when (state.problem) {
    LocationProblem.NO_PERMISSION -> LocationFix.ASK_PERMISSION
    LocationProblem.LOCATION_OFF -> LocationFix.OPEN_LOCATION_SETTINGS
    LocationProblem.NO_FIX, null -> LocationFix.NONE
}

/**
 * Android answers a permission request at once, without showing its prompt, once Kojo has said no
 * for good. An answer this fast means the prompt never showed, so the app's own settings page opens.
 */
internal fun promptWasSkipped(granted: Boolean, answeredAfterMs: Long): Boolean = !granted && answeredAfterMs < PROMPT_SKIPPED_MS

private const val PROMPT_SKIPPED_MS = 400L
