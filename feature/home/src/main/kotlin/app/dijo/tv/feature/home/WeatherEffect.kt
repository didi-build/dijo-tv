package app.dijo.tv.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import app.dijo.tv.core.designsystem.EaseInOut
import app.dijo.tv.core.designsystem.alternate
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.rememberAmbientTime
import app.dijo.tv.core.model.WeatherCondition

/** The effect area is 520 x 156 canvas px, 30 px left of and 16 px above the clock block. */
internal const val EFFECT_W = 520f
internal const val EFFECT_H = 156f

/**
 * Weather drawn softly behind the clock (canvas: snow, rain, sun, cloudy). The edges fade out
 * through an elliptical mask so the effect never looks boxed. [timeSeconds] pins a moment (screenshots).
 */
@Composable
internal fun WeatherEffect(condition: WeatherCondition, modifier: Modifier = Modifier, timeSeconds: Float? = null) {
    val time = rememberAmbientTime(timeSeconds)
    Box(
        modifier
            .size(EFFECT_W.cdp, EFFECT_H.cdp)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                ellipticalFade()
            },
    ) {
        when (condition) {
            WeatherCondition.SNOW -> Canvas(Modifier.size(EFFECT_W.cdp, EFFECT_H.cdp)) { snow(time.value) }
            WeatherCondition.RAIN -> Canvas(Modifier.size(EFFECT_W.cdp, EFFECT_H.cdp)) { rain(time.value) }
            WeatherCondition.SUNNY -> Canvas(Modifier.size(EFFECT_W.cdp, EFFECT_H.cdp)) { sun(time.value) }
            WeatherCondition.CLOUDY -> Clouds(time.value)
        }
    }
}

/** Canvas mask: radial-gradient(closest-side, black 60%, transparent). */
private fun DrawScope.ellipticalFade() {
    val c = Offset(size.width / 2f, size.height / 2f)
    val ry = size.height / 2f
    withTransform({ scale(size.width / size.height, 1f, pivot = c) }) {
        drawRect(
            brush = Brush.radialGradient(0.6f to Color.Black, 1f to Color.Transparent, center = c, radius = ry),
            topLeft = Offset(c.x - ry, 0f),
            size = Size(ry * 2f, size.height),
            blendMode = BlendMode.DstIn,
        )
    }
    // Outside the ellipse's bounding square nothing should survive.
    val sq = ry * (size.width / size.height)
    drawRect(Color.Transparent, topLeft = Offset(0f, 0f), size = Size(c.x - sq, size.height), blendMode = BlendMode.Clear)
    drawRect(Color.Transparent, topLeft = Offset(c.x + sq, 0f), size = Size(size.width - c.x - sq, size.height), blendMode = BlendMode.Clear)
}

/** Fraction of the way through a looping animation of [duration] s that started [delay] s ago (negative delay = already running). */
internal fun loopProgress(time: Float, duration: Float, delay: Float): Float {
    val t = (time - delay) / duration
    return t - kotlin.math.floor(t)
}

private fun DrawScope.snow(time: Float) {
    val px = size.width / EFFECT_W
    for (i in 0 until 26) {
        val left = ((i * 37) % 520).toFloat()
        val sizePx = 3f + (i % 3) * 2f
        val dur = 5f + (i % 5)
        val delay = -((i * 0.73f) % dur)
        val p = loopProgress(time, dur, delay)
        val y = -20f + 210f * p
        val alpha = if (p < 0.15f) 0.9f * (p / 0.15f) else 0.9f * (1f - (p - 0.15f) / 0.85f)
        drawCircle(
            Color.White.copy(alpha = 0.85f * alpha),
            radius = sizePx / 2f * px,
            center = Offset((left + sizePx / 2f) * px, (y + sizePx / 2f) * px),
        )
    }
}

private fun DrawScope.rain(time: Float) {
    val px = size.width / EFFECT_W
    for (i in 0 until 26) {
        val left = ((i * 23) % 520).toFloat()
        val dur = 0.9f + (i % 4) * 0.2f
        val p = loopProgress(time, dur, -((i * 0.17f) % dur))
        val x = left - 18f * p
        val y = -30f + 220f * p
        val alpha = if (p < 0.2f) 0.7f * (p / 0.2f) else 0.7f * (1f - (p - 0.2f) / 0.8f)
        val topLeft = Offset(x * px, y * px)
        rotate(12f, pivot = Offset(topLeft.x + px, topLeft.y + 11f * px)) {
            drawRoundRect(
                Color(0xFFAAC8FF).copy(alpha = 0.55f * alpha),
                topLeft = topLeft,
                size = Size(2f * px, 22f * px),
                cornerRadius = CornerRadius(px, px),
            )
        }
    }
}

private fun DrawScope.sun(time: Float) {
    val px = size.width / EFFECT_W
    val p = (time % 6f) / 6f
    val half = if (p < 0.5f) EaseInOut.transform(p * 2f) else EaseInOut.transform((1f - p) * 2f)
    val scale = 1f + 0.06f * half
    val alpha = 0.75f + 0.25f * half
    // Canvas: a 220 px glow at left 250, top -40 inside the effect area.
    val c = Offset((250f + 110f) * px, (-40f + 110f) * px)
    val r = 110f * px * scale
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFFFC86E).copy(alpha = 0.55f * alpha),
            0.45f to Color(0xFFFFAA50).copy(alpha = 0.18f * alpha),
            0.7f to Color.Transparent,
            center = c, radius = r,
        ),
        radius = r, center = c,
    )
}

/**
 * Two soft cloud bands drifting 40 px back and forth (canvas: 14 s and 18 s, the second reversed).
 * Drawn as elliptical gradients rather than blurred shapes: same look, no blur pass for the TV's GPU.
 */
@Composable
private fun Clouds(time: Float) {
    Canvas(Modifier.size(EFFECT_W.cdp, EFFECT_H.cdp)) {
        val px = size.width / EFFECT_W
        val a = EaseInOut.transform(alternate(time, 14f))
        val b = 1f - EaseInOut.transform(alternate(time, 18f))
        cloud(left = 40f + 40f * a, top = 10f, w = 300f, h = 90f, alpha = 0.16f, px = px)
        cloud(left = 220f + 40f * b, top = 60f, w = 240f, h = 80f, alpha = 0.12f, px = px)
    }
}

private fun DrawScope.cloud(left: Float, top: Float, w: Float, h: Float, alpha: Float, px: Float) {
    // Grow the band by the canvas blur radius so the soft edge spreads the way a 14 px blur does.
    val c = Offset((left + w / 2f) * px, (top + h / 2f) * px)
    val ry = (h / 2f + 14f) * px
    val color = Color(0xFFBEC8DC)
    withTransform({ scale((w / 2f + 14f) / (h / 2f + 14f), 1f, pivot = c) }) {
        drawCircle(
            Brush.radialGradient(0f to color.copy(alpha = alpha), 0.55f to color.copy(alpha = alpha * 0.85f), 1f to Color.Transparent, center = c, radius = ry),
            radius = ry, center = c,
        )
    }
}
