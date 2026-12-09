package app.dijo.tv.feature.home.lofi

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

/**
 * The Lo-fi room with its live sky, filling its box (16:9). [seconds] is read only while drawing, so
 * the clouds and stars move without recomposing.
 *
 * What only changes with the light (the sky's colours, sun and moon; the room behind and in front of
 * the dog; the light) is drawn into images when [scene] changes. Each frame copies them, with the
 * stars, clouds and the dog's body drawn live in between.
 */
@Composable
fun LofiView(images: LofiImages, scene: LofiScene, seconds: () -> Double, modifier: Modifier = Modifier) {
    val plan = remember(scene) { RoomPlan.of(scene, images.manifest) }
    Box(
        modifier.fillMaxSize().drawWithCache {
            val scale = size.width / CANVAS_WIDTH
            val cloudFilter = ColorFilter.colorMatrix(ColorMatrix(scene.filter("tod-clouds").colorMatrix()))
            val roofFilter = ColorFilter.colorMatrix(ColorMatrix(scene.filter("tod-roofs").colorMatrix()))
            val stars = scene.opacity("tod-stars")
            val cityLights = scene.opacity("tod-citylights")
            val clouds = images.manifest.clouds + scene.weather.layout.clouds
            val px = IntSize(size.width.roundToInt(), size.height.roundToInt())
            val grade = matrixFilter(plan.grade)
            fun canvasPx(draw: DrawScope.() -> Unit) = offscreen(px) {
                scale(scale, pivot = Offset.Zero) { clipRect(SkyMath.GLASS_LEFT, SkyMath.GLASS_TOP, SkyMath.GLASS_RIGHT, SkyMath.GLASS_BOTTOM) { draw() } }
            }
            val skyBack = canvasPx { skyColoursSunAndMoon(scene) }
            // still, in front of the clouds and overcast: roofs (snow on them), city lights, fog, snow on the sill
            val skyFront = canvasPx {
                withTransform({ scale(1f / scale, pivot = Offset.Zero) }) {
                    layer(images, RoomPlan.LayerDraw("roofs", 1f), scale, colorFilter = roofFilter)
                    if (scene.weather.snowcap > 0f) layer(images, RoomPlan.LayerDraw("roofcaps", scene.weather.snowcap), scale, colorFilter = roofFilter)
                    if (cityLights > 0f) layer(images, RoomPlan.LayerDraw("citylights", cityLights), scale)
                }
                fog(scene)
                sillSnow(scene)
            }
            val glass = canvasPx { drops(scene) }
            val back = offscreen(px) { plan.back.forEach { group(it, images, scale, grade) } }
            // The dog's head moves as he breathes: it is lifted out of the front image and drawn on its own.
            val front = offscreen(px) {
                plan.front.forEach { group(it, images, scale, grade) }
                layer(images, RoomPlan.LayerDraw(HEAD, 1f), scale, blendMode = BlendMode.DstOut)
            }
            // DstIn only reaches the pixels the mask image covers, so the rest is clipped away first.
            val head = offscreen(px) {
                val box = images.manifest.layers.getValue(HEAD)
                clipRect(box.x * scale, box.y * scale, (box.x + box.w) * scale, (box.y + box.h) * scale) {
                    plan.front.forEach { group(it, images, scale, grade) }
                    layer(images, RoomPlan.LayerDraw(HEAD, 1f), scale, blendMode = BlendMode.DstIn)
                }
            }
            val steamFilter = ColorFilter.colorMatrix(ColorMatrix(scene.filter("tod-room").colorMatrix()))
            val light = offscreen(px, Color.Black) { plan.light.forEach { layer(images, it, scale, blendMode = BlendMode.Screen) } }
            onDrawBehind {
                val t = seconds()
                drawImage(skyBack)
                clipRect(SkyMath.GLASS_LEFT * scale, SkyMath.GLASS_TOP * scale, SkyMath.GLASS_RIGHT * scale, SkyMath.GLASS_BOTTOM * scale) {
                    if (stars > 0f) starField(images.manifest, stars, t, scale)
                    drawClouds(images, clouds, scene.weather.wind, cloudFilter, t, scale)
                    scale(scale, pivot = Offset.Zero) {
                        overcast(scene, t)
                        glowThrough(scene)
                        lightning(scene, t)
                    }
                    drawImage(skyFront)
                    scale(scale, pivot = Offset.Zero) { falling(scene, t) }
                    drawImage(glass)
                    scale(scale, pivot = Offset.Zero) { trickles(scene, t) }
                }
                drawImage(back)
                scale(scale, pivot = Offset.Zero) { steam(t, steamFilter) }
                withTransform({ transform(composeMatrix(RoomMotion.body(t), scale)) }) {
                    plan.body.forEach { layer(images, it, scale, colorFilter = grade) }
                }
                drawImage(front)
                withTransform({ transform(composeMatrix(RoomMotion.head(t), scale)) }) { drawImage(head) }
                plan.lamplit.forEach { layer(images, it, scale, blendMode = BlendMode.Overlay) }
                drawImage(light, blendMode = BlendMode.Screen)
            }
        },
    )
}

private const val CANVAS_WIDTH = 1280f
private const val HEAD = "headmask"

/** A canvas-px transform as a matrix for screen px drawn at [scale]. */
private fun composeMatrix(t: RoomMotion.Affine, scale: Float) = androidx.compose.ui.graphics.Matrix(floatArrayOf(
    t.a, t.b, 0f, 0f,
    t.c, t.d, 0f, 0f,
    0f, 0f, 1f, 0f,
    t.e * scale, t.f * scale, 0f, 1f,
))

private val WISP_PATHS = RoomMotion.WISPS.map { PathParser().parsePathString(RoomMotion.wispPath(it)).toPath() }

/** Steam rising from the mug, in the room's light. */
private fun DrawScope.steam(t: Double, filter: ColorFilter) {
    RoomMotion.WISPS.forEachIndexed { i, wisp ->
        val (move, alpha) = RoomMotion.wisp(wisp, t)
        if (alpha <= 0f) return@forEachIndexed
        withTransform({ transform(composeMatrix(move, 1f)) }) {
            drawPath(WISP_PATHS[i], Color.White, alpha = alpha * 0.85f, style = Stroke(3f, cap = StrokeCap.Round), colorFilter = filter)
        }
    }
}

// ---------- sky (canvas px; the caller scales) ----------

private val DAY_SKY = listOf(0f to Color(0xFF2E74D6), 0.55f to Color(0xFF6FB2F2), 1f to Color(0xFFCDE8FB))
private val DAWN_SKY = listOf(0f to Color(0xFF5B6FB8), 0.55f to Color(0xFFE9A3A6), 1f to Color(0xFFFFD39A))
private val DUSK_SKY = listOf(0f to Color(0xFF3A3C8C), 0.5f to Color(0xFFD9677A), 1f to Color(0xFFFFA552))
private val NIGHT_SKY = listOf(0f to Color(0xFF070C24), 0.6f to Color(0xFF16224D), 1f to Color(0xFF2A3A6E))

/** The design's sky rectangle (its gradients run from y 20 to 440), clipped to the glass. */
private fun DrawScope.skyColoursSunAndMoon(scene: LofiScene) {
    clipRect(SkyMath.GLASS_LEFT, SkyMath.GLASS_TOP, SkyMath.GLASS_RIGHT, SkyMath.GLASS_BOTTOM) {
        fun gradient(stops: List<Pair<Float, Color>>, alpha: Float) {
            if (alpha <= 0f) return
            drawRect(
                Brush.verticalGradient(*stops.toTypedArray(), startY = 20f, endY = 440f),
                topLeft = Offset(500f, 20f), size = Size(560f, 420f), alpha = alpha,
            )
        }
        gradient(DAY_SKY, 1f)
        gradient(DAWN_SKY, scene.opacity("tod-op-dawn"))
        gradient(DUSK_SKY, scene.opacity("tod-op-dusk"))
        gradient(NIGHT_SKY, scene.opacity("tod-op-night"))
        moon(scene)
        sun(scene)
    }
}

private fun DrawScope.moon(scene: LofiScene) {
    val alpha = scene.opacity("tod-moon")
    if (alpha <= 0f) return
    val center = Offset(790f, 88f)
    drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint().apply { this.alpha = alpha })
    softDisc(center, 64f, 24f, Color(0xFFDDE6FF), scene.moon.glow)
    drawCircle(Color(0xFF2B3766), 22f, center, alpha = 0.6f)
    drawPath(moonPath(scene), Color(0xFFF4F1E4))
    drawContext.canvas.restore()
}

/** The crisp sun; the weather lets only [WeatherSettings.sunvis] of it through. */
private fun DrawScope.sun(scene: LofiScene) {
    val visible = scene.weather.sunvis
    if (visible <= 0f) return
    val at = scene.offset("tod-sun").let { Offset(it.x, it.y) }
    drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint().apply { alpha = visible })
    softDisc(at, 130f, 24f, Color(0xFFFFF6D6), 0.55f)
    softDisc(at, 110f, 24f, Color(0xFFFF9A55), scene.opacity("tod-sunwarm"))
    drawCircle(Color(0xFFFFFDF2), 34f, at)
    drawCircle(Color(0xFFFFC27A), 34f, at, alpha = scene.opacity("tod-sundisc"))
    drawContext.canvas.restore()
}

private fun DrawScope.starField(manifest: LofiManifest, alpha: Float, t: Double, scale: Float) {
    for (star in manifest.stars) {
        drawCircle(Color.White, star.r * scale, Offset(star.x * scale, star.y * scale), alpha = alpha * SkyMath.starAlpha(star, t))
    }
}

private fun DrawScope.drawClouds(images: LofiImages, clouds: List<LofiManifest.Cloud>, wind: Float, filter: ColorFilter, t: Double, scale: Float) {
    val sprite = images.manifest.cloudSprite
    val image = images[LofiImages.CLOUD]
    for (cloud in clouds) {
        val x = cloud.cx + SkyMath.cloudOffset(cloud, wind, t)
        val s = cloud.scale
        drawImage(
            image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, image.height),
            dstOffset = IntOffset(((x + sprite.x0 * s) * scale).roundToInt(), ((cloud.cy + sprite.y0 * s) * scale).roundToInt()),
            dstSize = IntSize((sprite.w * s * scale).roundToInt(), (sprite.h * s * scale).roundToInt()),
            colorFilter = filter,
            filterQuality = FilterQuality.Medium,
        )
    }
}

// ---------- room ----------

private fun offscreen(size: IntSize, background: Color = Color.Transparent, draw: DrawScope.() -> Unit): ImageBitmap {
    val image = ImageBitmap(size.width, size.height)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(size.width.toFloat(), size.height.toFloat())) {
        if (background != Color.Transparent) drawRect(background)
        draw()
    }
    return image
}

/** One phase's layers, faded together, with the weather's grade. */
private fun DrawScope.group(group: RoomPlan.PhaseGroup, images: LofiImages, scale: Float, grade: ColorFilter?) {
    val paint = Paint().apply {
        alpha = group.alpha
        colorFilter = grade
    }
    drawContext.canvas.saveLayer(Rect(Offset.Zero, size), paint)
    group.layers.forEach { layer(images, it, scale) }
    drawContext.canvas.restore()
}

private fun DrawScope.layer(
    images: LofiImages,
    draw: RoomPlan.LayerDraw,
    scale: Float,
    blendMode: BlendMode = BlendMode.SrcOver,
    colorFilter: ColorFilter? = null,
) {
    val box = images.manifest.layers.getValue(draw.layer)
    val image = images[draw.layer]
    drawImage(
        image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset((box.x * scale).roundToInt(), (box.y * scale).roundToInt()),
        dstSize = IntSize((box.w * scale).roundToInt(), (box.h * scale).roundToInt()),
        alpha = draw.alpha,
        blendMode = blendMode,
        colorFilter = colorFilter,
        filterQuality = FilterQuality.Medium,
    )
}

/** Brightness and saturation multipliers as one colour matrix; none under clear skies. */
private fun matrixFilter(grade: RoomPlan.Grade): ColorFilter? {
    if (grade.brightness == 1f && grade.saturation == 1f) return null
    return ColorFilter.colorMatrix(ColorMatrix(CssFilter(brightness = grade.brightness, saturate = grade.saturation).colorMatrix()))
}
