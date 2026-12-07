package app.dijo.tv.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.dijo.tv.core.designsystem.AmbientBackground
import java.time.LocalDateTime

/**
 * The home screen. Stateless: everything comes from [state].
 * [now], [use24Hour] and [timeSeconds] are fixed only by screenshot tests; the app leaves them null.
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    modifier: Modifier = Modifier,
    now: LocalDateTime? = null,
    use24Hour: Boolean? = null,
    timeSeconds: Float? = null,
) {
    val clock = now ?: rememberMinuteClock()
    val h24 = use24Hour ?: rememberUse24Hour()
    Box(modifier.fillMaxSize()) {
        AmbientBackground(timeSeconds = timeSeconds)
        HomeHeader(state, clock, h24, timeSeconds)
        // Favorites row: M2 step 2.
    }
}
