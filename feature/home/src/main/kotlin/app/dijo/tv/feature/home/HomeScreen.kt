package app.dijo.tv.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.dijo.tv.core.designsystem.AmbientBackground
import app.dijo.tv.core.designsystem.DijoMetrics
import app.dijo.tv.core.designsystem.cdp
import java.time.LocalDateTime

/**
 * The home screen. Stateless: everything comes from [state].
 * [now], [use24Hour], [timeSeconds] and [previewFocusIndex] are set only by screenshot tests (one frame
 * cannot show real focus moving); the app leaves them null.
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    modifier: Modifier = Modifier,
    now: LocalDateTime? = null,
    use24Hour: Boolean? = null,
    timeSeconds: Float? = null,
    onOpenFavorite: (FavoriteTile) -> Unit = {},
    previewFocusIndex: Int? = null,
) {
    val clock = now ?: rememberMinuteClock()
    val h24 = use24Hour ?: rememberUse24Hour()
    Box(modifier.fillMaxSize()) {
        AmbientBackground(timeSeconds = timeSeconds)
        HomeHeader(state, clock, h24, timeSeconds)
        FavoritesRow(
            state.favorites,
            onOpen = onOpenFavorite,
            previewFocusIndex = previewFocusIndex,
            modifier = Modifier.align(Alignment.BottomStart).padding(bottom = DijoMetrics.FAVORITES_BOTTOM.cdp),
        )
    }
}
