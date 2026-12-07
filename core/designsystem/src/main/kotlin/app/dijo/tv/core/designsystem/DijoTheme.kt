package app.dijo.tv.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

/** Wraps every dijo-tv screen: canvas scaling, colors and Manrope. */
@Composable
fun DijoTheme(content: @Composable () -> Unit) {
    val scale = canvasScale(LocalConfiguration.current.screenWidthDp)
    CompositionLocalProvider(LocalCanvasScale provides scale) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                background = DijoColors.Background,
                surface = DijoColors.Sheet,
                onBackground = DijoColors.TextPrimary,
                onSurface = DijoColors.TextOnSurface,
                primary = DijoColors.UpdateBlue,
                onPrimary = DijoColors.OnUpdateBlue,
            ),
            content = content,
        )
    }
}

/** The text style for [role], scaled from canvas pixels to this screen. */
@Composable
fun dijoText(role: DijoText): TextStyle = role.baseStyle().copy(
    fontSize = role.canvasSize.csp,
    letterSpacing = (role.letterSpacingPx * LocalCanvasScale.current).sp,
)
