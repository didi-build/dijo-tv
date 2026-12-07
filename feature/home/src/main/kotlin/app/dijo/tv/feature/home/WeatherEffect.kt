package app.dijo.tv.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.rememberAmbientTime
import app.dijo.tv.core.model.WeatherCondition

/** The effect area is 520 x 156 canvas px, 30 px left of and 16 px above the clock block. */
internal const val EFFECT_W = 520f
internal const val EFFECT_H = 156f

/**
 * Weather drawn softly behind the clock: one of the 15 looks on the canvas board "Weather effects".
 * The edges fade out through an elliptical mask so the effect never looks boxed. [timeSeconds] pins a
 * moment (screenshots).
 */
@Composable
internal fun WeatherEffect(condition: WeatherCondition, modifier: Modifier = Modifier, timeSeconds: Float? = null) {
    val time = rememberAmbientTime(timeSeconds)
    Canvas(
        modifier
            .size(EFFECT_W.cdp, EFFECT_H.cdp)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                ellipticalFade()
            },
    ) {
        drawWeather(condition, time.value)
    }
}

private fun DrawScope.drawWeather(condition: WeatherCondition, t: Float) {
    when (condition) {
        WeatherCondition.CLEAR_DAY -> sun(t)
        WeatherCondition.CLEAR_NIGHT -> { stars(t); moon(t) }
        WeatherCondition.PARTLY_CLOUDY_DAY -> { sun(t); clouds(t, listOf(PartlyCloudyDay)) }
        WeatherCondition.PARTLY_CLOUDY_NIGHT -> { stars(t, count = 7); moon(t); clouds(t, listOf(PartlyCloudyNight)) }
        WeatherCondition.CLOUDY -> clouds(t, DayClouds)
        WeatherCondition.CLOUDY_NIGHT -> clouds(t, NightClouds)
        WeatherCondition.FOG -> fog(t)
        WeatherCondition.DRIZZLE -> rain(t, Drizzle)
        WeatherCondition.RAIN -> rain(t, Rain)
        WeatherCondition.HEAVY_RAIN -> rain(t, HeavyRain)
        WeatherCondition.SLEET -> { rain(t, SleetRain); snow(t, Pellets) }
        WeatherCondition.FLURRIES -> snow(t, Flurries)
        WeatherCondition.SNOW -> snow(t, Snow)
        WeatherCondition.HEAVY_SNOW -> snow(t, HeavySnow)
        WeatherCondition.THUNDERSTORM -> { rain(t, StormRain); bolt(t) }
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
