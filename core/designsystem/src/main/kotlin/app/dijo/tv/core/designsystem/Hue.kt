package app.dijo.tv.core.designsystem

import androidx.compose.ui.graphics.Color
import kotlin.math.abs

/** Rotates [color]'s hue by [degrees], keeping saturation, lightness and alpha. */
fun rotateHue(color: Color, degrees: Float): Color {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) / 2f
    val d = max - min
    if (d == 0f) return color
    val s = d / (1f - abs(2f * l - 1f))
    var h = when (max) {
        r -> 60f * (((g - b) / d) % 6f)
        g -> 60f * (((b - r) / d) + 2f)
        else -> 60f * (((r - g) / d) + 4f)
    }
    h = ((h + degrees) % 360f + 360f) % 360f
    return Color.hsl(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f), color.alpha)
}
