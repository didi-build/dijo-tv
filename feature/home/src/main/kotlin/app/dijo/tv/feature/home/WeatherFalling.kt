package app.dijo.tv.feature.home

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate

/**
 * Falling particles, as the canvas board's `snow()` and `rain()` helpers lay them out: spread evenly
 * across the 520 px effect area, each on its own loop so they never fall in step.
 * Plain arithmetic per frame, no allocation: at most 48 particles on the TV's GPU.
 */

/** How a flake moves: straight down, with a sway, or as an icy pellet on a slight slant. */
internal enum class Fall { STRAIGHT, SWAY, PELLET }

internal data class SnowSpec(
    val count: Int,
    val minSize: Float = 3f,
    val maxSize: Float = 7f,
    val minDuration: Float = 5f,
    val maxDuration: Float = 9f,
    val fall: Fall = Fall.STRAIGHT,
    val alpha: Float = 0.85f,
)

internal data class RainSpec(
    val count: Int,
    val length: Float = 22f,
    val minDuration: Float = 0.9f,
    val maxDuration: Float = 1.5f,
    val alpha: Float = 0.55f,
)

internal val Snow = SnowSpec(26)
internal val Flurries = SnowSpec(12, minSize = 2.5f, maxSize = 5f, minDuration = 8f, maxDuration = 12f, fall = Fall.SWAY)
internal val HeavySnow = SnowSpec(45, minSize = 4f, maxSize = 8f, minDuration = 3.5f, maxDuration = 6f)
internal val Pellets = SnowSpec(14, minSize = 2.5f, maxSize = 3.5f, minDuration = 2.2f, maxDuration = 3.2f, fall = Fall.PELLET, alpha = 0.9f)

internal val Rain = RainSpec(26)
internal val Drizzle = RainSpec(16, length = 12f, minDuration = 1.3f, maxDuration = 1.9f, alpha = 0.38f)
internal val HeavyRain = RainSpec(48, length = 30f, minDuration = 0.55f, maxDuration = 0.85f, alpha = 0.62f)
internal val StormRain = RainSpec(40, length = 28f, minDuration = 0.6f, maxDuration = 0.9f, alpha = 0.55f)
internal val SleetRain = RainSpec(16, length = 18f, alpha = 0.5f)

private val RainColor = Color(0xFFAAC8FF)

/** Opacity rising to [peak] by [fadeInEnd], then fading to 0 at the bottom (canvas keyframes). */
private fun fade(p: Float, fadeInEnd: Float, peak: Float) =
    if (p < fadeInEnd) peak * (p / fadeInEnd) else peak * (1f - (p - fadeInEnd) / (1f - fadeInEnd))

internal fun DrawScope.snow(time: Float, spec: SnowSpec) {
    val px = size.width / EFFECT_W
    val n = spec.count
    for (i in 0 until n) {
        val left = kotlin.math.round((i * EFFECT_W / n + (i * 37) % 23) % EFFECT_W)
        val s = spec.minSize + (i % 3) * (spec.maxSize - spec.minSize) / 2f
        val d = spec.minDuration + (i % 5) * (spec.maxDuration - spec.minDuration) / 4f
        val p = loopProgress(time, d, -((i * 0.73f) % d))
        // dj-snow / dj-snow-sway / dj-pellet: from 20 px above to 190 px down.
        val y = -20f + 210f * p
        val x = when (spec.fall) {
            Fall.STRAIGHT -> 0f
            Fall.SWAY -> if (p < 0.5f) 14f * (p / 0.5f) else 14f - 20f * ((p - 0.5f) / 0.5f)
            Fall.PELLET -> -10f * p
        }
        val opacity = if (spec.fall == Fall.PELLET) fade(p, 0.15f, 0.85f) else fade(p, 0.15f, 0.9f)
        drawCircle(
            Color.White.copy(alpha = spec.alpha * opacity),
            radius = s / 2f * px,
            center = Offset((left + x + s / 2f) * px, (y + s / 2f) * px),
        )
    }
}

internal fun DrawScope.rain(time: Float, spec: RainSpec) {
    val px = size.width / EFFECT_W
    val n = spec.count
    for (i in 0 until n) {
        val left = kotlin.math.round((i * EFFECT_W / n + (i * 23) % 17) % EFFECT_W)
        val d = spec.minDuration + (i % 4) * (spec.maxDuration - spec.minDuration) / 3f
        val p = loopProgress(time, d, -((i * 0.17f) % d))
        // dj-rain: from 30 px above to 190 px down, drifting 18 px left; streaks tilted 12 degrees.
        val topLeft = Offset((left - 18f * p) * px, (-30f + 220f * p) * px)
        rotate(12f, pivot = Offset(topLeft.x + px, topLeft.y + spec.length / 2f * px)) {
            drawRoundRect(
                RainColor.copy(alpha = spec.alpha * fade(p, 0.2f, 0.7f)),
                topLeft = topLeft,
                size = Size(2f * px, spec.length * px),
                cornerRadius = CornerRadius(px, px),
            )
        }
    }
}
