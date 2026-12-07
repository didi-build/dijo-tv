package app.dijo.tv.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The design canvas draws every screen at 1280 x 720. The TV's screen size in dp depends on
 * Sony's display density, so sizes are written in canvas pixels and scaled to the real screen:
 * `236.cdp` is the focused tile width on any density, exactly as drawn.
 */
const val CANVAS_WIDTH = 1280f

internal val LocalCanvasScale = staticCompositionLocalOf { 1f }

/** A length in design-canvas pixels, scaled to this screen. */
val Number.cdp: Dp
    @Composable @ReadOnlyComposable get() = (toFloat() * LocalCanvasScale.current).dp

/** A text size in design-canvas pixels, scaled to this screen. */
val Number.csp: TextUnit
    @Composable @ReadOnlyComposable get() = (toFloat() * LocalCanvasScale.current).sp

/** Canvas-to-dp factor for a screen of [screenWidthDp]. */
fun canvasScale(screenWidthDp: Int): Float = screenWidthDp / CANVAS_WIDTH
