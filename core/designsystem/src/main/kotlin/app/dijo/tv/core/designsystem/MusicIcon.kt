package app.dijo.tv.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter

/**
 * The music button's icon (canvas board "Home · theme music button", locked Dec 9). On: the note.
 * Off: the note dimmed, cut away around a bold, bright line through it, so the state reads from the
 * couch. Focused, all of it is white.
 */
@Composable
fun MusicIcon(on: Boolean, focused: Boolean, modifier: Modifier = Modifier) {
    val note = rememberVectorPainter(DijoIcons.Music)
    val noteColor = when {
        focused -> Color.White
        on -> DijoColors.TextOnSurface
        else -> DijoColors.IconOff
    }
    val lineColor = if (focused) Color.White else DijoColors.TextOnSurface
    // Offscreen, so the cut-away clears the note only, not what is behind the button.
    Canvas(modifier.size(24.cdp).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        with(note) { draw(size, colorFilter = ColorFilter.tint(noteColor)) }
        if (!on) {
            val u = size.width / 24f
            val from = Offset(3 * u, 3 * u)
            val to = Offset(21 * u, 21 * u)
            drawLine(Color.Black, from, to, strokeWidth = 7 * u, cap = StrokeCap.Round, blendMode = BlendMode.Clear)
            drawLine(lineColor, from, to, strokeWidth = 2.8f * u, cap = StrokeCap.Round)
        }
    }
}
