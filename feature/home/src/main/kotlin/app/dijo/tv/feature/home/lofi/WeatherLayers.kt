package app.dijo.tv.feature.home.lofi

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser

/*
 * The weather seen through the window (`wx_block.py`), in canvas px: the caller scales and clips to
 * the glass. What never moves is drawn into the cached images; what moves is drawn each frame.
 */

/** The design's sky rectangle, which the weather's washes cover. */
private val SKY_TOP_LEFT = Offset(500f, 20f)
private val SKY_SIZE = Size(560f, 420f)

/** Overcast: a soft sheet in the look's tone, darker at the top, with masses drifting in it. Moves. */
internal fun DrawScope.overcast(scene: LofiScene, seconds: Double) {
    val wx = scene.weather
    if (wx.cover <= 0f) return
    drawContext.canvas.saveLayer(Rect(SKY_TOP_LEFT, SKY_SIZE), Paint().apply { alpha = wx.cover })
    drawRect(Color(scene.sheetColor() or 0xFF000000.toInt()), SKY_TOP_LEFT, SKY_SIZE)
    drawRect(
        Brush.verticalGradient(0f to Color(0x5905070E), 0.6f to Color(0x0005070E), startY = 20f, endY = 440f),
        SKY_TOP_LEFT, SKY_SIZE,
    )
    val masses = scene.opacity("wx-masses")
    for (mass in wx.layout.masses) {
        val x = mass.cx + SkyMath.massOffset(mass, wx.wind, seconds)
        val color = if (mass.dark) Color(0xFF141826) else Color.White
        softEllipse(Offset(x, mass.cy), mass.rx, mass.ry, 24f, color, (if (mass.dark) 0.28f else 0.16f) * masses)
    }
    drawContext.canvas.restore()
}

/** Sun and moon still glowing through cloud, fog or snow. */
internal fun DrawScope.glowThrough(scene: LofiScene) {
    val t = scene.weather.thru
    if (t <= 0f) return
    val sun = scene.offset("tod-sun").let { Offset(it.x, it.y) }
    softDisc(sun, 120f, 24f, Color(0xFFFFF4DC), 0.45f * t)
    softDisc(sun, 100f, 24f, Color(0xFFFF9A55), scene.opacity("wx-thru-warm") * t)
    softDisc(sun, 30f, 10f, Color(0xFFFFFBEC), 0.8f * t)
    softDisc(sun, 22f, 4f, Color(0xFFFFFDF5), 0.55f * t)
    val moon = scene.opacity("wx-moonthru")
    if (moon > 0f) {
        softDisc(Offset(790f, 88f), 60f, 24f, Color(0xFFDDE6FF), 0.35f * moon)
        drawPath(moonPath(scene), Color(0xFFF4F1E4), alpha = 0.75f * moon)
    }
}

/** The storm's single far-off bolt, and the sky behind the roofs flashing with it. The room never flashes. Moves. */
internal fun DrawScope.lightning(scene: LofiScene, seconds: Double) {
    if (!scene.weather.bolt) return
    val flash = SkyMath.flashAlpha(seconds)
    if (flash > 0f) drawRect(Color(0xFFDCE3FF), SKY_TOP_LEFT, SKY_SIZE, alpha = flash)
    val bolt = SkyMath.boltAlpha(seconds)
    if (bolt <= 0f) return
    drawPath(BOLT, Color(0xFFC9D6FF), alpha = 0.35f * bolt, style = Stroke(9f, join = StrokeJoin.Round, cap = StrokeCap.Round))
    drawPath(BOLT, Color.White, alpha = bolt, style = Stroke(2.6f, join = StrokeJoin.Round))
    drawLine(Color.White, Offset(728f, 110f), Offset(712f, 150f), 1.6f, alpha = bolt)
}

private val BOLT = Path().apply {
    val pts = listOf(742f to 36f, 728f to 110f, 748f to 112f, 720f to 200f, 738f to 202f, 706f to 300f)
    moveTo(pts[0].first, pts[0].second)
    pts.drop(1).forEach { (x, y) -> lineTo(x, y) }
}

/** Fog: soft bands in the fog's tone, and an even veil over everything. Still. */
internal fun DrawScope.fog(scene: LofiScene) {
    if (!scene.weather.fog) return
    val color = Color(scene.fogColor() or 0xFF000000.toInt())
    for ((top, height, alpha) in FOG_BANDS) {
        val stops = SkyMath.softBand(top, height, 10f)
        val brush = Brush.verticalGradient(
            *stops.map { (y, s) -> (y - stops.first().first) / (stops.last().first - stops.first().first) to color.copy(alpha = s * alpha) }
                .toTypedArray(),
            startY = stops.first().first, endY = stops.last().first,
        )
        drawRect(brush, Offset(440f, stops.first().first), Size(680f, stops.last().first - stops.first().first))
    }
    drawRect(color, SKY_TOP_LEFT, SKY_SIZE, alpha = 0.3f)
}

private val FOG_BANDS = listOf(
    Triple(90f, 90f, 0.28f), Triple(170f, 80f, 0.45f), Triple(240f, 70f, 0.55f),
    Triple(300f, 70f, 0.5f), Triple(350f, 80f, 0.55f), Triple(385f, 40f, 0.6f),
)

/** Snow piled on the outside sill, darker as the light goes. Still. */
internal fun DrawScope.sillSnow(scene: LofiScene) {
    val mound = scene.weather.layout.mound
    if (mound.isEmpty()) return
    val b = scene.filter("wx-mound").brightness
    fun shade(c: Long) = Color(c).let { Color(it.red * b, it.green * b, it.blue * b) }
    for (d in mound) {
        val path = PathParser().parsePathString(d).toPath()
        drawPath(path, shade(0xFFEEF2F8))
        drawPath(path, shade(0xFFFFFFFF), alpha = 0.8f, style = Stroke(1.2f))
    }
}

/** Rain streaks, snowflakes and sleet pellets falling past the window. Moves. */
internal fun DrawScope.falling(scene: LofiScene, seconds: Double) {
    val wx = scene.weather
    val rainVis = scene.opacity("wx-rainvis")
    val rainSlant = wx.slant ?: 10f
    val lean = Math.toRadians(rainSlant.toDouble())
    for (sheet in wx.layout.rain) {
        val vx = (-kotlin.math.sin(lean) * sheet.length).toFloat()
        val vy = (kotlin.math.cos(lean) * sheet.length).toFloat()
        val move = SkyMath.fallOffset(seconds, sheet.seconds, rainSlant)
        val tileX = SkyMath.tileShift(rainSlant)
        for (copy in 0..1) {
            val ox = move.x - copy * tileX
            val oy = move.y - copy * SkyMath.FALL_TILE
            for (p in sheet.points) {
                val start = Offset(p[0] + ox, p[1] + oy)
                drawLine(RAIN, start, start + Offset(vx, vy), sheet.width, StrokeCap.Round, alpha = sheet.alpha * rainVis)
            }
        }
    }
    val snowVis = scene.opacity("wx-snowvis")
    val snowSlant = wx.slant ?: 0f
    for (sheet in wx.layout.snow + wx.layout.pellets) {
        val move = SkyMath.fallOffset(seconds, sheet.seconds, snowSlant)
        val tileX = SkyMath.tileShift(snowSlant)
        val sway = SkyMath.swayOffset(sheet.sway, sheet.swaySeconds, seconds)
        for (copy in 0..1) {
            val ox = move.x - copy * tileX + sway
            val oy = move.y - copy * SkyMath.FALL_TILE
            for (p in sheet.points) drawCircle(Color.White, p[2], Offset(p[0] + ox, p[1] + oy), alpha = sheet.alpha * snowVis)
        }
    }
}

private val RAIN = Color(0xFFCFDDF5)

/** Drops beading on the glass. Still. */
internal fun DrawScope.drops(scene: LofiScene) {
    val vis = scene.opacity("wx-dropvis")
    for ((x, y, r) in scene.weather.layout.drops) {
        drawOval(Color(0xFFDCE8FF), Offset(x - r, y - r * 1.18f), Size(2 * r, 2 * r * 1.18f), alpha = 0.22f * vis)
        drawOval(Color(0xFF0A1022), Offset(x - r * 0.8f, y + r * 0.45f - r * 0.5f), Size(1.6f * r, r), alpha = 0.22f * vis)
        drawCircle(Color.White, maxOf(0.5f, r * 0.3f), Offset(x - r * 0.35f, y - r * 0.4f), alpha = 0.7f * vis)
    }
}

/** A few drops running down the lower panes, each with a fading trail. Moves. */
internal fun DrawScope.trickles(scene: LofiScene, seconds: Double) {
    val vis = scene.opacity("wx-dropvis")
    for (t in scene.weather.layout.trickles) {
        val (run, alpha) = SkyMath.trickle(t, seconds)
        val a = alpha * vis
        if (a <= 0f) continue
        val x = t.x
        val y = t.y + run
        drawRect(
            Brush.verticalGradient(0f to Color(0x00DCE8FF), 1f to Color(0x59DCE8FF), startY = y - 34f, endY = y),
            Offset(x - 1f, y - 34f), Size(2f, 34f), alpha = a,
        )
        drawOval(Color(0xFFDCE8FF), Offset(x - 2.6f, y - 3.2f), Size(5.2f, 6.4f), alpha = 0.45f * a)
        drawCircle(Color.White, 0.9f, Offset(x - 0.9f, y - 1.1f), alpha = 0.85f * a)
    }
}

// ---------- shared soft shapes ----------

internal fun moonPath(scene: LofiScene): Path = PathParser().parsePathString(SkyMath.moonPath(scene.moon.phase)).toPath()

/** A circle softened as by `feGaussianBlur`, drawn as a radial gradient. */
internal fun DrawScope.softDisc(center: Offset, r: Float, sigma: Float, color: Color, alpha: Float) {
    if (alpha <= 0f) return
    val stops = SkyMath.softDisc(r, sigma).map { (f, strength) -> f to color.copy(alpha = color.alpha * strength * alpha) }
    val outer = r + 3 * sigma
    drawCircle(Brush.radialGradient(*stops.toTypedArray(), center = center, radius = outer), outer, center)
}

/** A blurred ellipse: a soft disc of the ellipse's height, stretched to its width. */
private fun DrawScope.softEllipse(center: Offset, rx: Float, ry: Float, sigma: Float, color: Color, alpha: Float) {
    withTransform({ scale(rx / ry, 1f, pivot = center) }) { softDisc(center, ry, sigma, color, alpha) }
}
