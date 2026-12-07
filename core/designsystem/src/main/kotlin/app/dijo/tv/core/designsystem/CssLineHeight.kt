package app.dijo.tv.core.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * Gives single-line text the line box a browser would: [lineHeight] tall, with the font's own
 * height centered in it. Browsers let a tight line-height (like the clock's 0.95) overlap the
 * font's built-in space; Android never shrinks text below its natural height. This closes that gap
 * so text lands where the design canvas draws it.
 */
fun Modifier.cssLineHeight(lineHeight: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val box = lineHeight.roundToPx()
    layout(placeable.width, box) {
        // Negative when the font is taller than the line box: same as CSS half-leading.
        placeable.place(0, (box - placeable.height) / 2)
    }
}
