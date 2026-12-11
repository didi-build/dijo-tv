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
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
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
 * roofs, fog and drops in front of the clouds; the whole room, lit, in one image; and a small patch
 * around the dog, the only part of the room that moves. [build] does the drawing and can run off the
 * main thread, so a new frame never stalls the animation. [LofiView] copies these images every frame,
 * with the moving parts drawn live in between.
 *
 * Kept to as few full-screen images as possible, because copying them is most of the TV's work each
 * frame (Dec 10: 10.9 ms of GPU time of a 16.7 ms frame with the room in three full-screen layers).
 * Outside the window the room is solid, so its light is painted straight into [room]. Inside the
 * window the light also falls on the moving sky, so there it is drawn live ([windowLight]) over the
 * room and sky, as before. Around the dog, the room's layers are kept as small crops ([dog]) so he can
 * breathe between them.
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
    /** Drops on the glass; null when the weather has none. */
    internal val glass: ImageBitmap?,
    /** The whole room, lit, with the window clear where the sky shows. Light inside the window is not in it. */
    internal val room: ImageBitmap,
    /** The light that falls through the window, screen-blended live over the room and sky in the glass. */
    internal val windowLight: ImageBitmap,
    /** The curtains and plants that sway, cluster by cluster, drawn over the room where it holds only what is behind them. */
    internal val sway: List<SwayCluster>,
    internal val dog: DogPatch,
    internal val headAt: IntOffset,
    internal val head: ImageBitmap,
    internal val grade: ColorFilter?,
    internal val cloudFilter: ColorFilter,
    internal val steamFilter: ColorFilter,
) {
    /** The frame's own offscreen images: the window, room and light caches. */
    private fun ownImages(): List<ImageBitmap> =
        listOfNotNull(skyBack, sun, skyFront, glass, room, windowLight, dog.back, dog.front, dog.light, head) +
            sway.flatMap { c -> listOf(c.light) + c.pieces.flatMap { listOfNotNull(it.image, it.after) } }

    /** Memory this frame's offscreen images take, for Developer mode. */
    fun cacheBytes(): Long = ownImages().sumOf { with(LofiImages) { it.bytes() } }

    /**
     * Starts sending every image this frame draws live to the GPU, in the background on the render
     * thread, so that the first frame to show it does not stop to upload some 30 MB at once (a dropped
     * frame of a tenth of a second or more as the live room came in, Dec 11). Call before showing it.
     */
    internal fun prepareToDraw(images: LofiImages) {
        ownImages().forEach { it.prepareToDraw() }
        (plan.body + plan.lamplit).forEach { images[it.layer].prepareToDraw() }
        images[LofiImages.CLOUD].prepareToDraw()
    }

    /**
     * Swaying pieces whose swing overlaps, in their [box] (screen px): each piece turning about its origin
     * and the room's layers drawn after it, in order; then, over the box, the arm lamp's light (if it
     * reaches) and the room's [light], live, because the pieces move under them.
     */
    class SwayCluster internal constructor(
        internal val box: IntRect,
        internal val pieces: List<SwayPiece>,
        internal val lamplit: Boolean,
        internal val light: ImageBitmap,
    )

    /** One piece at rest ([image] at [at]), turning about [origin] (screen px), and what is drawn after it ([after] at [afterAt]). */
    class SwayPiece internal constructor(
        internal val at: IntOffset,
        internal val image: ImageBitmap?,
        internal val origin: Offset,
        internal val period: Float,
        internal val degrees: Float,
        internal val afterAt: IntOffset,
        internal val after: ImageBitmap?,
    )

    /**
     * The room around the dog, at [at] in screen px, in the layers he moves between: what is behind
     * him, what is in front of him (with a hole where his head goes), and the light on top.
     */
    class DogPatch internal constructor(
        internal val at: IntOffset,
        internal val back: ImageBitmap,
        internal val front: ImageBitmap,
        internal val light: ImageBitmap,
    )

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
            val skyBack = inGlass {
                skyColours(scene)
                moon(scene)
            }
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
            val glass = if (scene.weather.layout.drops.isEmpty()) null else inGlass { drops(scene) }
            fun DrawScope.back() = plan.back.forEach { group(it, images, scale, grade) }
            fun DrawScope.front() = plan.front.forEach { group(it, images, scale, grade) }
            fun DrawScope.lamplit() = plan.lamplit.forEach { layer(images, it, scale, blendMode = BlendMode.Overlay) }
            fun DrawScope.light() = plan.light.forEach { layer(images, it, scale, blendMode = BlendMode.Screen) }
            val swayBoxes = plan.sway.map { c ->
                val b = images.manifest.sway.clusters.first { it.name == c.name }.box
                pixelBox(b[0], b[1], b[2], b[3], scale)
            }
            val room = offscreen(size) {
                back()
                front()
                // In the swaying pieces' boxes the room holds only what is behind them; their light goes on live.
                outside(swayBoxes) { lamplit() }
                // Outside the window the room is solid, so its light can be painted straight on.
                clipRect(glassBox.left.toFloat(), glassBox.top.toFloat(), glassBox.right.toFloat(), glassBox.bottom.toFloat(), ClipOp.Difference) {
                    outside(swayBoxes) { light() }
                }
                plan.sway.zip(swayBoxes).forEach { (cluster, box) ->
                    clipRect(box.left.toFloat(), box.top.toFloat(), box.right.toFloat(), box.bottom.toFloat()) {
                        drawRect(Color.Black, blendMode = BlendMode.Clear)
                        cluster.under.forEach { group(it, images, scale, grade) }
                    }
                }
            }
            fun crop(box: IntRect, background: Color = Color.Transparent, draw: DrawScope.() -> Unit) =
                offscreen(box.size, background) { translate(-box.left.toFloat(), -box.top.toFloat()) { draw() } }
            val windowLight = crop(glassBox, Color.Black) { light() }
            val sway = plan.sway.zip(swayBoxes).map { (cluster, box) ->
                val lamplitBoxes = plan.lamplit.map { images.manifest.layers.getValue(it.layer).let { l -> pixelBox(l.x, l.y, l.x + l.w, l.y + l.h, scale) } }
                SwayCluster(
                    box = box,
                    pieces = cluster.steps.map { step ->
                        val piece = images.manifest.sway.pieces.first { it.name == step.name }
                        val pieceBox = extent(step.piece, images, scale, box)
                        val afterBox = extent(step.after, images, scale, box)
                        SwayPiece(
                            at = pieceBox?.topLeft ?: IntOffset.Zero,
                            image = pieceBox?.let { b -> crop(b) { step.piece.forEach { group(it, images, scale, grade) } } },
                            origin = Offset(piece.origin[0] * scale, piece.origin[1] * scale),
                            period = piece.period,
                            degrees = piece.degrees,
                            afterAt = afterBox?.topLeft ?: IntOffset.Zero,
                            after = afterBox?.let { b -> crop(b) { step.after.forEach { group(it, images, scale, grade) } } },
                        )
                    },
                    lamplit = lamplitBoxes.any { it.overlaps(box) },
                    light = crop(box, Color.Black) { light() },
                )
            }
            // The dog breathes between the room's back and front layers, under its lamp light and window light.
            val dogBox = pixelBox(DOG.left, DOG.top, DOG.right, DOG.bottom, scale)
            val dog = DogPatch(
                at = dogBox.topLeft,
                back = crop(dogBox) { back() },
                front = crop(dogBox) {
                    front()
                    layer(images, RoomPlan.LayerDraw(HEAD, 1f), scale, blendMode = BlendMode.DstOut)
                },
                light = crop(dogBox, Color.Black) { light() },
            )
            val mask = images.manifest.layers.getValue(HEAD)
            val headBox = pixelBox(mask.x, mask.y, mask.x + mask.w, mask.y + mask.h, scale)
            val head = offscreen(headBox.size) {
                translate(-headBox.left.toFloat(), -headBox.top.toFloat()) {
                    front()
                    layer(images, RoomPlan.LayerDraw(HEAD, 1f), scale, blendMode = BlendMode.DstIn)
                }
            }
            // The swaying pieces' layers are drawn only here, into the frame's own images: let them go until the next frame.
            images.retainPhases(plan.layers - plan.swayLayers)
            return LofiFrame(
                scene, size, plan, scale,
                glassBox.topLeft, skyBack, sun, skyFront, glass, room, windowLight, sway, dog, headBox.topLeft, head,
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

/**
 * The room as it looks at [t] seconds with the [light] mix, drawn into one image of the frame's size
 * (for [RoomSnapshot] and [BuiltInRoom]). The sky in it is blank, only its colours: no sun, moon,
 * stars, clouds or falling weather, so all of them fade in with the live room instead of jumping
 * from where the still had them (the user's call, Dec 10).
 */
internal fun LofiFrame.picture(images: LofiImages, t: Double, light: PhaseMix): ImageBitmap =
    offscreen(size) { drawFrame(images, this@picture, t, light, still = true) }

/** The room at [t] seconds with the [light] mix, for a caller that draws it itself ([LofiBackground]). */
internal fun DrawScope.drawRoom(images: LofiImages, frame: LofiFrame, t: Double, light: PhaseMix) = drawFrame(images, frame, t, light)

private fun DrawScope.drawFrame(images: LofiImages, frame: LofiFrame, t: Double, light: PhaseMix, still: Boolean = false) {
    val scene = frame.scene
    val scale = frame.scale
    val sunAt = scene.offset("tod-sun", light).let { Offset(it.x, it.y) }
    val stars = scene.opacity("tod-stars")
    val clouds = images.manifest.clouds + scene.weather.layout.clouds
    if (still) scale(scale, pivot = Offset.Zero) { skyColours(scene) } else drawImage(frame.skyBack, topLeft = frame.glassAt.toOffset())
    clipRect(SkyMath.GLASS_LEFT * scale, SkyMath.GLASS_TOP * scale, SkyMath.GLASS_RIGHT * scale, SkyMath.GLASS_BOTTOM * scale) {
        if (!still) {
            frame.sun?.let { drawImage(it, Offset(sunAt.x * scale - it.width / 2f, sunAt.y * scale - it.height / 2f), alpha = scene.weather.sunvis) }
            if (stars > 0f) starField(images.manifest, stars, t, scale)
            drawClouds(images, clouds, scene.weather.wind, frame.cloudFilter, t, scale)
            scale(scale, pivot = Offset.Zero) {
                overcast(scene, t)
                glowThrough(scene, sunAt)
                lightning(scene, t)
            }
        }
        drawImage(frame.skyFront, topLeft = frame.glassAt.toOffset())
        if (!still) scale(scale, pivot = Offset.Zero) { falling(scene, t) }
        frame.glass?.let { drawImage(it, topLeft = frame.glassAt.toOffset()) }
        if (!still) scale(scale, pivot = Offset.Zero) { trickles(scene, t) }
    }
    drawImage(frame.room)
    frame.sway.forEach { swayCluster(it, images, frame, t) }
    scale(scale, pivot = Offset.Zero) { steam(t, frame.steamFilter) }
    // The window's light falls on the room, the steam and the sky alike: screen-blended over all of them.
    val glass = frame.glassAt.toOffset()
    clipRect(glass.x, glass.y, glass.x + frame.windowLight.width, glass.y + frame.windowLight.height) {
        drawImage(frame.windowLight, topLeft = glass, blendMode = BlendMode.Screen)
    }
    // The dog, breathing between the room's layers. Only this small patch of the room is redrawn.
    val dog = frame.dog
    val at = dog.at.toOffset()
    drawImage(dog.back, topLeft = at)
    clipRect(at.x, at.y, at.x + dog.back.width, at.y + dog.back.height) {
        withTransform({ transform(composeMatrix(RoomMotion.body(t), scale)) }) {
            frame.plan.body.forEach { layer(images, it, scale, colorFilter = frame.grade) }
        }
        drawImage(dog.front, topLeft = at)
        withTransform({ transform(composeMatrix(RoomMotion.head(t), scale)) }) { drawImage(frame.head, topLeft = frame.headAt.toOffset()) }
        frame.plan.lamplit.forEach { layer(images, it, scale, blendMode = BlendMode.Overlay) }
        drawImage(dog.light, topLeft = at, blendMode = BlendMode.Screen)
    }
}

/** One cluster of swaying pieces, over the room: each piece at its turn for [t], the room in front of it, then the light. */
private fun DrawScope.swayCluster(cluster: LofiFrame.SwayCluster, images: LofiImages, frame: LofiFrame, t: Double) {
    val box = cluster.box
    clipRect(box.left.toFloat(), box.top.toFloat(), box.right.toFloat(), box.bottom.toFloat()) {
        cluster.pieces.forEach { piece ->
            piece.image?.let { image ->
                rotate(RoomMotion.sway(t, piece.period, piece.degrees), pivot = piece.origin) { drawImage(image, topLeft = piece.at.toOffset()) }
            }
            piece.after?.let { drawImage(it, topLeft = piece.afterAt.toOffset()) }
        }
        if (cluster.lamplit) frame.plan.lamplit.forEach { layer(images, it, frame.scale, blendMode = BlendMode.Overlay) }
        // In the window the light falls on the sky too, and goes on with the window's light, after this.
        val glass = frame.glassAt.toOffset()
        clipRect(glass.x, glass.y, glass.x + frame.windowLight.width, glass.y + frame.windowLight.height, ClipOp.Difference) {
            drawImage(cluster.light, topLeft = box.topLeft.toOffset(), blendMode = BlendMode.Screen)
        }
    }
}

/** Draws [draw] everywhere except in [boxes]. */
private fun DrawScope.outside(boxes: List<IntRect>, draw: DrawScope.() -> Unit) {
    if (boxes.isEmpty()) return draw()
    val b = boxes.first()
    clipRect(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(), ClipOp.Difference) { outside(boxes.drop(1), draw) }
}

/** Where [groups]' layers lie (screen px), within [box]; null if nowhere. */
private fun extent(groups: List<RoomPlan.PhaseGroup>, images: LofiImages, scale: Float, box: IntRect): IntRect? {
    val boxes = groups.flatMap { it.layers }.map { images.manifest.layers.getValue(it.layer).let { l -> pixelBox(l.x, l.y, l.x + l.w, l.y + l.h, scale) } }
    if (boxes.isEmpty()) return null
    val all = IntRect(boxes.minOf { it.left }, boxes.minOf { it.top }, boxes.maxOf { it.right }, boxes.maxOf { it.bottom }).intersect(box)
    return if (all.width > 0 && all.height > 0) all else null
}

/** A canvas-px rectangle at [scale], rounded outwards to whole screen px. */
private fun pixelBox(left: Float, top: Float, right: Float, bottom: Float, scale: Float) = IntRect(
    floor(left * scale).toInt(), floor(top * scale).toInt(), ceil(right * scale).toInt(), ceil(bottom * scale).toInt(),
)

private fun IntOffset.toOffset() = Offset(x.toFloat(), y.toFloat())

private const val CANVAS_WIDTH = 1280f
private const val HEAD = "headmask"
private val GLASS = Rect(SkyMath.GLASS_LEFT, SkyMath.GLASS_TOP, SkyMath.GLASS_RIGHT, SkyMath.GLASS_BOTTOM)

/**
 * Everywhere the breathing dog can reach (canvas px): his body grows up to 1.5% wider and 7.5% taller
 * from his belly, his head lifts 2 px and nods 1°, with a few px to spare. Outside the window, so the
 * room is solid under it.
 */
private val DOG = Rect(1038f, 474f, 1194f, 558f)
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
private fun DrawScope.skyColours(scene: LofiScene) {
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
