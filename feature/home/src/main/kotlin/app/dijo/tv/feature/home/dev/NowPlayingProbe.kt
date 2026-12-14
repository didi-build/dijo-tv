package app.dijo.tv.feature.home.dev

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalWindowInfo
import app.dijo.tv.system.media.MediaSessions
import app.dijo.tv.system.media.NowPlaying
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** How often Developer mode reads what is playing while Home is in front. */
private const val READ_EVERY_MS = 2_000L

/**
 * Developer mode's Spotify probe, the Home half: what other apps are playing, read every two seconds
 * while Home is in front, so a playlist opened or paused from Settings shows here. Null until read.
 */
@Composable
internal fun rememberNowPlaying(sessions: MediaSessions): State<NowPlaying?> {
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    return produceState<NowPlaying?>(null, windowFocused) {
        while (windowFocused) {
            value = withContext(Dispatchers.IO) { sessions.read() }
            delay(READ_EVERY_MS)
        }
    }
}
