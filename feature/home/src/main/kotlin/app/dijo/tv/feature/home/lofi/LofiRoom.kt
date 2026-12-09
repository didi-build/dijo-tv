package app.dijo.tv.feature.home.lofi

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/**
 * The Lo-fi room, filling its box (16:9). [sky] draws what shows through the window, behind the room.
 * The room behind and in front of the dog, and the light, are drawn into images that are only redrawn
 * when [plan] changes; each frame then only copies them, with the dog's body drawn live in between.
 */
@Composable
fun LofiRoom(
    images: LofiImages,
    plan: RoomPlan,
    modifier: Modifier = Modifier,
    sky: DrawScope.() -> Unit = {},
) {
    androidx.compose.foundation.layout.Box(
        modifier.fillMaxSize().drawWithCache {
            val scale = size.width / CANVAS_WIDTH
            val px = IntSize(size.width.roundToInt(), size.height.roundToInt())
            val grade = gradeFilter(plan.grade)
            val back = offscreen(px) { plan.back.forEach { group(it, images, scale, grade) } }
            val front = offscreen(px) { plan.front.forEach { group(it, images, scale, grade) } }
            val light = offscreen(px, Color.Black) { plan.light.forEach { layer(images, it, scale, blendMode = BlendMode.Screen) } }
            onDrawBehind {
                sky()
                drawImage(back)
                plan.body.forEach { layer(images, it, scale, colorFilter = grade) }
                drawImage(front)
                plan.lamplit.forEach { layer(images, it, scale, blendMode = BlendMode.Overlay) }
                drawImage(light, blendMode = BlendMode.Screen)
            }
        },
    )
}

private const val CANVAS_WIDTH = 1280f

private fun offscreen(size: IntSize, background: Color = Color.Transparent, draw: DrawScope.() -> Unit): ImageBitmap {
    val image = ImageBitmap(size.width, size.height)
    val canvas = Canvas(image)
    CanvasDrawScope().draw(androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr, canvas, Size(size.width.toFloat(), size.height.toFloat())) {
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
private fun gradeFilter(grade: RoomPlan.Grade): ColorFilter? {
    if (grade.brightness == 1f && grade.saturation == 1f) return null
    val m = ColorMatrix().apply { setToSaturation(grade.saturation) }
    m.timesAssign(ColorMatrix(floatArrayOf(
        grade.brightness, 0f, 0f, 0f, 0f,
        0f, grade.brightness, 0f, 0f, 0f,
        0f, 0f, grade.brightness, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )))
    return ColorFilter.colorMatrix(m)
}
