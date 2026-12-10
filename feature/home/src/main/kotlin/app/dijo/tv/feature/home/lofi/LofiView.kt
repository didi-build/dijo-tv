package app.dijo.tv.feature.home.lofi

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntRect
import kotlin.math.ceil
import kotlin.math.floor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

/**
 * What only changes with the light, drawn once into images: the sky's colours and moon; the sun; the
 * roofs, fog and drops in front of the clouds; the room behind and in front of the dog; his head; the
 * light. [build] does the drawing and can run off the main thread, so a new frame never stalls the
 * animation. [LofiView] copies these images every frame, with the moving parts drawn live in between.
 */
class LofiFrame private constructor(
    val scene: LofiScene,
    val size: IntSize,
    internal val plan: RoomPlan,
    internal val scale: Float,
    internal val glassAt: IntOffset,
    internal val skyBack: ImageBitmap,
    internal val sun: ImageBitmap?,
    internal val skyFront: ImageBitmap,
    internal val glass: ImageBitmap,
    internal val back: ImageBitmap,
    internal val front: ImageBitmap,
    internal val headAt: IntOffset,
    internal val head: ImageBitmap,
    internal val light: ImageBitmap,
    internal val grade: ColorFilter?,
    internal val cloudFilter: ColorFilter,
    internal val steamFilter: ColorFilter,
) {
    /** Memory this frame's offscreen images take (the window, room and light caches), for Developer mode. */
    fun cacheBytes(): Long = listOfNotNull(skyBack, sun, skyFront, glass, back, front, head, light).sumOf { with(LofiImages) { it.bytes() } }

    companion object {
        /** Draws [scene] for a box of [size] px. Decodes the images it needs and lets go of the others. */
        fun build(images: LofiImages, scene: LofiScene, size: IntSize): LofiFrame {
            val plan = RoomPlan.of(scene, images.manifest)
            val scale = size.width / CANVAS_WIDTH
            val roofFilter = ColorFilter.colorMatrix(ColorMatrix(scene.filter("tod-roofs").colorMatrix()))
            val cityLights = scene.opacity("tod-citylights")
            val grade = matrixFilter(plan.grade)
            // The window's images only cover the glass.
            val glassBox = pixelBox(SkyMath.GLASS_LEFT, SkyMath.GLASS_TOP, SkyMath.GLASS_RIGHT, SkyMath.GLASS_BOTTOM, scale)
            fun inGlass(draw: DrawScope.() -> Unit) = offscreen(glassBox.size) {
                translate(-glassBox.left.toFloat(), -glassBox.top.toFloat()) {
                    scale(scale, pivot = Offset.Zero) { clipRect(SkyMath.GLASS_LEFT, SkyMath.GLASS_TOP, SkyMath.GLASS_RIGHT, SkyMath.GLASS_BOTTOM) { draw() } }
                }
            }
            val skyBack = inGlass { skyColoursAndMoon(scene) }
            // The sun moves all day: it is drawn on its own, so it can glide between frames.
            val sun = if (scene.weather.sunvis > 0f) {
                val side = ceil(2 * SUN_REACH * scale).toInt()
                offscreen(IntSize(side, side)) { scale(scale, pivot = Offset.Zero) { sun(scene, Offset(side / 2f / scale, side / 2f / scale)) } }
            } else {
                null
            }
            // still, in front of the clouds and overcast: roofs (snow on them), city lights, fog, snow on the sill
            val skyFront = inGlass {
                withTransform({ scale(1f / scale, pivot = Offset.Zero) }) {
                    layer(images, RoomPlan.LayerDraw("roofs", 1f), scale, colorFilter = roofFilter)
                    if (scene.weather.snowcap > 0f) layer(images, RoomPlan.LayerDraw("roofcaps", scene.weather.snowcap), scale, colorFilter = roofFilter)
                    if (cityLights > 0f) layer(images, RoomPlan.LayerDraw("citylights", cityLights), scale)
                }
                fog(scene)
                sillSnow(scene)
            }
            val glass = inGlass { drops(scene) }
            val back = offscreen(size) { plan.back.forEach { group(it, images, scale, grade) } }
            // The dog's head moves as he breathes: it is lifted out of the front image and drawn on its own.
            val front = offscreen(size) {
                plan.front.forEach { group(it, images, scale, grade) }
                layer(images, RoomPlan.LayerDraw(HEAD, 1f), scale, blendMode = BlendMode.DstOut)
            }
            val mask = images.manifest.layers.getValue(HEAD)
            val headBox = pixelBox(mask.x, mask.y, mask.x + mask.w, mask.y + mask.h, scale)
            val head = offscreen(headBox.size) {
                translate(-headBox.left.toFloat(), -headBox.top.toFloat()) {
                    plan.front.forEach { group(it, images, scale, grade) }
                    layer(images, RoomPlan.LayerDraw(HEAD, 1f), scale, blendMode = BlendMode.DstIn)
                }
            }
            val light = offscreen(size, Color.Black) { plan.light.forEach { layer(images, it, scale, blendMode = BlendMode.Screen) } }
            images.retainPhases(plan.layers)
            return LofiFrame(
                scene, size, plan, scale,
                glassBox.topLeft, skyBack, sun, skyFront, glass, back, front, headBox.topLeft, head, light,
                grade,
                cloudFilter = ColorFilter.colorMatrix(ColorMatrix(scene.filter("tod-clouds").colorMatrix())),
                steamFilter = ColorFilter.colorMatrix(ColorMatrix(scene.filter("tod-room").colorMatrix())),
            )
        }
    }
}

/**
 * The Lo-fi room with its live sky, filling its box (16:9), from a [frame] built for that box's size.
 * [seconds] is read only while drawing, so the clouds, rain and the dog move without recomposing.
 * [light] is the time-of-day mix right now, read while drawing too, so the sun glides along its path
 * between frames (which are drawn only when the light visibly changes); by default the frame's own.
 */
@Composable
fun LofiView(
    images: LofiImages,
    frame: LofiFrame,
    seconds: () -> Double,
    modifier: Modifier = Modifier,
    light: () -> PhaseMix = { frame.scene.mix },
) {
    Box(modifier.fillMaxSize().drawBehind { drawFrame(images, frame, seconds(), light()) })
}

/** The room as it looks at [t] seconds with the [light] mix, drawn into one image of the frame's size (for [RoomSnapshot]). */
internal fun LofiFrame.picture(images: LofiImages, t: Double, light: PhaseMix): ImageBitmap =
    offscreen(size) { drawFrame(images, this@picture, t, light) }

private fun DrawScope.drawFrame(images: LofiImages, frame: LofiFrame, t: Double, light: PhaseMix) {
    val scene = frame.scene
    val scale = frame.scale
    val sunAt = scene.offset("tod-sun", light).let { Offset(it.x, it.y) }
    val stars = scene.opacity("tod-stars")
    val clouds = images.manifest.clouds + scene.weather.layout.clouds
    drawImage(frame.skyBack, topLeft = frame.glassAt.toOffset())
    clipRect(SkyMath.GLASS_LEFT * scale, SkyMath.GLASS_TOP * scale, SkyMath.GLASS_RIGHT * scale, SkyMath.GLASS_BOTTOM * scale) {
        frame.sun?.let { drawImage(it, Offset(sunAt.x * scale - it.width / 2f, sunAt.y * scale - it.height / 2f), alpha = scene.weather.sunvis) }
        if (stars > 0f) starField(images.manifest, stars, t, scale)
        drawClouds(images, clouds, scene.weather.wind, frame.cloudFilter, t, scale)
        scale(scale, pivot = Offset.Zero) {
            overcast(scene, t)
            glowThrough(scene, sunAt)
            lightning(scene, t)
        }
        drawImage(frame.skyFront, topLeft = frame.glassAt.toOffset())
        scale(scale, pivot = Offset.Zero) { falling(scene, t) }
        drawImage(frame.glass, topLeft = frame.glassAt.toOffset())
        scale(scale, pivot = Offset.Zero) { trickles(scene, t) }
    }
    drawImage(frame.back)
    scale(scale, pivot = Offset.Zero) { steam(t, frame.steamFilter) }
    withTransform({ transform(composeMatrix(RoomMotion.body(t), scale)) }) {
        frame.plan.body.forEach { layer(images, it, scale, colorFilter = frame.grade) }
    }
    drawImage(frame.front)
    withTransform({ transform(composeMatrix(RoomMotion.head(t), scale)) }) { drawImage(frame.head, topLeft = frame.headAt.toOffset()) }
    frame.plan.lamplit.forEach { layer(images, it, scale, blendMode = BlendMode.Overlay) }
    drawImage(frame.light, blendMode = BlendMode.Screen)
}

/** A canvas-px rectangle at [scale], rounded outwards to whole screen px. */
private fun pixelBox(left: Float, top: Float, right: Float, bottom: Float, scale: Float) = IntRect(
    floor(left * scale).toInt(), floor(top * scale).toInt(), ceil(right * scale).toInt(), ceil(bottom * scale).toInt(),
)

private fun IntOffset.toOffset() = Offset(x.toFloat(), y.toFloat())

private const val CANVAS_WIDTH = 1280f
private const val HEAD = "headmask"
private val GLASS = Rect(SkyMath.GLASS_LEFT, SkyMath.GLASS_TOP, SkyMath.GLASS_RIGHT, SkyMath.GLASS_BOTTOM)
private val EVERYWHERE = Rect(-1e5f, -1e5f, 1e5f, 1e5f)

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
private fun DrawScope.skyColoursAndMoon(scene: LofiScene) {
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
    }
}

private fun DrawScope.moon(scene: LofiScene) {
    val alpha = scene.opacity("tod-moon")
    if (alpha <= 0f) return
    val center = Offset(790f, 88f)
    drawContext.canvas.saveLayer(GLASS, Paint().apply { this.alpha = alpha })
    softDisc(center, 64f, 24f, Color(0xFFDDE6FF), scene.moon.glow)
    drawCircle(Color(0xFF2B3766), 22f, center, alpha = 0.6f)
    drawPath(moonPath(scene), Color(0xFFF4F1E4))
    drawContext.canvas.restore()
}

/** How far the sun's glow reaches from its centre: the widest soft disc, 130 + 3 sigma. */
private const val SUN_REACH = 130f + 3 * 24f

/** The crisp sun at [at], fully visible: the weather lets only [WeatherSettings.sunvis] of it through when it is drawn. */
private fun DrawScope.sun(scene: LofiScene, at: Offset) {
    softDisc(at, 130f, 24f, Color(0xFFFFF6D6), 0.55f)
    softDisc(at, 110f, 24f, Color(0xFFFF9A55), scene.opacity("tod-sunwarm"))
    drawCircle(Color(0xFFFFFDF2), 34f, at)
    drawCircle(Color(0xFFFFC27A), 34f, at, alpha = scene.opacity("tod-sundisc"))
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
        // Clouds drift a few px a second: drawn at whole pixels they would step, not glide. The image
        // goes to a whole pixel and the canvas moves it the fraction left over.
        val left = (x + sprite.x0 * s) * scale
        val top = (cloud.cy + sprite.y0 * s) * scale
        translate(left - floor(left), top - floor(top)) {
            drawImage(
                image,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(image.width, image.height),
                dstOffset = IntOffset(floor(left).toInt(), floor(top).toInt()),
                dstSize = IntSize((sprite.w * s * scale).roundToInt(), (sprite.h * s * scale).roundToInt()),
                colorFilter = filter,
                filterQuality = FilterQuality.Medium,
            )
        }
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
    drawContext.canvas.saveLayer(EVERYWHERE, paint) // the caller may have moved the origin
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
