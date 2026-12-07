package app.dijo.tv.core.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp

/**
 * A CSS-style `box-shadow`, drawn only outside the shape. Compose's elevation shadow shows through
 * see-through surfaces (the focused tile, the sheet edge), which the canvas never does.
 *
 * [blur] is Android's shadow radius: for a CSS blur of B px pass about 0.85 * B
 * (CSS blur B is a Gaussian with sigma B / 2; Android's radius is about sigma / 0.577).
 */
fun Modifier.dropShadow(cornerRadius: Dp, blur: Dp, offsetX: Dp, offsetY: Dp, alpha: Float): Modifier = drawBehind {
    val r = cornerRadius.toPx()
    val outline = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }
    val paint = android.graphics.Paint().apply {
        color = Color.Black.toArgb()
        setShadowLayer(blur.toPx(), offsetX.toPx(), offsetY.toPx(), Color.Black.copy(alpha = alpha).toArgb())
    }
    clipPath(outline, ClipOp.Difference) {
        drawIntoCanvas { it.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, paint) }
    }
}
