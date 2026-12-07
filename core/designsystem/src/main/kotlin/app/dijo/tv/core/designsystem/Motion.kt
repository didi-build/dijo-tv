package app.dijo.tv.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing

/** CSS `ease-in-out`, used by every ambient animation on the canvas. */
val EaseInOut: Easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

internal fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * Value at progress [t] (0..1) through evenly spaced keyframes, eased per segment,
 * the way CSS applies a timing function between keyframes.
 */
internal fun keyframes(values: List<Float>, t: Float, easing: Easing = EaseInOut): Float {
    require(values.size >= 2) { "need at least two keyframes" }
    val clamped = t.coerceIn(0f, 1f)
    val segments = values.size - 1
    val i = minOf((clamped * segments).toInt(), segments - 1)
    val local = clamped * segments - i
    return lerp(values[i], values[i + 1], easing.transform(local))
}

/** Keyframes at uneven [stops] (0..1), linear between them like the canvas's `linear` timing. */
fun keyframes(stops: List<Float>, values: List<Float>, t: Float): Float {
    val i = (1 until stops.size).firstOrNull { t <= stops[it] } ?: (stops.size - 1)
    val local = (t - stops[i - 1]) / (stops[i] - stops[i - 1])
    return lerp(values[i - 1], values[i], local.coerceIn(0f, 1f))
}

/** Ping-pong progress (CSS `alternate`): 0 -> 1 over [periodSeconds], then back. */
fun alternate(timeSeconds: Float, periodSeconds: Float): Float {
    val cycle = timeSeconds / periodSeconds
    val n = kotlin.math.floor(cycle).toInt()
    val f = cycle - n
    return if (n % 2 == 0) f else 1f - f
}
