package app.dijo.tv.feature.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import app.dijo.tv.core.designsystem.EaseInOut
import app.dijo.tv.core.designsystem.alternate
import app.dijo.tv.core.designsystem.keyframes

/**
 * Sky elements from the canvas board: sun, moon, stars, cloud and fog bands, and the storm's bolt.
 * Positions are canvas px inside the 520 x 156 effect area. Soft shapes are radial gradients, not
 * blurs, so the TV's GPU never runs a blur pass.
 */

/** 0 -> 1 -> 0 over [period] s with CSS ease-in-out on each half (the canvas's pulse, halo, twinkle). */
private fun breathe(time: Float, period: Float, delay: Float = 0f): Float {
    val p = loopProgress(time, period, delay)
    return if (p < 0.5f) EaseInOut.transform(p * 2f) else EaseInOut.transform((1f - p) * 2f)
}

internal fun DrawScope.sun(time: Float) {
    val px = size.width / EFFECT_W
    val half = breathe(time, 6f)
    val scale = 1f + 0.06f * half
    val alpha = 0.75f + 0.25f * half
    // A 220 px glow at left 250, top -40.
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

/** A pale moon where the sun glow sits: a breathing halo, a soft glow and the disc. */
internal fun DrawScope.moon(time: Float) {
    val px = size.width / EFFECT_W
    val c = Offset(390f * px, 60f * px)
    val half = breathe(time, 8f)
    val haloR = 90f * px * (1f + 0.08f * half)
    val haloAlpha = 0.6f + 0.3f * half
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFC8D6FF).copy(alpha = 0.30f * haloAlpha),
            0.45f to Color(0xFFAABEFF).copy(alpha = 0.08f * haloAlpha),
            0.7f to Color.Transparent,
            center = c, radius = haloR,
        ),
        radius = haloR, center = c,
    )
    // box-shadow 0 0 18px rgba(210,222,255,.35) around the 44 px disc.
    val discR = 22f * px
    val glowR = discR + 18f * px
    drawCircle(
        Brush.radialGradient(
            (discR / glowR) to Color(0xFFD2DEFF).copy(alpha = 0.35f),
            1f to Color.Transparent,
            center = c, radius = glowR,
        ),
        radius = glowR, center = c,
    )
    val light = Offset((368f + 44f * 0.38f) * px, (38f + 44f * 0.36f) * px)
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFF4F6FF),
            0.6f to Color(0xFFD9DFF2),
            1f to Color(0xFFC3CBE4),
            center = light, radius = 39f * px,
        ),
        radius = discR, center = c,
    )
}

/** Tiny stars twinkling slowly, each on its own period and phase. */
internal fun DrawScope.stars(time: Float, count: Int = 11) {
    val px = size.width / EFFECT_W
    for (i in 0 until count) {
        val left = ((i * 47 + 20) % 500).toFloat()
        val top = ((i * 29 + 6) % 120).toFloat()
        val s = if (i % 4 == 0) 3f else 2f
        val opacity = 0.15f + 0.75f * breathe(time, 3f + (i % 4), -(i * 0.9f))
        drawCircle(Color.White.copy(alpha = opacity), radius = s / 2f * px, center = Offset((left + s / 2f) * px, (top + s / 2f) * px))
    }
}

/** A soft band drifting 40 px back and forth over [period] s (`reverse` starts at the far end). */
internal data class CloudBand(
    val left: Float,
    val top: Float,
    val w: Float,
    val h: Float,
    val alpha: Float,
    val period: Float,
    val reverse: Boolean = false,
    val blur: Float = 14f,
)

internal val DayClouds = listOf(CloudBand(40f, 10f, 300f, 90f, 0.16f, 14f), CloudBand(220f, 60f, 240f, 80f, 0.12f, 18f, reverse = true, blur = 16f))
internal val NightClouds = listOf(CloudBand(40f, 10f, 300f, 90f, 0.10f, 14f), CloudBand(220f, 60f, 240f, 80f, 0.08f, 18f, reverse = true, blur = 16f))
internal val PartlyCloudyDay = CloudBand(170f, 40f, 260f, 80f, 0.20f, 20f, blur = 15f)
internal val PartlyCloudyNight = CloudBand(200f, 44f, 260f, 76f, 0.16f, 20f, blur = 15f)

/** Low, wide haze bands drifting very slowly (canvas dj-fog: -40 to 50 px, brightest midway). */
internal val FogBands = listOf(
    CloudBand(-40f, 64f, 620f, 46f, 0.13f, 26f, blur = 18f),
    CloudBand(-80f, 98f, 640f, 40f, 0.16f, 32f, reverse = true, blur = 18f),
    CloudBand(-20f, 128f, 600f, 36f, 0.12f, 22f, blur = 16f),
)

private val CloudColor = Color(0xFFBEC8DC)

internal fun DrawScope.clouds(time: Float, bands: List<CloudBand>) {
    for (band in bands) {
        val p = alternate(time, band.period).let { if (band.reverse) 1f - it else it }
        drawBand(band, left = band.left + 40f * EaseInOut.transform(p), alpha = band.alpha)
    }
}

internal fun DrawScope.fog(time: Float) {
    for (band in FogBands) {
        val p = alternate(time, band.period).let { if (band.reverse) 1f - it else it }
        val opacity = if (p < 0.5f) {
            0.55f + 0.45f * EaseInOut.transform(p * 2f)
        } else {
            1f - 0.4f * EaseInOut.transform((p - 0.5f) * 2f)
        }
        drawBand(band, left = band.left - 40f + 90f * EaseInOut.transform(p), alpha = band.alpha * opacity)
    }
}

private fun DrawScope.drawBand(band: CloudBand, left: Float, alpha: Float) {
    val px = size.width / EFFECT_W
    val top = band.top
    val w = band.w
    val h = band.h
    val blur = band.blur
    // Grow the band by the canvas blur radius so the soft edge spreads the way the CSS blur does.
    val c = Offset((left + w / 2f) * px, (top + h / 2f) * px)
    val ry = (h / 2f + blur) * px
    withTransform({ scale((w / 2f + blur) / (h / 2f + blur), 1f, pivot = c) }) {
        drawCircle(
            Brush.radialGradient(
                0f to CloudColor.copy(alpha = alpha),
                0.55f to CloudColor.copy(alpha = alpha * 0.85f),
                1f to Color.Transparent,
                center = c, radius = ry,
            ),
            radius = ry, center = c,
        )
    }
}

/** Bolt opacity: dark for most of 9 s, then two quick flickers (canvas dj-bolt and dj-bolt-glow). */
private val BoltStops = listOf(0f, 0.88f, 0.886f, 0.896f, 0.904f, 0.925f, 1f)
private val BoltOpacity = listOf(0f, 0f, 0.75f, 0.12f, 0.6f, 0f, 0f)
private val GlowStops = listOf(0f, 0.88f, 0.886f, 0.896f, 0.904f, 0.935f, 1f)
private val GlowOpacity = listOf(0f, 0f, 0.45f, 0.08f, 0.35f, 0f, 0f)
internal const val BOLT_PERIOD = 9f
internal const val BOLT_DELAY = 2f

/** One small bolt to the right of the clock with a soft glow behind it. Never lights the whole screen. */
internal fun DrawScope.bolt(time: Float) {
    val px = size.width / EFFECT_W
    val p = loopProgress(time, BOLT_PERIOD, BOLT_DELAY)
    val glow = keyframes(GlowStops, GlowOpacity, p)
    val bolt = keyframes(BoltStops, BoltOpacity, p)
    if (glow <= 0f && bolt <= 0f) return
    // Glow: a 90 x 100 ellipse at (352, 6), blurred 10 px.
    val c = Offset((352f + 45f) * px, (6f + 50f) * px)
    val ry = (50f + 10f) * px
    withTransform({ scale(55f / 60f, 1f, pivot = c) }) {
        drawCircle(
            Brush.radialGradient(0f to Color(0xFFC8D7FF).copy(alpha = 0.9f * glow), 1f to Color.Transparent, center = c, radius = ry),
            radius = ry, center = c,
        )
    }
    // The bolt: 34 x 72 at (380, 18), the canvas's clip-path polygon.
    val x0 = 380f * px
    val y0 = 18f * px
    val w = 34f * px
    val h = 72f * px
    val path = Path().apply {
        moveTo(x0 + 0.62f * w, y0)
        lineTo(x0 + 0.18f * w, y0 + 0.56f * h)
        lineTo(x0 + 0.47f * w, y0 + 0.56f * h)
        lineTo(x0 + 0.30f * w, y0 + h)
        lineTo(x0 + 0.86f * w, y0 + 0.38f * h)
        lineTo(x0 + 0.56f * w, y0 + 0.38f * h)
        lineTo(x0 + 0.80f * w, y0)
        close()
    }
    drawPath(path, Brush.verticalGradient(listOf(Color.White, Color(0xFFCFDBFF)), startY = y0, endY = y0 + h), alpha = bolt)
}
