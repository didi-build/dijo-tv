package app.dijo.tv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp

/**
 * The right-hand sheet both All apps and Settings use (canvas: 580 px wide, #121726, a hairline on
 * its left edge and a soft shadow over Home). Padding 40 px sides, [top] and [bottom] as the page needs.
 */
@Composable
fun SideSheet(
    modifier: Modifier = Modifier,
    spacing: Dp = 12.cdp,
    top: Dp = 34.cdp,
    bottom: Dp = 0.cdp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .width(DijoMetrics.SHEET_WIDTH.cdp)
            .fillMaxHeight()
            .dropShadow(0.cdp, blur = 51.cdp, offsetX = (-30).cdp, offsetY = 0.cdp, alpha = 0.45f)
            .background(DijoColors.Sheet)
            .leftHairline(1.cdp)
            .padding(start = 40.cdp, end = 40.cdp, top = top, bottom = bottom),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

private fun Modifier.leftHairline(width: Dp): Modifier = drawBehind {
    drawLine(DijoColors.Hairline, Offset(0f, 0f), Offset(0f, size.height), width.toPx())
}
