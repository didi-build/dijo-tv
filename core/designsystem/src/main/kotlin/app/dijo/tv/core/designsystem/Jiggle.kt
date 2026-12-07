package app.dijo.tv.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * The iPhone-style jiggle from the Edit favorites board (`dj-jiggle-a` and `dj-jiggle-b`): a fast,
 * small rock with a hint of bounce. Neighbouring tiles use different keyframes, periods and phases
 * so the row never moves in step. Reads [time] in the draw layer, so it never recomposes.
 */
fun Modifier.jiggle(time: State<Float>, index: Int, density: Float): Modifier {
    val style = JiggleStyles[index % JiggleStyles.size]
    return graphicsLayer {
        val t = ((time.value + style.delay) / style.period).mod(1f)
        rotationZ = keyframes(style.stops, style.rotation, t)
        translationY = keyframes(style.stops, style.lift, t) * density
    }
}

private class JiggleStyle(
    val stops: List<Float>,
    val rotation: List<Float>,
    val lift: List<Float>,
    val period: Float,
    val delay: Float,
)

private val StopsA = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
private val RotationA = listOf(-0.9f, 0.5f, 0.9f, -0.4f, -0.9f)
private val LiftA = listOf(0f, -0.7f, 0f, 0.7f, 0f)
private val StopsB = listOf(0f, 0.3f, 0.55f, 0.8f, 1f)
private val RotationB = listOf(0.8f, -0.6f, -0.9f, 0.4f, 0.8f)
private val LiftB = listOf(0.5f, 0f, -0.6f, 0f, 0.5f)

/** Periods and phases per tile, as on the canvas (0.27 s to 0.33 s; CSS negative delays). */
private val JiggleStyles = listOf(
    JiggleStyle(StopsA, RotationA, LiftA, period = 0.27f, delay = 0.06f),
    JiggleStyle(StopsB, RotationB, LiftB, period = 0.31f, delay = 0.19f),
    JiggleStyle(StopsA, RotationA, LiftA, period = 0.29f, delay = 0.12f),
    JiggleStyle(StopsB, RotationB, LiftB, period = 0.33f, delay = 0.24f),
)

/** Keyframes at uneven [stops] (0..1), linear between them like the canvas's `linear` timing. */
internal fun keyframes(stops: List<Float>, values: List<Float>, t: Float): Float {
    val i = (1 until stops.size).firstOrNull { t <= stops[it] } ?: (stops.size - 1)
    val local = (t - stops[i - 1]) / (stops[i] - stops[i - 1])
    return lerp(values[i - 1], values[i], LinearEasing.transform(local.coerceIn(0f, 1f)))
}
