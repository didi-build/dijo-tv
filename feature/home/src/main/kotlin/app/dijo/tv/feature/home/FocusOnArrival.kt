package app.dijo.tv.feature.home

import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester

/**
 * Requests focus once the target is on screen. Lazy rows and grids compose their items during layout,
 * which can come a frame after the effect that wants to focus them, so this retries for a few frames.
 */
internal suspend fun FocusRequester.requestWhenAttached(frames: Int = 10) {
    repeat(frames) {
        if (runCatching { requestFocus() }.isSuccess) return
        withFrameNanos { }
    }
}
