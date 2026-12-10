package app.dijo.tv.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color

/**
 * Home fading up from black the first time it shows after the app starts (a cold start), with the
 * header and favorites, so the start looks intentional rather than drawn in pieces. Once per process:
 * coming back to Home later shows it at once. Off when [enabled] is false (screenshot tests).
 */
@Composable
internal fun Modifier.wakeFade(enabled: Boolean): Modifier {
    if (!enabled || WakeFade.done) return this
    val dark = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        dark.animateTo(0f, tween(WAKE_FADE_MS))
        WakeFade.done = true
    }
    return drawWithContent {
        drawContent()
        if (dark.value > 0f) drawRect(Color.Black, alpha = dark.value)
    }
}

private object WakeFade {
    @Volatile var done = false
}

private const val WAKE_FADE_MS = 600
