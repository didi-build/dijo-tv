package app.dijo.tv.core.designsystem

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform

/**
 * One soft glow behind the home screen. Positions are canvas pixels (1280 x 720).
 * It moves through three [frames] and shifts hue between [hueFrom] and [hueTo], each on its own period.
 */
data class Orb(
    val center: Offset,
    val radiusX: Float,
    val radiusY: Float,
    val color: Color,
    val frames: List<OrbFrame>,
    val moveSeconds: Float,
    val hueFrom: Float,
    val hueTo: Float,
    val hueSeconds: Float,
)

data class OrbFrame(val dx: Float, val dy: Float, val scale: Float, val alpha: Float = 1f)

/** Where an orb is and what color it has at one moment. */
data class OrbState(val center: Offset, val radiusX: Float, val radiusY: Float, val color: Color)

fun Orb.stateAt(timeSeconds: Float): OrbState {
    val m = alternate(timeSeconds, moveSeconds)
    val h = alternate(timeSeconds, hueSeconds)
    val dx = keyframes(frames.map { it.dx }, m)
    val dy = keyframes(frames.map { it.dy }, m)
    val s = keyframes(frames.map { it.scale }, m)
    val a = keyframes(frames.map { it.alpha }, m)
    val hue = lerp(hueFrom, hueTo, EaseInOut.transform(h))
    val c = rotateHue(color, hue)
    return OrbState(
        center = Offset(center.x + dx, center.y + dy),
        radiusX = radiusX * s,
        radiusY = radiusY * s,
        color = c.copy(alpha = c.alpha * a),
    )
}

/** The three orbs from the design canvas (Main board). */
val DijoOrbs: List<Orb> = listOf(
    Orb(
        center = Offset(250f, 60f), radiusX = 550f, radiusY = 380f, color = DijoColors.OrbViolet,
        frames = listOf(OrbFrame(0f, 0f, 1f), OrbFrame(220f, 110f, 1.25f), OrbFrame(-60f, 170f, 0.9f)),
        moveSeconds = 48f, hueFrom = -35f, hueTo = 30f, hueSeconds = 37f,
    ),
    Orb(
        center = Offset(1140f, 290f), radiusX = 500f, radiusY = 410f, color = DijoColors.OrbTeal,
        frames = listOf(OrbFrame(0f, 0f, 1.08f), OrbFrame(-240f, -60f, 0.86f), OrbFrame(-90f, 140f, 1.18f)),
        moveSeconds = 59f, hueFrom = 30f, hueTo = -40f, hueSeconds = 44f,
    ),
    Orb(
        center = Offset(710f, 790f), radiusX = 450f, radiusY = 350f, color = DijoColors.OrbPlum,
        frames = listOf(OrbFrame(0f, 0f, 0.88f, 0.55f), OrbFrame(190f, -90f, 1.15f, 1f), OrbFrame(-200f, -30f, 1f, 0.7f)),
        moveSeconds = 67f, hueFrom = -25f, hueTo = 45f, hueSeconds = 52f,
    ),
)

/**
 * Seconds since this composable appeared, ticking every frame. Read it only inside draw code,
 * so a new frame redraws without recomposing. [fixed] pins time for screenshots.
 */
@Composable
fun rememberAmbientTime(fixed: Float? = null): State<Float> {
    val time = remember { mutableFloatStateOf(fixed ?: 0f) }
    if (fixed == null) {
        LaunchedEffect(Unit) {
            val start = withInfiniteAnimationFrameMillis { it }
            while (true) {
                withInfiniteAnimationFrameMillis { time.floatValue = (it - start) / 1000f }
            }
        }
    }
    return time
}

/** The calm, slowly moving background of the home screen. [timeSeconds] pins a moment (screenshots). */
@Composable
fun AmbientBackground(modifier: Modifier = Modifier, timeSeconds: Float? = null) {
    val time = rememberAmbientTime(timeSeconds)
    Canvas(modifier.fillMaxSize().background(DijoColors.Background)) {
        val px = size.width / CANVAS_WIDTH
        DijoOrbs.forEach { drawOrb(it.stateAt(time.value), px) }
    }
}

private fun DrawScope.drawOrb(o: OrbState, px: Float) {
    val c = Offset(o.center.x * px, o.center.y * px)
    val ry = o.radiusY * px
    withTransform({ scale(scaleX = o.radiusX / o.radiusY, scaleY = 1f, pivot = c) }) {
        drawCircle(
            brush = Brush.radialGradient(listOf(o.color, o.color.copy(alpha = 0f)), center = c, radius = ry),
            radius = ry,
            center = c,
        )
    }
}
